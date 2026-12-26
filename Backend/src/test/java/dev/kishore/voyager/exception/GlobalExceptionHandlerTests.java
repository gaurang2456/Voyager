package dev.kishore.voyager.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTests {

    private MockMvc mockMvc;

    @RestController
    static class TestErrorController {

        @GetMapping("/test/internal-error")
        String internalError() {
            throw new RuntimeException(
                    "Internal SQL failure on table users",
                    new SQLException("ORA-00942 secret_internal_cause")
            );
        }

        @GetMapping("/test/not-found-with-cause")
        String notFoundWithCause() {
            throw new RuntimeException(
                    "Trip not found on internal-host-01",
                    new RuntimeException("jdbc:postgresql://internal:5432/prod")
            );
        }

        @GetMapping("/test/places-error")
        String placesError() {
            throw new PlacesServiceException("Upstream key xyz-secret rejected");
        }

        @PostMapping("/test/validate")
        String validate(@Valid @RequestBody ValidationPayload payload) {
            return payload.name();
        }
    }

    record ValidationPayload(@NotBlank(message = "Name must not be blank") String name) {}

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestErrorController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void internalErrorsDoNotExposeExceptionMessageOrCause() throws Exception {
        mockMvc.perform(get("/test/internal-error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(jsonPath("$.message", not(containsString("Cause"))))
                .andExpect(jsonPath("$.message", not(containsString("secret_internal_cause"))))
                .andExpect(jsonPath("$.message", not(containsString("Internal SQL failure"))));
    }

    @Test
    void notFoundErrorReturnsGenericMessageWithoutInternalCause() throws Exception {
        mockMvc.perform(get("/test/not-found-with-cause"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Requested resource was not found"))
                .andExpect(jsonPath("$.message", not(containsString("internal-host-01"))))
                .andExpect(jsonPath("$.message", not(containsString("jdbc:"))));
    }

    @Test
    void placesServiceExceptionReturnsGenericMessage() throws Exception {
        mockMvc.perform(get("/test/places-error"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Unable to retrieve places for this destination."))
                .andExpect(jsonPath("$.message", not(containsString("xyz-secret"))));
    }

    @Test
    void validationErrorsPreserveHelpfulFieldMessages() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("name: Name must not be blank"));
    }
}
