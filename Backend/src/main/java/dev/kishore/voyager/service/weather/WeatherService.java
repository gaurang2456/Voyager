package dev.kishore.voyager.service.weather;

import dev.kishore.voyager.dto.weather.WeatherForecastDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class WeatherService {

    static final int PROVIDER_FORECAST_WINDOW_DAYS = 10;
    static final String SOURCE_WEATHERAPI = "weatherapi";
    static final String SOURCE_FALLBACK = "fallback";
    static final String REASON_MISSING_API_KEY = "missing_api_key";
    static final String REASON_PROVIDER_ERROR = "provider_error";
    static final String REASON_OUT_OF_RANGE = "out_of_range";
    static final String REASON_EMPTY_RESPONSE = "empty_provider_response";

    @Value("${weather.api.key:}")
    private String apiKey;

    private final RestClient restClient;
    private final Clock clock;

    @Autowired
    public WeatherService() {
        this(RestClient.create(), Clock.systemDefaultZone());
    }

    WeatherService(RestClient restClient, String apiKey, Clock clock) {
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.clock = clock;
    }

    WeatherService(RestClient restClient, Clock clock) {
        this(restClient, "", clock);
    }

    public List<WeatherForecastDto> getWeatherForecast(String destination, LocalDate startDate, LocalDate endDate) {
        if (isOutsideEarlyRejectionWindow(startDate, endDate)) {
            log.info("Trip dates {} to {} are outside WeatherAPI's {}-day forecast window for {}. Returning unavailable forecast.",
                    startDate, endDate, PROVIDER_FORECAST_WINDOW_DAYS, destination);
            return buildUnavailableForecast(startDate, endDate, REASON_OUT_OF_RANGE);
        }

        if (apiKey == null || apiKey.isBlank()) {
            log.warn("WeatherAPI key is not configured for {}. Returning unavailable forecast.", destination);
            return buildUnavailableForecast(startDate, endDate, REASON_MISSING_API_KEY);
        }

        try {
            return fetchFromWeatherApi(destination, startDate, endDate);
        } catch (Exception e) {
            log.warn("WeatherAPI call failed for {}: {}. Returning unavailable forecast.", destination, e.getMessage());
            return buildUnavailableForecast(startDate, endDate, REASON_PROVIDER_ERROR);
        }
    }

    private boolean isOutsideEarlyRejectionWindow(LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            return false;
        }
        // Allow ±1 day tolerance on early rejection to account for destination-local
        // timezone differences relative to the server clock.
        LocalDate today = LocalDate.now(clock);
        LocalDate earliestSupportedDate = today.minusDays(1L);
        LocalDate lastSupportedDate = today.plusDays(PROVIDER_FORECAST_WINDOW_DAYS);
        if (startDate != null && startDate.isAfter(lastSupportedDate)) {
            return true;
        }
        if (endDate != null && endDate.isBefore(earliestSupportedDate)) {
            return true;
        }
        return false;
    }

    private boolean isOutsideForecastWindow(LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            return false;
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate lastSupportedDate = today.plusDays(PROVIDER_FORECAST_WINDOW_DAYS - 1L);
        if (startDate != null && startDate.isAfter(lastSupportedDate)) {
            return true;
        }
        if (endDate != null && endDate.isBefore(today)) {
            return true;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private List<WeatherForecastDto> fetchFromWeatherApi(String destination, LocalDate startDate, LocalDate endDate) {
        String url = String.format("https://api.weatherapi.com/v1/forecast.json?key=%s&q=%s&days=%d",
                apiKey, destination, PROVIDER_FORECAST_WINDOW_DAYS);
        Map<String, Object> response = restClient.get()
                .uri(url)
                .retrieve()
                .body(Map.class);

        List<WeatherForecastDto> forecasts = new ArrayList<>();
        if (response != null && response.containsKey("forecast")) {
            Map<String, Object> forecastObj = (Map<String, Object>) response.get("forecast");
            List<Map<String, Object>> forecastDays = forecastObj != null
                    ? (List<Map<String, Object>>) forecastObj.get("forecastday")
                    : null;

            if (forecastDays != null) {
                for (Map<String, Object> dayMap : forecastDays) {
                    String dateStr = (String) dayMap.get("date");
                    LocalDate date = LocalDate.parse(dateStr);

                    if ((startDate != null && date.isBefore(startDate)) || (endDate != null && date.isAfter(endDate))) {
                        continue;
                    }

                    Map<String, Object> dayData = (Map<String, Object>) dayMap.get("day");
                    Map<String, Object> conditionMap = dayData != null ? (Map<String, Object>) dayData.get("condition") : null;

                    Double minTemp = dayData != null && dayData.get("mintemp_c") != null
                            ? ((Number) dayData.get("mintemp_c")).doubleValue() : null;
                    Double maxTemp = dayData != null && dayData.get("maxtemp_c") != null
                            ? ((Number) dayData.get("maxtemp_c")).doubleValue() : null;
                    String condition = conditionMap != null && conditionMap.get("text") != null
                            ? (String) conditionMap.get("text") : null;
                    Integer chanceOfRain = dayData != null && dayData.get("daily_chance_of_rain") != null
                            ? ((Number) dayData.get("daily_chance_of_rain")).intValue() : null;
                    Integer humidity = dayData != null && dayData.get("avghumidity") != null
                            ? ((Number) dayData.get("avghumidity")).intValue() : null;
                    Double windSpeed = dayData != null && dayData.get("maxwind_kph") != null
                            ? ((Number) dayData.get("maxwind_kph")).doubleValue() : null;

                    boolean hasUsableData = minTemp != null
                            || maxTemp != null
                            || condition != null
                            || chanceOfRain != null
                            || humidity != null
                            || windSpeed != null;

                    if (!hasUsableData) {
                        forecasts.add(WeatherForecastDto.builder()
                                .date(date)
                                .minTemperature(null)
                                .maxTemperature(null)
                                .condition("Unavailable")
                                .chanceOfRain(null)
                                .humidity(null)
                                .windSpeed(null)
                                .source(SOURCE_FALLBACK)
                                .isFallback(true)
                                .fallbackReason(REASON_EMPTY_RESPONSE)
                                .build());
                        continue;
                    }

                    forecasts.add(WeatherForecastDto.builder()
                            .date(date)
                            .minTemperature(minTemp)
                            .maxTemperature(maxTemp)
                            .condition(condition)
                            .chanceOfRain(chanceOfRain)
                            .humidity(humidity)
                            .windSpeed(windSpeed)
                            .source(SOURCE_WEATHERAPI)
                            .isFallback(false)
                            .fallbackReason(null)
                            .build());
                }
            }
        }

        if (forecasts.isEmpty()) {
            String reason = isOutsideForecastWindow(startDate, endDate) ? REASON_OUT_OF_RANGE : REASON_EMPTY_RESPONSE;
            return buildUnavailableForecast(startDate, endDate, reason);
        }
        return forecasts;
    }

    private List<WeatherForecastDto> buildUnavailableForecast(LocalDate startDate, LocalDate endDate, String reason) {
        List<WeatherForecastDto> forecasts = new ArrayList<>();
        LocalDate start = startDate != null ? startDate : LocalDate.now(clock);
        LocalDate end = endDate != null ? endDate : start;

        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            forecasts.add(WeatherForecastDto.builder()
                    .date(date)
                    .minTemperature(null)
                    .maxTemperature(null)
                    .condition("Unavailable")
                    .chanceOfRain(null)
                    .humidity(null)
                    .windSpeed(null)
                    .source(SOURCE_FALLBACK)
                    .isFallback(true)
                    .fallbackReason(reason)
                    .build());
        }
        return forecasts;
    }
}
