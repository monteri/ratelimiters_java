# Rate Limiter Java Application

A Spring Boot application implementing rate limiting using Bucket4j with a web interface for testing and configuration.

## Features

- Token-based rate limiting configuration
- Multiple rate limiting algorithms (Token Bucket, Fixed Window, Sliding Window)
- Web interface for token generation and testing
- Docker and Docker Compose support
- Real-time statistics and monitoring

## Quick Start with Docker

1. Build and run the application:
```bash
docker-compose up --build
```

2. Open your browser and navigate to:
```
http://localhost:8080
```

## Manual Setup

1. Build the application:
```bash
./mvnw clean package
```

2. Run the application:
```bash
java -jar target/ratelimiter-0.0.1-SNAPSHOT.jar
```

## Usage

1. **Generate Token**: Configure rate limiting settings and generate a token
2. **Test Requests**: Use the token to make requests and observe rate limiting
3. **Monitor Stats**: View real-time statistics and remaining tokens

## API Endpoints

- `GET /` - Web interface
- `POST /generate-token` - Generate rate limit token
- `POST /api/request` - Test rate limiting with token
- `GET /api/stats/{userId}/{type}` - Get rate limit statistics
- `GET /api/protected/data` - Protected endpoint (requires X-Rate-Limit-Token header)

## Rate Limiting Types

- **Token Bucket**: Classic token bucket algorithm
- **Fixed Window**: Fixed time window rate limiting  
- **Sliding Window**: Sliding window rate limiting

## Docker Health Check

The application includes health checks accessible at:
```
http://localhost:8080/actuator/health
```

