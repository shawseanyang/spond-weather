package com.spond.weather;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@RestClientTest(MetWeatherReportService.class)
public class MetWeatherReportServiceTest {

    @Autowired
    private MetWeatherReportService service;

    @Autowired
    private MockRestServiceServer server;

    @Test
    public void getWeatherReport_success() {
        // Arrange
        double lat = 60.10;
        double lon = 9.58;
        Instant eventTime = Instant.parse("2023-10-10T12:00:00Z");
        Event event = new Event(lon, lat, eventTime, eventTime.plusSeconds(3600));

        String jsonResponse = """
                {
                  "type": "Feature",
                  "geometry": {
                    "type": "Point",
                    "coordinates": [9.58, 60.1, 100]
                  },
                  "properties": {
                    "meta": {
                      "updated_at": "2023-10-10T10:00:00Z",
                      "units": {
                        "air_temperature": "celsius",
                        "wind_speed": "m/s"
                      }
                    },
                    "timeseries": [
                      {
                        "time": "2023-10-10T11:00:00Z",
                        "data": {
                          "instant": {
                            "details": {
                              "air_temperature": 5.0,
                              "wind_speed": 3.0
                            }
                          }
                        }
                      },
                      {
                        "time": "2023-10-10T12:00:00Z",
                        "data": {
                          "instant": {
                            "details": {
                              "air_temperature": 10.5,
                              "wind_speed": 5.2
                            }
                          }
                        }
                      },
                      {
                        "time": "2023-10-10T13:00:00Z",
                        "data": {
                          "instant": {
                            "details": {
                              "air_temperature": 11.0,
                              "wind_speed": 6.0
                            }
                          }
                        }
                      }
                    ]
                  }
                }
                """;

        server.expect(requestTo("https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=60.1&lon=9.58"))
                .andExpect(header("User-Agent", "SpondCodingChallenge/1.0 github.com/seanyang/spond-coding-challenge"))
                .andRespond(withSuccess(jsonResponse, MediaType.APPLICATION_JSON));

        // Act
        WeatherReport report = service.getWeatherReport(event);

        // Assert
        assertEquals(10.5, report.getTemperature(), 0.001);
        assertEquals(5.2, report.getWindSpeed(), 0.001);
    }

    @Test
    public void getWeatherReport_picksClosestTime() {
        // Arrange
        // Event at 12:20, should pick 12:00 (diff 20 min) vs 13:00 (diff 40 min)
        double lat = 60.10;
        double lon = 9.58;
        Instant eventTime = Instant.parse("2023-10-10T12:20:00Z");
        Event event = new Event(lon, lat, eventTime, eventTime.plusSeconds(3600));

        String jsonResponse = """
                {
                  "properties": {
                    "timeseries": [
                      {
                        "time": "2023-10-10T12:00:00Z",
                        "data": { "instant": { "details": { "air_temperature": 10.0, "wind_speed": 5.0 } } }
                      },
                      {
                        "time": "2023-10-10T13:00:00Z",
                        "data": { "instant": { "details": { "air_temperature": 12.0, "wind_speed": 6.0 } } }
                      }
                    ]
                  }
                }
                """;

        server.expect(requestTo("https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=60.1&lon=9.58"))
                .andRespond(withSuccess(jsonResponse, MediaType.APPLICATION_JSON));

        // Act
        WeatherReport report = service.getWeatherReport(event);

        // Assert
        assertEquals(10.0, report.getTemperature(), 0.001);
    }

    @Test
    public void getWeatherReport_serverError_throwsException() {
        // Arrange
        Event event = new Event(9.58, 60.1, Instant.now(), Instant.now().plusSeconds(3600));

        server.expect(requestTo("https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=60.1&lon=9.58"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withServerError());

        // Act & Assert
        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> service.getWeatherReport(event));
    }
}
