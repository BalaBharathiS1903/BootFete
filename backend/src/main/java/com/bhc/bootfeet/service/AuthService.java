package com.bhc.bootfeet.service;

import java.time.LocalDateTime;
import java.util.Optional;
import com.bhc.bootfeet.dto.LoginRequest;
import com.bhc.bootfeet.dto.LoginResponse;
import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.UserRepository;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.JwtUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    @org.springframework.beans.factory.annotation.Autowired private com.bhc.bootfeet.repository.StudentRepository students;
    @org.springframework.beans.factory.annotation.Autowired private com.bhc.bootfeet.repository.RoleRepository roles;
    @org.springframework.beans.factory.annotation.Autowired private com.bhc.bootfeet.repository.StudentEventRepository links;
    private final EmailService mail;
    private final com.bhc.bootfeet.repository.EventRepository events;
    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();
    @org.springframework.beans.factory.annotation.Value("${app.admin.email}")
    private String adminEmail;
    private final JwtUtil jwtUtil;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            EmailService mail, com.bhc.bootfeet.repository.EventRepository events,
            JwtUtil jwtUtil,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.mail = mail;
        this.events = events;
        this.jwtUtil = jwtUtil;
        this.auditService = auditService;
    }

    private Optional<User> account(String input) {
        String id = input.trim().toLowerCase(java.util.Locale.ROOT);
        return (id.contains("@") ? userRepository.findLockedByEmail(id) : userRepository.findLockedByUsername(id))
                .filter(User::isActive).filter(u -> u.getRole()!=null)
                .filter(u -> u.getRole().getName()!=RoleName.ADMIN || adminEmail.trim().equalsIgnoreCase(u.getEmail()));
    }

    @Transactional
    public void requestCode(String identifier) {
        String email = identifier.trim().toLowerCase(java.util.Locale.ROOT);
        // Pending students can prove mailbox ownership before they have a public User ID.
        if (email.contains("@")) students.findLockedByEmail(email).filter(st -> st.getUser()==null)
                .filter(st -> links.countByStudentIdAndStatusIn(st.getId(),
                        java.util.List.of(com.bhc.bootfeet.entity.RegistrationStatus.PENDING))>0)
                .filter(st -> !userRepository.existsByEmailIgnoreCase(email)).ifPresent(st -> {
                    User u = new User();
                    u.setUsername("pending-" + java.util.UUID.randomUUID());
                    u.setEmail(email);
                    u.setFullName(st.getName());
                    u.setPhone(st.getPhone());
                    u.setDepartment(st.getDepartment());
                    u.setRole(roles.findByName(RoleName.STUDENT).orElseThrow());
                    st.setUser(userRepository.save(u));
                });
        account(identifier).ifPresent(u -> issue(u, null, null));
    }

    @Transactional
    public String invite(Long eventId, AuthenticatedUser admin) {
        var event = events.findLockedById(eventId).orElseThrow();
        if (event.getEventHead() == null) return "To be confirmed";
        User lead = userRepository.findLockedById(event.getEventHead().getId()).orElseThrow();
        if (!lead.isActive() || lead.getRole().getName() != RoleName.EVENT_HEAD) return "To be confirmed";
        return issue(lead, event.getTitle(), admin);
    }

    private String issue(User user, String event, AuthenticatedUser admin) {
        LocalDateTime now = LocalDateTime.now();
        if (!user.canRequest(now)) return user.locked(now) ? "Locked for 15 minutes" : "Wait 30 seconds";
        if (event == null && user.getRole().getName() == RoleName.EVENT_HEAD) {
            event = events.findByEventHeadId(user.getId()).map(com.bhc.bootfeet.entity.Event::getTitle).orElse(null);
        }
        if (event == null && user.getRole().getName() == RoleName.STUDENT) {
            event = students.findByUserId(user.getId()).map(student ->
                    links.findActiveByStudentIdWithEventRounds(student.getId(),
                            java.util.List.of(com.bhc.bootfeet.entity.RegistrationStatus.PENDING,
                                    com.bhc.bootfeet.entity.RegistrationStatus.CONFIRMED))
                            .stream().map(link -> link.getEvent().getTitle()).distinct()
                            .collect(java.util.stream.Collectors.joining(", "))).orElse("");
            if (event.isBlank()) event = null;
        }
        final String eventNames = event;
        String code = String.format(java.util.Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        int minutes = 5;
        String hash = passwordEncoder.encode(code);
        user.issue(hash, now, minutes);
        Long id = user.getId();
        String name = user.getFullName(), email = user.getEmail(), username = user.getUsername().startsWith("pending-") ? email : user.getUsername();
        auditService.log(admin == null ? null : admin.userId(), admin == null ? "PUBLIC" : "ADMIN",
                "OTP_REQUESTED","USER", id.toString(), event == null ? "Sign in" : event);
        var expires = now.plusMinutes(minutes).atZone(java.time.ZoneId.systemDefault()).toInstant();
        mail.runAfterCommit(() -> mail.sendCode(id, hash, email, name, username, eventNames, code, minutes, expires));
        return "Sending";
    }

    @Transactional(noRollbackFor=ResponseStatusException.class)
    public LoginResponse login(LoginRequest request, RoleName requiredRole) {
        var invalid = new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid code. Please try again.");
        User user = account(request.username()).orElseThrow(() -> invalid);
        var locked = new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Try again in 15 minutes.");
        if (user.locked(LocalDateTime.now())) throw locked;
        if (user.expired(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "This code has expired. Request a new code.");
        }
        String hash = user.validHash();
        if (hash == null) throw invalid;
        RoleName actualRole = user.getRole().getName();
        if (!passwordEncoder.matches(request.otp(), hash) || (requiredRole != null && actualRole != requiredRole)) {
            user.failedAttempt();
            if (user.locked(LocalDateTime.now())) throw locked;
            throw invalid;
        }
        user.consumeCode();
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), actualRole.name(), user.getTokenVersion());
        auditService.log(user.getId(), actualRole.name(), "LOGIN", "USER", String.valueOf(user.getId()), "User signed in");
        return new LoginResponse(token, user.getUsername(), actualRole.name(), user.getId());
    }

    @Transactional
    public Map<String, Object> logout(AuthenticatedUser principal) {
        if (principal == null) {
            return Map.of("message", "Signed out");
        }
        User user = userRepository.findWithRoleById(principal.userId()).orElse(null);
        if (user == null) {
            return Map.of("message", "Signed out");
        }
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        auditService.log(user.getId(), user.getRole().getName().name(), "LOGOUT", "USER", String.valueOf(user.getId()), "Signed out (token revoked)");
        return Map.of("message", "Signed out");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCurrentUser(AuthenticatedUser principal) {
        User user = userRepository.findWithRoleById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return Map.of(
                "userId", user.getId(),
                "username", user.getUsername(),
                "fullName", user.getFullName() != null ? user.getFullName() : user.getUsername(),
                "email", user.getEmail(),
                "role", user.getRole().getName().name()
        );
    }
}
