package com.spond.weather;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WeatherReportCacherTest {

    @Mock
    private WeatherReportService delegate;

    private MutableClock clock;
    private WeatherReportCacher cacher;
    private final Instant NOW = Instant.parse("2023-01-01T12:00:00Z");

    @BeforeEach
    public void setUp() {
        clock = new MutableClock(NOW, java.time.ZoneId.of("UTC"));
        cacher = new WeatherReportCacher(delegate, clock);
    }

    @Test
    public void getWeatherReport_delegatesOnCacheMiss() {
        Event event = new Event(10.0, 10.0, NOW, NOW.plusSeconds(3600));
        WeatherReport report = new WeatherReport(10.0, 5.0);

        when(delegate.getWeatherReport(event)).thenReturn(report);

        WeatherReport result = cacher.getWeatherReport(event);

        assertEquals(report, result);
        verify(delegate, times(1)).getWeatherReport(event);
    }

    @Test
    public void getWeatherReport_usesCacheOnHit() {
        Event event = new Event(10.0, 10.0, NOW, NOW.plusSeconds(3600));
        WeatherReport report = new WeatherReport(10.0, 5.0);

        when(delegate.getWeatherReport(event)).thenReturn(report);

        cacher.getWeatherReport(event); // Populate cache
        WeatherReport result = cacher.getWeatherReport(event); // Should use cache

        assertEquals(report, result);
        verify(delegate, times(1)).getWeatherReport(event);
    }

    @Test
    public void getWeatherReport_refreshesOnStale() {
        Event event = new Event(10.0, 10.0, NOW, NOW.plusSeconds(3600));
        WeatherReport report1 = new WeatherReport(10.0, 5.0);
        WeatherReport report2 = new WeatherReport(12.0, 6.0);

        when(delegate.getWeatherReport(event)).thenReturn(report1).thenReturn(report2);

        // 1. First call, cache miss, populates cache at time NOW
        cacher.getWeatherReport(event);

        // 2. Advance time beyond TTL (2 hours)
        clock.setInstant(NOW.plus(2, ChronoUnit.HOURS).plusSeconds(1));

        // 3. Second call, should detect stale and call delegate again
        WeatherReport result = cacher.getWeatherReport(event);

        assertEquals(report2, result);
        verify(delegate, times(2)).getWeatherReport(event);
    }

    @Test
    public void getWeatherReport_fallsBackToStaleOnException() {
        Event event = new Event(10.0, 10.0, NOW, NOW.plusSeconds(3600));
        WeatherReport report = new WeatherReport(10.0, 5.0);

        when(delegate.getWeatherReport(event)).thenReturn(report).thenThrow(new RuntimeException("API down"));

        // 1. Populate cache
        cacher.getWeatherReport(event);

        // 2. Advance time to make it stale
        clock.setInstant(NOW.plus(2, ChronoUnit.HOURS).plusSeconds(1));

        // 3. Call again, delegate throws exception
        WeatherReport result = cacher.getWeatherReport(event);

        assertEquals(report, result);
        verify(delegate, times(2)).getWeatherReport(event);
    }

    private static class MutableClock extends Clock {
        private Instant instant;
        private final java.time.ZoneId zone;

        public MutableClock(Instant instant, java.time.ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        public void setInstant(Instant instant) {
            this.instant = instant;
        }

        @Override
        public java.time.ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return new MutableClock(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
