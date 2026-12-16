package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.QuestionBankDto;
import com.bhc.bootfeet.entity.*;
import com.bhc.bootfeet.repository.*;
import com.bhc.bootfeet.security.AuthenticatedUser;
import com.bhc.bootfeet.security.EventAccessGuard;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.*;

@Service
public class QuestionBankService {

    private static final long MAX_IMPORT_BYTES = 5L * 1024L * 1024L;
    private static final int MAX_IMPORT_ROWS = 5000;
    private static final Set<String> VALID_OPTIONS = Set.of("A", "B", "C", "D");
    private static final Set<String> VALID_DIFFICULTIES = Set.of("EASY", "MEDIUM", "HARD");

    private final QuestionBankRepository bankRepository;
    private final QuestionRepository questionRepository;
    private final QuestionUploadHistoryRepository uploadHistoryRepository;
    private final QuestionApprovalHistoryRepository approvalHistoryRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final EventAccessGuard eventAccessGuard;
    private final AuditService auditService;

    public QuestionBankService(
            QuestionBankRepository bankRepository,
            QuestionRepository questionRepository,
            QuestionUploadHistoryRepository uploadHistoryRepository,
            QuestionApprovalHistoryRepository approvalHistoryRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            EventAccessGuard eventAccessGuard,
            AuditService auditService) {
        this.bankRepository = bankRepository;
        this.questionRepository = questionRepository;
        this.uploadHistoryRepository = uploadHistoryRepository;
        this.approvalHistoryRepository = approvalHistoryRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.eventAccessGuard = eventAccessGuard;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<QuestionBankDto.BankSummary> listForTeamLead(AuthenticatedUser principal) {
        List<Long> assignedIds = eventAccessGuard.getAssignedEventIds(principal);
        if (assignedIds.isEmpty()) return List.of();
        return toSummaries(bankRepository.findByEventIdInOrderByCreatedAtDesc(assignedIds));
    }

    @Transactional(readOnly = true)
    public List<QuestionBankDto.BankSummary> listForAdmin(String status, Long eventId) {
        List<QuestionBank> banks = (eventId != null)
                ? bankRepository.findByEventIdOrderByCreatedAtDesc(eventId)
                : (status != null && !status.isBlank())
                ? bankRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase())
                : bankRepository.findAll();

        List<QuestionBank> filtered = banks.stream()
                .filter(b -> status == null || status.isBlank() || status.equalsIgnoreCase(b.getStatus()))
                .sorted(Comparator.comparing(QuestionBank::getCreatedAt).reversed())
                .toList();
        return toSummaries(filtered);
    }

