package com.spond.weather;

import java.time.Instant;
import java.util.Objects;

/**
 * Represents a Spond event with a location and time range.
 */
public class Event {
    private double longitude;
    private double latitude;
    private Instant startTime;
    private Instant endTime;

    public Event() {
    }

    public Event(double longitude, double latitude, Instant startTime, Instant endTime) {
        this.longitude = longitude;
        this.latitude = latitude;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public void setStartTime(Instant startTime) {
        this.startTime = startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public void setEndTime(Instant endTime) {
        this.endTime = endTime;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o == null || getClass() != o.getClass())
            return false;
        Event event = (Event) o;
        return Double.compare(event.longitude, longitude) == 0 &&
                Double.compare(event.latitude, latitude) == 0 &&
                Objects.equals(startTime, event.startTime) &&
                Objects.equals(endTime, event.endTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(longitude, latitude, startTime, endTime);
    }

    @Override
    public String toString() {
        return "Event{" +
                "longitude=" + longitude +
                ", latitude=" + latitude +
                ", startTime=" + startTime +
                ", endTime=" + endTime +
                '}';
    }
}
