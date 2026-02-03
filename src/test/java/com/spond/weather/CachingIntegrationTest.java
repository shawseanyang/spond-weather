package com.spond.weather;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Integration tests for the caching behavior of the WeatherReportService.
 * Uses WireMock to mock the external API and verifies that the cache is
 * populated and used correctly.
 * 
 * Sends two requests with the same parameters and verifies that the Wiremock is
 * called once since the second request should be served from the cache. Then,
 * sends a third request with different parameters and verifies that the
 * Wiremock is called a second time since this is an uncached value.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class CachingIntegrationTest {

        @RegisterExtension
        static WireMockExtension wireMockServer = WireMockExtension.newInstance()
                        .options(wireMockConfig().dynamicPort())
                        .build();

        @LocalServerPort
        private int port;

        @Autowired
        private TestRestTemplate restTemplate;

        @DynamicPropertySource
        static void configureProperties(DynamicPropertyRegistry registry) {
                registry.add("met.api.url",
                                () -> wireMockServer.baseUrl() + "/weatherapi/locationforecast/2.0/compact");
        }

        @Test
        public void testCachingBehavior() {
                // Mock the external API response
                String jsonResponse = """
                                {
                                  "properties": {
                                    "timeseries": [
                                      {
                                        "time": "2023-10-10T12:00:00Z",
                                        "data": { "instant": { "details": { "air_temperature": 10.0, "wind_speed": 5.0 } } }
                                      }
                                    ]
                                  }
                                }
                                """;

                wireMockServer.stubFor(get(urlMatching("/weatherapi/locationforecast/2.0/compact.*"))
                                .willReturn(aResponse()
                                                .withHeader("Content-Type", "application/json")
                                                .withBody(jsonResponse)));

                // 1. First request
                String url = "http://localhost:" + port
                                + "/api/weather?lat=60.10&lon=9.58&start=2023-10-10T12:00:00Z&end=2023-10-10T14:00:00Z";
                ResponseEntity<WeatherReport> response1 = restTemplate.getForEntity(url, WeatherReport.class);

                assertEquals(HttpStatus.OK, response1.getStatusCode());
                assertEquals(10.0, response1.getBody().getTemperature());

                // Verify that WireMock received exactly 1 request
                wireMockServer.verify(1, getRequestedFor(urlMatching("/weatherapi/locationforecast/2.0/compact.*")));

                // 2. Second request (Same parameters)
                ResponseEntity<WeatherReport> response2 = restTemplate.getForEntity(url, WeatherReport.class);

                assertEquals(HttpStatus.OK, response2.getStatusCode());
                assertEquals(10.0, response2.getBody().getTemperature());

                // Verify that WireMock STILL received only 1 request (Cache Hit)
                wireMockServer.verify(1, getRequestedFor(urlMatching("/weatherapi/locationforecast/2.0/compact.*")));

                // 3. Third request (Different parameters)
                // Note: Caching key depends on Event (lat, lon, start, end). Changing any of
                // these should trigger a new call.
                String url2 = "http://localhost:" + port
                                + "/api/weather?lat=70.0&lon=10.0&start=2023-10-10T12:00:00Z&end=2023-10-10T14:00:00Z";
                ResponseEntity<WeatherReport> response3 = restTemplate.getForEntity(url2, WeatherReport.class);

                assertEquals(HttpStatus.OK, response3.getStatusCode());

                // Verify that WireMock has now received 2 requests total
                wireMockServer.verify(2, getRequestedFor(urlMatching("/weatherapi/locationforecast/2.0/compact.*")));
        }
}
