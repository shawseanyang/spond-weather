package com.spond.weather;

/**
 * Interface for retrieving weather reports for events.
 */
public interface WeatherReportService {
    
    /**
     * Retrieves the weather report for the given event.
     * 
     * @param event The event for which to get the weather forecast.
     * @return The weather report containing temperature and wind speed.
     * @throws RuntimeException if the weather data cannot be retrieved.
     */
    WeatherReport getWeatherReport(Event event);
}
