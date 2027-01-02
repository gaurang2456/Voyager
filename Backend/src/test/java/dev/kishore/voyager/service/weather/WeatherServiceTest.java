package dev.kishore.voyager.service.weather;

import dev.kishore.voyager.dto.weather.WeatherForecastDto;
import dev.kishore.voyager.entity.Trip;
import dev.kishore.voyager.service.ai.PromptBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class WeatherServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2027-01-02T00:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.now(FIXED_CLOCK);

    private WeatherService createService(String apiKey, MockRestServiceServer[] serverOut) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        serverOut[0] = server;
        return new WeatherService(builder.build(), apiKey, FIXED_CLOCK);
    }

    @Test
    void returnsExplicitFallbackWhenApiKeyIsMissing() {
        MockRestServiceServer[] serverHolder = new MockRestServiceServer[1];
        WeatherService service = createService("", serverHolder);

        List<WeatherForecastDto> result = service.getWeatherForecast("Kyoto", TODAY, TODAY.plusDays(1));

        assertEquals(2, result.size());
        for (WeatherForecastDto day : result) {
            assertTrue(day.isFallback());
            assertEquals("fallback", day.getSource());
            assertEquals("missing_api_key", day.getFallbackReason());
            assertEquals("Unavailable", day.getCondition());
            assertNull(day.getMinTemperature());
            assertNull(day.getMaxTemperature());
            assertNull(day.getChanceOfRain());
            assertNull(day.getHumidity());
            assertNull(day.getWindSpeed());
        }
        serverHolder[0].verify();
    }

    @Test
    void returnsExplicitFallbackWhenProviderFails() {
        MockRestServiceServer[] serverHolder = new MockRestServiceServer[1];
        WeatherService service = createService("test-key", serverHolder);
        serverHolder[0].expect(requestTo(containsString("api.weatherapi.com/v1/forecast.json")))
                .andRespond(withServerError());

        List<WeatherForecastDto> result = service.getWeatherForecast("Kyoto", TODAY, TODAY);

        assertEquals(1, result.size());
        WeatherForecastDto day = result.get(0);
        assertTrue(day.isFallback());
        assertEquals("fallback", day.getSource());
        assertEquals("provider_error", day.getFallbackReason());
        assertEquals("Unavailable", day.getCondition());
        assertNull(day.getMinTemperature());
        assertNull(day.getMaxTemperature());
        assertNull(day.getChanceOfRain());
        serverHolder[0].verify();
    }

    @Test
    void returnsOutOfRangeFallbackWithoutCallingProviderForDatesBeyondWindow() {
        MockRestServiceServer[] serverHolder = new MockRestServiceServer[1];
        WeatherService service = createService("test-key", serverHolder);
        LocalDate futureStart = TODAY.plusDays(15);
        LocalDate futureEnd = TODAY.plusDays(16);

        List<WeatherForecastDto> result = service.getWeatherForecast("Kyoto", futureStart, futureEnd);

        assertEquals(2, result.size());
        for (WeatherForecastDto day : result) {
            assertTrue(day.isFallback());
            assertEquals("fallback", day.getSource());
            assertEquals("out_of_range", day.getFallbackReason());
            assertEquals("Unavailable", day.getCondition());
            assertNull(day.getMinTemperature());
            assertNull(day.getMaxTemperature());
        }
        serverHolder[0].verify();
    }

    @Test
    void returnsEmptyResponseFallbackWhenProviderReturnsNoMatchingDays() {
        MockRestServiceServer[] serverHolder = new MockRestServiceServer[1];
        WeatherService service = createService("test-key", serverHolder);
        serverHolder[0].expect(requestTo(containsString("api.weatherapi.com/v1/forecast.json")))
                .andRespond(withSuccess("{\"forecast\":{\"forecastday\":[]}}", MediaType.APPLICATION_JSON));

        List<WeatherForecastDto> result = service.getWeatherForecast("Kyoto", TODAY, TODAY);

        assertEquals(1, result.size());
        WeatherForecastDto day = result.get(0);
        assertTrue(day.isFallback());
        assertEquals("fallback", day.getSource());
        assertEquals("empty_provider_response", day.getFallbackReason());
        assertNull(day.getMinTemperature());
        serverHolder[0].verify();
    }

    @Test
    void returnsLiveWeatherApiForecastWithNonFallbackMetadata() {
        MockRestServiceServer[] serverHolder = new MockRestServiceServer[1];
        WeatherService service = createService("test-key", serverHolder);
        String body = """
                {
                  "forecast": {
                    "forecastday": [
                      {
                        "date": "%s",
                        "day": {
                          "mintemp_c": 11.5,
                          "maxtemp_c": 19.2,
                          "daily_chance_of_rain": 25,
                          "avghumidity": 60,
                          "maxwind_kph": 14.0,
                          "condition": { "text": "Partly cloudy" }
                        }
                      }
                    ]
                  }
                }
                """.formatted(TODAY);
        serverHolder[0].expect(requestTo(containsString("api.weatherapi.com/v1/forecast.json")))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        List<WeatherForecastDto> result = service.getWeatherForecast("Kyoto", TODAY, TODAY);

        assertEquals(1, result.size());
        WeatherForecastDto day = result.get(0);
        assertFalse(day.isFallback());
        assertEquals("weatherapi", day.getSource());
        assertNull(day.getFallbackReason());
        assertEquals(11.5, day.getMinTemperature());
        assertEquals(19.2, day.getMaxTemperature());
        assertEquals(25, day.getChanceOfRain());
        assertEquals(60, day.getHumidity());
        assertEquals(14.0, day.getWindSpeed());
        assertEquals("Partly cloudy", day.getCondition());
        serverHolder[0].verify();
    }

    @Test
    void promptBuilderMarksUnavailableFallbackWeatherHonestly() {
        Trip trip = new Trip();
        trip.setDestination("Kyoto");
        trip.setStartDate(TODAY.plusDays(15));
        trip.setEndDate(TODAY.plusDays(16));

        WeatherForecastDto fallback = WeatherForecastDto.builder()
                .date(TODAY.plusDays(15))
                .condition("Unavailable")
                .source("fallback")
                .isFallback(true)
                .fallbackReason("out_of_range")
                .build();

        String prompt = new PromptBuilder().buildPrompt(trip, List.of(), List.of(fallback), null);

        assertTrue(prompt.contains("Weather Summary: Forecast unavailable."));
        assertFalse(prompt.contains("Rain Chance: null%"));
    }

    @Test
    void marksEmptyProviderEntryAsUnavailableWhilePreservingValidEntries() {
        MockRestServiceServer[] serverHolder = new MockRestServiceServer[1];
        WeatherService service = createService("test-key", serverHolder);
        String body = """
                {
                  "forecast": {
                    "forecastday": [
                      {
                        "date": "%s",
                        "day": {}
                      },
                      {
                        "date": "%s",
                        "day": {
                          "mintemp_c": 12.0,
                          "maxtemp_c": 20.0,
                          "daily_chance_of_rain": 15,
                          "condition": { "text": "Clear" }
                        }
                      }
                    ]
                  }
                }
                """.formatted(TODAY, TODAY.plusDays(1));
        serverHolder[0].expect(requestTo(containsString("api.weatherapi.com/v1/forecast.json")))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        List<WeatherForecastDto> result = service.getWeatherForecast("Kyoto", TODAY, TODAY.plusDays(1));

        assertEquals(2, result.size());
        WeatherForecastDto missing = result.get(0);
        assertTrue(missing.isFallback());
        assertEquals("fallback", missing.getSource());
        assertEquals("empty_provider_response", missing.getFallbackReason());
        assertEquals("Unavailable", missing.getCondition());

        WeatherForecastDto valid = result.get(1);
        assertFalse(valid.isFallback());
        assertEquals("weatherapi", valid.getSource());
        assertEquals("Clear", valid.getCondition());
        serverHolder[0].verify();
    }

    @Test
    void allowsOneDayTimezoneToleranceBeforeEarlyRejection() {
        MockRestServiceServer[] serverHolder = new MockRestServiceServer[1];
        WeatherService service = createService("test-key", serverHolder);
        LocalDate yesterday = TODAY.minusDays(1);
        serverHolder[0].expect(requestTo(containsString("api.weatherapi.com/v1/forecast.json")))
                .andRespond(withSuccess("{\"forecast\":{\"forecastday\":[]}}", MediaType.APPLICATION_JSON));

        List<WeatherForecastDto> result = service.getWeatherForecast("Honolulu", yesterday, yesterday);

        assertEquals(1, result.size());
        assertTrue(result.get(0).isFallback());
        assertEquals("out_of_range", result.get(0).getFallbackReason());
        serverHolder[0].verify();
    }
}
