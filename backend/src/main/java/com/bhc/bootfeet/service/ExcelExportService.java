package com.bhc.bootfeet.service;

import com.bhc.bootfeet.entity.Registration;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ExcelExportService {

    public byte[] exportRegistrations(List<Registration> registrations) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("BOOTFEET Registrations");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            String[] columns = {
                    "Registration ID", "Register No", "Name", "College", "Department", "Year",
                    "Email", "Phone", "Events", "Total Amount (INR)", "Source",
                    "Payment Status", "Razorpay Payment ID", "Registered At"
            };

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (Registration r : registrations) {
                Row row = sheet.createRow(rowIdx++);
                String eventsStr = r.getRegistrationEvents().stream()
                        .map(re -> re.getEvent().getTitle())
                        .collect(Collectors.joining(", "));

                row.createCell(0).setCellValue(r.getRegistrationCode());
                row.createCell(1).setCellValue(r.getStudent().getRegisterNo());
                row.createCell(2).setCellValue(r.getStudent().getName());
                row.createCell(3).setCellValue(r.getStudent().getCollege() != null ? r.getStudent().getCollege() : "");
                row.createCell(4).setCellValue(r.getStudent().getDepartment());
                row.createCell(5).setCellValue(r.getStudent().getYear());
                row.createCell(6).setCellValue(r.getStudent().getEmail());
                row.createCell(7).setCellValue(r.getStudent().getPhone());
                row.createCell(8).setCellValue(eventsStr);
                row.createCell(9).setCellValue(r.getTotalAmount().doubleValue());
                row.createCell(10).setCellValue(r.getSource().name());
                row.createCell(11).setCellValue(r.getPaymentStatus().name());
                row.createCell(12).setCellValue(r.getRazorpayPaymentId() != null ? r.getRazorpayPaymentId() : "");
                row.createCell(13).setCellValue(r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
            }

            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }
}
