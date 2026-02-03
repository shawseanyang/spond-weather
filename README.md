# Spond Weather Service

A RESTful API service that provides weather information (temperature and wind speed) for a specified event. This service fetches data from the [met.no](https://api.met.no) Compact API and implements caching to minimize external API calls.

## Features

- **Weather Forecast**: Returns air temperature (Celsius) and wind speed (m/s) for a given location and time.
- **Caching**: Caches weather data for 2 hours to reduce load on the external API.
- **Freshness**: Ensures data is not older than 2 hours.

## Prerequisites

- Java 17+
- Maven 3.6+

## Building the Project

```bash
mvn clean package
```

## Running the Service

```bash
mvn spring-boot:run
```

The service will start on port 8080 by default.

## API Usage

### Get Weather Report

**Endpoint:** `GET /api/weather`

**Parameters:**

- `lat` (double): Latitude of the event location.
- `lon` (double): Longitude of the event location.
- `start` (ISO 8601 string): Start time of the event (e.g., `2023-10-10T12:00:00Z`).
- `end` (ISO 8601 string): End time of the event.

**Example Request:**

```bash
curl "http://localhost:8080/api/weather?lat=59.91&lon=10.75&start=2023-10-10T12:00:00Z&end=2023-10-10T14:00:00Z"
```

**Example Response:**

```json
{
  "temperature": 15.5,
  "windSpeed": 4.2
}
```

## Design Decisions

- **Architecture**: Spring Boot for the service framework.
- **Caching**: Simple in-memory `ConcurrentHashMap` for caching responses. The key is the `Event` object. This is sufficient for the scale of this exercise (80 QPS). For production, a distributed cache like Redis would be better.
- **API Client**: `RestClient` (Spring 6) for non-blocking HTTP requests.
- **External API**: Uses `met.no` Locationforecast 2.0 Compact endpoint.
- **Data Selection**: Currently selects the forecast point closest to the event start time.

## Future Improvements

- **Distributed Caching**: Migrate to Redis to share cache across multiple instances.
- **Resilience**: Implement Circuit Breaker (e.g., using Resilience4j) for the `met.no` API calls.
- **Pre-fetching**: Opportunistically update cache for nearby events when fetching data.
- **Metrics**: Add Prometheus/Micrometer metrics for cache hit rate and external API latency.
