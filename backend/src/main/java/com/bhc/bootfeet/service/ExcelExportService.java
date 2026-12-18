package com.bhc.bootfeet.service;

import com.bhc.bootfeet.entity.Registration;
import com.bhc.bootfeet.entity.Student;
import com.bhc.bootfeet.repository.StudentEventRepository;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ExcelExportService {

    private final StudentEventRepository studentEventRepository;

    public ExcelExportService(StudentEventRepository studentEventRepository) {
        this.studentEventRepository = studentEventRepository;
    }

    public byte[] exportRegistrations(List<Registration> registrations) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("BOOTFETE Registrations");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            String[] columns = {
                    "Registration Code", "Event", "Event Type", "Status", "Qualified",
                    "Team Code", "Team Name", "Members", "Roll / Register No", "Lead Name",
                    "College", "Department", "Year", "Email", "Phone", "Source", "Registered At"
            };

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            var qualifiedIds = new java.util.HashSet<Long>();
            for (int start = 0; start < registrations.size(); start += 500) {
                var batch = registrations.subList(start, Math.min(start + 500, registrations.size()));
                qualifiedIds.addAll(studentEventRepository.qualifiedRegistrations(
                        batch.stream().map(Registration::getId).toList()));
            }
            int rowIdx = 1;
            for (Registration r : registrations) {
                Row row = sheet.createRow(rowIdx++);
                boolean qualified = qualifiedIds.contains(r.getId());
                String membersStr = r.getTeam() != null && r.getTeam().getMembers() != null
                        ? r.getTeam().getMembers().stream()
                            .map(tm -> tm.getStudent().getName() + " (" + tm.getStudent().getRegisterNo() + ")")
                            .collect(Collectors.joining(", "))
                        : r.getStudent().getName();

                Student s = r.getStudent();
                row.createCell(0).setCellValue(r.getRegistrationCode());
                row.createCell(1).setCellValue(r.getEvent().getTitle());
                row.createCell(2).setCellValue(r.getEvent().getEventType().name());
                row.createCell(3).setCellValue(r.getStatus().name());
                row.createCell(4).setCellValue(qualified ? "QUALIFIED" : "NO");
                row.createCell(5).setCellValue(r.getTeam() != null ? r.getTeam().getTeamCode() : "");
                row.createCell(6).setCellValue(r.getTeam() != null ? r.getTeam().getTeamName() : "");
                row.createCell(7).setCellValue(membersStr);
                row.createCell(8).setCellValue(s.getRegisterNo());
                row.createCell(9).setCellValue(s.getName());
                row.createCell(10).setCellValue(s.getCollege() != null ? s.getCollege() : "");
                row.createCell(11).setCellValue(s.getDepartment());
                row.createCell(12).setCellValue(s.getYear());
                row.createCell(13).setCellValue(s.getEmail());
                row.createCell(14).setCellValue(RegistrationViewMapper.phone(s.getPhone()));
                row.createCell(15).setCellValue(r.getSource().name());
                row.createCell(16).setCellValue(r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
            }

            for (int i = 0; i < columns.length; i++) {
                // Avoid AWT font metrics on headless JRE images and cap very long cells.
                int width = columns[i].length();
                for (int row = 1; row < rowIdx && width < 60; row++) {
                    width = Math.max(width, sheet.getRow(row).getCell(i).toString().length());
                }
                sheet.setColumnWidth(i, Math.min(width + 3, 63) * 256);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }
}
