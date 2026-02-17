package kg.ademity.jbank.e2e.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.net.http.HttpClient;
import java.time.Duration;

public class TestConfig {

    // Direct service URLs (bypassing gateway for Windows compatibility)
    public static final String USER_SERVICE_URL = System.getProperty("user.service.url", "http://localhost:8081");
    public static final String TRANSACTION_SERVICE_URL = System.getProperty("transaction.service.url", "http://localhost:8082");
    public static final String FRAUD_SERVICE_URL = System.getProperty("fraud.service.url", "http://localhost:8083");

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public static ObjectMapper objectMapper() {
        return OBJECT_MAPPER;
    }

    public static HttpClient httpClient() {
        return HTTP_CLIENT;
    }
}
