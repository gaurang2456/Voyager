package dev.kishore.voyager.controller;

import dev.kishore.voyager.entity.Trip;
import dev.kishore.voyager.entity.User;
import dev.kishore.voyager.repository.TripRepository;
import dev.kishore.voyager.repository.UserRepository;
import dev.kishore.voyager.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class WeatherControllerAuthorizationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;
    private User owner;
    private User otherUser;
    private Trip ownerTrip;
    private String ownerJwt;
    private String otherUserJwt;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        String suffix = String.valueOf(System.nanoTime());

        owner = new User();
        owner.setName("Trip Owner");
        owner.setEmail("owner-" + suffix + "@voyager.app");
        owner.setPassword(passwordEncoder.encode("StrongPass123!"));
        owner = userRepository.save(owner);

        otherUser = new User();
        otherUser.setName("Other User");
        otherUser.setEmail("other-" + suffix + "@voyager.app");
        otherUser.setPassword(passwordEncoder.encode("StrongPass123!"));
        otherUser = userRepository.save(otherUser);

        ownerTrip = Trip.builder()
                .destination("Mumbai")
                .title("Mumbai Trip")
                .startDate(LocalDate.now().plusDays(30))
                .endDate(LocalDate.now().plusDays(32))
                .budget(BigDecimal.valueOf(2500))
                .currency("USD")
                .user(owner)
                .build();
        ownerTrip = tripRepository.save(ownerTrip);

        ownerJwt = jwtService.generateToken(owner);
        otherUserJwt = jwtService.generateToken(otherUser);
    }

    @Test
    void ownerCanRetrieveWeatherForOwnedTrip() throws Exception {
        mockMvc.perform(get("/api/trips/{tripId}/weather", ownerTrip.getId())
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void anotherAuthenticatedUserReceives404ForUnownedTrip() throws Exception {
        mockMvc.perform(get("/api/trips/{tripId}/weather", ownerTrip.getId())
                        .header("Authorization", "Bearer " + otherUserJwt))
                .andExpect(status().isNotFound());
    }

    @Test
    void nonexistentTripReceives404() throws Exception {
        mockMvc.perform(get("/api/trips/{tripId}/weather", 999999L)
                        .header("Authorization", "Bearer " + ownerJwt))
                .andExpect(status().isNotFound());
    }
}
