package dev.kishore.voyager.service;

import dev.kishore.voyager.dto.request.TripPhotoRequest;
import dev.kishore.voyager.dto.response.TripPhotoResponse;
import dev.kishore.voyager.entity.Trip;
import dev.kishore.voyager.entity.TripPhoto;
import dev.kishore.voyager.entity.User;
import dev.kishore.voyager.repository.TripPhotoRepository;
import dev.kishore.voyager.repository.TripRepository;
import dev.kishore.voyager.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TripPhotoService {

    public static final long MAX_PHOTO_SIZE_BYTES = 5L * 1024 * 1024;

    private final TripPhotoRepository tripPhotoRepository;
    private final TripRepository tripRepository;
    private final UserRepository userRepository;

    @Value("${app.photo-storage.dir:./data/trip-photos}")
    private String photoStorageDir;

    public record StoredPhotoFile(Resource resource, MediaType mediaType) {}

    private record DetectedImageFormat(String extension, MediaType mediaType) {}

    @Transactional(readOnly = true)
    public List<TripPhotoResponse> getPhotosForTrip(Long tripId, String userEmail) {
        // Verify trip ownership
        Trip trip = tripRepository.findByIdAndUserEmail(tripId, userEmail)
                .orElseThrow(() -> new RuntimeException("Trip not found or unauthorized access"));

        return tripPhotoRepository.findByTripIdAndUserEmailOrderByUploadedAtDesc(tripId, userEmail)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional
    public TripPhotoResponse addPhotoToTrip(Long tripId, TripPhotoRequest request, String userEmail) {
        String validatedUrl = validateAndNormalizePhotoUrl(request != null ? request.getUrl() : null);

        Trip trip = tripRepository.findByIdAndUserEmail(tripId, userEmail)
                .orElseThrow(() -> new RuntimeException("Trip not found or unauthorized access"));

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        String title = request.getTitle() != null && !request.getTitle().isBlank()
                ? request.getTitle().trim()
                : trip.getDestination() + " Photo";

        String location = request.getLocationName() != null && !request.getLocationName().isBlank()
                ? request.getLocationName().trim()
                : trip.getDestination();

        TripPhoto photo = TripPhoto.builder()
                .url(validatedUrl)
                .title(title)
                .locationName(location)
                .uploadedAt(LocalDateTime.now())
                .trip(trip)
                .user(user)
                .build();

        TripPhoto savedPhoto = tripPhotoRepository.save(photo);
        return mapToResponse(savedPhoto);
    }

    @Transactional
    public TripPhotoResponse uploadPhotoFile(
            Long tripId,
            MultipartFile file,
            String rawTitle,
            String rawLocationName,
            String userEmail
    ) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Invalid photo file: file is required");
        }
        if (file.getSize() > MAX_PHOTO_SIZE_BYTES) {
            throw new IllegalArgumentException("Invalid photo file: maximum file size is 5MB");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid photo file: unable to read uploaded file");
        }
        if (bytes.length == 0 || bytes.length > MAX_PHOTO_SIZE_BYTES) {
            throw new IllegalArgumentException("Invalid photo file: size must be between 1 byte and 5MB");
        }

        DetectedImageFormat format = detectAndValidateImageContent(bytes);

        Trip trip = tripRepository.findByIdAndUserEmail(tripId, userEmail)
                .orElseThrow(() -> new RuntimeException("Trip not found"));

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        String title = rawTitle != null && !rawTitle.isBlank()
                ? rawTitle.trim()
                : trip.getDestination() + " Photo";

        String location = rawLocationName != null && !rawLocationName.isBlank()
                ? rawLocationName.trim()
                : trip.getDestination();

        String storageKey = UUID.randomUUID() + format.extension();
        Path storageRoot = getNormalizedStorageRoot();
        Path targetFile = resolveSafeStoragePath(storageRoot, storageKey);

        try {
            Files.createDirectories(storageRoot);
            Files.write(targetFile, bytes);
        } catch (IOException ex) {
            throw new RuntimeException("Failed to store uploaded photo");
        }

        try {
            TripPhoto photo = TripPhoto.builder()
                    .url("")
                    .storageKey(storageKey)
                    .contentType(format.mediaType().toString())
                    .title(title)
                    .locationName(location)
                    .uploadedAt(LocalDateTime.now())
                    .trip(trip)
                    .user(user)
                    .build();

            TripPhoto savedPhoto = tripPhotoRepository.save(photo);
            savedPhoto.setUrl("/api/trips/" + trip.getId() + "/photos/" + savedPhoto.getId() + "/file");
            savedPhoto = tripPhotoRepository.save(savedPhoto);
            return mapToResponse(savedPhoto);
        } catch (RuntimeException ex) {
            deleteStoredFileQuietly(storageKey);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public StoredPhotoFile getPhotoFile(Long tripId, Long photoId, String userEmail) {
        TripPhoto photo = tripPhotoRepository.findByIdAndTripIdAndUserEmail(photoId, tripId, userEmail)
                .orElseThrow(() -> new RuntimeException("Photo not found"));

        if (photo.getStorageKey() == null || photo.getStorageKey().isBlank()) {
            throw new RuntimeException("Photo file not found");
        }

        Path storageRoot = getNormalizedStorageRoot();
        Path filePath = resolveSafeStoragePath(storageRoot, photo.getStorageKey());
        if (!Files.isRegularFile(filePath)) {
            throw new RuntimeException("Photo file not found");
        }

        try {
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new RuntimeException("Photo file not found");
            }
            MediaType mediaType = parseStoredMediaType(photo.getContentType());
            return new StoredPhotoFile(resource, mediaType);
        } catch (MalformedURLException ex) {
            throw new RuntimeException("Photo file not found");
        }
    }

    private DetectedImageFormat detectAndValidateImageContent(byte[] bytes) {
        // Check magic bytes of supported formats (PNG, JPEG, WEBP, GIF) rather than trusting filename or Content-Type
        if (bytes.length >= 8
                && bytes[0] == (byte) 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            verifyDecodableRasterImage(bytes);
            return new DetectedImageFormat(".png", MediaType.IMAGE_PNG);
        }

        if (bytes.length >= 3
                && bytes[0] == (byte) 0xFF
                && bytes[1] == (byte) 0xD8
                && bytes[2] == (byte) 0xFF) {
            verifyDecodableRasterImage(bytes);
            return new DetectedImageFormat(".jpg", MediaType.IMAGE_JPEG);
        }

        if (bytes.length >= 6) {
            String gifHeader = new String(bytes, 0, 6, StandardCharsets.US_ASCII);
            if ("GIF87a".equals(gifHeader) || "GIF89a".equals(gifHeader)) {
                verifyDecodableRasterImage(bytes);
                return new DetectedImageFormat(".gif", MediaType.IMAGE_GIF);
            }
        }

        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new DetectedImageFormat(".webp", MediaType.parseMediaType("image/webp"));
        }

        throw new IllegalArgumentException("Invalid photo file: only PNG, JPEG, WEBP, and GIF images are allowed");
    }

    private void verifyDecodableRasterImage(byte[] bytes) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                throw new IllegalArgumentException("Invalid photo file: corrupted or unsupported image content");
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid photo file: corrupted or unsupported image content");
        }
    }

    private Path getNormalizedStorageRoot() {
        return Paths.get(photoStorageDir).toAbsolutePath().normalize();
    }

    private Path resolveSafeStoragePath(Path storageRoot, String storageKey) {
        Path resolved = storageRoot.resolve(storageKey).normalize();
        if (!resolved.startsWith(storageRoot) || resolved.equals(storageRoot)) {
            throw new IllegalArgumentException("Invalid photo storage path");
        }
        return resolved;
    }

    private MediaType parseStoredMediaType(String storedContentType) {
        if ("image/png".equals(storedContentType)) return MediaType.IMAGE_PNG;
        if ("image/jpeg".equals(storedContentType)) return MediaType.IMAGE_JPEG;
        if ("image/gif".equals(storedContentType)) return MediaType.IMAGE_GIF;
        if ("image/webp".equals(storedContentType)) return MediaType.parseMediaType("image/webp");
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    private void deleteStoredFileQuietly(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path storageRoot = getNormalizedStorageRoot();
            Path targetFile = resolveSafeStoragePath(storageRoot, storageKey);
            Files.deleteIfExists(targetFile);
        } catch (Exception ex) {
            log.warn("Failed to delete stored photo file '{}': {}", storageKey, ex.getMessage());
        }
    }

    private String validateAndNormalizePhotoUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalArgumentException("Invalid photo URL: URL is required");
        }
        String trimmed = rawUrl.trim();
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid photo URL: malformed URL");
        }

        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("Invalid photo URL: only HTTP and HTTPS URLs are allowed");
        }

        if (!uri.isAbsolute() || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("Invalid photo URL: URL must include a valid host");
        }

        return trimmed;
    }

    @Transactional
    public void deletePhoto(Long tripId, Long photoId, String userEmail) {
        TripPhoto photo = tripPhotoRepository.findByIdAndTripIdAndUserEmail(photoId, tripId, userEmail)
                .orElseThrow(() -> new RuntimeException("Photo not found or unauthorized access"));

        String storageKey = photo.getStorageKey();
        tripPhotoRepository.delete(photo);
        deleteStoredFileQuietly(storageKey);
    }

    @Transactional
    public void deletePhotosForTrip(Long tripId, String userEmail) {
        List<TripPhoto> photos = tripPhotoRepository.findByTripIdAndUserEmailOrderByUploadedAtDesc(tripId, userEmail);
        List<String> keys = photos.stream()
                .map(TripPhoto::getStorageKey)
                .filter(k -> k != null && !k.isBlank())
                .toList();
        tripPhotoRepository.deleteByTripIdAndUserEmail(tripId, userEmail);
        keys.forEach(this::deleteStoredFileQuietly);
    }

    private TripPhotoResponse mapToResponse(TripPhoto photo) {
        return TripPhotoResponse.builder()
                .id(photo.getId())
                .tripId(photo.getTrip().getId())
                .url(photo.getUrl())
                .title(photo.getTitle())
                .locationName(photo.getLocationName())
                .uploadedAt(photo.getUploadedAt())
                .build();
    }
}
