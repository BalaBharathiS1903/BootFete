package com.bhc.bootfeet.service;

import com.bhc.bootfeet.config.CacheConfig;
import com.bhc.bootfeet.dto.UserManagementDto;
import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.dto.ParticipantUpdateRequest;
import com.bhc.bootfeet.entity.Role;
import com.bhc.bootfeet.entity.RoleName;
import com.bhc.bootfeet.entity.User;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.RoleRepository;
import com.bhc.bootfeet.repository.UserRepository;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.util.CsvUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class UserManagementService {


    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EventRepository eventRepository;
    private final com.bhc.bootfeet.repository.AuditLogRepository logs;
    private final com.bhc.bootfeet.repository.StudentRepository students;

    public List<com.bhc.bootfeet.entity.AuditLog> history() {
        return logs.findByActionInOrderByIdDesc(List.of("USER_CREATED","ROLE_CHANGED","EVENT_ROLES_ASSIGNED",
                "USER_TOGGLED","EVENT_ASSIGNED"));
    }

    private final EmailService emailService;
    private final AuditService auditService;

    public UserManagementService(
            com.bhc.bootfeet.repository.AuditLogRepository logs, com.bhc.bootfeet.repository.StudentRepository students,
            UserRepository userRepository,
            RoleRepository roleRepository,
            EventRepository eventRepository,
            AuditService auditService, EmailService emailService) {
        this.logs = logs;
        this.students = students;
        this.emailService = emailService;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.eventRepository = eventRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserManagementDto.UserView> listAllUsers(RoleName roleFilter) {
        List<User> users = (roleFilter != null)
                ? userRepository.findByRoleNameOrderByFullNameAsc(roleFilter)
                : userRepository.findAllByOrderByIdAsc();
        var byUser = new HashMap<Long,Event>();
        for (Event event : eventRepository.findAll()) {
            if (event.getEventHead()!=null) byUser.put(event.getEventHead().getId(),event);
        }
        return users.stream().filter(u -> u.getRole()!=null).map(u -> view(u,Optional.ofNullable(byUser.get(u.getId())))).toList();
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional
    public Map<String, Object> createUser(AuthenticatedUser admin, UserManagementDto.CreateUserRequest req) {
        if (req.role()!=RoleName.EVENT_HEAD)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only event heads can be added here");
        String username = req.username()==null ? UserIds.allocate(userRepository,req.fullName(),req.staffCode())
                : req.username().trim().toLowerCase(java.util.Locale.ROOT);
        String email = req.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists: " + username);
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists: " + email);
        }

        Role role = roleRepository.findByName(req.role())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Role missing: " + req.role()));

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(req.fullName().trim());
        user.setStaffCode(req.staffCode() != null ? req.staffCode().trim() : null);
        user.setDepartment(req.department() != null ? req.department().trim() : "MCA");
        user.setPhone(req.phone() != null ? req.phone().trim() : null);
        user.setRole(role);
        user.setActive(true);
        user = userRepository.save(user);

        if (req.assignedEventId() != null) {
            assignUserToEvent(admin, user, req.assignedEventId());
        }

        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "USER_CREATED",
                "USER", String.valueOf(user.getId()),
                "Created " + req.role().name() + " user " + username);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("user", toUserView(user));
        return resp;
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional
    public UserManagementDto.UserView updateUser(AuthenticatedUser admin, Long userId, UserManagementDto.UpdateUserRequest req) {
        User user = userRepository.findLockedById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (user.getRole()==null || user.getRole().getName()==RoleName.ADMIN)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Administrator identity is configured through ADMIN_EMAIL");
        if (req.email() != null && !req.email().isBlank() && !req.email().equalsIgnoreCase(user.getEmail())) {
            if (user.getRole().getName() == RoleName.STUDENT || userRepository.existsByEmailIgnoreCase(req.email()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Use the student directory or a unique email");
            user.setEmail(req.email().trim().toLowerCase());
            user.setTokenVersion(user.getTokenVersion()+1);
        }
        RoleName before = user.getRole().getName();
        RoleName next = req.role() == null ? before : req.role();
        if (admin.userId().equals(userId) && (next != before || Boolean.FALSE.equals(req.active())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot change your own access");
        if (next != before) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Account roles cannot be changed");
        user.setFullName(req.fullName().trim());
        if (req.staffCode() != null) user.setStaffCode(req.staffCode().trim());
        if (req.department() != null) user.setDepartment(req.department().trim());
        if (req.phone() != null) user.setPhone(req.phone().trim());
        if (before == RoleName.STUDENT) {
            var student = students.findByUserId(userId).orElse(null);
            if (student != null) {
                if (user.getDepartment() == null || user.getDepartment().isBlank() || user.getPhone() == null
                        || !user.getPhone().matches("[0-9+ -]{10,15}"))
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Student department and phone required");
                student.setName(user.getFullName());
                student.setDepartment(user.getDepartment());
                student.setPhone(user.getPhone());
            }
        }
        if (req.active() != null) {
            user.setActive(req.active());
            if (!req.active()) {
                user.setTokenVersion(user.getTokenVersion() + 1);
            }
        }
        user = userRepository.save(user);

        if (req.assignedEventId() != null) {
            assignUserToEvent(admin, user, req.assignedEventId());
        }

        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "USER_UPDATED",
                "USER", String.valueOf(userId), "Updated user " + user.getUsername());
        return toUserView(user);
    }

    @Transactional
    public UserManagementDto.UserView toggleActive(AuthenticatedUser admin, Long userId) {
        User user = userRepository.findLockedById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (admin.userId().equals(userId) || user.getRole()==null || user.getRole().getName()==RoleName.ADMIN)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Cannot change access for this account");
        boolean next = !user.isActive();
        user.setActive(next);
        if (!next) {
            user.setTokenVersion(user.getTokenVersion() + 1);
        }
        user = userRepository.save(user);

        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "USER_TOGGLED",
                "USER", String.valueOf(userId), "active=" + next);
        return toUserView(user);
    }

    @CacheEvict(value = CacheConfig.CACHE_PUBLIC_EVENTS, allEntries = true)
    @Transactional
    public void assignEventRoles(AuthenticatedUser admin, Long eventId, UserManagementDto.AssignEventRolesRequest req) {
        Event event = eventRepository.findWithDetailsById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));

        if (req.eventHeadUserId() != null) {
            User lead = userRepository.findLockedById(req.eventHeadUserId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event Head not found"));
            if (!lead.isActive() || lead.getRole().getName() != RoleName.EVENT_HEAD) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User must have EVENT_HEAD role");
            }
            eventRepository.findByEventHeadId(lead.getId()).ifPresent(other -> {
                if (!other.getId().equals(eventId)) {
                    other.setEventHead(null);
                    eventRepository.saveAndFlush(other);
                }
            });
            event.setEventHead(lead);
        } else {
            event.setEventHead(null);
        }

        event.recordEdit(admin.userId());
        eventRepository.save(event);
        auditService.log(admin != null ? admin.userId() : null, "ADMIN", "EVENT_ROLES_ASSIGNED",
                "EVENT", String.valueOf(eventId),
                "Assigned lead=" + req.eventHeadUserId());
    }

    private void assignUserToEvent(AuthenticatedUser admin, User user, Long eventId) {
        if (!user.isActive()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose an active account");
        Event event = eventRepository.findWithDetailsById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        RoleName role = user.getRole().getName();
        if (role == RoleName.EVENT_HEAD) {
            eventRepository.findByEventHeadId(user.getId()).ifPresent(other -> {
                if (!other.getId().equals(eventId)) {
                    other.setEventHead(null);
                    eventRepository.saveAndFlush(other);
                }
            });
            event.setEventHead(user);
            eventRepository.save(event);
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Only event heads can be assigned");
        }
        event.recordEdit(admin.userId());
        auditService.log(admin.userId(),"ADMIN","EVENT_ASSIGNED","EVENT",eventId.toString(),role+" user="+user.getId());
    }

    private UserManagementDto.UserView toUserView(User u) {
        Optional<Event> assigned = Optional.empty();
        if (u.getRole().getName() == RoleName.EVENT_HEAD) {
            assigned = eventRepository.findByEventHeadId(u.getId());
        }
        return view(u,assigned);
    }

    private UserManagementDto.UserView view(User u,Optional<Event> assigned) {
        return new UserManagementDto.UserView(
                u.getId(),
                u.getUsername(),
                u.getFullName() != null ? u.getFullName() : u.getUsername(),
                u.getEmail(),
                u.getRole().getName(),
                u.getDepartment(),
                u.getStaffCode(),
                u.getPhone(),
                u.isActive(),
                assigned.map(Event::getId).orElse(null),
                assigned.map(Event::getTitle).orElse(null),
                u.getCreatedAt()
        );
    }

    @Transactional
    public void updateStudent(Long id, ParticipantUpdateRequest p) {
        Student s = students.findAllByIdInOrderByIdAscForUpdate(List.of(id)).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Student not found"));
        String registerNo = p.registerNo()==null ? s.getRegisterNo() : p.registerNo();
        User u = s.getUser() == null ? null : userRepository.findLockedById(s.getUser().getId()).orElseThrow();
        if (students.findByRegisterNoIgnoreCase(registerNo).filter(x -> !id.equals(x.getId())).isPresent()
                || students.findByEmailIgnoreCase(p.email()).filter(x -> !id.equals(x.getId())).isPresent()
                || userRepository.findByEmailIgnoreCase(p.email()).filter(x -> u == null || !u.getId().equals(x.getId())).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Register number or email already belongs to another record");
        s.setName(p.name().trim());
        s.setRegisterNo(registerNo);
        s.setEmail(p.email());
        if (p.college()!=null) s.setCollege(p.college().trim());
        s.setPhone(p.phone());
        s.setDepartment(p.department().trim());
        s.setYear(p.year().trim());
        if (u != null) {
            u.setEmail(s.getEmail());
            u.setFullName(s.getName());
            u.setPhone(s.getPhone());
            u.setDepartment(s.getDepartment());
            u.setTokenVersion(u.getTokenVersion()+1);
        }
    }

}
