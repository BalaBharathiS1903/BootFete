package com.bhc.bootfeet.config;

import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Component
public class DataSeeder implements CommandLineRunner {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DataSeeder.class);


    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.core.env.Environment environment;

    private final EventRepository eventRepository;
    private final VenueRepository venueRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;

    @Value("${app.admin.default-username:admin}")
    private String defaultAdminUsername;

    @Value("${app.admin.email}")
    private String defaultAdminEmail;

    @Value("${HEAD_SEED_PATH:heads.private.csv}")
    private String seedPath;

    @Value("${app.seed.fixture-users:true}")
    private boolean fixtures;

    private boolean testUsers() {
        return fixtures && environment.matchesProfiles("test & !prod");
    }

    public DataSeeder(
            EventRepository eventRepository,
            VenueRepository venueRepository,
            RoleRepository roleRepository,
            UserRepository userRepository) {
        this.eventRepository = eventRepository;
        this.venueRepository = venueRepository;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        for (RoleName rn : RoleName.values()) {
            roleRepository.findByName(rn).orElseGet(() -> roleRepository.save(new Role(rn)));
        }

        seedAdmin();

        seedProgram();
        importSources();
        importHeads();
        eventRepository.flush();
        log.info("Festival seeding complete");
    }

    private void importSources() {
        try (var input = new org.springframework.core.io.ClassPathResource("event-sources.json").getInputStream()) {
            var sources = new com.fasterxml.jackson.databind.ObjectMapper().readValue(input,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String,com.bhc.bootfeet.entity.EventInformation>>() {});
            sources.forEach((title, info) -> eventRepository.findByTitleIgnoreCase(title)
                    .flatMap(event -> eventRepository.findLockedById(event.getId()))
                    .filter(event -> event.getEditedAt() == null)
                    .ifPresent(event -> {
                        event.setInformation(info);
                        switch (title) {
                            case "Web Design" -> { event.setEventType(EventType.TEAM); event.setMinTeamSize(2); event.setMaxTeamSize(2); }
                            case "Quiz" -> event.setMaxTeamSize(3);
                            case "Marketing" -> { event.setMinTeamSize(3); event.setMaxTeamSize(5); }
                            default -> {}
                        }
                        if (!testUsers()) {
                            User lead = event.getEventHead();
                            if (lead != null && lead.getEmail().matches("lead[.][a-z]+@bhc[.]edu[.]in") && lead.getUsername().startsWith("lead_")) {
                                lead.setActive(false);
                                event.setEventHead(null);
                            }
                        }
                    }));
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Unable to load event sources", ex);
        }
    }

    private void seedAdmin() {
        String email = defaultAdminEmail.trim().toLowerCase(java.util.Locale.ROOT);
        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new IllegalStateException("Set ADMIN_EMAIL to a valid, monitored inbox");
        var existing = userRepository.findByEmailIgnoreCase(email);
        if (existing.isPresent() && (existing.get().getRole()==null || existing.get().getRole().getName()!=RoleName.ADMIN))
            throw new IllegalStateException("ADMIN_EMAIL is already assigned to another account");
        var admins = userRepository.findByRoleNameOrderByFullNameAsc(RoleName.ADMIN);
        User admin = existing.orElseGet(() -> admins.stream().findFirst().orElseGet(User::new));
        for (User old : admins) {
            if (old == admin) continue;
            old.setRole(null);
            old.setActive(false);
            old.setTokenVersion(old.getTokenVersion()+1);
        }
        if (admin.getId()==null) {
            admin.setUsername(defaultAdminUsername.trim().toLowerCase(java.util.Locale.ROOT));
            admin.setFullName("BOOTFETE Administrator");
            admin.setDepartment("MCA");
            admin.setRole(roleRepository.findByName(RoleName.ADMIN).orElseThrow());
        } else if (!email.equals(admin.getEmail())) {
            admin.setTokenVersion(admin.getTokenVersion()+1);
        }
        admin.setEmail(email);
        admin.setActive(true);
        userRepository.save(admin);
    }

    // Fixture identities belong on the server, outside the public schedule bundle.
    private record Staff(String leadUsername, String leadName, String coordinator) {}
    private static final Map<String, Staff> STAFF = Map.of(
            "Debugging", new Staff("lead_debugging", "Pramoth Kumar K", "K. Mohamed Amanullah"),
            "Web Design", new Staff("lead_webdesign", "Joash E", "Dr. Florence Deepa. A"),
            "Quiz", new Staff("lead_quiz", "Arthi K", "Dr. B. Arputhamary"),
            "AI Event", new Staff("lead_ai", "To be confirmed", "To be confirmed"),
            "Software Contest", new Staff("lead_software", "Nithika M", "Dr. Pearly Charles"),
            "Personality Contest", new Staff("lead_personality", "Benjamin Raj R", "Dr. P. Thangaraju"),
            "Marketing", new Staff("lead_marketing", "Atchaya V", "Dr. H. B. Vincent Raj"),
            "Connection", new Staff("lead_connection", "Anirudh", "Dr. M. S. Mythili"));

    private Map<String, Venue> seedVenues() {
        Map<String, Venue> venues = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (var seed : FestivalProgram.DAY.events()) {
            for (var slot : seed.rounds()) {
                String name = slot.venueName() == null ? "" : slot.venueName().strip();
                if (name.isEmpty()) throw unresolvedVenue(seed, slot, null);
                if (venues.containsKey(name)) continue;
                try {
                    Venue venue = venueRepository.findByNameIgnoreCase(name).orElseGet(() -> {
                        Venue created = new Venue();
                        created.setName(name);
                        created.setCapacity(name.contains("Auditorium") ? 350 : 60);
                        return venueRepository.saveAndFlush(created);
                    });
                    venues.put(name, venue);
                } catch (org.springframework.dao.DataAccessException ex) {
                    throw unresolvedVenue(seed, slot, ex);
                }
            }
        }
        return venues;
    }

    private IllegalStateException unresolvedVenue(FestivalProgram.Seed seed, FestivalProgram.Slot slot, Throwable cause) {
        return new IllegalStateException("Cannot resolve venue '" + slot.venueName() + "' for "
                + seed.title() + " - " + seed.nickname() + " (" + slot.type().label() + ")", cause);
    }

    private void seedProgram() {
        Map<String, Venue> venues = seedVenues();
        Map<FestivalProgram.Seed, Event> pending = new LinkedHashMap<>();
        boolean empty = eventRepository.count() == 0;
        Role leadRole = roleRepository.findByName(RoleName.EVENT_HEAD).orElseThrow();
        for (var seed : FestivalProgram.DAY.events()) {
            // V22 added nicknames to existing installations, including events with saved schedules.
            Event event = empty ? new Event() : eventRepository.findByTitleIgnoreCase(seed.title())
                    .flatMap(found -> eventRepository.findLockedById(found.getId())).orElse(null);
            if (event == null || event.getNickname() != null) continue;
            if (empty) {
                event.setTitle(seed.title());
                event.setDescription(seed.desc());
                event.setCategoryColor(seed.color());
                event.setMapLink("https://maps.google.com/?q=Bishop+Heber+College+Trichy");
                event.setEventType(seed.type());
                event.setMinTeamSize(seed.minTeam());
                event.setMaxTeamSize(seed.maxTeam());
                Staff staff = STAFF.get(seed.title());
                if (staff != null) {
                    if (testUsers() && !List.of("AI Event","Connection").contains(seed.title())) {
                        event.setEventHead(testUser(staff.leadUsername(), staff.leadName(), leadRole));
                    }
                    event.setStaffCoordinatorName(staff.coordinator());
                }
            }
            event.setNickname(seed.nickname());
            event = eventRepository.save(event);
            if (event.getRounds().isEmpty()) pending.put(seed, event);
        }
        eventRepository.flush();

        // No lookups while constructing rounds. Only attach fully populated children.
        pending.forEach((seed, event) -> {
            for (var slot : seed.rounds()) {
                Venue venue = venues.get(slot.venueName().strip());
                if (venue == null || venue.getId() == null) throw unresolvedVenue(seed, slot, null);
                Round round = new Round();
                round.setVenue(venue);
                round.setEvent(event);
                round.setRoundType(slot.type());
                round.setRoundDate(FestivalProgram.DAY.date());
                round.setStartTime(slot.start());
                round.setEndTime(slot.end());
                event.getRounds().add(round);
            }
        });
    }

    private User testUser(String username,String name,Role role) {
        User u = new User();
        u.setUsername(username);
        u.setFullName(name);
        u.setEmail(username + "@example.org");
        u.setRole(role);
        return userRepository.save(u);
    }

    private void importHeads() {
        if (testUsers() || seedPath.isBlank()) return;
        var path = java.nio.file.Path.of(seedPath);
        if (!java.nio.file.Files.isRegularFile(path)) return;
        Role role = roleRepository.findByName(RoleName.EVENT_HEAD).orElseThrow();
        try (var lines = java.nio.file.Files.lines(path)) {
            lines.skip(1).filter(line -> !line.isBlank()).forEach(line -> {
                String[] row = line.split(",", -1);
                if (row.length != 5 || !row[1].contains("@")) throw new IllegalArgumentException("Invalid head seed");
                Event event = eventRepository.findByTitleIgnoreCase(row[2]).orElse(null);
                if (event == null || event.getEditedAt()!=null || event.getEventHead()!=null) return;
                User u = userRepository.findByEmailIgnoreCase(row[1]).orElse(null);
                if (u == null) {
                    u = new User();
                    u.setUsername(com.bhc.bootfeet.service.UserIds.allocate(userRepository,row[0],row[3]));
                    u.setEmail(row[1]);
                    u.setFullName(row[0]);
                    u.setStaffCode(row[3]);
                    u.setPhone(row[4]);
                    u.setDepartment("MCA");
                    u.setRole(role);
                    u = userRepository.save(u);
                }
                if (u.getRole().getName()==RoleName.EVENT_HEAD && u.isActive()
                        && eventRepository.findByEventHeadId(u.getId()).isEmpty()) event.setEventHead(u);
            });
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Cannot read head seed",ex);
        }
    }
}