    @Transactional
    public QuestionBankDto.BankSummary createBank(AuthenticatedUser principal, QuestionBankDto.CreateBankRequest req) {
        eventAccessGuard.assertEventAccess(principal, req.eventId());
        Event event = eventRepository.findById(req.eventId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        QuestionBank qb = new QuestionBank();
        qb.setEvent(event);
        qb.setCreatedBy(user);
        qb.setTitle(req.title().trim());
        qb.setDescription(req.description());
        qb.setStatus("DRAFT");
        qb = bankRepository.save(qb);

        recordApproval(qb, user, principal.role(), null, "DRAFT", "Question bank created");
        return toSummary(qb);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getBankDetails(AuthenticatedUser principal, Long bankId) {
        QuestionBank qb = findBankOrThrow(bankId);
        authorizeBankAccess(principal, qb);

        List<QuestionBankDto.QuestionItem> questions = questionRepository.findByQuestionBankIdOrderByIdAsc(bankId).stream()
                .map(this::toQuestionItem)
                .toList();
        List<QuestionBankDto.UploadHistoryItem> uploads = uploadHistoryRepository.findByQuestionBankIdOrderByCreatedAtDesc(bankId).stream()
                .map(u -> new QuestionBankDto.UploadHistoryItem(
                        u.getId(), u.getFileName(), u.getFileType(), u.getTotalRows(), u.getImportedRows(), u.getErrorRows(), u.getCreatedAt()
                ))
                .toList();
        List<QuestionBankDto.ApprovalHistoryItem> history = approvalHistoryRepository.findByQuestionBankIdOrderByCreatedAtDesc(bankId).stream()
                .map(h -> new QuestionBankDto.ApprovalHistoryItem(
                        h.getId(), h.getActor().getUsername(), h.getActorRole(), h.getFromStatus(), h.getToStatus(), h.getRemarks(), h.getCreatedAt()
                ))
                .toList();

        return Map.of(
                "bank", toSummary(qb),
                "questions", questions,
                "uploadHistory", uploads,
                "approvalHistory", history
        );
    }

    @Transactional
    public QuestionBankDto.QuestionItem addManualQuestion(AuthenticatedUser principal, Long bankId, QuestionBankDto.QuestionRequest req) {
        QuestionBank qb = findBankOrThrow(bankId);
        authorizeBankAccess(principal, qb);
        assertEditable(qb);

        validateQuestionRequest(req);
        String hash = hashQuestion(req.questionText());
        if (questionRepository.existsByQuestionBankIdAndQuestionHash(bankId, hash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate question already exists in this bank");
        }

        Question q = buildQuestion(qb, req, hash);
        q = questionRepository.save(q);
        return toQuestionItem(q);
    }

    @Transactional
    public QuestionBankDto.QuestionItem updateQuestion(AuthenticatedUser admin, Long bankId, Long questionId, QuestionBankDto.QuestionRequest req) {
        requireAdmin(admin);
        QuestionBank qb = findBankOrThrow(bankId);
        if (qb.isLocked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Question bank is locked because an active test uses it");
        }
        Question q = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
        if (!q.getQuestionBank().getId().equals(bankId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question does not belong to this bank");
        }

        validateQuestionRequest(req);
        String newHash = hashQuestion(req.questionText());
        if (!newHash.equals(q.getQuestionHash()) && questionRepository.existsByQuestionBankIdAndQuestionHash(bankId, newHash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate question text");
        }

        q.setQuestionText(req.questionText().trim());
        q.setQuestionHash(newHash);
        q.setCorrectOption(normalizeOption(req.correctOption()));
        q.setMarks(req.marks() != null ? req.marks() : 1);
        q.setNegativeMarks(req.negativeMarks() != null ? req.negativeMarks() : 0);
        q.setDifficulty(normalizeDifficulty(req.difficulty()));
        q.setExplanation(req.explanation());

        q.getOptions().clear();
        addOptions(q, req.optionA(), req.optionB(), req.optionC(), req.optionD());
        q = questionRepository.save(q);

        auditService.log(admin.userId(), admin.role(), "QUESTION_EDITED", "QUESTION", String.valueOf(questionId), "Bank " + bankId);
        return toQuestionItem(q);
    }

    @Transactional
    public void deleteQuestion(AuthenticatedUser principal, Long bankId, Long questionId) {
        QuestionBank qb = findBankOrThrow(bankId);
        authorizeBankAccess(principal, qb);
        assertEditable(qb);
        Question q = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
        if (!q.getQuestionBank().getId().equals(bankId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question does not belong to this bank");
        }
        questionRepository.delete(q);
    }

    @Transactional
    public QuestionBankDto.ImportResult importQuestions(AuthenticatedUser principal, Long bankId, MultipartFile file, boolean dryRun) {
        QuestionBank qb = findBankOrThrow(bankId);
        authorizeBankAccess(principal, qb);
        assertEditable(qb);

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload a CSV or XLSX file");
        }
        if (file.getSize() > MAX_IMPORT_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Question file exceeds maximum 5MB limit");
        }

        String rawName = Optional.ofNullable(file.getOriginalFilename()).orElse("upload.csv");
        String filename = Paths.get(rawName).getFileName().toString();
        if (filename.length() > 200) {
            filename = filename.substring(filename.length() - 200);
        }
        String lower = filename.toLowerCase(Locale.ROOT);
        String fileType = lower.endsWith(".xlsx") ? "XLSX" : lower.endsWith(".csv") ? "CSV" : null;
        if (fileType == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only .csv and .xlsx files are supported");
        }

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded file");
        }
        validateImportFileSignature(fileType, fileBytes);

        List<List<String>> rows = "XLSX".equals(fileType) ? parseXlsxRows(fileBytes) : parseCsvRows(fileBytes);
        if (rows.size() <= 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File has no data rows");
        }
        if (rows.size() - 1 > MAX_IMPORT_ROWS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File exceeds maximum " + MAX_IMPORT_ROWS + " rows per import");
        }

        Map<String, Integer> headerMap = new HashMap<>();
        List<String> headers = rows.get(0);
        for (int i = 0; i < headers.size(); i++) {
            headerMap.put(headers.get(i).trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", ""), i);
        }
        validateRequiredHeaders(headerMap);

        Set<String> seenHashes = new HashSet<>();
        questionRepository.findByQuestionBankIdOrderByIdAsc(bankId).forEach(q -> seenHashes.add(q.getQuestionHash()));

        List<Question> validToSave = new ArrayList<>();
        List<QuestionBankDto.ImportRowError> errors = new ArrayList<>();
        int totalRows = 0;

        for (int r = 1; r < rows.size(); r++) {
            List<String> cols = rows.get(r);
            if (cols.stream().allMatch(String::isBlank)) continue;
            totalRows++;
            int displayRow = r + 1;

            String qText = getCell(cols, headerMap, "question", "questiontext");
            String optA = getCell(cols, headerMap, "optiona", "a");
            String optB = getCell(cols, headerMap, "optionb", "b");
            String optC = getCell(cols, headerMap, "optionc", "c");
            String optD = getCell(cols, headerMap, "optiond", "d");
            String correct = getCell(cols, headerMap, "correctoption", "correct", "answer").toUpperCase(Locale.ROOT);
            String marksStr = getCell(cols, headerMap, "marks");
            String negMarksStr = getCell(cols, headerMap, "negativemarks", "negative");
            String diff = getCell(cols, headerMap, "difficulty");
            String expl = getCell(cols, headerMap, "explanation");

            if (qText.isBlank()) {
                errors.add(new QuestionBankDto.ImportRowError(displayRow, "Question text is required"));
                continue;
            }
            if (optA.isBlank() || optB.isBlank() || optC.isBlank() || optD.isBlank()) {
                errors.add(new QuestionBankDto.ImportRowError(displayRow, "All 4 options (A, B, C, D) are required"));
                continue;
            }
            if (!VALID_OPTIONS.contains(correct)) {
                errors.add(new QuestionBankDto.ImportRowError(displayRow, "correctOption must be A, B, C, or D (got: " + correct + ")"));
                continue;
            }

            int marks = 1;
            if (!marksStr.isBlank()) {
                try {
                    marks = Integer.parseInt(marksStr.trim());
                    if (marks <= 0 || marks > 1000) throw new NumberFormatException();
                } catch (NumberFormatException ex) {
                    errors.add(new QuestionBankDto.ImportRowError(displayRow, "Invalid marks value (1-1000): " + marksStr));
                    continue;
                }
            }

            int negativeMarks = 0;
            if (!negMarksStr.isBlank()) {
                try {
                    negativeMarks = Integer.parseInt(negMarksStr.trim());
                    if (negativeMarks < 0 || negativeMarks > marks) throw new NumberFormatException();
                } catch (NumberFormatException ex) {
                    errors.add(new QuestionBankDto.ImportRowError(displayRow, "Invalid negativeMarks value: " + negMarksStr));
                    continue;
                }
            }

            String normalizedDiff = "MEDIUM";
            if (!diff.isBlank()) {
                normalizedDiff = diff.trim().toUpperCase(Locale.ROOT);
                if (!VALID_DIFFICULTIES.contains(normalizedDiff)) {
                    errors.add(new QuestionBankDto.ImportRowError(displayRow, "difficulty must be EASY, MEDIUM, or HARD (got: " + diff + ")"));
                    continue;
                }
            }

            String hash = hashQuestion(qText);
            if (!seenHashes.add(hash)) {
                errors.add(new QuestionBankDto.ImportRowError(displayRow, "Duplicate question detected"));
                continue;
            }

            QuestionBankDto.QuestionRequest qReq = new QuestionBankDto.QuestionRequest(
                    qText, optA, optB, optC, optD, correct, marks, negativeMarks, normalizedDiff, expl
            );
            validToSave.add(buildQuestion(qb, qReq, hash));
        }

        int imported = 0;
        if (!dryRun && !validToSave.isEmpty()) {
            questionRepository.saveAll(validToSave);
            imported = validToSave.size();

            User user = userRepository.findById(principal.userId()).orElseThrow();
            QuestionUploadHistory uh = new QuestionUploadHistory();
            uh.setQuestionBank(qb);
            uh.setUploadedBy(user);
            uh.setFileName(filename);
            uh.setFileType(fileType);
            uh.setTotalRows(totalRows);
            uh.setImportedRows(imported);
            uh.setErrorRows(errors.size());
            uploadHistoryRepository.save(uh);
        }

        return new QuestionBankDto.ImportResult(dryRun, totalRows, validToSave.size(), imported, errors);
    }

    @Transactional
    public QuestionBankDto.BankSummary submitToAdmin(AuthenticatedUser principal, Long bankId) {
        QuestionBank qb = findBankOrThrow(bankId);
        eventAccessGuard.assertEventAccess(principal, qb.getEvent().getId());
        assertEditable(qb);
        if (!"DRAFT".equals(qb.getStatus()) && !"REJECTED".equals(qb.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Question bank is already " + qb.getStatus());
        }
        if (questionRepository.countByQuestionBankId(bankId) == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot submit an empty question bank");
        }
        String from = qb.getStatus();
        qb.setStatus("SUBMITTED_TO_ADMIN");
        qb = bankRepository.save(qb);

        User user = userRepository.findById(principal.userId()).orElseThrow();
        recordApproval(qb, user, "TEAM_LEAD", from, "SUBMITTED_TO_ADMIN", "Submitted to Admin for review");
        auditService.log(principal.userId(), "TEAM_LEAD", "QB_SUBMITTED", "QUESTION_BANK", String.valueOf(bankId), qb.getTitle());
        return toSummary(qb);
    }

    @Transactional
    public QuestionBankDto.BankSummary adminApprove(AuthenticatedUser admin, Long bankId, String remarks) {
        requireAdmin(admin);
        QuestionBank qb = findBankOrThrow(bankId);
        if ("APPROVED".equals(qb.getStatus())) {
            return toSummary(qb);
        }
        if (questionRepository.countByQuestionBankId(bankId) == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot approve an empty question bank");
        }
        String from = qb.getStatus();
        qb.setStatus("APPROVED");
        qb.setAdminNotes(remarks);
        qb = bankRepository.save(qb);

        User user = userRepository.findById(admin.userId()).orElseThrow();
        recordApproval(qb, user, "ADMIN", from, "APPROVED", remarks != null ? remarks : "Approved by Admin");
        auditService.log(admin.userId(), "ADMIN", "QB_APPROVED", "QUESTION_BANK", String.valueOf(bankId), qb.getTitle());
        return toSummary(qb);
    }

    @Transactional
    public QuestionBankDto.BankSummary adminReject(AuthenticatedUser admin, Long bankId, String remarks) {
        requireAdmin(admin);
        if (remarks == null || remarks.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection remarks are required");
        }
        QuestionBank qb = findBankOrThrow(bankId);
        if (qb.isLocked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot reject a locked question bank used by an examination");
        }
        String from = qb.getStatus();
        qb.setStatus("REJECTED");
        qb.setAdminNotes(remarks.trim());
        qb = bankRepository.save(qb);

        User user = userRepository.findById(admin.userId()).orElseThrow();
        recordApproval(qb, user, "ADMIN", from, "REJECTED", remarks.trim());
        auditService.log(admin.userId(), "ADMIN", "QB_REJECTED", "QUESTION_BANK", String.valueOf(bankId), remarks.trim());
        return toSummary(qb);
    }

    @Transactional
    public QuestionBankDto.BankSummary adminRequestChanges(AuthenticatedUser admin, Long bankId, String remarks) {
        requireAdmin(admin);
        if (remarks == null || remarks.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Change request remarks are required");
        }
        QuestionBank qb = findBankOrThrow(bankId);
        if (qb.isLocked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot request changes for a locked question bank used by an examination");
        }
        String from = qb.getStatus();
        qb.setStatus("DRAFT");
        qb.setAdminNotes(remarks.trim());
        qb = bankRepository.save(qb);

        User user = userRepository.findById(admin.userId()).orElseThrow();
        recordApproval(qb, user, "ADMIN", from, "DRAFT", "Changes requested: " + remarks.trim());
        return toSummary(qb);
    }

    private void authorizeBankAccess(AuthenticatedUser principal, QuestionBank qb) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if ("ADMIN".equals(principal.role())) {
            return;
        }
        if ("TEAM_LEAD".equals(principal.role())) {
            eventAccessGuard.assertEventAccess(principal, qb.getEvent().getId());
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to access this question bank");
    }

    private void requireAdmin(AuthenticatedUser admin) {
        if (admin == null || !"ADMIN".equals(admin.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required");
        }
    }

    private void assertEditable(QuestionBank qb) {
        if (qb.isLocked() || "APPROVED".equals(qb.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Approved or locked question banks cannot be modified");
        }
    }

    private void validateQuestionRequest(QuestionBankDto.QuestionRequest req) {
        normalizeOption(req.correctOption());
        normalizeDifficulty(req.difficulty());
        if (req.marks() != null && req.negativeMarks() != null && req.negativeMarks() > req.marks()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Negative marks cannot exceed question marks");
        }
    }

    private String normalizeDifficulty(String difficulty) {
        if (difficulty == null || difficulty.isBlank()) return "MEDIUM";
        String norm = difficulty.trim().toUpperCase(Locale.ROOT);
        if (!VALID_DIFFICULTIES.contains(norm)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Difficulty must be EASY, MEDIUM, or HARD");
        }
        return norm;
    }

    private void validateImportFileSignature(String fileType, byte[] bytes) {
        if ("XLSX".equals(fileType)) {
            if (bytes.length < 4 || bytes[0] != 0x50 || bytes[1] != 0x4B || bytes[2] != 0x03 || bytes[3] != 0x04) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid XLSX file signature");
            }
        } else {
            for (int i = 0; i < Math.min(bytes.length, 4096); i++) {
                if (bytes[i] == 0x00) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid CSV file content");
                }
            }
        }
    }

    private void validateRequiredHeaders(Map<String, Integer> headerMap) {
        boolean hasQuestion = headerMap.containsKey("question") || headerMap.containsKey("questiontext");
        boolean hasA = headerMap.containsKey("optiona") || headerMap.containsKey("a");
        boolean hasB = headerMap.containsKey("optionb") || headerMap.containsKey("b");
        boolean hasC = headerMap.containsKey("optionc") || headerMap.containsKey("c");
        boolean hasD = headerMap.containsKey("optiond") || headerMap.containsKey("d");
        boolean hasCorrect = headerMap.containsKey("correctoption") || headerMap.containsKey("correct") || headerMap.containsKey("answer");
        if (!hasQuestion || !hasA || !hasB || !hasC || !hasD || !hasCorrect) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Missing required columns. Expected: question, optionA, optionB, optionC, optionD, correctOption"
            );
        }
    }

    private QuestionBank findBankOrThrow(Long id) {
        return bankRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question bank not found"));
    }

    private Question buildQuestion(QuestionBank qb, QuestionBankDto.QuestionRequest req, String hash) {
        Question q = new Question();
        q.setQuestionBank(qb);
        q.setQuestionText(req.questionText().trim());
        q.setQuestionHash(hash);
        q.setCorrectOption(normalizeOption(req.correctOption()));
        q.setMarks(req.marks() != null ? req.marks() : 1);
        q.setNegativeMarks(req.negativeMarks() != null ? req.negativeMarks() : 0);
        q.setDifficulty(normalizeDifficulty(req.difficulty()));
        q.setExplanation(req.explanation());
        addOptions(q, req.optionA(), req.optionB(), req.optionC(), req.optionD());
        return q;
    }

    private void addOptions(Question q, String a, String b, String c, String d) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("A", a.trim());
        map.put("B", b.trim());
        map.put("C", c.trim());
        map.put("D", d.trim());
        map.forEach((k, v) -> {
            QuestionOption opt = new QuestionOption();
            opt.setQuestion(q);
            opt.setOptionKey(k);
            opt.setOptionText(v);
            q.getOptions().add(opt);
        });
    }

    private String normalizeOption(String opt) {
        String norm = opt != null ? opt.trim().toUpperCase(Locale.ROOT) : "";
        if (!VALID_OPTIONS.contains(norm)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "correctOption must be A, B, C, or D");
        }
        return norm;
    }

    private void recordApproval(QuestionBank qb, User actor, String role, String from, String to, String remarks) {
        QuestionApprovalHistory h = new QuestionApprovalHistory();
        h.setQuestionBank(qb);
        h.setActor(actor);
        h.setActorRole(role);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setRemarks(remarks);
        approvalHistoryRepository.save(h);
    }

    private String hashQuestion(String text) {
        try {
            String normalized = text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(normalized.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private List<List<String>> parseXlsxRows(byte[] bytes) {
        List<List<String>> result = new ArrayList<>();
        DataFormatter fmt = new DataFormatter();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            for (Row row : sheet) {
                List<String> cols = new ArrayList<>();
                int last = Math.max(row.getLastCellNum(), 0);
                for (int c = 0; c < last; c++) {
                    Cell cell = row.getCell(c);
                    cols.add(cell != null ? fmt.formatCellValue(cell).trim() : "");
                }
                result.add(cols);
            }
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Failed to parse XLSX file");
        }
        return result;
    }

    private List<List<String>> parseCsvRows(byte[] bytes) {
        List<List<String>> result = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                result.add(parseCsvLine(line));
            }
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Failed to parse CSV file");
        }
        return result;
    }

    private List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                result.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        result.add(cur.toString().trim());
        return result;
    }

    private String getCell(List<String> cols, Map<String, Integer> headerMap, String... keys) {
        for (String k : keys) {
            Integer idx = headerMap.get(k);
            if (idx != null && idx < cols.size()) {
                String v = cols.get(idx).trim();
                if (!v.isEmpty()) return v;
            }
        }
        return "";
    }

    private List<QuestionBankDto.BankSummary> toSummaries(List<QuestionBank> banks) {
        if (banks.isEmpty()) return List.of();
        List<Long> ids = banks.stream().map(QuestionBank::getId).toList();
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : questionRepository.countByQuestionBankIdIn(ids)) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return banks.stream()
                .map(qb -> toSummaryWithCount(qb, counts.getOrDefault(qb.getId(), 0L)))
                .toList();
    }

    private QuestionBankDto.BankSummary toSummary(QuestionBank qb) {
        return toSummaryWithCount(qb, questionRepository.countByQuestionBankId(qb.getId()));
    }

    private QuestionBankDto.BankSummary toSummaryWithCount(QuestionBank qb, long count) {
        return new QuestionBankDto.BankSummary(
                qb.getId(),
                qb.getEvent().getId(),
                qb.getEvent().getTitle(),
                qb.getTitle(),
                qb.getDescription(),
                qb.getStatus(),
                qb.getAdminNotes(),
                qb.isLocked(),
                count,
                qb.getCreatedBy().getUsername(),
                qb.getCreatedAt(),
                qb.getUpdatedAt()
        );
    }

    private QuestionBankDto.QuestionItem toQuestionItem(Question q) {
        List<QuestionBankDto.OptionItem> opts = q.getOptions().stream()
                .map(o -> new QuestionBankDto.OptionItem(o.getOptionKey(), o.getOptionText()))
                .toList();
        return new QuestionBankDto.QuestionItem(
                q.getId(),
                q.getQuestionText(),
                q.getDifficulty(),
                q.getMarks(),
                q.getNegativeMarks(),
                q.getCorrectOption(),
                q.getExplanation(),
                opts
        );
    }
}
