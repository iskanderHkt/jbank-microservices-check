package kg.ademity.jbank.e2e.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import kg.ademity.jbank.e2e.config.TestConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public abstract class BaseClient {

    protected final Logger log = LoggerFactory.getLogger(getClass());
    protected final HttpClient httpClient;
    protected final ObjectMapper objectMapper;
    protected final String baseUrl;

    protected BaseClient(String serviceUrl, String basePath) {
        this.httpClient = TestConfig.httpClient();
        this.objectMapper = TestConfig.objectMapper();
        this.baseUrl = serviceUrl + basePath;
    }

    protected <T> T post(String path, Object body, Class<T> responseType) {
        return post(path, body, responseType, 201);
    }

    protected <T> T post(String path, Object body, Class<T> responseType, int expectedStatus) {
        try {
            String jsonBody = objectMapper.writeValueAsString(body);
            log.info("POST {} body: {}", baseUrl + path, jsonBody);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Response status: {}, body: {}", response.statusCode(), response.body());

            if (response.statusCode() != expectedStatus) {
                throw new RuntimeException("Expected status " + expectedStatus +
                        " but got " + response.statusCode() + ": " + response.body());
            }

            return objectMapper.readValue(response.body(), responseType);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("JSON serialization error", e);
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("HTTP request failed", e);
        }
    }

    protected <T> T get(String path, Class<T> responseType) {
        return get(path, responseType, 200);
    }

    protected <T> T get(String path, Class<T> responseType, int expectedStatus) {
        try {
            log.info("GET {}", baseUrl + path);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Response status: {}, body: {}", response.statusCode(), response.body());

            if (response.statusCode() != expectedStatus) {
                throw new RuntimeException("Expected status " + expectedStatus +
                        " but got " + response.statusCode() + ": " + response.body());
            }

            return objectMapper.readValue(response.body(), responseType);
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("HTTP request failed", e);
        }
    }

    protected <T> T get(String path, TypeReference<T> typeReference) {
        try {
            log.info("GET {}", baseUrl + path);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .header("Accept", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Response status: {}, body: {}", response.statusCode(), response.body());

            if (response.statusCode() != 200) {
                throw new RuntimeException("Expected status 200 but got " +
                        response.statusCode() + ": " + response.body());
            }

            return objectMapper.readValue(response.body(), typeReference);
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("HTTP request failed", e);
        }
    }

    protected void delete(String path) {
        delete(path, 204);
    }

    protected void delete(String path, int expectedStatus) {
        try {
            log.info("DELETE {}", baseUrl + path);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .DELETE()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Response status: {}", response.statusCode());

            if (response.statusCode() != expectedStatus) {
                throw new RuntimeException("Expected status " + expectedStatus +
                        " but got " + response.statusCode() + ": " + response.body());
            }
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("HTTP request failed", e);
        }
    }

    protected <T> T put(String path, Object body, Class<T> responseType) {
        return put(path, body, responseType, 200);
    }

    protected <T> T put(String path, Object body, Class<T> responseType, int expectedStatus) {
        try {
            String jsonBody = objectMapper.writeValueAsString(body);
            log.info("PUT {} body: {}", baseUrl + path, jsonBody);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .PUT(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Response status: {}, body: {}", response.statusCode(), response.body());

            if (response.statusCode() != expectedStatus) {
                throw new RuntimeException("Expected status " + expectedStatus +
                        " but got " + response.statusCode() + ": " + response.body());
            }

            return objectMapper.readValue(response.body(), responseType);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("JSON serialization error", e);
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("HTTP request failed", e);
        }
    }

    protected HttpResponse<String> putRaw(String path, Object body) {
        try {
            String jsonBody = objectMapper.writeValueAsString(body);
            log.info("PUT {} body: {}", baseUrl + path, jsonBody);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .PUT(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Response status: {}, body: {}", response.statusCode(), response.body());
            return response;
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("HTTP request failed", e);
        }
    }

    protected HttpResponse<String> postRaw(String path, Object body) {
        try {
            String jsonBody = objectMapper.writeValueAsString(body);
            log.info("POST {} body: {}", baseUrl + path, jsonBody);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            log.info("Response status: {}, body: {}", response.statusCode(), response.body());
            return response;
        } catch (IOException | InterruptedException e) {
            throw new RuntimeException("HTTP request failed", e);
        }
    }
}
