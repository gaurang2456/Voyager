package dev.kishore.voyager.controller;

import dev.kishore.voyager.dto.request.TripPhotoRequest;
import dev.kishore.voyager.dto.response.TripPhotoResponse;
import dev.kishore.voyager.service.TripPhotoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/trips/{tripId}/photos")
@RequiredArgsConstructor
public class TripPhotoController {

    private final TripPhotoService tripPhotoService;

    @GetMapping
    public ResponseEntity<List<TripPhotoResponse>> getPhotos(
            @PathVariable Long tripId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<TripPhotoResponse> photos = tripPhotoService.getPhotosForTrip(tripId, userDetails.getUsername());
        return ResponseEntity.ok(photos);
    }

    @PostMapping
    public ResponseEntity<TripPhotoResponse> addPhoto(
            @PathVariable Long tripId,
            @Valid @RequestBody TripPhotoRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        TripPhotoResponse photo = tripPhotoService.addPhotoToTrip(tripId, request, userDetails.getUsername());
        return ResponseEntity.ok(photo);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TripPhotoResponse> uploadPhoto(
            @PathVariable Long tripId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "locationName", required = false) String locationName,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        TripPhotoResponse photo = tripPhotoService.uploadPhotoFile(
                tripId,
                file,
                title,
                locationName,
                userDetails.getUsername()
        );
        return ResponseEntity.ok(photo);
    }

    @GetMapping("/{photoId}/file")
    public ResponseEntity<Resource> getPhotoFile(
            @PathVariable Long tripId,
            @PathVariable Long photoId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        TripPhotoService.StoredPhotoFile storedFile =
                tripPhotoService.getPhotoFile(tripId, photoId, userDetails.getUsername());

        return ResponseEntity.ok()
                .contentType(storedFile.mediaType())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .body(storedFile.resource());
    }

    @DeleteMapping("/{photoId}")
    public ResponseEntity<Void> deletePhoto(
            @PathVariable Long tripId,
            @PathVariable Long photoId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        tripPhotoService.deletePhoto(tripId, photoId, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }
}
