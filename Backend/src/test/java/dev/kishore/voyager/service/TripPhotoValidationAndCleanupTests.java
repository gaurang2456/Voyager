package dev.kishore.voyager.service;

import dev.kishore.voyager.entity.Trip;
import dev.kishore.voyager.entity.TripPhoto;
import dev.kishore.voyager.entity.User;
import dev.kishore.voyager.repository.TripPhotoRepository;
import dev.kishore.voyager.repository.TripRepository;
import dev.kishore.voyager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class TripPhotoValidationAndCleanupTests {

    @TempDir
    static Path tempPhotoDir;

    @DynamicPropertySource
    static void overridePhotoStorageDir(DynamicPropertyRegistry registry) {
        registry.add("app.photo-storage.dir", () -> tempPhotoDir.toAbsolutePath().toString());
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private TripPhotoRepository tripPhotoRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;
    private User owner;
    private User otherUser;
    private Trip ownerTrip;
    private Trip otherTrip;
    private String ownerJwt;
    private String otherJwt;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        String suffix = String.valueOf(System.nanoTime());

        owner = new User();
        owner.setName("Owner");
        owner.setEmail("photo-owner-" + suffix + "@voyager.app");
        owner.setPassword(passwordEncoder.encode("StrongPass123!"));
        owner = userRepository.save(owner);

        otherUser = new User();
        otherUser.setName("Other");
        otherUser.setEmail("photo-other-" + suffix + "@voyager.app");
        otherUser.setPassword(passwordEncoder.encode("StrongPass123!"));
        otherUser = userRepository.save(otherUser);

        ownerTrip = tripRepository.save(Trip.builder()
                .destination("Kyoto")
                .title("Kyoto Autumn")
                .startDate(LocalDate.now().plusDays(10))
                .endDate(LocalDate.now().plusDays(12))
                .budget(BigDecimal.valueOf(1500))
                .currency("USD")
                .user(owner)
                .build());

        otherTrip = tripRepository.save(Trip.builder()
                .destination("Paris")
                .title("Paris Spring")
                .startDate(LocalDate.now().plusDays(15))
                .endDate(LocalDate.now().plusDays(18))
                .budget(BigDecimal.valueOf(2000))
                .currency("USD")
                .user(otherUser)
                .build());

        ownerJwt = jwtService.generateToken(owner);
        otherJwt = jwtService.generateToken(otherUser);
    }

    @Test
    void validHttpAndHttpsPhotoUrlsAreAccepted() throws Exception {
        mockMvc.perform(post("/api/trips/{tripId}/photos", ownerTrip.getId())
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"  https://images.example.com/kyoto.jpg  \",\"title\":\"Temple\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://images.example.com/kyoto.jpg"));

        mockMvc.perform(post("/api/trips/{tripId}/photos", ownerTrip.getId())
                        .header("Authorization", "Bearer " + ownerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"http://cdn.example.com/garden.png\",\"title\":\"Garden\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("http://cdn.example.com/garden.png"));
    }

    @Test
    void malformedAndUnsupportedSchemePhotoUrlsReturn400() throws Exception {
        String[] invalidUrls = {
                "javascript:alert(1)",
                "data:image/png;base64,iVBORw0KGgo=",
                "ftp://example.com/photo.jpg",
                "file:///etc/passwd",
                "http:///missing-host",
                "not a valid url",
                "   "
        };

        for (String badUrl : invalidUrls) {
            mockMvc.perform(post("/api/trips/{tripId}/photos", ownerTrip.getId())
                            .header("Authorization", "Bearer " + ownerJwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"url\":\"" + badUrl + "\",\"title\":\"Bad\"}"))
                    .andExpect(status().isBadRequest());
        }

        assertThat(tripPhotoRepository.countByTripIdAndUserEmail(ownerTrip.getId(), owner.getEmail())).isZero();
    }

    @Test
    void deletingOwnedTripDeletesItsPhotosWithoutAffectingOtherTripsOrUsers() throws Exception {
        Trip secondOwnerTrip = tripRepository.save(Trip.builder()
                .destination("Osaka")
                .title("Osaka Food")
                .startDate(LocalDate.now().plusDays(20))
                .endDate(LocalDate.now().plusDays(22))
                .budget(BigDecimal.valueOf(1200))
                .currency("USD")
                .user(owner)
                .build());

        tripPhotoRepository.save(TripPhoto.builder()
                .url("https://images.example.com/kyoto-1.jpg")
                .title("Kyoto 1")
                .locationName("Kyoto")
                .trip(ownerTrip)
                .user(owner)
                .build());
        tripPhotoRepository.save(TripPhoto.builder()
                .url("https://images.example.com/kyoto-2.jpg")
                .title("Kyoto 2")
                .locationName("Kyoto")
                .trip(ownerTrip)
                .user(owner)
                .build());
        tripPhotoRepository.save(TripPhoto.builder()
                .url("https://images.example.com/osaka-1.jpg")
                .title("Osaka 1")
                .locationName("Osaka")
                .trip(secondOwnerTrip)
                .user(owner)
                .build());
        tripPhotoRepository.save(TripPhoto.builder()
                .url("https://images.example.com/paris-1.jpg")
                .title("Paris 1")
                .locationName("Paris")
                .trip(otherTrip)
                .user(otherUser)
                .build());

        mockMvc.perform(delete("/api/trips/{id}", ownerTrip.getId())
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isNoContent());

        assertThat(tripRepository.findById(ownerTrip.getId())).isEmpty();
        assertThat(tripPhotoRepository.countByTripIdAndUserEmail(ownerTrip.getId(), owner.getEmail())).isZero();
        assertThat(tripPhotoRepository.countByTripIdAndUserEmail(secondOwnerTrip.getId(), owner.getEmail())).isEqualTo(1);
        assertThat(tripPhotoRepository.countByTripIdAndUserEmail(otherTrip.getId(), otherUser.getEmail())).isEqualTo(1);

        // Ensure another user cannot delete owner's remaining trip
        mockMvc.perform(delete("/api/trips/{id}", secondOwnerTrip.getId())
                        .header("Authorization", "Bearer " + otherJwt))
                .andExpect(status().isNotFound());
        assertThat(tripPhotoRepository.countByTripIdAndUserEmail(secondOwnerTrip.getId(), owner.getEmail())).isEqualTo(1);
    }

    @Test
    void multipartUploadStoresValidImageOutsideWebrootAndEnforcesOwnershipOnReadAndDelete() throws Exception {
        byte[] pngBytes = createSamplePngBytes();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../../evil-name.png",
                MediaType.IMAGE_PNG_VALUE,
                pngBytes
        );

        MvcResult uploadResult = mockMvc.perform(multipart("/api/trips/{tripId}/photos/upload", ownerTrip.getId())
                        .file(file)
                        .param("title", "Sunset Shrine")
                        .param("locationName", "Fushimi Inari")
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Sunset Shrine"))
                .andExpect(jsonPath("$.locationName").value("Fushimi Inari"))
                .andReturn();

        Long photoId = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                .readTree(uploadResult.getResponse().getContentAsString())
                .get("id").asLong();

        TripPhoto saved = tripPhotoRepository.findById(photoId).orElseThrow();
        assertThat(saved.getStorageKey()).isNotBlank();
        assertThat(saved.getStorageKey()).doesNotContain("evil-name");
        assertThat(saved.getStorageKey()).endsWith(".png");
        assertThat(saved.getUrl()).isEqualTo("/api/trips/" + ownerTrip.getId() + "/photos/" + photoId + "/file");
        Path storedPath = tempPhotoDir.resolve(saved.getStorageKey());
        assertThat(Files.isRegularFile(storedPath)).isTrue();

        // Owner can download image bytes
        mockMvc.perform(get("/api/trips/{tripId}/photos/{photoId}/file", ownerTrip.getId(), photoId)
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(pngBytes));

        // Unauthenticated caller receives 401
        mockMvc.perform(get("/api/trips/{tripId}/photos/{photoId}/file", ownerTrip.getId(), photoId))
                .andExpect(status().isUnauthorized());

        // Different authenticated user receives 404
        mockMvc.perform(get("/api/trips/{tripId}/photos/{photoId}/file", ownerTrip.getId(), photoId)
                        .header("Authorization", "Bearer " + otherJwt))
                .andExpect(status().isNotFound());

        // Listing photos works for owner
        mockMvc.perform(get("/api/trips/{tripId}/photos", ownerTrip.getId())
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Deleting photo removes both DB row and stored file
        mockMvc.perform(delete("/api/trips/{tripId}/photos/{photoId}", ownerTrip.getId(), photoId)
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isNoContent());

        assertThat(Files.exists(storedPath)).isFalse();
        assertThat(tripPhotoRepository.findById(photoId)).isEmpty();
    }

    @Test
    void multipartUploadRejectsSpoofedOrUnsupportedFileTypes() throws Exception {
        MockMultipartFile spoofedPng = new MockMultipartFile(
                "file",
                "exploit.png",
                MediaType.IMAGE_PNG_VALUE,
                "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/trips/{tripId}/photos/upload", ownerTrip.getId())
                        .file(spoofedPng)
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isBadRequest());

        assertThat(tripPhotoRepository.countByTripIdAndUserEmail(ownerTrip.getId(), owner.getEmail())).isZero();
    }

    @Test
    void multipartUploadRejectsOversizedFiles() throws Exception {
        byte[] oversized = new byte[(5 * 1024 * 1024) + 10];
        // Include valid PNG header prefix to prove size check rejects oversized files regardless of header
        oversized[0] = (byte) 0x89;
        oversized[1] = 0x50;
        oversized[2] = 0x4E;
        oversized[3] = 0x47;
        oversized[4] = 0x0D;
        oversized[5] = 0x0A;
        oversized[6] = 0x1A;
        oversized[7] = 0x0A;

        MockMultipartFile tooLarge = new MockMultipartFile(
                "file",
                "huge.png",
                MediaType.IMAGE_PNG_VALUE,
                oversized
        );

        mockMvc.perform(multipart("/api/trips/{tripId}/photos/upload", ownerTrip.getId())
                        .file(tooLarge)
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anotherUserCannotUploadPhotoToUnownedTrip() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.png",
                MediaType.IMAGE_PNG_VALUE,
                createSamplePngBytes()
        );

        mockMvc.perform(multipart("/api/trips/{tripId}/photos/upload", ownerTrip.getId())
                        .file(file)
                        .header("Authorization", "Bearer " + otherJwt))
                .andExpect(status().isNotFound());

        assertThat(tripPhotoRepository.countByTripIdAndUserEmail(ownerTrip.getId(), owner.getEmail())).isZero();
    }

    private byte[] createSamplePngBytes() throws Exception {
        BufferedImage img = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }
}
