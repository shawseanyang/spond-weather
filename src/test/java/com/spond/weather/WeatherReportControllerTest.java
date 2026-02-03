package com.spond.weather;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WeatherReportController.class)
public class WeatherReportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WeatherReportService weatherReportService;

    @Test
    public void getWeather_returnsWeatherReport() throws Exception {
        WeatherReport report = new WeatherReport(15.5, 4.2);
        when(weatherReportService.getWeatherReport(any(Event.class))).thenReturn(report);

        mockMvc.perform(get("/api/weather")
                .param("lat", "60.10")
                .param("lon", "9.58")
                .param("start", "2023-10-10T12:00:00Z")
                .param("end", "2023-10-10T14:00:00Z")
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temperature").value(15.5))
                .andExpect(jsonPath("$.windSpeed").value(4.2));
    }

    @Test
    public void getWeather_withInvalidParameters_returnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/weather")
                .param("lat", "invalid-lat")
                .param("lon", "9.58")
                .param("start", "2023-10-10T12:00:00Z")
                .param("end", "2023-10-10T14:00:00Z")
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }
}
