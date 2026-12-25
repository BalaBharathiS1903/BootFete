package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.GoogleFormRequest;
import com.bhc.bootfeet.dto.RegistrationDto;
import com.bhc.bootfeet.dto.WorkflowDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.EventRepository;
import com.bhc.bootfeet.repository.RegistrationConflictRepository;
import com.bhc.bootfeet.repository.UserRepository;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.util.CsvUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ImportService {

    private final EventRepository eventRepository;
    private final RegistrationValidationService validationService;
    private final RegistrationConflictRepository conflictRepository;
    private final UserRepository userRepository;
    private final RegistrationViewMapper mapper;
    private final ObjectMapper objectMapper;

    @Value("${app.google-form.sheet-id:}")
    private String sheetId;

    @Value("${app.google-form.access-token:}")
    private String accessToken;

    @Value("${GOOGLE_SHEET_RANGE:A:Z}")
    private String sheetRange;

    private final FormDeliveryService deliveries;
    private final org.springframework.transaction.support.TransactionTemplate preview;

    public ImportService(
            FormDeliveryService deliveries,
            org.springframework.transaction.PlatformTransactionManager manager,
            EventRepository eventRepository,
            RegistrationValidationService validationService,
            RegistrationConflictRepository conflictRepository,
            UserRepository userRepository,
            RegistrationViewMapper mapper,
            ObjectMapper objectMapper) {
        this.deliveries = deliveries;
        this.preview = new org.springframework.transaction.support.TransactionTemplate(manager);
        preview.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
        preview.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        preview.setTimeout(30);
        this.eventRepository = eventRepository;
        this.validationService = validationService;
        this.conflictRepository = conflictRepository;
        this.userRepository = userRepository;
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> processGoogleFormWebhook(GoogleFormRequest formReq, String deliveryId) {
        if (deliveryId != null && !deliveryId.matches("[a-zA-Z0-9_-]{1,128}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid delivery ID");
        }
        List<RegistrationDto.ConflictView> conflicts = new ArrayList<>();
        checkedMembersJson(formReq.members());
        var created = importRegistration(formReq, RegistrationSource.GOOGLE_FORM, deliveryId, conflicts);
        return Map.of(
                "importedCount", created.size(),
                "replayedCount", created.isEmpty() && conflicts.isEmpty() ? formReq.eventTitles().size() : 0,
                "conflictCount", conflicts.size(),
                "registrations", created,
                "conflicts", conflicts
        );
    }

    // One form or spreadsheet row is one registration transaction, including mixed selections.
    private List<RegistrationDto.RegistrationView> importRegistration(
            GoogleFormRequest row, RegistrationSource source, String deliveryId,
            List<RegistrationDto.ConflictView> conflicts) {
        List<Event> events = new ArrayList<>();
        for (String title : row.eventTitles()) {
            var event = eventRepository.findByTitleIgnoreCase(title.trim());
            if (event.isEmpty()) {
                conflicts.add(recordConflict(null, title, source, row.name(), row.registerNo(), row.email(), row.phone(),
                        row.department(), row.college(), row.year(), row.teamName(), row.members(),
                        "Unknown event title: " + title));
                return List.of();
            }
            events.add(event.get());
        }
        var request = new RegistrationDto.RegisterRequest(
                row.name(), row.registerNo(),
                row.college() == null || row.college().isBlank() ? "Bishop Heber College" : row.college(),
                row.department(), row.year(), row.email(), row.phone(), events.stream().map(Event::getId).toList(),
                row.teamName(), row.teamCode(), row.members(), false, null);
        try {
            if (deliveryId != null) {
                return deliveries.register(deliveryId, request)
                        .map(RegistrationDto.RegisterBatchResponse::registrations).orElse(List.of());
            }
            return validationService.validateAndRegister(request, source, null).registrations();
        } catch (ResponseStatusException ex) {
            for (Event event : events) {
                boolean team = event.getEventType() == EventType.TEAM;
                conflicts.add(recordConflict(event, event.getTitle(), source, row.name(), row.registerNo(),
                        row.email(), row.phone(), row.department(), row.college(), row.year(),
                        team ? row.teamName() : null, team ? row.members() : null,
                        Objects.requireNonNullElse(ex.getReason(), "Validation failed")));
            }
            return List.of();
        }
    }

    public Map<String, Object> importCsvUpload(MultipartFile file, boolean dryRun) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV file is required");
        }
        try (InputStream in = file.getInputStream()) {
            return processCsvStream(in, RegistrationSource.CSV_IMPORT, dryRun);
        } catch (ResponseStatusException rse) {
            throw rse;
        } catch (java.io.IOException | java.io.UncheckedIOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Failed to read CSV file", ex);
        }
    }

    public Map<String, Object> syncGoogleSheet(boolean dryRun) {
        if (sheetId == null || sheetId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google Sheet ID (GOOGLE_SHEET_ID) is not configured");
        }
        if (!sheetId.trim().matches("[A-Za-z0-9_-]+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid spreadsheet ID");
        }
        boolean privateSheet = accessToken != null && !accessToken.isBlank();
        if (!privateSheet && !"A:Z".equals(sheetRange)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Custom ranges require Sheets read access");
        }
        String range = java.net.URLEncoder.encode(sheetRange, StandardCharsets.UTF_8).replace("+", "%20");
        String url = privateSheet
                ? "https://sheets.googleapis.com/v4/spreadsheets/" + sheetId.trim() + "/values/" + range
                : "https://docs.google.com/spreadsheets/d/" + sheetId.trim() + "/export?format=csv";
        try {
            var client = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5))
                    .followRedirects(privateSheet ? HttpClient.Redirect.NEVER : HttpClient.Redirect.NORMAL).build();
            var request = HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(20));
            if (privateSheet) request.header("Authorization", "Bearer " + accessToken.trim());
            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
            try (var body = response.body()) {
                if (response.statusCode() != 200) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Sheets returned HTTP " + response.statusCode());
                }
                byte[] bytes = body.readNBytes(5_242_881);
                if (bytes.length > 5_242_880) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Sheet exceeds 5 MiB");
                if (privateSheet) return processSheetValues(bytes, dryRun);
                if (!response.headers().firstValue("Content-Type").orElse("").startsWith("text/csv")) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Expected CSV. Configure Sheets read access");
                }
                return processCsvStream(new ByteArrayInputStream(bytes), RegistrationSource.GOOGLE_FORM, dryRun);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Sheet request interrupted", ex);
        } catch (java.io.IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Cannot read spreadsheet", ex);
        }
    }

    Map<String, Object> processSheetValues(byte[] bytes, boolean dryRun) throws java.io.IOException {
        var body = objectMapper.readTree(bytes);
        var values = body == null ? com.fasterxml.jackson.databind.node.MissingNode.getInstance() : body.path("values");
        if (!values.isArray() || values.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sheet has no rows");
        List<List<String>> rows = new ArrayList<>();
        for (var row : values) {
            if (!row.isArray()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sheet row");
            List<String> cells = new ArrayList<>();
            for (var cell : row) {
                if (cell.isContainerNode()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sheet cell");
                cells.add(cell.asText(""));
            }
            rows.add(cells);
        }
        return importRows(rows, RegistrationSource.GOOGLE_FORM, dryRun);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Map<String, Object> resolveConflict(AuthenticatedUser admin, Long conflictId, WorkflowDto.ResolveConflictRequest req) {
        RegistrationConflict c = conflictRepository.findLockedById(conflictId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conflict record not found"));

        String action = req.action().trim().toUpperCase();
        User resolver = userRepository.findById(admin.userId()).orElseThrow();

        if (c.getStatus() != ConflictStatus.OPEN || !Set.of("DISMISS", "RETRY", "OVERRIDE").contains(action)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid conflict action or conflict already closed");
        }
        if ("DISMISS".equals(action)) {
            c.setStatus(ConflictStatus.DISMISSED);
            c.setResolvedBy(resolver);
            c.setResolvedAt(LocalDateTime.now());
            conflictRepository.save(c);
            return Map.of("conflict", mapper.toConflictView(c));
        }

        if (c.getEvent() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot register conflict without a valid target event");
        }

        boolean override = "OVERRIDE".equals(action);
        if (override && (req.reason() == null || req.reason().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Override reason is required");
        }

        List<RegistrationDto.MemberInput> members = parseMembersJson(c.getMembersJson());
        RegistrationDto.RegisterRequest regReq = new RegistrationDto.RegisterRequest(
                c.getStudentName(),
                c.getRegisterNo(),
                c.getCollege() != null ? c.getCollege() : "Bishop Heber College",
                c.getDepartment() != null ? c.getDepartment() : "MCA",
                c.getYear() != null ? c.getYear() : "I MCA",
                c.getEmail(),
                c.getPhone(),
                List.of(c.getEvent().getId()),
                c.getTeamName(),
                null,
                members,
                override,
                req.reason()
        );

        RegistrationDto.RegisterBatchResponse res = validationService.validateAndRegister(
                regReq, override ? RegistrationSource.ADMIN_OVERRIDE : c.getSource(), admin);

        c.setStatus(ConflictStatus.RESOLVED);
        c.setResolvedBy(resolver);
        c.setResolvedAt(LocalDateTime.now());
        conflictRepository.save(c);

        return Map.of("conflict", mapper.toConflictView(c), "registrationResult", res);
    }

    private Map<String, Object> processCsvStream(InputStream csvStream, RegistrationSource source, boolean dryRun) throws java.io.IOException {
        try (var reader = new BufferedReader(new InputStreamReader(csvStream, StandardCharsets.UTF_8))) {
            List<List<String>> rows = new ArrayList<>();
            StringBuilder record = new StringBuilder();
            boolean quoted = false;
            String line;
            while ((line = reader.readLine()) != null) {
                if (!quoted && line.isBlank()) continue;
                if (quoted) record.append('\n');
                record.append(line);
                // Escaped quotes occur in pairs and leave the quote state unchanged.
                for (int i = 0; i < line.length(); i++) if (line.charAt(i) == '"') quoted = !quoted;
                if (!quoted) {
                    rows.add(CsvUtils.parseCsvLine(record.toString()));
                    record.setLength(0);
                }
            }
            if (quoted) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unterminated quoted CSV field");
            return importRows(rows, source, dryRun);
        }
    }

    private Map<String, Object> importRows(List<List<String>> rows, RegistrationSource source, boolean dryRun) {
        // Validate storage bounds for the entire file before the first per-row commit.
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing header row");
        var columns = columnsFor(rows.get(0));
        for (int i = 1; i < rows.size(); i++) {
            var row = rows.get(i);
            for (var column : columns.entrySet()) {
                if (column.getValue() >= row.size()) continue;
                int max = switch (column.getKey()) {
                    case "full name", "name", "student name" -> 120;
                    case "register number", "register no", "roll number", "roll no" -> 40;
                    case "college" -> 180;
                    case "department" -> 100;
                    case "year" -> 20;
                    case "email", "email address", "team name" -> 150;
                    case "phone number", "phone", "mobile" -> 25;
                    case "events selected", "events", "event" -> 200;
                    default -> Integer.MAX_VALUE;
                };
                if (row.get(column.getValue()).trim().length() > max) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Row " + (i + 1) + ", " + column.getKey() + " exceeds " + max + " characters");
                }
            }
            String members = getCol(row, columns, "team members", "members");
            if (!members.isBlank()) {
                List<RegistrationDto.MemberInput> parsed;
                try {
                    parsed = parseMembersColumn(members, getCol(row, columns, "college"),
                            getCol(row, columns, "department"), getCol(row, columns, "year"));
                } catch (IllegalArgumentException invalid) {
                    // The normal row path records malformed member syntax as a conflict.
                    continue;
                }
                checkedMembersJson(parsed);
            }
        }
        var data = rows.subList(1, rows.size());
        if (!dryRun) return processRows(data, columns, source);
        // Roll back the entire preview together so later rows see earlier registrations.
        return preview.execute(status -> {
            var result = processRows(data, columns, source);
            status.setRollbackOnly();
            return Map.of("dryRun", true, "importedCount", 0,
                    "wouldImportCount", result.get("importedCount"), "conflictCount", result.get("conflictCount"),
                    "conflicts", result.get("conflicts"));
        });
    }

    private Map<String, Integer> columnsFor(List<String> headers) {
        Map<String, Integer> colMap = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            String key = headers.get(i).replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT);
            if (!key.isBlank() && colMap.put(key, i) != null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate column header");
        }

        for (var group : List.of(List.of("full name", "name", "student name"),
                List.of("register number", "register no", "roll number", "roll no"),
                List.of("email", "email address"), List.of("events selected", "events", "event"),
                List.of("phone number", "phone", "mobile"))) {
            if (Collections.disjoint(colMap.keySet(), group))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing column: " + group.get(0));
            if (group.stream().filter(colMap::containsKey).count() > 1)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ambiguous column: " + group.get(0));
        }
        return colMap;
    }

    private Map<String, Object> processRows(List<List<String>> rows, Map<String, Integer> colMap,
                                             RegistrationSource source) {
        int imported = 0;
        List<RegistrationDto.ConflictView> conflicts = new ArrayList<>();
        for (List<String> cols : rows) {
            if (cols.stream().allMatch(String::isBlank)) continue;

            String name = getCol(cols, colMap, "full name", "name", "student name");
            String regNo = getCol(cols, colMap, "register number", "register no", "roll number", "roll no");
            String college = getCol(cols, colMap, "college");
            String dept = getCol(cols, colMap, "department");
            String year = getCol(cols, colMap, "year");
            String email = getCol(cols, colMap, "email", "email address");
            String phone = getCol(cols, colMap, "phone number", "phone", "mobile");
            String eventsRaw = getCol(cols, colMap, "events selected", "events", "event");
            String teamName = getCol(cols, colMap, "team name");
            String teamMembersRaw = getCol(cols, colMap, "team members", "members");

            if (regNo.isBlank() || email.isBlank() || name.isBlank() || eventsRaw.replace(",", "").isBlank()) {
                conflicts.add(recordConflict(null, eventsRaw, source, name, regNo, email, phone,
                        dept, college, year, teamName, null,
                        "Missing required fields (name, roll/register number, email, or events)"));
                continue;
            }

            List<RegistrationDto.MemberInput> extraMembers;
            try {
                extraMembers = parseMembersColumn(teamMembersRaw, college, dept, year);
            } catch (IllegalArgumentException invalid) {
                conflicts.add(recordConflict(null, eventsRaw, source, name, regNo, email, phone,
                        dept, college, year, teamName, null, invalid.getMessage()));
                continue;
            }
            List<String> titles = Arrays.stream(eventsRaw.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();

            var row = new GoogleFormRequest(name, regNo, college, dept.isBlank() ? "MCA" : dept,
                    year.isBlank() ? "I MCA" : year, email, phone, titles, teamName, null, extraMembers);
            imported += importRegistration(row, source, null, conflicts).size();
        }

        return Map.of(
                "importedCount", imported,
                "conflictCount", conflicts.size(),
                "imported", imported,
                "conflictsCount", conflicts.size(),
                "conflicts", conflicts
        );
    }

    private RegistrationDto.ConflictView recordConflict(
            Event event, String eventTitleRaw, RegistrationSource source,
            String name, String regNo, String email, String phone,
            String dept, String college, String year, String teamName,
            List<RegistrationDto.MemberInput> members, String reason) {
        RegistrationConflict c = new RegistrationConflict();
        c.setEvent(event);
        c.setEventTitleRaw(eventTitleRaw);
        c.setSource(source);
        c.setStudentName(name);
        c.setRegisterNo(regNo != null ? regNo.trim().toUpperCase() : null);
        c.setEmail(email != null ? email.trim().toLowerCase() : null);
        c.setPhone(phone);
        c.setDepartment(dept);
        c.setCollege(college);
        c.setYear(year);
        c.setTeamName(teamName);
        c.setConflictReason(reason);
        c.setStatus(ConflictStatus.OPEN);
        if (members != null && !members.isEmpty()) {
            c.setMembersJson(checkedMembersJson(members));
        }
        return mapper.toConflictView(conflictRepository.save(c));
    }

    private String checkedMembersJson(List<RegistrationDto.MemberInput> members) {
        if (members == null || members.isEmpty()) return null;
        try {
            String json = objectMapper.writeValueAsString(members);
            if (json.getBytes(StandardCharsets.UTF_8).length > 65535) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Team members exceed the database text limit");
            }
            return json;
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalStateException("Cannot store team members", ex);
        }
    }

    private List<RegistrationDto.MemberInput> parseMembersColumn(String raw, String defCollege, String defDept, String defYear) {
        if (raw == null || raw.isBlank()) return List.of();
        // Format supported: "Name|RegNo|Email|Phone; Name2|RegNo2|Email2|Phone2"
        List<RegistrationDto.MemberInput> list = new ArrayList<>();
        for (String entry : raw.split(";")) {
            String[] parts = entry.trim().split("\\|");
            if (parts.length != 4) throw new IllegalArgumentException("Expected member name|register number|email|phone");
            list.add(new RegistrationDto.MemberInput(
                    parts[0].trim(),
                    parts[1].trim(),
                    defCollege.isBlank() ? "Bishop Heber College" : defCollege,
                    defDept.isBlank() ? "MCA" : defDept,
                    defYear.isBlank() ? "I MCA" : defYear,
                    parts[2].trim(),
                    parts[3].trim()
            ));
        }
        return list;
    }

    private List<RegistrationDto.MemberInput> parseMembersJson(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid stored team data", ex);
        }
    }

    private String getCol(List<String> cols, Map<String, Integer> colMap, String... names) {
        for (String n : names) {
            Integer idx = colMap.get(n);
            if (idx != null && idx < cols.size()) {
                String val = cols.get(idx).trim();
                if (!val.isEmpty()) return val;
            }
        }
        return "";
    }
}
