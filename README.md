# Java Web Crawler API

> [!WARNING]
> **Disclaimer**: This project was for a technical-test and has some flaws, both from security and implementation. I will implement a new crawler in my main stack (C#/.NET) adressing those issues.

A simple, concurrent web crawler API built with Java.

![Sequence Diagram](assets/sequence-diagram.png)

## Features
- **Keyword Search**: Crawls a website to find a specific keyword.
- **Asynchronous Execution**: Crawling happens in the background.
- **Politeness**: Respects a configurable delay between requests.
- **REST API**: Simple endpoints to start and monitor crawls.

## Tech Stack
- **Java 14**: Core language.
- **SparkJava**: Micro-framework for creating web applications.
- **Maven**: Dependency management and build tool.
- **Docker**: Containerization for consistent deployment.
- **Gson**: JSON serialization/deserialization.
- **SLF4J**: Simple Logging Facade for Java.
- **JUnit 5 & Mockito**: Testing frameworks.

## Getting Started

### Running with Docker (Recommended)
The application is intended to be run as a Docker container. You can specify the target website using the `BASE_URL` environment variable.

1.  **Build the image**:
    ```bash
    docker build -t crawler-api .
    ```

2.  **Run the container**:
    ```bash
    docker run -p 4567:4567 -e BASE_URL=http://example.com/ crawler-api
    ```

### Configuration
The application is highly configurable via `src/main/resources/app.properties`. Key configurations include thread pools, timeouts, and rate limits. You can override these settings using environment variables (e.g., `CRAWL_THREAD_POOL`, `MAX_CONCURRENT_CRAWLS`).

### Manual Build & Run
If you prefer to run locally without Docker:

1.  **Prerequisites**: Java 14+ and Maven 3.6+.
2.  **Build**:
    ```bash
    mvn clean package
    ```
3.  **Run**:
    ```bash
    java -jar target/crawler-test-1.0-SNAPSHOT.jar
    ```

The API will start on `http://localhost:4567`.

## API Usage

### Start a Crawl
**POST** `/crawl`
```json
{
  "keyword": "security"
}
```
**Response**:
```json
{
  "id": "a1b2c3d4"
}
```

### Get Crawl Status
**GET** `/crawl/{id}`
```json
{
  "id": "a1b2c3d4",
  "status": "active",
  "urls": [
    "http://hiring.axreng.com/page1.html",
    "http://hiring.axreng.com/sub/page2.html"
  ]
}
```
