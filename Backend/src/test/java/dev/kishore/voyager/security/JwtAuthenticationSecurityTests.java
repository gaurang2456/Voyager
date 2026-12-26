package dev.kishore.voyager.security;

import dev.kishore.voyager.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class JwtAuthenticationSecurityTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void unauthenticatedRequestsToProtectedEndpointsReturn401AndCreateNoFallbackUser() throws Exception {
        mockMvc.perform(get("/api/trips"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"destination\":\"Paris\"}"))
                .andExpect(status().isUnauthorized());

        assertThat(userRepository.findByEmail("explorer@voyager.app")).isEmpty();
    }

    @Test
    void mockBearerTokenReturns401AndCreatesNoFallbackUser() throws Exception {
        mockMvc.perform(get("/api/trips")
                        .header("Authorization", "Bearer mock-jwt-token-123"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/trips")
                        .header("Authorization", "Bearer mock-anything"))
                .andExpect(status().isUnauthorized());

        assertThat(userRepository.findByEmail("explorer@voyager.app")).isEmpty();
    }

    @Test
    void invalidMalformedAndUnknownUserJwtReturns401AndCreatesNoFallbackUser() throws Exception {
        mockMvc.perform(get("/api/trips")
                        .header("Authorization", "Bearer not.a.valid.jwt"))
                .andExpect(status().isUnauthorized());

        String unknownUserJwt = Jwts.builder()
                .subject("nonexistent@voyager.app")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/trips")
                        .header("Authorization", "Bearer " + unknownUserJwt))
                .andExpect(status().isUnauthorized());

        assertThat(userRepository.findByEmail("explorer@voyager.app")).isEmpty();
    }

    @Test
    void expiredJwtReturns401() throws Exception {
        String expiredJwt = Jwts.builder()
                .subject("validuser@voyager.app")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/trips")
                        .header("Authorization", "Bearer " + expiredJwt))
                .andExpect(status().isUnauthorized());

        assertThat(userRepository.findByEmail("explorer@voyager.app")).isEmpty();
    }

    @Test
    void publicEndpointsRemainAccessibleAndValidJwtAuthenticatesSuccessfully() throws Exception {
        String email = "valid-" + System.nanoTime() + "@voyager.app";

        mockMvc.perform(options("/api/trips")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Valid User\",\"email\":\"" + email + "\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String jwt = loginResult.getResponse().getContentAsString().trim();
        assertThat(jwt).isNotBlank();

        mockMvc.perform(get("/api/trips")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk());

        assertThat(userRepository.findByEmail("explorer@voyager.app")).isEmpty();
    }
}
