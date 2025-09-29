# Run all tests
test: docker-check
	@echo "Running all tests in Docker..."
	docker-compose --profile test up --build ratelimiter-tests
