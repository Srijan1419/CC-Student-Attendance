package com.example.attendance;

import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Utility class for JSON parsing, response building, and AWS SDK client initialization.
 */
public class Utils {
    
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static DynamoDbClient dynamoDbClient;
    
    /**
     * Get or create a singleton DynamoDB client.
     * Uses AWS SDK v2 with default credentials and region from environment.
     */
    public static DynamoDbClient getDynamoDbClient() {
        if (dynamoDbClient == null) {
            dynamoDbClient = DynamoDbClient.builder()
                    .region(Region.of(System.getenv().getOrDefault("AWS_REGION", "us-east-1")))
                    .build();
        }
        return dynamoDbClient;
    }
    
    /**
     * Parse JSON input stream to a Map.
     */
    public static Map<String, Object> parseJson(InputStream inputStream) throws IOException {
        return objectMapper.readValue(inputStream, Map.class);
    }
    
    /**
     * Parse JSON string to a Map.
     */
    public static Map<String, Object> parseJson(String json) throws IOException {
        return objectMapper.readValue(json, Map.class);
    }
    
    /**
     * Convert object to JSON string.
     */
    public static String toJson(Object obj) throws IOException {
        return objectMapper.writeValueAsString(obj);
    }
    
    /**
     * Write JSON response to output stream.
     */
    public static void writeJsonResponse(OutputStream outputStream, int statusCode, Object body) throws IOException {
        Map<String, Object> response = new HashMap<>();
        response.put("statusCode", statusCode);
        
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        headers.put("Access-Control-Allow-Headers", "Content-Type");
        response.put("headers", headers);
        
        if (body instanceof String) {
            response.put("body", body);
        } else {
            response.put("body", toJson(body));
        }
        
        String responseJson = toJson(response);
        outputStream.write(responseJson.getBytes(StandardCharsets.UTF_8));
    }
    
    /**
     * Extract body from API Gateway proxy request.
     */
    public static Map<String, Object> extractBody(Map<String, Object> event) throws IOException {
        Object bodyObj = event.get("body");
        if (bodyObj == null) {
            return new HashMap<>();
        }

        String bodyStr = bodyObj.toString();
        if (bodyStr.isEmpty()) {
            return new HashMap<>();
        }

        return parseJson(bodyStr);
    }

    /**
     * Extract query parameters from API Gateway proxy request.
     */
    public static Map<String, String> extractQueryParams(Map<String, Object> event) {
        Object queryParams = event.get("queryStringParameters");
        if (queryParams == null) {
            return new HashMap<>();
        }
        Map<String, String> result = new HashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) queryParams).entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                result.put(entry.getKey().toString(), entry.getValue().toString());
            }
        }
        return result;
    }
    
    /**
     * Create error response map.
     */
    public static Map<String, Object> createErrorResponse(String message) {
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("error", message);
        return errorResponse;
    }
    
    /**
     * Create success response map.
     */
    public static Map<String, Object> createSuccessResponse(String message, Object data) {
        Map<String, Object> successResponse = new HashMap<>();
        successResponse.put("message", message);
        if (data != null) {
            successResponse.put("data", data);
        }
        return successResponse;
    }
}
