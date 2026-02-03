package com.spond.weather;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Local in-memory caching implementation for WeatherReportService.
 * 
 * Can be interchanged with other implementations such as a Redis-based cache.
 * Keeps a TTL of 2 hours.
 */
@Service
@Primary
public class WeatherReportCacher implements WeatherReportService {

    private static final long CACHE_TTL_HOURS = 2;

    private final WeatherReportService delegate;
    private final Map<Event, CachedReport> cache = new ConcurrentHashMap<>();

    public WeatherReportCacher(@Qualifier("metWeatherReportService") WeatherReportService delegate) {
        this.delegate = delegate;
    }

    @Override
    public WeatherReport getWeatherReport(Event event) {
        CachedReport cached = cache.get(event);

        if (cached != null) {
            if (isFresh(cached)) {
                return cached.report();
            } else {
                // Remove stale entry
                cache.remove(event);
            }
        }

        try {
            WeatherReport report = delegate.getWeatherReport(event);
            cache.put(event, new CachedReport(report, Instant.now()));
            return report;
        } catch (Exception e) {
            // Fallback to stale cache if available
            if (cached != null) {
                return cached.report();
            }
            throw e;
        }
    }

    private boolean isFresh(CachedReport cached) {
        return cached.messageTimestamp().plus(CACHE_TTL_HOURS, ChronoUnit.HOURS).isAfter(Instant.now());
    }

    private record CachedReport(WeatherReport report, Instant messageTimestamp) {
    }
}
