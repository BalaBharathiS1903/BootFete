package com.bhc.bootfeet.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@Service
public class FileStorageService {

    public record StoredImage(byte[] bytes, MediaType mediaType, String filename) {}

    private static final long MAX_IMAGE_BYTES = 5L * 1024L * 1024L;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "webp");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/png", "image/jpeg", "image/jpg", "image/webp");
    private static final Pattern SAFE_UPI_PATTERN = Pattern.compile("^[A-Za-z0-9._\\-]{2,}@[A-Za-z0-9._\\-]{2,}$");

    private final Path baseDir;
    private final Path qrDir;
    private final Path screenshotsDir;
    private final Path upiSettingsFile;
    private final Path legacyScreenshotsDir;

    public FileStorageService(@Value("${app.storage.base-dir:storage}") String baseDirPath) {
        this.baseDir = Paths.get(baseDirPath).toAbsolutePath().normalize();
        this.qrDir = this.baseDir.resolve("qr").normalize();
        this.screenshotsDir = this.baseDir.resolve("screenshots").normalize();
        this.upiSettingsFile = this.baseDir.resolve("config").resolve("upi-settings.properties").normalize();
        this.legacyScreenshotsDir = Paths.get("uploads", "screenshots").toAbsolutePath().normalize();
    }

    public String saveQrCode(MultipartFile file) {
        ValidatedImage img = validateImage(file);
        try {
            Files.createDirectories(qrDir);
            try (Stream<Path> existing = Files.list(qrDir)) {
                existing.forEach(p -> {
                    try { Files.deleteIfExists(p); } catch (IOException ignored) {}
                });
            }
            String filename = "upi-qr-" + UUID.randomUUID() + "." + img.extension();
            Path target = resolveSafe(qrDir, filename);
            Files.write(target, img.bytes(), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            return "/api/public/payment-qr";
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save QR image");
        }
    }

    public String getUploadedQrUrl() {
        return findQrFile().isPresent() ? "/api/public/payment-qr" : null;
    }

    public StoredImage loadQrImage() {
        Path file = findQrFile()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Custom UPI QR code not configured"));
        try {
            byte[] bytes = Files.readAllBytes(file);
            return new StoredImage(bytes, mediaTypeFromFilename(file.getFileName().toString()), file.getFileName().toString());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read QR image");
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
        ValidatedImage img = validateImage(file);
        try {
            Files.createDirectories(screenshotsDir);
            String safeCode = registrationCode.replaceAll("[^A-Za-z0-9\\-]", "");
            if (safeCode.isBlank()) {
                safeCode = "REG";
            }
            String filename = safeCode + "-" + UUID.randomUUID() + "." + img.extension();
            Path target = resolveSafe(screenshotsDir, filename);
            Files.write(target, img.bytes(), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            return filename;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save payment screenshot");
        }
    }

    public StoredImage loadScreenshot(String storedRef) {
        if (storedRef == null || storedRef.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment screenshot not found");
        }
        String cleanRef = storedRef.trim().replace("\\", "/");
        int lastSlash = cleanRef.lastIndexOf('/');
        String filename = (lastSlash >= 0) ? cleanRef.substring(lastSlash + 1) : cleanRef;
        if (filename.isBlank() || filename.contains("..") || !filename.matches("^[A-Za-z0-9._\\-]+$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid screenshot reference");
        }

        Path candidate = resolveSafe(screenshotsDir, filename);
        if (!Files.exists(candidate) || !Files.isRegularFile(candidate)) {
            Path legacyCandidate = resolveSafe(legacyScreenshotsDir, filename);
            if (Files.exists(legacyCandidate) && Files.isRegularFile(legacyCandidate)) {
                candidate = legacyCandidate;
            } else {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment screenshot not found");
            }
        }

        try {
            byte[] bytes = Files.readAllBytes(candidate);
            return new StoredImage(bytes, mediaTypeFromFilename(filename), filename);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read payment screenshot");
        }
    }

    public void saveUpiSettings(String upiId, String upiName) {
        if (upiId == null || !SAFE_UPI_PATTERN.matcher(upiId.trim()).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid UPI ID (e.g. name@bank)");
        }
        try {
            Files.createDirectories(upiSettingsFile.getParent());
            Properties props = new Properties();
            props.setProperty("upiId", upiId.trim());
            props.setProperty("upiName", (upiName == null || upiName.isBlank()) ? "BOOTFETE MCA BHC" : upiName.trim());
            try (var out = Files.newOutputStream(upiSettingsFile)) {
                props.store(out, "BOOTFETE UPI Settings");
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

    private java.util.Optional<Path> findQrFile() {
        if (!Files.exists(qrDir)) return java.util.Optional.empty();
        try (Stream<Path> files = Files.list(qrDir)) {
            return files.filter(Files::isRegularFile).findFirst();
        } catch (IOException ex) {
            return java.util.Optional.empty();
        }
    }

    private String readUpiProp(String key, String fallback) {
        if (!Files.exists(upiSettingsFile)) return fallback;
        try (var in = Files.newInputStream(upiSettingsFile)) {
            Properties props = new Properties();
            props.load(in);
            String val = props.getProperty(key);
            return (val != null && !val.isBlank()) ? val.trim() : fallback;
        } catch (IOException ex) {
            return fallback;
        }
    }

    private Path resolveSafe(Path rootDir, String filename) {
        Path normalizedRoot = rootDir.toAbsolutePath().normalize();
        Path resolved = normalizedRoot.resolve(filename).normalize();
        if (!resolved.startsWith(normalizedRoot) || !resolved.getParent().equals(normalizedRoot)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file path");
        }
        return resolved;
    }

    private ValidatedImage validateImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file is required");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image file exceeds maximum 5MB limit");
        }

        String originalName = file.getOriginalFilename();
        if (originalName != null && !originalName.isBlank()) {
            String baseName = Paths.get(originalName).getFileName().toString().toLowerCase(Locale.ROOT);
            int dot = baseName.lastIndexOf('.');
            if (dot >= 0) {
                String origExt = baseName.substring(dot + 1);
                if (!ALLOWED_EXTENSIONS.contains(origExt)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported image file extension. Only PNG, JPG, or WEBP are allowed");
                }
            }
        }

        String ct = file.getContentType();
        if (ct != null && !ct.isBlank() && !ALLOWED_CONTENT_TYPES.contains(ct.toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PNG, JPG, or WEBP images are allowed");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read uploaded file");
        }
        if (bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image size");
        }

        String detectedExt = detectImageFormat(bytes);
        if (detectedExt == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image content. Only valid PNG, JPG, or WEBP images are allowed");
        }

        if ("png".equals(detectedExt) || "jpg".equals(detectedExt)) {
            try {
                BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(bytes));
                if (decoded == null || decoded.getWidth() <= 0 || decoded.getHeight() <= 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Corrupted or invalid image file");
                }
            } catch (ResponseStatusException rse) {
                throw rse;
            } catch (Exception ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Corrupted or invalid image file");
            }
        }

        return new ValidatedImage(bytes, detectedExt);
    }

    private String detectImageFormat(byte[] b) {
        if (b.length >= 8
                && (b[0] & 0xFF) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "png";
        }
        if (b.length >= 3
                && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (b.length >= 16
                && new String(b, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                && new String(b, 8, 4, StandardCharsets.US_ASCII).equals("WEBP")) {
            String chunk = new String(b, 12, 4, StandardCharsets.US_ASCII);
            if ("VP8 ".equals(chunk) || "VP8L".equals(chunk) || "VP8X".equals(chunk)) {
                return "webp";
            }
        }
        return null;
    }

    private MediaType mediaTypeFromFilename(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        return MediaType.IMAGE_JPEG;
    }

    private record ValidatedImage(byte[] bytes, String extension) {}
}
