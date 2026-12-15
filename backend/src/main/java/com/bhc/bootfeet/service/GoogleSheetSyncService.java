package com.bhc.bootfeet.service;

import com.bhc.bootfeet.dto.RegistrationRequest;
import com.bhc.bootfeet.entity.Event;
import com.bhc.bootfeet.entity.RegistrationSource;
import com.bhc.bootfeet.repository.EventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class GoogleSheetSyncService {

    private static final Pattern EVENT_NUM_PATTERN = Pattern.compile("^event\\s*(\\d+)$", Pattern.CASE_INSENSITIVE);

    private final EventRepository eventRepository;
    private final RegistrationService registrationService;

    @Value("${app.google-form.sheet-id:}")
    private String sheetId;

    public GoogleSheetSyncService(EventRepository eventRepository, RegistrationService registrationService) {
        this.eventRepository = eventRepository;
        this.registrationService = registrationService;
    }

    public List<Long> resolveEventIds(List<String> titles, boolean ignoreUnknown) {
        List<Event> allEvents = eventRepository.findAll();
        List<Long> ids = new ArrayList<>();
        for (String raw : titles) {
            String title = raw.trim();
            if (title.isEmpty()) continue;

            Optional<Event> byTitle = eventRepository.findByTitleIgnoreCase(title);
            if (byTitle.isPresent()) {
                ids.add(byTitle.get().getId());
                continue;
            }

            Matcher m = EVENT_NUM_PATTERN.matcher(title);
            if (m.matches()) {
                int idx = Integer.parseInt(m.group(1)) - 1;
                if (idx >= 0 && idx < allEvents.size()) {
                    ids.add(allEvents.get(idx).getId());
                    continue;
                }
            }

            if (!ignoreUnknown) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown event title: " + title);
            }
        }
        return ids;
    }

    public List<Long> resolveEventIds(List<String> titles) {
        return resolveEventIds(titles, false);
    }

    public Map<String, Object> syncFromSheet() {
        if (sheetId == null || sheetId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google Sheet ID is not configured");
        }

        String csvUrl = "https://docs.google.com/spreadsheets/d/" + sheetId.trim() + "/export?format=csv";
        int imported = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        try {
            InputStream csvStream = fetchCsvStream(csvUrl);

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(csvStream, StandardCharsets.UTF_8))) {
                String headerLine = reader.readLine();
                if (headerLine == null) {
                    return Map.of("imported", 0, "skipped", 0, "errors", List.of());
                }
                List<String> headers = parseCsvLine(headerLine);
                Map<String, Integer> colMap = new HashMap<>();
                for (int i = 0; i < headers.size(); i++) {
                    colMap.put(headers.get(i).trim().toLowerCase(), i);
                }

                String line;
                int rowNum = 1;
                while ((line = reader.readLine()) != null) {
                    rowNum++;
                    if (line.isBlank()) continue;
                    List<String> cols = parseCsvLine(line);

                    String name = getCol(cols, colMap, "full name", "name");
                    String regNo = getCol(cols, colMap, "register number", "register no");
                    String college = getCol(cols, colMap, "college");
                    String dept = getCol(cols, colMap, "department");
                    String year = getCol(cols, colMap, "year");
                    String email = getCol(cols, colMap, "email", "email address");
                    String phone = getCol(cols, colMap, "phone number", "phone");
                    String eventsRaw = getCol(cols, colMap, "events selected", "events");

                    if (regNo.isBlank() || name.isBlank() || eventsRaw.isBlank()) {
                        skipped++;
                        continue;
                    }

                    try {
                        List<String> titles = Arrays.stream(eventsRaw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
                        List<Long> eventIds = resolveEventIds(titles, true);
                        if (eventIds.isEmpty()) {
                            skipped++;
                            continue;
                        }

                        RegistrationRequest regReq = new RegistrationRequest(
                                name,
                                regNo,
                                college.isBlank() ? "Bishop Heber College" : college,
                                dept.isBlank() ? "MCA" : dept,
                                year.isBlank() ? "I MCA" : year,
                                email,
                                phone,
                                eventIds
                        );
                        registrationService.register(regReq, RegistrationSource.GOOGLE_FORM);
                        imported++;
                    } catch (ResponseStatusException rse) {
                        if (rse.getStatusCode() == HttpStatus.CONFLICT) {
                            skipped++;
                        } else {
                            errors.add("Row " + rowNum + ": " + rse.getReason());
                        }
                    }
                }
            }
        } catch (ResponseStatusException rse) {
            throw rse;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Failed to sync Google Sheet: " + ex.getMessage());
        }

        return Map.of("imported", imported, "skipped", skipped, "errors", errors);
    }

    private InputStream fetchCsvStream(String csvUrl) throws Exception {
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(csvUrl)).GET().build();
        HttpResponse<byte[]> resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());

        if (resp.statusCode() == 200) {
            return new ByteArrayInputStream(resp.body());
        }

        if (resp.statusCode() == 401 || resp.statusCode() == 403) {
            Path tempCsv = Files.createTempFile("bootfeet-sheet-", ".csv");
            try {
                ProcessBuilder pb = new ProcessBuilder(
                        "cmd.exe", "/c", "gsheets", "readonly", "export",
                        sheetId.trim(), tempCsv.toAbsolutePath().toString(), "--format", "csv"
                );
                pb.redirectErrorStream(true);
                Process proc = pb.start();
                String cliOut = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                int exit = proc.waitFor();
                if (exit == 0 && Files.exists(tempCsv)) {
                    byte[] bytes = Files.readAllBytes(tempCsv);
                    return new ByteArrayInputStream(bytes);
                }
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Sheet is private (HTTP " + resp.statusCode() + "). Set Sheet sharing to 'Anyone with the link can view'. CLI fallback: " + cliOut.trim()
                );
            } finally {
                Files.deleteIfExists(tempCsv);
            }
        }

        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to fetch Google Sheet (HTTP " + resp.statusCode() + ")");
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
                result.add(cur.toString());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        result.add(cur.toString());
        return result;
    }
}
