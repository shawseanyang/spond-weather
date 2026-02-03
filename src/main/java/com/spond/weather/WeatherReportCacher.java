package com.spond.weather;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.time.Clock;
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
    private final Clock clock;

    /**
     * Uses the MetWeatherReportService as the delegate. Can be changed to use a
     * different WeatherReportService by changing the @Qualifier.
     * 
     * @param delegate The WeatherReportService to query to get weather reports and
     *                 populate the cache.
     * @param clock    The clock to use for checking cache expiration.
     */
    public WeatherReportCacher(@Qualifier("metWeatherReportService") WeatherReportService delegate, Clock clock) {
        this.delegate = delegate;
        this.clock = clock;
    }

    @Override
    public WeatherReport getWeatherReport(Event event) {
        CachedReport cached = cache.get(event);

        if (cached != null) {
            if (isFresh(cached)) {
                return cached.report();
            }
            // If stale, we keep it in the map for now in case we need to fallback to it
        }

        // Attempt to refresh the cache. If the delegate fails, we fallback to the stale
        // cached value if available.
        try {
            WeatherReport report = delegate.getWeatherReport(event);
            cache.put(event, new CachedReport(report, Instant.now(clock)));
            return report;
        } catch (Exception e) {
            // Fallback to stale cache if available
            if (cached != null) {
                return cached.report();
            }
            throw e;
        }
    }

    /**
     * Checks if the cached report is within TTL.
     * 
     * @param cached The cached report to check.
     * @return True if the cached report is within TTL, false otherwise.
     */
    private boolean isFresh(CachedReport cached) {
        return cached.messageTimestamp().plus(CACHE_TTL_HOURS, ChronoUnit.HOURS).isAfter(Instant.now(clock));
    }

    /**
     * A record to store the cached weather report and creation timestamp.
     * 
     * @param report           The weather report to cache.
     * @param messageTimestamp The timestamp of when the report was last cached.
     */
    private record CachedReport(WeatherReport report, Instant messageTimestamp) {
    }
}
