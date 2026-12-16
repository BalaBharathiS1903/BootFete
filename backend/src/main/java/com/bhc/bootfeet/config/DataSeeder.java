package com.bhc.bootfeet.config;

import com.bhc.bootfeet.entity.Admin;
import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.Role;
import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.AdminRepository;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.RoleRepository;
import com.bhc.bootfeet.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final AdminRepository adminRepository;
    private final EventRepository eventRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.default-username:admin}")
    private String defaultUsername;

    @Value("${app.admin.default-email:}")
    private String defaultEmail;

    @Value("${app.admin.default-password:}")
    private String defaultPassword;

    @Value("${app.admin.force-password-change-on-seed:true}")
    private boolean forcePasswordChangeOnSeed;

    public DataSeeder(
            AdminRepository adminRepository,
            EventRepository eventRepository,
            RoleRepository roleRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.adminRepository = adminRepository;
        this.eventRepository = eventRepository;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedRoles();
        seedInitialAdminSafely();
        seedOfficialEvents();
    }

    private void seedRoles() {
        for (RoleName rn : RoleName.values()) {
            if (roleRepository.findByName(rn).isEmpty()) {
                try {
                    roleRepository.save(new Role(rn));
                } catch (DataIntegrityViolationException ignored) {
                    // Another replica inserted the role concurrently
                }
            }
        }
    }

    private void seedInitialAdminSafely() {
        if (userRepository.existsByRoleName(RoleName.ADMIN)) {
            return;
        }

        String username = (defaultUsername == null || defaultUsername.isBlank()) ? "admin" : defaultUsername.trim();
        Optional<User> existingByUsername = userRepository.findByUsernameIgnoreCase(username);
        if (existingByUsername.isPresent()) {
            return;
        }

        if (defaultPassword == null || defaultPassword.isBlank()) {
            throw new IllegalStateException(
                    "No ADMIN account exists and ADMIN_DEFAULT_PASSWORD is not configured for initial provisioning"
            );
        }
        if (defaultPassword.length() < 10) {
            throw new IllegalStateException("ADMIN_DEFAULT_PASSWORD must be at least 10 characters long");
        }
        if (defaultEmail == null || defaultEmail.isBlank()) {
            throw new IllegalStateException("ADMIN_DEFAULT_EMAIL must be configured for initial admin provisioning");
        }

        Role adminRole = roleRepository.findByName(RoleName.ADMIN).orElseThrow();
        String encodedPassword = passwordEncoder.encode(defaultPassword);
        String normalizedEmail = defaultEmail.trim().toLowerCase();

        try {
            User adminUser = new User();
            adminUser.setUsername(username);
            adminUser.setEmail(normalizedEmail);
            adminUser.setPasswordHash(encodedPassword);
            adminUser.setRole(adminRole);
            adminUser.setActive(true);
            adminUser.setMustChangePassword(forcePasswordChangeOnSeed);
            adminUser = userRepository.save(adminUser);

            if (adminRepository.findByUsername(username).isEmpty()) {
                Admin admin = new Admin();
                admin.setUsername(username);
                admin.setEmail(normalizedEmail);
                admin.setPasswordHash(encodedPassword);
                admin.setRole("ADMIN");
                admin.setUser(adminUser);
                adminRepository.save(admin);
            }
            log.info("Provisioned initial administrator account '{}'", username);
        } catch (DataIntegrityViolationException ignored) {
            log.info("Administrator account already provisioned by another instance");
        }
    }

    private void seedOfficialEvents() {
        LocalDate eventDate = LocalDate.of(2027, 1, 20);
        String venue = "CS Block, Bishop Heber College, Trichy";
        String mapLink = "https://maps.google.com/?q=Bishop+Heber+College+Trichy";

        List<Event> officialEvents = List.of(
                createEvent("Debugging",
                        "Track down tricky syntax, logic, and runtime bugs under timed competition.",
                        "purple", eventDate, "09:30 AM - 11:00 AM", venue, mapLink,
                        new BigDecimal("100.00"), "Dr. KMA", "9876543210"),
                createEvent("Personality Contest",
                        "Showcase communication, leadership, stage presence, and rapid Q&A confidence.",
                        "cyan", eventDate, "10:00 AM - 12:00 PM", venue, mapLink,
                        new BigDecimal("100.00"), "Dr. TR", "9876543211"),
                createEvent("Quiz",
                        "Fast-paced tech and CS fundamentals quiz with prelims and live stage finals.",
                        "orange", eventDate, "11:00 AM - 12:30 PM", venue, mapLink,
                        BigDecimal.ZERO, "Dr. AM", "9876543212"),
                createEvent("Marketing",
                        "Pitch innovative tech product campaigns, branding ideas, and market strategies.",
                        "yellow", eventDate, "11:30 AM - 01:00 PM", venue, mapLink,
                        new BigDecimal("100.00"), "Dr. VR", "9876543213"),
                createEvent("Software Contest",
                        "Build and demonstrate working software solutions to real-world problem statements.",
                        "cyan", eventDate, "01:30 PM - 03:30 PM", venue, mapLink,
                        new BigDecimal("150.00"), "Dr. PC", "9876543214"),
                createEvent("Web Design",
                        "Craft responsive, modern web interfaces from a live creative prompt.",
                        "purple", eventDate, "01:30 PM - 03:00 PM", venue, mapLink,
                        new BigDecimal("100.00"), "Dr. AFD", "9876543215"),
                createEvent("Connection",
                        "Connect visual clues, tech terms, and lateral-thinking puzzles with your team.",
                        "yellow", eventDate, "02:30 PM - 04:00 PM", venue, mapLink,
                        new BigDecimal("50.00"), "Dr. MSM", "9876543216"),
                createEvent("AI integrated Event (To be introduced)",
                        "Next-generation AI challenge combining prompt engineering and smart automation.",
                        "orange", eventDate, "03:00 PM - 04:30 PM", venue, mapLink,
                        new BigDecimal("150.00"), "Dr. ML", "9876543217")
        );

        for (String legacyTitle : List.of("Code Sprint", "UI/UX Design Jam", "Tech Quiz", "Web Hackathon", "web desgin")) {
            eventRepository.findByTitleIgnoreCase(legacyTitle).ifPresent(ev -> {
                if (ev.isOpen()) {
                    ev.setOpen(false);
                    eventRepository.save(ev);
                }
            });
        }

        for (Event candidate : officialEvents) {
            if (eventRepository.findByTitleIgnoreCase(candidate.getTitle()).isEmpty()) {
                try {
                    eventRepository.save(candidate);
                } catch (DataIntegrityViolationException ignored) {
                    // Concurrent replica startup
                }
            }
        }
    }

    private Event createEvent(
            String title, String description, String color, LocalDate date,
            String time, String venue, String mapLink, BigDecimal fee,
            String coordinatorName, String coordinatorPhone) {
        Event e = new Event();
        e.setTitle(title);
        e.setDescription(description);
        e.setCategoryColor(color);
        e.setEventDate(date);
        e.setEventTime(time);
        e.setVenue(venue);
        e.setMapLink(mapLink);
        e.setFee(fee);
        e.setCoordinatorName(coordinatorName);
        e.setCoordinatorPhone(coordinatorPhone);
        e.setOpen(true);
        return e;
    }
}
