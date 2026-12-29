package com.ecommerce.platform.modules.media.controller;

import com.ecommerce.platform.common.media.MediaUrlResolver;
import com.ecommerce.platform.modules.media.dto.ImageUploadResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@RestController
@RequestMapping("/api/v1/images")
public class ImageUploadController {

    private static final Logger log = LoggerFactory.getLogger(ImageUploadController.class);

    private static final Map<String, String> ALLOWED_EXTENSIONS = Map.of(
            "image/png", ".png",
            "image/jpeg", ".jpg",
            "image/webp", ".webp"
    );

    private final String mediaStorage;
    private final Path uploadDir;
    private final String publicBaseUrl;
    private final String azureBlobSasToken;
    private final long maxUploadBytes;
    private final HttpClient httpClient;

    public ImageUploadController(
            @Value("${app.media.storage:local}") String mediaStorage,
            @Value("${app.media.upload-dir}") String uploadDir,
            @Value("${app.media.public-base-url:/images/}") String publicBaseUrl,
            @Value("${app.media.azure-blob-sas-token:}") String azureBlobSasToken,
            @Value("${app.media.max-upload-bytes:5242880}") long maxUploadBytes
    ) {
        this.mediaStorage = mediaStorage == null ? "local" : mediaStorage.trim();
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.publicBaseUrl = MediaUrlResolver.normalizeBaseUrl(publicBaseUrl);
        this.azureBlobSasToken = azureBlobSasToken == null ? "" : azureBlobSasToken.trim();
        this.maxUploadBytes = maxUploadBytes;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @PostMapping("/upload")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<ImageUploadResponse> uploadImage(@RequestParam("file") MultipartFile file) {
        validateBasicFileChecks(file);

        try {
            byte[] bytes = file.getBytes();
            String contentType = normalizeContentType(file.getContentType());
            validateImage(contentType, bytes);

            String extension = ALLOWED_EXTENSIONS.get(contentType);
            String newFilename = UUID.randomUUID() + extension;

            if (isAzureBlobStorage()) {
                uploadToAzureBlob(newFilename, contentType, bytes);
                return ResponseEntity.ok(new ImageUploadResponse(publicBaseUrl + newFilename));
            }

            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve(newFilename).normalize();
            if (!target.startsWith(uploadDir)) {
                throw new ResponseStatusException(BAD_REQUEST, "Invalid upload path");
            }

            Files.write(target, bytes, StandardOpenOption.CREATE_NEW);
            return ResponseEntity.ok(new ImageUploadResponse(publicBaseUrl + newFilename));
        } catch (IOException e) {
            log.error("Failed to store uploaded image", e);
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "Failed to upload image");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Interrupted while uploading image to external storage", e);
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "Failed to upload image");
        }
    }

    private boolean isAzureBlobStorage() {
        return "azure-blob".equalsIgnoreCase(mediaStorage);
    }

    private void uploadToAzureBlob(String filename, String contentType, byte[] bytes)
            throws IOException, InterruptedException {
        if (azureBlobSasToken.isBlank() || (!publicBaseUrl.startsWith("https://") && !publicBaseUrl.startsWith("http://"))) {
            log.warn("Rejecting upload for {}: azure-blob storage requires an absolute app.media.public-base-url and app.media.azure-blob-sas-token", filename);
            throw new ResponseStatusException(
                    SERVICE_UNAVAILABLE,
                    "Azure Blob upload is not configured (set APP_MEDIA_PUBLIC_BASE_URL and APP_MEDIA_AZURE_BLOB_SAS_TOKEN)"
            );
        }

        String sasQuery = azureBlobSasToken.startsWith("?") ? azureBlobSasToken.substring(1) : azureBlobSasToken;
        URI blobUri = URI.create(publicBaseUrl + filename + "?" + sasQuery);

        HttpRequest request = HttpRequest.newBuilder(blobUri)
                .timeout(Duration.ofSeconds(15))
                .header("x-ms-blob-type", "BlockBlob")
                .header("Content-Type", contentType)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build();

        HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.error("Azure Blob upload failed for {} with HTTP {}", filename, response.statusCode());
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, "Failed to upload image to blob storage");
        }
    }

    private void validateBasicFileChecks(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "No file selected");
        }
        if (file.getSize() > maxUploadBytes) {
            throw new ResponseStatusException(BAD_REQUEST, "File size exceeds allowed limit");
        }
    }

    private String normalizeContentType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "Content type is required");
        }
        String normalized = rawType.toLowerCase(Locale.ROOT);
        if ("image/jpg".equals(normalized)) {
            return "image/jpeg";
        }
        return normalized;
    }

    private void validateImage(String contentType, byte[] bytes) {
        if (!ALLOWED_EXTENSIONS.containsKey(contentType)) {
            throw new ResponseStatusException(BAD_REQUEST, "Unsupported content type");
        }
        if (!matchesSignature(contentType, bytes)) {
            throw new ResponseStatusException(BAD_REQUEST, "File content does not match type");
        }
    }

    private boolean matchesSignature(String contentType, byte[] bytes) {
        return switch (contentType) {
            case "image/png" -> isPng(bytes);
            case "image/jpeg" -> isJpeg(bytes);
            case "image/webp" -> isWebp(bytes);
            default -> false;
        };
    }

    private boolean isPng(byte[] bytes) {
        return bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A;
    }

    private boolean isJpeg(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF;
    }

    private boolean isWebp(byte[] bytes) {
        return bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
    }
}
