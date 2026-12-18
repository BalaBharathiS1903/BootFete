package com.bhc.bootfeet.config;

import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Component
public class DataSeeder implements CommandLineRunner {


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

        Map<String, Venue> venues = seedVenues();
        seedEventsWithRoundsAndStaff(venues);
        importSources();
        importHeads();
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

    private Map<String, Venue> seedVenues() {
        record VenueSeed(String name, String building, int capacity) {}
        List<VenueSeed> seeds = List.of(
                new VenueSeed("CS Lab 4", "CS Block", 60),
                new VenueSeed("CS 202", "CS Block", 60),
                new VenueSeed("CS 203", "CS Block", 60),
                new VenueSeed("CS 204", "CS Block", 60),
                new VenueSeed("Multipurpose Auditorium", "Main Campus", 350),
                new VenueSeed("GJ Block Seminar Hall", "GJ Block", 140)
        );
        Map<String, Venue> result = new LinkedHashMap<>();
        for (VenueSeed vs : seeds) {
            Venue venue = venueRepository.findByNameIgnoreCase(vs.name())
                    .orElseGet(() -> {
                        Venue v = new Venue();
                        v.setName(vs.name());
                        v.setBuilding(vs.building());
                        v.setCapacity(vs.capacity());
                        return venueRepository.save(v);
                    });
            result.put(vs.name(), venue);
        }
        return result;
    }

    private void seedEventsWithRoundsAndStaff(Map<String, Venue> venues) {
        if (eventRepository.count() > 0) {
            return;
        }

        LocalDate festDate = LocalDate.of(2027, 1, 20);
        String mapLink = "https://maps.google.com/?q=Bishop+Heber+College+Trichy";
        Role leadRole = roleRepository.findByName(RoleName.EVENT_HEAD).orElseThrow();

        record RoundSeed(RoundType type, LocalTime start, LocalTime end, String venueName) {}
        record EventSeed(
                String title, String desc, String color, EventType type, int minTeam, int maxTeam,
                String leadUsername, String leadName,
                String coordName,
                List<RoundSeed> rounds
        ) {}

        List<EventSeed> seeds = List.of(
                new EventSeed("Debugging",
                        "Track down tricky syntax, logic, and runtime bugs under timed competition.",
                        "purple", EventType.INDIVIDUAL, 1, 1,
                        "lead_debugging", "Pramoth Kumar K",
                        "K. Mohamed Amanullah",
                        List.of(
                                new RoundSeed(RoundType.PRELIMS, LocalTime.of(10, 30), LocalTime.of(11, 0), "CS Lab 4"),
                                new RoundSeed(RoundType.FINALS, LocalTime.of(11, 0), LocalTime.of(12, 0), "CS Lab 4")
                        )),
                new EventSeed("Web Design",
                        "Craft responsive, modern web interfaces from a live creative prompt.",
                        "purple", EventType.INDIVIDUAL, 1, 1,
                        "lead_webdesign", "Joash E",
                        "Dr. Florence Deepa. A",
                        List.of(
                                new RoundSeed(RoundType.PRELIMS, LocalTime.of(10, 30), LocalTime.of(11, 0), "CS Lab 4"),
                                new RoundSeed(RoundType.FINALS, LocalTime.of(11, 0), LocalTime.of(12, 0), "CS Lab 4")
                        )),
                new EventSeed("Quiz",
                        "Fast-paced tech and CS fundamentals quiz with prelims and auditorium stage finals.",
                        "orange", EventType.TEAM, 2, 2,
                        "lead_quiz", "Arthi K",
                        "Dr. B. Arputhamary",
                        List.of(
                                new RoundSeed(RoundType.PRELIMS, LocalTime.of(10, 30), LocalTime.of(11, 0), "CS 202"),
                                new RoundSeed(RoundType.FINALS, LocalTime.of(13, 30), LocalTime.of(14, 30), "Multipurpose Auditorium")
                        )),
                new EventSeed("AI Event",
                        "Next-generation AI challenge combining prompt engineering and smart automation.",
                        "orange", EventType.INDIVIDUAL, 1, 1,
                        "lead_ai", "To be confirmed",
                        "To be confirmed",
                        List.of(
                                new RoundSeed(RoundType.PRELIMS, LocalTime.of(10, 30), LocalTime.of(11, 0), "Multipurpose Auditorium")
                        )),
                new EventSeed("Software Contest",
                        "Build and demonstrate working software solutions to real-world problem statements.",
                        "cyan", EventType.TEAM, 2, 3,
                        "lead_software", "Nithika M",
                        "Dr. Pearly Charles",
                        List.of(
                                new RoundSeed(RoundType.PRELIMS, LocalTime.of(12, 0), LocalTime.of(12, 30), "CS Lab 4"),
                                new RoundSeed(RoundType.FINALS, LocalTime.of(14, 30), LocalTime.of(15, 20), "CS Lab 4")
                        )),
                new EventSeed("Personality Contest",
                        "Showcase communication, leadership, stage presence, and rapid Q&A confidence.",
                        "cyan", EventType.INDIVIDUAL, 1, 1,
                        "lead_personality", "Benjamin Raj R",
                        "Dr. P. Thangaraju",
                        List.of(
                                new RoundSeed(RoundType.PRELIMS, LocalTime.of(12, 0), LocalTime.of(12, 30), "CS 204"),
                                new RoundSeed(RoundType.FINALS, LocalTime.of(14, 30), LocalTime.of(15, 20), "Multipurpose Auditorium")
                        )),
                new EventSeed("Marketing",
                        "Pitch innovative tech product campaigns, branding ideas, and market strategies.",
                        "yellow", EventType.TEAM, 2, 4,
                        "lead_marketing", "Atchaya V",
                        "Dr. H. B. Vincent Raj",
                        List.of(
                                new RoundSeed(RoundType.PRELIMS, LocalTime.of(12, 0), LocalTime.of(12, 30), "CS 202"),
                                new RoundSeed(RoundType.FINALS, LocalTime.of(15, 20), LocalTime.of(16, 10), "Multipurpose Auditorium")
                        )),
                new EventSeed("Connection",
                        "Connect visual clues, tech terms, and lateral-thinking puzzles with your team.",
                        "yellow", EventType.TEAM, 2, 3,
                        "lead_connection", "Anirudh",
                        "Dr. M. S. Mythili",
                        List.of(
                                new RoundSeed(RoundType.PRELIMS, LocalTime.of(12, 0), LocalTime.of(12, 30), "CS 203"),
                                new RoundSeed(RoundType.FINALS, LocalTime.of(14, 30), LocalTime.of(15, 20), "GJ Block Seminar Hall")
                        ))
        );


        for (EventSeed es : seeds) {

            Event event = new Event();
            event.setTitle(es.title());
            event.setDescription(es.desc());
            event.setCategoryColor(es.color());
            event.setMapLink(mapLink);
            event.setEventType(es.type());
            event.setMinTeamSize(es.minTeam());
            event.setMaxTeamSize(es.maxTeam());
            if (testUsers() && !List.of("AI Event","Connection").contains(es.title())) {
                event.setEventHead(testUser(es.leadUsername(),es.leadName(),leadRole));
            }
            event.setStaffCoordinatorName(es.coordName());
            event.setOpen(true);

            for (RoundSeed rs : es.rounds()) {
                Round round = new Round();
                round.setEvent(event);
                round.setRoundType(rs.type());
                round.setRoundDate(festDate);
                round.setStartTime(rs.start());
                round.setEndTime(rs.end());
                round.setVenue(venues.get(rs.venueName()));
                event.getRounds().add(round);
            }
            eventRepository.save(event);
        }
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
