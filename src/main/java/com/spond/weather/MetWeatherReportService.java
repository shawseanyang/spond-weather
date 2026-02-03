package com.spond.weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class MetWeatherReportService implements WeatherReportService {

    private final String metApiUrl;
    // Unique User-Agent as required by met.no Terms of Service
    private static final String USER_AGENT = "SpondCodingChallenge/1.0 github.com/seanyang/spond-coding-challenge";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public MetWeatherReportService(RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            @org.springframework.beans.factory.annotation.Value("${met.api.url}") String metApiUrl) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
        this.metApiUrl = metApiUrl;
    }

    @Override
    public WeatherReport getWeatherReport(Event event) {
        String uri = UriComponentsBuilder.fromHttpUrl(metApiUrl)
                .queryParam("lat", event.getLatitude())
                .queryParam("lon", event.getLongitude())
                .toUriString();

        String responseBody = restClient.get()
                .uri(uri)
                .header("User-Agent", USER_AGENT)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class);

        return parseResponse(responseBody, event.getStartTime());
    }

    private WeatherReport parseResponse(String responseBody, Instant eventStartTime) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode timeseries = root.path("properties").path("timeseries");

            if (timeseries.isMissingNode() || !timeseries.isArray()) {
                throw new RuntimeException("Invalid response format from met.no");
            }

            // Find the closest forecast to the event start time
            JsonNode closestForecast = null;
            long minDiffSeconds = Long.MAX_VALUE;

            for (JsonNode forecast : timeseries) {
                String timeStr = forecast.path("time").asText();
                Instant forecastTime = Instant.parse(timeStr);

                // We want to find the forecast time that is closest to the event start time.
                // met.no provides hourly forecasts.
                long diff = Math.abs(ChronoUnit.SECONDS.between(forecastTime, eventStartTime));

                if (diff < minDiffSeconds) {
                    minDiffSeconds = diff;
                    closestForecast = forecast;
                }
            }

            if (closestForecast == null) {
                throw new RuntimeException("No forecast data found for the given time");
            }

            JsonNode data = closestForecast.path("data").path("instant").path("details");
            double temperature = data.path("air_temperature").asDouble();
            double windSpeed = data.path("wind_speed").asDouble();

            return new WeatherReport(temperature, windSpeed);

        } catch (Exception e) {
            throw new RuntimeException("Failed to parse weather data", e);
        }
    }
}
