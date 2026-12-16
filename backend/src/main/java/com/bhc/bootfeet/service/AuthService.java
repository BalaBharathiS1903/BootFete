package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.ChangePasswordRequest;
import com.bhc.bootfeet.dto.LoginRequest;
import com.bhc.bootfeet.dto.LoginResponse;
import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.AdminRepository;
import com.bhc.bootfeet.repository.StudentRepository;
import com.bhc.bootfeet.repository.UserRepository;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.JwtUtil;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private static final String OTP_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long OTP_COOLDOWN_SECONDS = 30L;

    private final UserRepository userRepository;
    private final AdminRepository adminRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final EmailService emailService;
    private final AuditService auditService;
    private final Map<String, LocalDateTime> otpCooldowns = new ConcurrentHashMap<>();

    public AuthService(
            UserRepository userRepository,
            AdminRepository adminRepository,
            StudentRepository studentRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            EmailService emailService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.adminRepository = adminRepository;
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.emailService = emailService;
        this.auditService = auditService;
    }

    @Transactional
    public LoginResponse login(LoginRequest request, RoleName requiredRole) {
        String identifier = request.username().trim();
        User user = userRepository.findByUsernameIgnoreCase(identifier)
                .or(() -> userRepository.findByEmailIgnoreCase(identifier))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));

        if (!user.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is deactivated");
        }
        if (user.getRole().getName() == RoleName.STUDENT && user.isOtpConsumed()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "This One-Time Password was already used. Check your email for the new OTP or click 'Send New OTP'."
            );
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditService.log(user.getId(), user.getRole().getName().name(), "LOGIN_FAILED", "USER", String.valueOf(user.getId()), "Invalid password");
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }

        RoleName actualRole = user.getRole().getName();
        if (requiredRole != null && actualRole != requiredRole) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied for role: " + actualRole.name());
        }

        boolean mustChange = user.isMustChangePassword();
        if (actualRole == RoleName.STUDENT) {
            user.setOtpConsumed(true);
            user.setMustChangePassword(false);
            user = userRepository.save(user);
            mustChange = false;
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), actualRole.name(), user.getTokenVersion());
        auditService.log(user.getId(), actualRole.name(), "LOGIN", "USER", String.valueOf(user.getId()), "User signed in");
        return new LoginResponse(token, user.getUsername(), actualRole.name(), user.getId(), mustChange);
    }

    @Transactional
    public Map<String, Object> logout(AuthenticatedUser principal) {
        if (principal == null) {
            return Map.of("message", "Signed out");
        }
        User user = userRepository.findById(principal.userId()).orElse(null);
        if (user == null) {
            return Map.of("message", "Signed out");
        }

        user.setTokenVersion(user.getTokenVersion() + 1);

        if (user.getRole().getName() == RoleName.STUDENT) {
            String nextOtp = generateOtp();
            user.setPasswordHash(passwordEncoder.encode(nextOtp));
            user.setOtpConsumed(false);
            user.setMustChangePassword(false);
            userRepository.save(user);

            String studentName = studentRepository.findByUserId(user.getId())
                    .map(Student::getName)
                    .orElse(user.getUsername());
            String err = emailService.sendStudentPortalCredentialsSync(
                    user.getEmail(),
                    studentName,
                    "Student Portal Next Login",
                    user.getUsername(),
                    nextOtp
            );
            auditService.log(user.getId(), "STUDENT", "LOGOUT_OTP_ISSUED", "USER", String.valueOf(user.getId()), "New OTP emailed=" + (err == null));
            return Map.of(
                    "message", err == null ? "Signed out. A new OTP has been sent to your email." : "Signed out.",
                    "emailSent", err == null
            );
        }

        userRepository.save(user);
        auditService.log(user.getId(), user.getRole().getName().name(), "LOGOUT", "USER", String.valueOf(user.getId()), "User signed out");
        return Map.of("message", "Signed out");
    }

    @Transactional
    public Map<String, Object> requestOtp(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter your Student ID or Email first");
        }
        if (!emailService.isMailConfigured()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email delivery is not configured on the server");
        }

        String key = identifier.trim().toLowerCase();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime lastReq = otpCooldowns.get(key);
        if (lastReq != null && Duration.between(lastReq, now).getSeconds() < OTP_COOLDOWN_SECONDS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Please wait before requesting another OTP");
        }
        otpCooldowns.put(key, now);

        User user = userRepository.findByUsernameIgnoreCase(identifier.trim())
                .or(() -> userRepository.findByEmailIgnoreCase(identifier.trim()))
                .orElse(null);

        if (user != null && user.isActive() && user.getRole().getName() == RoleName.STUDENT) {
            String nextOtp = generateOtp();
            user.setPasswordHash(passwordEncoder.encode(nextOtp));
            user.setOtpConsumed(false);
            user.setMustChangePassword(false);
            userRepository.save(user);

            String studentName = studentRepository.findByUserId(user.getId())
                    .map(Student::getName)
                    .orElse(user.getUsername());
            String err = emailService.sendStudentPortalCredentialsSync(
                    user.getEmail(),
                    studentName,
                    "Student Portal Login",
                    user.getUsername(),
                    nextOtp
            );
            if (err != null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to send OTP email");
            }
            auditService.log(user.getId(), "STUDENT", "OTP_REQUESTED", "USER", String.valueOf(user.getId()), "New OTP emailed");
        }

        return Map.of("message", "If an active student account matches, a new One-Time Password has been sent to the registered email.");
    }

    @Transactional
    public Map<String, Object> changePassword(AuthenticatedUser principal, ChangePasswordRequest req) {
        User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (user.getRole().getName() == RoleName.STUDENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student accounts authenticate using One-Time Passwords only");
        }
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be different from current password");
        }
        if (req.newPassword().trim().equalsIgnoreCase(user.getUsername())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must not match username");
        }

        String encoded = passwordEncoder.encode(req.newPassword());
        user.setPasswordHash(encoded);
        user.setMustChangePassword(false);
        user.setTokenVersion(user.getTokenVersion() + 1);
        user = userRepository.save(user);

        adminRepository.findByUsername(user.getUsername()).ifPresent(admin -> {
            admin.setPasswordHash(encoded);
            adminRepository.save(admin);
        });

        String refreshedToken = jwtUtil.generateToken(
                user.getId(), user.getUsername(), user.getRole().getName().name(), user.getTokenVersion()
        );
        auditService.log(user.getId(), user.getRole().getName().name(), "PASSWORD_CHANGED", "USER", String.valueOf(user.getId()), "Password updated");
        return Map.of(
                "message", "Password updated successfully",
                "mustChangePassword", false,
                "token", refreshedToken,
                "username", user.getUsername(),
                "role", user.getRole().getName().name(),
                "userId", user.getId()
        );
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCurrentUser(AuthenticatedUser principal) {
        User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return Map.of(
                "userId", user.getId(),
                "username", user.getUsername(),
                "email", user.getEmail(),
                "role", user.getRole().getName().name(),
                "mustChangePassword", user.isMustChangePassword()
        );
    }

    private String generateOtp() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(OTP_CHARS.charAt(RANDOM.nextInt(OTP_CHARS.length())));
        }
        return sb.toString();
    }
}
