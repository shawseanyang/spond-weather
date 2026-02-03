# Spond Coding Task

# Initial Notes

## Problem Statement

* Java  
* RESTful API service  
* Given a location (long, lat) and a time range (event start and end time, typically lasting up to 2 hrs) return air temp (c) and wind speed (m/s)  
* Use [met.no](http://met.no) Located Forecast API to get the data  
* Forecast info should not be more than 2 hours old  
* QPS could be up to 80 at peak times (when users open an event)  
* Git repo with run instructions  
* Test coverage  
* Local run  
* README with potential improvements/next steps  
* Explain how to deploy it and manage it in a prod environment  
* Goal: provide information within the constraints while minimizing the number of API calls to the [met.no](http://met.no) API

## Notes about the [met.no](http://met.no) Located Forecast API

* This is key for the design of the service, since it is the central dependency  
* we only care about temp and wind speed, so we can use the /compact API  
* unfortunately its sad that the API doesn’t provide filtering or requesting a specific time, so you end up with a ton of other data  
* data is provided in 1 hour intervals for the first 54 hours and then in 6 hour intervals for hour 54 to hour 240 (which is the end of the 10 day forecast)

## Assumption: What time to use?

Since events last for a range of time, its possible to either get the weather for the start time, or the end time, an average, or the point in time with the “worst” weather (ie. hottest, coldest, windiest).

Given that the weather report is meant to be a suggestive feature and not a holistic weather report, I think we can start with just using the weather at the start of the event.

## Key algorithmic concept

* I think the most important tool we will use is caching  
  * we can either cache for each exact location \+ time (and invalidate the cache if the last time the item was refreshed was more than 2 hours ago)  
  * or we can choose a certain granularity of chunking the locations and the times for even better caching with some sacrifice on accuracy if the volume of API calls becomes a concern. I think we should start with the first option though, for simplicity, and the chunking can be added later on if metrics suggest that many users often create different events in similar but non-identical locations at similar but non-identical times

## Infrastructure

* Given its a simple project, let’s use Maven for the package/build system, no need for Gradle right now  
* Use Spring boot \+ Spring web for building the service as the defacto industry standard for Java RESTful services  
* Local cache or caching service?  
  * Local cache: straightforward and low risk but is lost on crash or restart and cannot be shared across multiple clone servers for load balancing and gradual roll out  
  * Caching service: resilient to server restarts and allows many clones of the server to share the same cache for load balancing and gradual roll out, but risks of cloud outages and introduces external dependencies for a simple coding task  
  * It’s always possible to migrate to a caching server if needed to facilitate growth as long as the interfaces are well coded and caching interactions are well abstracted, so let’s start with an in-memory cache

# Design

## Problem Statement

Design a RESTful API service implemented in Java to provide weather information for a specified event.

Core Functionality:

* **Input:** A location (longitude, latitude) and a time range (event start and end time, typically up to 2 hours).  
* **Output:** Air temperature (in Celsius) and wind speed (in meters per second).  
* **Data Source:** The [met.no](http://met.no) Located Forecast API (`/compact` endpoint) will be used to retrieve the data.

## Constraints & Requirements

* ## **Data Freshness:** Forecast information provided to the user must not be more than **2 hours old**.

* **Load:** The service should be able to handle a QPS (Queries Per Second) of up to **80** at peak times (when users open an event).  
* **Goal:** Provide the required information while minimizing the number of API calls to the `met.no` API.  
* **Deliverables:**  
  * A Git repository with run instructions.  
  * Sufficient test coverage.  
  * Instructions for local execution.  
  * A `README` detailing potential improvements/next steps.  
  * An explanation of deployment and production environment management.

## Technical Design & Algorithm

### Met.no API Notes

* The `/compact` API must be used, as we only need temperature and wind speed.  
* The API does not support filtering by time, meaning all available forecast data will be returned.  
* Data is provided in 1-hour intervals for the first 54 hours, and 6-hour intervals from hour 54 to hour 240 (the end of the 10-day forecast).

### Assumption: Time to Use for Forecast

* **Problem:** Since events have a time range, weather could be reported for the start time, end time, an average, or the "worst" weather point.  
* **Decision:** Given the weather report is a suggestive feature, the service will initially use the weather forecast at the **start of the event**.

### Key Algorithmic Concept: Caching

Caching is the most important tool to manage load and minimize external API calls.

Initial Caching Strategy (Simplicity/Accuracy First):

* Cache weather data for each exact location \+ time.  
* Invalidate the cache if the last refresh was more than 2 hours ago.

Future Improvement 1: Chunking Cache

* If metrics show many events at similar locations/times, consider implementing a second layer of caching with a certain granularity of chunking locations and times. This would sacrifice some accuracy for better caching efficiency.

Future Improvement 2: Opportunistic Updates

* Whenever we make an API call to [met.no](http://met.no), also check if any other events besides the one we’re currently serving is also located at the same location (or same location chunk if the first optimization is performed) within the next ten days and update the cached weather values for those events as well to take advantage of the fact that the [met.no](http://met.no) API returns the weather data for ten days at a time.

### Implementation & Infrastructure

Build System: Use Maven for package and build management.

Service Framework: Use Spring Boot \+ Spring Web as the standard for Java RESTful services.

Caching Infrastructure (Initial Choice):

* Start with an in-memory local cache.  
* Rationale: It is straightforward, low-risk, and sufficient for a simple coding task.  
* Future Strategy: Abstract the caching interactions well. This will allow for a later migration to a shared caching service (like Redis) if needed for growth, load balancing across multiple server clones, or resilience to restarts.

Class structure:

* Event class: represents a Spond event by storing the long, lat, start timestamp and end timestamp  
* WeatherReport class: represents the weather report for a given Spond event by storing the temperature and air speed  
* WeatherReportService interface:  
  * GetWeatherReport(Event event): returns the weather report for the given event, either from the cache or by making an API call if necessary  
* WeatherReportCacher class:  
  * implements WeatherReportService  
  * constructed with a specific WeatherReportService to call, such as the MetWeatherReportService  
  * holds the actual in-memory cache via a ConcurrentMap where the key is an Event (long, lat, start) and the value is a (WeatherReport, TTL timestamp)  
  * when GetWeatherReport() is called, check if there is a cached value within TTL for the given Event. If there is, return it. If not, try querying the underlying WeatherReportService.GetWeatherReport() to get the weather report. If the WeatherReportService.GetWeatherReport() returns an error, fallback to using the stale cached value if available, otherwise return an error as well.  
* MetWeatherReportService: implements WeatherReportService with the specific API logic to get the WeatherReport for a given Event by calling [met.no](http://met.no)’s Located Forecast API  
* WeatherReportController: annotated with Spring web’s @RestController and @GetMapping to handle incoming GET requests on the RESTful server, parse and validate the input, delegate to the service layer WeatherReportService and return the output

An alternative class structure I considered was using Spring’s @Cacheable decoration, but the @Cacheable decoration would not have allowed me to implement the graceful failure feature that allows us to re-use a stale cached value if the [met.no](http://met.no) API does not return successfully. The @Cacheable decoration would’ve simply thrown the stale cache value away and returned an error.

# Implementation

## Initial Antigravity Prompt

| Your task is your follow this (A) design doc and implementation plan and implement this project. I have also provided the API reference for the (B) met.no Located Forecast API to help you. Please start with the build system and MetWeatherReportService class so that we can at least test that the data is coming back properly. Make sure to comment your code reasonably and write unit tests.(A):\# Design\#\# Problem StatementDesign a RESTful API service implemented in Java to provide weather information for a specified event.Core Functionality:\* \*\*Input:\*\* A location (longitude, latitude) and a time range (event start and end time, typically up to 2 hours).  \* \*\*Output:\*\* Air temperature (in Celsius) and wind speed (in meters per second).  \* \*\*Data Source:\*\* The \[met.no\](http://met.no) Located Forecast API (\`/compact\` endpoint) will be used to retrieve the data.\#\# Constraints & Requirements\* \#\# \*\*Data Freshness:\*\* Forecast information provided to the user must not be more than \*\*2 hours old\*\*.\* \*\*Load:\*\* The service should be able to handle a QPS (Queries Per Second) of up to \*\*80\*\* at peak times (when users open an event).  \* \*\*Goal:\*\* Provide the required information while minimizing the number of API calls to the \`met.no\` API.  \* \*\*Deliverables:\*\*    \* A Git repository with run instructions.    \* Sufficient test coverage.    \* Instructions for local execution.    \* A \`README\` detailing potential improvements/next steps.    \* An explanation of deployment and production environment management.\#\# Technical Design & Algorithm\#\#\# Met.no API Notes\* The \`/compact\` API must be used, as we only need temperature and wind speed.  \* The API does not support filtering by time, meaning all available forecast data will be returned.  \* Data is provided in 1\-hour intervals for the first 54 hours, and 6\-hour intervals from hour 54 to hour 240 (the end of the 10\-day forecast).\#\#\# Assumption: Time to Use for Forecast\* \*\*Problem:\*\* Since events have a time range, weather could be reported for the start time, end time, an average, or the "worst" weather point.  \* \*\*Decision:\*\* Given the weather report is a suggestive feature, the service will initially use the weather forecast at the \*\*start of the event\*\*.\#\#\# Key Algorithmic Concept: CachingCaching is the most important tool to manage load and minimize external API calls.Initial Caching Strategy (Simplicity/Accuracy First):\* Cache weather data for each exact location \\+ time.  \* Invalidate the cache if the last refresh was more than 2 hours ago.Future Improvement 1: Chunking Cache\* If metrics show many events at similar locations/times, consider implementing a second layer of caching with a certain granularity of chunking locations and times. This would sacrifice some accuracy for better caching efficiency.Future Improvement 2: Opportunistic Updates\* Whenever we make an API call to \[met.no\](http://met.no), also check if any other events besides the one we're currently serving is also located at the same location (or same location chunk if the first optimization is performed) within the next ten days and update the cached weather values for those events as well to take advantage of the fact that the \[met.no\](http://met.no) API returns the weather data for ten days at a time.\#\#\# Implementation & InfrastructureBuild System: Use Maven for package and build management.Service Framework: Use Spring Boot \\+ Spring Web as the standard for Java RESTful services.Caching Infrastructure (Initial Choice):\* Start with an in\-memory local cache.  \* Rationale: It is straightforward, low-risk, and sufficient for a simple coding task.  \* Future Strategy: Abstract the caching interactions well. This will allow for a later migration to a shared caching service (like Redis) if needed for growth, load balancing across multiple server clones, or resilience to restarts.Class structure:\* Event class: represents a Spond event by storing the long, lat, start timestamp and end timestamp  \* WeatherReport class: represents the weather report for a given Spond event by storing the temperature and air speed  \* WeatherReportService interface:    \* GetWeatherReport(Event event): returns the weather report for the given event, either from the cache or by making an API call if necessary  \* WeatherReportCacher class:    \* implements WeatherReportService    \* constructed with a specific WeatherReportService to call, such as the MetWeatherReportService    \* holds the actual in\-memory cache via a ConcurrentMap where the key is an Event (long, lat, start) and the value is a (WeatherReport, TTL timestamp)    \* when GetWeatherReport() is called, check if there is a cached value within TTL for the given Event. If there is, return it. If not, try querying the underlying WeatherReportService.GetWeatherReport() to get the weather report. If the WeatherReportService.GetWeatherReport() returns an error, fallback to using the stale cached value if available, otherwise return an error as well.  \* MetWeatherReportService: implements WeatherReportService with the specific API logic to get the WeatherReport for a given Event by calling \[met.no\](http://met.no)'s Located Forecast API  \* WeatherReportController: annotated with Spring web's @RestController and @GetMapping to handle incoming GET requests on the RESTful server, parse and validate the input, delegate to the service layer WeatherReportService and return the output(B) NAMELocationforecast \- Weather forecasts for any location on earthDESCRIPTIONThis service delivers weather forecasts for any given coordinate for the next nine days, in JSON and (deprecated) XML formats. There are several variants with different parameters, with most data for the Nordic region.For up-to\-date precipitation forecasts, see our Nowcast service which is updated every five minures. The service is not suitable for forecasts above ground level. For aviation purposes, please see our IsobaricGRIB service.For more information see the Locationforecast data model.DATA FORMATSJSON format and variablesVersion 2.0 defaults to JSON format for data. For an explanation of the various variables, see the Datamodel documentation. The JSON format is described in the General Forecast Format documentation.XML formatFor those who want to continue using their existing clients with a minimum of changes, you can also continue using the old XML format. This must be accessed via the classic method, like this:    https://api.met.no/weatherapi/locationforecast/2.0/classic?lat=59.93\&lon=10.72\&altitude=90Note that the msi parameter is now called altitude in 2.0.The XML format is considered legacy, and as similar to 1.9 as possible except for additional time periods and the XML Schema URI. Future enhancements will primarily be added to the JSON format.Also, some elements will be removed when version 1.9 is terminated, including the following elements:    \<temperatureProbability unit="probabilitycode" value="0"/\>    \<windProbability unit="probabilitycode" value="0"/\>    \<symbolProbability unit="probabilitycode" value="1"/\>Weather iconsAlong with the new JSON format we also have a new set of weather icons, in PNG, SVG and PDF formats. They can be downloaded from GitHub.The filename (minus extension) corresponds to the symbol\_code in the JSON format, including variations for day, night and polar day. This means there is no need for calculations or fetching data from the Sunrise service in order to present the correct weather icons. This has also been added to the XML as an attribute code to the symbol element:    \<symbol id="PartlyCloud" number="3" code="partlycloudy\_day"\>\</symbol\>Note: There is a typing error in lightssleetshowersandthunder and lightssnowshowersandthunder (extra "s" after "light"). Unfortunately, correcting this would mean breaking existing applications, so it has been postponed to the next version of weathericon/locationforecast.Wind symbolsWind direction denote where the wind is coming from, where 0° is north, 90° east, etc. For GUI applications use we suggest using arrows, like these:⬇0° (north)⬅90° (east)⬆180° (south)➡270° (west)UV indexThe new format also includes UV radiation forecasts per location, to replace the old graphical UVforecast product. For those wanting UV maps these can be downloaded directly from CAMS.USAGEMethods/completeJSON forecast with all values. This will shortly be expanded with probabilities, so that each variable will be repeated for a set of percentiles./compactA shorter version with only the most used parameters (if you feel something is missing, please let us know)/classicThe old XML format, now considered legacy. It matches the output of version 1.9 closely, but includes more time periods. Future new parameters will not be added to this version.Parameterslatlatitude in decimal degrees, mandatorylonlongtitude in decimal degrees, mandatoryaltitudeGround surface height above (or sometimes below) sea level in whole meters (integers). Optional but recommended for precise temperature values. When missing the internal topography model is used for temperature correction, which is rather course and may be incorrect in hilly terrain.Note that this is the altitude of the ground surface\! You cannot use this to ask for atmospheric predictions, e.g. for aviation purposes.Sample request URLs    https://api.met.no/weatherapi/locationforecast/2.0/compact?lat=60.10\&lon=9.58                             \# JSON    https://api.met.no/weatherapi/locationforecast/2.0/complete?lat=-16.516667\&lon=-68.166667\&altitude=4150   \# El Alto, Bolivia    https://api.met.no/weatherapi/locationforecast/2.0/classic?lat=60.10\&lon=9.58                             \# Classic XMLStatusOperational status for the model can be checked like this:    https://api.met.no/weatherapi/locationforecast/2.0/statusSchemaThe XML Schema is available at https://api.met.no/weatherapi/locationforecast/2.0/schemaSchema for the JSON format is included in the OpenAPI spec:    https://api.met.no/weatherapi/locationforecast/2.0/swaggerAUTHENTICATIONDue to poor adherence to the identification requirements in the Terms of Service, we have implemented more stringent checks on sending a unique identifier in the User-Agent header. Any requests with a prohibited or missing User-Agent will receive a 403 Forbidden error.Examples of banned User-Agents include:okhttpDalvikfhttpJavaHISTORICAL FORECASTSWhile we only serve current forecasts via the API, you can find historical forecast model data in NetCDF format on https://thredds.met.no/thredds/metno.html.Due to licensing issues we can only distribute model data for the Nordic and Arctic regions. For global model data, please contact ECMWF.Locationforecast data modeltags: reference \- locationforecastData sourcesThe data sources for locationforecast are divided into three separate regions. Although the forecasts cover the whole globe, the Nordic and Arctic regions are our main priority. In these regions you will find the most frequently updated and accurate forecasts. All forecasts are automatic. There is no manual editing by meteorologists.Nordic areaNordic regionThe weather forecasting model for the Nordic area is the MetCoOp Ensemble Prediction System (MEPS). MetCoOp is the Meteorological Cooperation on Operational Numeric Weather Prediction (NWP) between Finnish Meteorological Institute (FMI), MET Norway, Swedish Meteorological and Hydrological Institute (SMHI) and Estonian Weather Service. It provides short term forecasts (0 \- 60 hours) and has a horizontal resolution of 2.5 kilometers. More scientific details about this forecasting system can be found here: MEPS articleWe also use extensive post-processing to correct for errors in the weather model output caused by unresolved features such as cold pools, inversions, urban heat islands, and an intricate coastline. This is one of the reasons why our forecasts may differ from other forecast providers using MEPS.Our Nordic forecasts are updated once every hour.For medium range forecasts (2\-10 days) the 51 member ensemble forecast from ECMWF is used. It it updated twice pr day. Horizontal resolution is approximately 9 km. Air temperature, precipitation and wind speed are further post-processed to better represent local geographical features.Historical short term forecasts for the Nordic region are available for download from our thredds server. For more information, see the NPW Wiki.Arctic areaArctic regionThe weather forecasting model used for the Arctic region is the AROME-Arctic weather model. It provides short term forecasts (0\-60 hours) and the horizontal geographic resolution is 2.5 kilometres. The development of AROME-Arctic is done by MET Norway in collaboration with several national and international projects and institutions. The model system is built on HARMONIE-Arome, a configuration of the ALADIN-HIRLAM NWP system.Our Arctic forecasts are updated 4 times pr day.Historical forecasts short term forecasts for the Arctic region are available for download from our thredds server in NetCDF format.For medium range forecasts (2\-10 days) the 51 member ensemble forecast from ECMWF is used. It it updated twice pr day. Horizontal resolution is approximately 18 km.Rest of the worldThe source for our global weather forecasts is the high-resolution weather forecasting model from ECMWF It is used for forecasts from 0 to 10 days. The horizontal geographic resolution is approximately 9 km. Since the resolution is relatively coarse, care should be taken when using particularly the wind speed forecasts in areas with complex topography. It is also recommended to always include elevation information in the query for a location specific forecast. If elevation is not provided, the 1 kilometer resolution global topography GMTED2010 is used instead to adjust the air temperature forecasts. Adjustments are made using a standard adiabatic lapse rate.Our global forecasts are updated 4 times pr day.Historical forecasts for this area are not available from our API. A subset of ECMWF real-time forecast data are made available to the public free of charge directly from ECMWF.Global UV forecastsGlobal UV forecasts are provided by Copernicus Atmosphere Monitoring Service .VariablesThe list of variables varies between different models and products. Variables in bold are included in compact.json, others only in complete.json.Some variables are not available for every geographic area (e.g. outside the Nordic region) or only in the short term forecast, so make sure your client can handle that. Also, some time period aggregations will not always be present if there are insufficient model data.The variable names are based on the international CF Standard Name vocabulary, which is mandatory for all governmental scientific institutions under the EU INSPIRE directive.Instance variablesThese are valid for a specific point in time, and can be found under instant.Name	XML tag	Unit	Descriptionair\_pressure\_at\_sea\_level	pressure	hPa	air pressure at sea levelair\_temperature	temperature	celsius	air temperature at 2m above the groundair\_temperature\_percentile\_10	 	celcius	10th percentile of air temperature (i.e 90% chance it will be above this value)air\_temperature\_percentile\_90	 	celcius	90th percentile of air temperature (i.e 10% chance it will be above this value)cloud\_area\_fraction	cloudiness	%	total cloud cover for all heightscloud\_area\_fraction\_high	highClouds	%	cloud cover higher than 5000m above the groundcloud\_area\_fraction\_low	lowClouds	%	cloud cover lower than 2000m above the groundcloud\_area\_fraction\_medium	mediumClouds	%	cloud cover between 2000 and 5000m above the grounddew\_point\_temperature	dewpointTemperature	celsius	dew point temperature 2m above the groundfog\_area\_fraction †	fog	%	amount of surrounding area covered in fog (horizontal view under a 1000 meters)relative\_humidity	humidity	%	relative humidity at 2m above the groundultraviolet\_index\_clear\_sky †	 	1	ultraviolet index for cloud free conditions, 0 (low) to 11\+ (extreme)wind\_from\_direction	windDirection	degrees	direction the wind is coming from (0° is north, 90° east, etc.)wind\_speed	windSpeed	m/s	wind speed at 10m above the ground (10 min average)wind\_speed\_percentile\_10	 	m/s	10th percentile of wind speed at 10m above the ground (10 min average)wind\_speed\_percentile\_90	 	m/s	90th percentile of wind speed at 10m above the ground (10 min average)wind\_speed\_of\_gust †	windGust	m/s	maximum gust for period at 10m above the ground. Gust is wind speed averaged over 3s† not available for long term forecasts (+60 hours)Period variablesThese are aggregations or minima/maxima for a given time period, either the next 1, 6 or 12 hours. Not that next\_1\_hours is only available in the short range forecast.Name	XML tag	Unit	Descriptionair\_temperature\_max †	maxTemperature	celsius	maximum air temperature over periodair\_temperature\_min †	minTemperature	celsius	minimum air temperature over periodsymbol\_code	symbol	string	see WeatherIcon productprecipitation\_amount	precipitation	mm	expected precipitation amount for periodprecipitation\_amount\_max	@maxvalue	mm	maximum likely precipitation for periodprecipitation\_amount\_min	@minvalue	mm	minimum likely precipitation for periodprobability\_of\_precipitation	 	%	chance of precipitation during periodprobability\_of\_thunder	 	%	chance of thunder during period† not available for next\_1\_hoursAvailabilityTo get an overview of when the various variables are present, check the following examples (x denotes missing variable):Nordic region forecast    time                 Variable                          Short range (1 hour steps)               Medium range  (6 hour steps)\-------------  \----------------------------- \<---------------------------------------------------\>\<-----------------------------\>      instant      air\_pressure\_at\_sea\_level ....................................................................................      instant                air\_temperature ....................................................................................      instant  air\_temperature\_percentile\_10 ....................................................................................      instant  air\_temperature\_percentile\_90 ....................................................................................      instant            cloud\_area\_fraction ....................................................................................      instant       cloud\_area\_fraction\_high ....................................................................................      instant        cloud\_area\_fraction\_low ....................................................................................      instant     cloud\_area\_fraction\_medium ....................................................................................      instant          dew\_point\_temperature ....................................................................................      instant              fog\_area\_fraction .....................................................xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx      instant              relative\_humidity ....................................................................................      instant    ultraviolet\_index\_clear\_sky .....................................................xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx      instant            wind\_from\_direction ....................................................................................      instant                     wind\_speed ....................................................................................      instant             wind\_speed\_of\_gust .....................................................xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx      instant       wind\_speed\_percentile\_10 ....................................................................................      instant       wind\_speed\_percentile\_90 .................................................................................... next\_1\_hours           precipitation\_amount ....................................................xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx next\_1\_hours       precipitation\_amount\_max ....................................................xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx next\_1\_hours       precipitation\_amount\_min ....................................................xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx next\_1\_hours   probability\_of\_precipitation ....................................................xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx next\_1\_hours         probability\_of\_thunder ....................................................xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx next\_6\_hours            air\_temperature\_max ...............................................xxxxx...............................x next\_6\_hours            air\_temperature\_min ...............................................xxxxx...............................x next\_6\_hours           precipitation\_amount ...............................................xxxxx...............................x next\_6\_hours       precipitation\_amount\_max ...............................................xxxxx...............................x next\_6\_hours       precipitation\_amount\_min ...............................................xxxxx...............................x next\_6\_hours   probability\_of\_precipitation ...............................................xxxxx...............................xnext\_12\_hours   probability\_of\_precipitation .........................................xxxxx.xxxxx..............................xx |
| :---- |

## Manual Verification

I manually launched the server using `mvn clean package` and `mvn spring-boot:run` and then curl’d the server using `curl "http://localhost:8080/api/weather?lat=59.91&lon=10.75&start=2023-10-10T12:00:00Z&end=2023-10-10T14:00:00Z"` and verified that air speed and temperature were indeed returned. I repeated the same curl and got the same result as expected.

## Integration Test

However, for stricter verification, I believe we should add an automated e2e test. I asked Antigravity for advice on Java web e2e testing frameworks and it recommended Wiremock, so I asked Antigravity to use Wiremock, which mocks the external [met.no](http://met.no) API, and implement an e2e test that sends 2 identical HTTP requests to the service and makes sure that the Wiremock only receives one [met.no](http://met.no) API call total (because the second request re-uses the cache value) and finally a third HTTP request that is different and which should trigger a second [met.no](http://met.no) API call on the Wiremock since this is a cache miss.

It’s possible to add more e2e tests to verify the TTL eviction, fallback to stale, and other behaviors, but I think to start this is sufficient to verify the most basic behavior.

# AI Usage

I approach this task how I would’ve approach my regular work, which is a process where I define the problem, ideate solutions, consider tradeoffs, design the architecture, and write the implementation myself. Then, I ask an LLM to pretend that it is a senior software engineer and critique the design. In this case, it suggested one thing that I ended up incorporating:

1. Handle case where the underlying [met.no](http://met.no) API returns an error and handle that gracefully – I ended up deciding to fallback on a stale cached value instead of simply emptying the cache if the entry is stale and the API returns an error

After completing the design, I used an AI coding environment (in this case, Antigravity, because that’s what we use at work so I just used what I’m most familiar with right now) to execute the implementation plan. After its implementation, I read through all its code and made these changes:

1. Added comments where I saw fit but the agent did not  
2. Added a mockable clock and added unit tests to test the staleness/cache-eviction behavior and the graceful failure behavior, which requires manipulating the clock time  
3. Fix the graceful failure fallback logic, which was incorrectly implemented  
4. Added test for bad request params  
5. Added an E2E integration test that launches a local server and executes HTTP requests against it with a mocked [met.no](http://met.no) API to prevent flakiness  
6. Added a test for the scenario where [met.no](http://met.no) returns an error  
7. Did some other minor cleanup like remove unused imports

I believe that knowing how to use AI tools safely and responsibly is an important part of being a modern software engineer. I am constantly evolving my AI usage strategy, but I believe my current approach allows me to write well architected and structured code in a fraction of the time.

# Future Improvements

Summarizing the future improvements that I pointed out earlier in the design, in order of priority:

P0 Future Improvement 1: Move to caching service

* Use a caching service like Redis instead of an in-memory cache to allow for growth, load balancing across multiple server clones, and resilience to restarts.  
* This is absolutely necessary to have a production-ready service.

P1 Future Improvement 2: Chunking Cache

* If metrics show many events at similar locations/times, consider implementing a second layer of caching with a certain granularity of chunking locations and times. This would sacrifice some accuracy for better caching efficiency.

P1 Future Improvement 3: Opportunistic Updates

* Whenever we make an API call to [met.no](http://met.no), also check if any other events besides the one we’re currently serving is also located at the same location (or same location chunk if the first optimization is performed) within the next ten days and update the cached weather values for those events as well to take advantage of the fact that the [met.no](http://met.no) API returns the weather data for ten days at a time.

# Production and Deployment

For deployment, we either need to set up a CI/CD system or use one of the Cloud products that provide this as a built-in or via a GitOps service to automatically make builds, deploy to a dev and canary environments, and perform regression testing before gradually deploying to a prod instance.

For the production environment with a full engineering team, we should host the server using one of the standard cloud server hosting services. The standard choice is to use Kubernetes containers on EKS for AWS, GKE for GCP, or AKS for Azure. This allows the K8 container to be used interchangeably across cloud providers.

If there is only one dev, then a better option might be to use one of the platform services that Cloud providers have such as AWS Fargate, GCP Cloud Run, or Azure Container Apps which abstract more of the deployment and infrastructure but is not portable between cloud providers.

Besides deployment and hosting, we also need monitoring in deployment. We need to both monitor the health of the service and set up alerts:

1. HTTP response latency and success/failure rates  
2. QPS  
3. Cache hit/miss rates  
4. [met.no](http://met.no) API success/failure rates  
5. Task crashes/restarts  
6. Memory and compute usage