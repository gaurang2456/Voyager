package dev.kishore.voyager.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.kishore.voyager.dto.response.DestinationDetailDto;
import dev.kishore.voyager.service.places.GooglePlacesService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DestinationExplorationServiceTests {

    @Mock
    private GooglePlacesService googlePlacesService;

    @InjectMocks
    private DestinationExplorationService destinationExplorationService;

    @Test
    void shouldNotReturnGenericMetadataForUnsupportedDestination() {

        // Arrange: Mock Google Places API response
        when(googlePlacesService.getRealPlacesForDestination("Tokyo"))
                .thenReturn(Collections.emptyList());

        // Act: Request exploration details for an unsupported destination
        DestinationDetailDto result =
                destinationExplorationService.getDestinationExploration("Tokyo");

        // Assert: Generic metadata should not be returned
        assertEquals("Tokyo", result.getName());
        assertNull(result.getCountry());
        assertNull(result.getRegion());
        assertNull(result.getTagline());
        assertNull(result.getDescription());
        assertNull(result.getHeroImage());
        assertNull(result.getBestTimeToVisit());
        assertNull(result.getCurrency());
        assertNull(result.getAvgDailyCost());
        assertNull(result.getRating());

        assertNotNull(result.getPopularStyles());
        assertTrue(result.getPopularStyles().isEmpty());
    }
    @Test
    void shouldReturnCorrectMetadataForSupportedDestination() {
        when(googlePlacesService.getRealPlacesForDestination("Paris"))
                .thenReturn(Collections.emptyList());

        // Act
        DestinationDetailDto result =
                destinationExplorationService.getDestinationExploration("Paris");

        // Assert
        assertEquals("Paris", result.getName());
        assertEquals("France", result.getCountry());
        assertEquals("ÃŽle-de-France", result.getRegion());
        assertNotNull(result.getTagline());
        assertNotNull(result.getDescription());
        assertNotNull(result.getHeroImage());
        assertEquals("April - October", result.getBestTimeToVisit());
        assertEquals("EUR (â‚¬)", result.getCurrency());
        assertEquals(0, result.getAvgDailyCost().compareTo(
                java.math.BigDecimal.valueOf(320)));
        assertEquals(4.9, result.getRating());
        assertEquals(3, result.getPopularStyles().size());
    }


    @Test
    void shouldReturnCorrectMetadataForKyoto() {
        // Arrange
        when(googlePlacesService.getRealPlacesForDestination("Kyoto"))
                .thenReturn(Collections.emptyList());
        // Act
        DestinationDetailDto result =
                destinationExplorationService.getDestinationExploration("Kyoto");

        // Assert
        assertEquals("Kyoto", result.getName());
        assertEquals("Japan", result.getCountry());
        assertEquals("Kansai", result.getRegion());
        assertEquals("JPY (Â¥)", result.getCurrency());
        assertEquals("March - May & Oct - Nov", result.getBestTimeToVisit());
        assertEquals(0, result.getAvgDailyCost().compareTo(
                java.math.BigDecimal.valueOf(250)));
        assertEquals(4.9, result.getRating());
        assertEquals(3, result.getPopularStyles().size());
    }


    @ParameterizedTest
    @CsvSource({
            "Amalfi Coast, Italy, Campania, EUR (â‚¬), 380",
            "Zurich, Switzerland, Alpine Canton, CHF (Fr), 410"
    })
    void shouldReturnCorrectMetadataForOtherSupportedDestinations(
            String destination,
            String expectedCountry,
            String expectedRegion,
            String expectedCurrency,
            int expectedDailyCost) {

        // Arrange
        when(googlePlacesService.getRealPlacesForDestination(destination))
                .thenReturn(Collections.emptyList());

        // Act
        DestinationDetailDto result =
                destinationExplorationService.getDestinationExploration(destination);

        // Assert
        assertEquals(destination, result.getName());
        assertEquals(expectedCountry, result.getCountry());
        assertEquals(expectedRegion, result.getRegion());
        assertEquals(expectedCurrency, result.getCurrency());
        assertEquals(0, result.getAvgDailyCost().compareTo(
                java.math.BigDecimal.valueOf(expectedDailyCost)));
        assertEquals(4.9, result.getRating());
        assertEquals(3, result.getPopularStyles().size());
    }


    @Test
    void shouldReturnDestinationMetadataWhenGooglePlacesApiFails() {
        // Arrange
        when(googlePlacesService.getRealPlacesForDestination("Paris"))
                .thenThrow(new RuntimeException("Google Places API unavailable"));
        // Act
        DestinationDetailDto result =
                destinationExplorationService.getDestinationExploration("Paris");
        // Assert
        assertNotNull(result);
        assertEquals("Paris", result.getName());
        assertEquals("France", result.getCountry());
        assertEquals("EUR (â‚¬)", result.getCurrency());
        assertEquals(4.9, result.getRating());
        assertNotNull(result.getPlaces());
        assertTrue(result.getPlaces().isEmpty());
    }

}
