package kg.ademity.jbank.e2e.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.net.http.HttpClient;
import java.time.Duration;

public class TestConfig {

    // All requests go through Traefik API Gateway
    public static final String GATEWAY_URL = System.getProperty("gateway.url", "http://127.0.0.1:80");

    public static final String USER_SERVICE_URL = GATEWAY_URL;
    public static final String TRANSACTION_SERVICE_URL = GATEWAY_URL;
    public static final String FRAUD_SERVICE_URL = GATEWAY_URL;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public static ObjectMapper objectMapper() {
        return OBJECT_MAPPER;
    }

    public static HttpClient httpClient() {
        return HTTP_CLIENT;
    }
}
