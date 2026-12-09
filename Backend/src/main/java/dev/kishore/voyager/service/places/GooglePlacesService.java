package dev.kishore.voyager.service.places;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.kishore.voyager.exception.PlacesServiceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GooglePlacesService {

    @Value("${google.places.api-key:}")
    private String apiKey;

    private final ObjectMapper objectMapper;
    private final RestClient restClient = createRestClient();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static RestClient createRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        return RestClient.builder().requestFactory(factory).build();
    }

    private record SearchCategoryTask(String textQuery, String uiCategory) {}

    public List<RealPlaceDto> getRealPlacesForDestination(String destination) {
        if (destination == null || destination.isBlank()) {
            throw new PlacesServiceException("Destination name is required.");
        }

        String safeDest = destination.trim();
        Map<String, RealPlaceDto> deduplicatedPlaces = new LinkedHashMap<>();

        if (apiKey != null && !apiKey.isBlank()) {
            log.info("Fetching real Google Places API (New) POIs for destination '{}' concurrently across 7 categories...", safeDest);

            List<SearchCategoryTask> tasks = List.of(
                    new SearchCategoryTask("Tourist attractions in " + safeDest, "Sightseeing"),
                    new SearchCategoryTask("Landmarks in " + safeDest, "Sightseeing"),
                    new SearchCategoryTask("Museums in " + safeDest, "Culture"),
                    new SearchCategoryTask("Parks & Nature in " + safeDest, "Relaxation"),
                    new SearchCategoryTask("Restaurants in " + safeDest, "Food"),
                    new SearchCategoryTask("Cafes in " + safeDest, "Food"),
                    new SearchCategoryTask("Shopping in " + safeDest, "Shopping")
            );

            try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
                List<CompletableFuture<List<RealPlaceDto>>> futures = tasks.stream()
                        .map(task -> CompletableFuture.supplyAsync(() -> fetchCategoryFromGooglePlaces(task.textQuery(), task.uiCategory()), executor))
                        .toList();

                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

                for (CompletableFuture<List<RealPlaceDto>> future : futures) {
                    try {
                        for (RealPlaceDto p : future.join()) {
                            if (p.getPlaceId() != null) {
                                deduplicatedPlaces.putIfAbsent(p.getPlaceId(), p);
                            }
                        }
                    } catch (Exception e) {
                        log.warn("One of the Google Places category queries failed: {}", e.getMessage());
                    }
                }
            } catch (Exception e) {
                log.warn("Google Places API requests failed for destination '{}': {}", safeDest, e.getMessage());
            }
        } else {
            log.warn("GOOGLE_PLACES_API_KEY is not configured; falling back to OpenStreetMap Overpass for '{}'.", safeDest);
        }

        if (deduplicatedPlaces.isEmpty()) {
            for (RealPlaceDto p : fetchRealPlacesFromOsm(safeDest)) {
                if (p.getPlaceId() != null) {
                    deduplicatedPlaces.putIfAbsent(p.getPlaceId(), p);
                }
            }
        }

        if (deduplicatedPlaces.isEmpty()) {
            log.error("No real places found for destination '{}' from Google Places or fallback providers.", safeDest);
            throw new PlacesServiceException("Unable to retrieve places for this destination.");
        }

        List<RealPlaceDto> result = new ArrayList<>(deduplicatedPlaces.values());
        log.info("Successfully fetched {} unique real places for destination '{}'", result.size(), safeDest);
        return result;
    }

    private List<RealPlaceDto> fetchRealPlacesFromOsm(String destination) {
        List<RealPlaceDto> places = new ArrayList<>();
        double lat = 0.0;
        double lng = 0.0;

        try {
            String geoUrl = "https://nominatim.openstreetmap.org/search?format=json&limit=1&q="
                    + URLEncoder.encode(destination, StandardCharsets.UTF_8);
            HttpRequest geoReq = HttpRequest.newBuilder(URI.create(geoUrl))
                    .timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "VoyagerTravelApp/1.0")
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> geoRes = httpClient.send(geoReq, HttpResponse.BodyHandlers.ofString());

            JsonNode geoRoot = geoRes.statusCode() == 200 ? objectMapper.readTree(geoRes.body()) : null;
            if (geoRoot == null || !geoRoot.isArray() || geoRoot.isEmpty()) return places;

            lat = geoRoot.get(0).path("lat").asDouble(0.0);
            lng = geoRoot.get(0).path("lon").asDouble(0.0);
        } catch (Exception e) {
            log.warn("Nominatim geocoding failed for '{}': {}", destination, e.getMessage());
            return places;
        }

        if (lat == 0.0 && lng == 0.0) return places;

        // Try Overpass API first
        try {
            String query = String.format(Locale.US,
                    "[out:json][timeout:10];(" +
                            "node[\"name\"][\"tourism\"~\"attraction|museum|viewpoint|gallery\"](around:10000,%f,%f);" +
                            "way[\"name\"][\"tourism\"~\"attraction|museum|viewpoint|gallery\"](around:10000,%f,%f);" +
                            "node[\"name\"][\"historic\"~\"monument|castle|memorial|fort\"](around:10000,%f,%f);" +
                            "node[\"name\"][\"leisure\"~\"park|garden\"](around:10000,%f,%f);" +
                            "node[\"name\"][\"amenity\"~\"restaurant|cafe\"](around:6000,%f,%f);" +
                            "node[\"name\"][\"shop\"~\"mall|department_store\"](around:6000,%f,%f);" +
                            ");out center 50;",
                    lat, lng, lat, lng, lat, lng, lat, lng, lat, lng, lat, lng);

            HttpRequest overpassReq = HttpRequest.newBuilder(URI.create("https://overpass-api.de/api/interpreter"))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "VoyagerTravelApp/1.0")
                    .header("Content-Type", MediaType.APPLICATION_FORM_URLENCODED_VALUE)
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("data=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                    .build();
            HttpResponse<String> overpassRes = httpClient.send(overpassReq, HttpResponse.BodyHandlers.ofString());

            JsonNode elements = overpassRes.statusCode() == 200
                    ? objectMapper.readTree(overpassRes.body()).get("elements")
                    : null;
            if (elements != null && elements.isArray()) {
                Set<String> seenNames = new HashSet<>();
                for (JsonNode el : elements) {
                    JsonNode tags = el.get("tags");
                    String name = tags != null ? tags.path("name").asText("").trim() : "";
                    double pLat = el.has("lat") ? el.get("lat").asDouble() : el.path("center").path("lat").asDouble(0.0);
                    double pLng = el.has("lon") ? el.get("lon").asDouble() : el.path("center").path("lon").asDouble(0.0);
                    if (name.isBlank() || (pLat == 0.0 && pLng == 0.0) || !seenNames.add(name.toLowerCase())) continue;

                    String category = classifyOsmTags(tags);
                    String address = tags.path("addr:street").asText("");
                    String formattedAddress = address.isBlank() ? destination : address + ", " + destination;

                    places.add(RealPlaceDto.builder()
                            .placeId("osm-" + el.path("type").asText("node") + "-" + el.path("id").asText())
                            .name(name)
                            .category(category)
                            .latitude(pLat)
                            .longitude(pLng)
                            .rating(4.5)
                            .formattedAddress(formattedAddress)
                            .estimatedCost("Food".equals(category) ? BigDecimal.valueOf(20.0) : BigDecimal.valueOf(15.0))
                            .description(name + " in " + formattedAddress)
                            .build());
                }
            }
        } catch (Exception e) {
            log.warn("OpenStreetMap Overpass lookup failed for '{}': {}", destination, e.getMessage());
        }

        // If Overpass is overloaded (502/429) or empty, fetch real landmarks via Wikipedia GeoSearch
        if (places.isEmpty()) {
            places.addAll(fetchRealPlacesFromWikipedia(destination, lat, lng));
        }

        return places;
    }

    private List<RealPlaceDto> fetchRealPlacesFromWikipedia(String destination, double lat, double lng) {
        List<RealPlaceDto> places = new ArrayList<>();
        try {
            String wikiUrl = String.format(Locale.US,
                    "https://en.wikipedia.org/w/api.php?action=query&list=geosearch&gscoord=%f%%7C%f&gsradius=10000&gslimit=30&format=json",
                    lat, lng);

            HttpRequest wikiReq = HttpRequest.newBuilder(URI.create(wikiUrl))
                    .timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "VoyagerTravelApp/1.0")
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> wikiRes = httpClient.send(wikiReq, HttpResponse.BodyHandlers.ofString());

            JsonNode geoSearch = wikiRes.statusCode() == 200
                    ? objectMapper.readTree(wikiRes.body()).path("query").path("geosearch")
                    : null;
            if (geoSearch != null && geoSearch.isArray()) {
                for (JsonNode item : geoSearch) {
                    String title = item.path("title").asText("").trim();
                    double pLat = item.path("lat").asDouble(0.0);
                    double pLng = item.path("lon").asDouble(0.0);
                    String pageId = item.path("pageid").asText("");
                    if (title.isBlank() || (pLat == 0.0 && pLng == 0.0)) continue;

                    String category = classifyPlaceTitle(title);
                    places.add(RealPlaceDto.builder()
                            .placeId("wiki-" + pageId)
                            .name(title)
                            .category(category)
                            .latitude(pLat)
                            .longitude(pLng)
                            .rating(4.6)
                            .formattedAddress(destination)
                            .estimatedCost("Food".equals(category) ? BigDecimal.valueOf(20.0) : BigDecimal.valueOf(15.0))
                            .description(title + " — landmark in " + destination)
                            .build());
                }
            }
        } catch (Exception e) {
            log.warn("Wikipedia GeoSearch lookup failed for '{}': {}", destination, e.getMessage());
        }
        return places;
    }

    private String classifyPlaceTitle(String title) {
        String lower = title.toLowerCase();
        if (lower.contains("museum") || lower.contains("gallery") || lower.contains("library") || lower.contains("temple") || lower.contains("church") || lower.contains("cathedral")) {
            return "Culture";
        }
        if (lower.contains("park") || lower.contains("garden") || lower.contains("beach") || lower.contains("lake")) {
            return "Relaxation";
        }
        if (lower.contains("cafe") || lower.contains("restaurant") || lower.contains("hotel") || lower.contains("bakery")) {
            return "Food";
        }
        if (lower.contains("market") || lower.contains("bazaar") || lower.contains("mall")) {
            return "Shopping";
        }
        return "Sightseeing";
    }

    private String classifyOsmTags(JsonNode tags) {
        String tourism = tags.path("tourism").asText("");
        if ("museum".equals(tourism) || "gallery".equals(tourism)) return "Culture";
        if (!tags.path("leisure").asText("").isBlank()) return "Relaxation";
        String amenity = tags.path("amenity").asText("");
        if ("restaurant".equals(amenity) || "cafe".equals(amenity)) return "Food";
        if (!tags.path("shop").asText("").isBlank()) return "Shopping";
        return "Sightseeing";
    }

    private List<RealPlaceDto> fetchCategoryFromGooglePlaces(String textQuery, String uiCategory) {
        List<RealPlaceDto> places = new ArrayList<>();
        try {
            Map<String, Object> requestBody = Map.of(
                    "textQuery", textQuery,
                    "maxResultCount", 10
            );

            String responseJson = restClient.post()
                    .uri("https://places.googleapis.com/v1/places:searchText")
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .header("X-Goog-Api-Key", apiKey.trim())
                    .header("X-Goog-FieldMask", "places.id,places.displayName,places.primaryType,places.primaryTypeDisplayName,places.location,places.rating,places.priceLevel,places.formattedAddress")
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            if (responseJson == null || responseJson.isBlank()) {
                return places;
            }

            JsonNode root = objectMapper.readTree(responseJson);
            JsonNode placesNode = root.get("places");
            if (placesNode != null && placesNode.isArray()) {
                for (JsonNode node : placesNode) {
                    RealPlaceDto dto = parseSinglePlace(node, uiCategory);
                    if (dto != null) {
                        places.add(dto);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Google Places API call failed for query '{}': {}", textQuery, e.getMessage());
        }
        return places;
    }

    private RealPlaceDto parseSinglePlace(JsonNode node, String defaultUiCategory) {
        if (node == null || !node.has("id") || node.get("id").asText().isBlank()) {
            return null;
        }

        String placeId = node.get("id").asText();

        String name = placeId;
        if (node.has("displayName") && node.get("displayName").has("text")) {
            name = node.get("displayName").get("text").asText();
        }

        double lat = 0.0;
        double lng = 0.0;
        if (node.has("location")) {
            JsonNode loc = node.get("location");
            if (loc.has("latitude")) lat = loc.get("latitude").asDouble();
            if (loc.has("longitude")) lng = loc.get("longitude").asDouble();
        }

        double rating = node.has("rating") ? node.get("rating").asDouble() : 4.5;
        String priceLevelStr = node.has("priceLevel") ? node.get("priceLevel").asText() : null;
        String address = node.has("formattedAddress") ? node.get("formattedAddress").asText() : null;

        BigDecimal estimatedCost = mapPriceLevelToCost(priceLevelStr);

        String description = (address != null && !address.isBlank())
                ? address
                : "Popular " + defaultUiCategory + " destination.";

        return RealPlaceDto.builder()
                .placeId(placeId)
                .name(name)
                .category(defaultUiCategory)
                .latitude(lat)
                .longitude(lng)
                .rating(rating)
                .priceLevel(priceLevelStr)
                .formattedAddress(address)
                .estimatedCost(estimatedCost)
                .description(description)
                .build();
    }

    private BigDecimal mapPriceLevelToCost(String priceLevel) {
        if (priceLevel == null) return BigDecimal.valueOf(15.0);
        return switch (priceLevel) {
            case "PRICE_LEVEL_FREE" -> BigDecimal.valueOf(0.0);
            case "PRICE_LEVEL_INEXPENSIVE" -> BigDecimal.valueOf(10.0);
            case "PRICE_LEVEL_MODERATE" -> BigDecimal.valueOf(25.0);
            case "PRICE_LEVEL_EXPENSIVE" -> BigDecimal.valueOf(50.0);
            case "PRICE_LEVEL_VERY_EXPENSIVE" -> BigDecimal.valueOf(100.0);
            default -> BigDecimal.valueOf(15.0);
        };
    }
}
