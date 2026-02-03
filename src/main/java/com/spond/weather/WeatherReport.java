package com.spond.weather;

import java.util.Objects;

/**
 * Represents the weather forecast for a specific event.
 */
public class WeatherReport {
    /**
     * Air temperature in Celsius.
     */
    private double temperature;

    /**
     * Wind speed in meters per second.
     */
    private double windSpeed;

    public WeatherReport() {
    }

    public WeatherReport(double temperature, double windSpeed) {
        this.temperature = temperature;
        this.windSpeed = windSpeed;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public double getWindSpeed() {
        return windSpeed;
    }

    public void setWindSpeed(double windSpeed) {
        this.windSpeed = windSpeed;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        WeatherReport that = (WeatherReport) o;
        return Double.compare(that.temperature, temperature) == 0 &&
                Double.compare(that.windSpeed, windSpeed) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(temperature, windSpeed);
    }

    @Override
    public String toString() {
        return "WeatherReport{" +
                "temperature=" + temperature +
                ", windSpeed=" + windSpeed +
                '}';
    }
}
