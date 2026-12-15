package com.bhc.bootfeet.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.*;
import java.util.Set;
import java.util.stream.Stream;

@Service
public class FileStorageService {

    private static final Set<String> ALLOWED_TYPES = Set.of("image/png", "image/jpeg", "image/jpg", "image/webp");
    private final Path qrDir = Paths.get("uploads", "qr");
    private final Path screenshotsDir = Paths.get("uploads", "screenshots");
    private final Path upiSettingsFile = Paths.get("uploads", "upi-settings.properties");

    public String saveQrCode(MultipartFile file) {
        String ext = validateImageAndGetExt(file);
        try {
            Files.createDirectories(qrDir);
            try (Stream<Path> existing = Files.list(qrDir)) {
                existing.forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                });
            }
            String filename = "upi-qr." + ext;
            Files.copy(file.getInputStream(), qrDir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/qr/" + filename;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save QR image");
        }
    }

    public String getUploadedQrUrl() {
        if (!Files.exists(qrDir)) return null;
        try (Stream<Path> files = Files.list(qrDir)) {
            return files.filter(Files::isRegularFile)
                    .findFirst()
                    .map(p -> "/uploads/qr/" + p.getFileName().toString())
                    .orElse(null);
        } catch (IOException ex) {
            return null;
        }
    }

    public void deleteQrCode() {
        if (!Files.exists(qrDir)) return;
        try (Stream<Path> existing = Files.list(qrDir)) {
            existing.forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to delete QR image");
        }
    }

    public String saveScreenshot(String registrationCode, MultipartFile file) {
        String ext = validateImageAndGetExt(file);
        try {
            Files.createDirectories(screenshotsDir);
            String safeCode = registrationCode.replaceAll("[^A-Za-z0-9\\-]", "");
            String filename = safeCode + "-" + System.currentTimeMillis() + "." + ext;
            Files.copy(file.getInputStream(), screenshotsDir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/screenshots/" + filename;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save payment screenshot");
        }
    }

    public void saveUpiSettings(String upiId, String upiName) {
        if (upiId == null || !upiId.trim().contains("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid UPI ID (e.g. name@bank)");
        }
        try {
            Files.createDirectories(upiSettingsFile.getParent());
            java.util.Properties props = new java.util.Properties();
            props.setProperty("upiId", upiId.trim());
            props.setProperty("upiName", (upiName == null || upiName.isBlank()) ? "BOOTFEET MCA BHC" : upiName.trim());
            try (var out = Files.newOutputStream(upiSettingsFile)) {
                props.store(out, "BOOTFEET UPI Settings");
            }
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save UPI settings");
        }
    }

    public String getUpiId(String fallback) {
        return readUpiProp("upiId", fallback);
    }

    public String getUpiName(String fallback) {
        return readUpiProp("upiName", fallback);
    }

    private String readUpiProp(String key, String fallback) {
        if (!Files.exists(upiSettingsFile)) return fallback;
        try (var in = Files.newInputStream(upiSettingsFile)) {
            java.util.Properties props = new java.util.Properties();
            props.load(in);
            String val = props.getProperty(key);
            return (val != null && !val.isBlank()) ? val.trim() : fallback;
        } catch (IOException ex) {
            return fallback;
        }
    }

    private String validateImageAndGetExt(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file is required");
        }
        String ct = file.getContentType();
        if (ct == null || !ALLOWED_TYPES.contains(ct.toLowerCase())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PNG, JPG, or WEBP images are allowed");
        }
        return ct.toLowerCase().contains("png") ? "png" : ct.toLowerCase().contains("webp") ? "webp" : "jpg";
    }
}
