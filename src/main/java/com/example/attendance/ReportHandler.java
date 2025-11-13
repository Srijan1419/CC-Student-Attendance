package com.example.attendance;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lambda handler for attendance report endpoint.
 * GET /attendance?date=YYYY-MM-DD
 * 
 * Queries DynamoDB for all attendance records on a specific date.
 * Returns JSON array of attendance records with student info.
 */
public class ReportHandler implements RequestStreamHandler {
    
    private static final String TABLE_NAME = System.getenv("ATT_TABLE");
    private final DynamoDbClient dynamoDb;
    
    public ReportHandler() {
        this.dynamoDb = Utils.getDynamoDbClient();
    }
    
    @Override
    public void handleRequest(InputStream input, OutputStream output, Context context) throws IOException {
        try {
            // Parse API Gateway proxy request
            Map<String, Object> event = Utils.parseJson(input);
            Map<String, String> queryParams = Utils.extractQueryParams(event);
            
            // Validate required query parameter
            if (!queryParams.containsKey("date")) {
                Utils.writeJsonResponse(output, 400, 
                    Utils.createErrorResponse("Missing required query parameter: date (format: YYYY-MM-DD)"));
                return;
            }
            
            String date = queryParams.get("date");
            
            // Validate date format (basic check)
            if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) {
                Utils.writeJsonResponse(output, 400, 
                    Utils.createErrorResponse("Invalid date format. Use YYYY-MM-DD"));
                return;
            }
            
            // Create partition key for query
            String pk = "date#" + date;
            
            // Query DynamoDB for all records with this partition key
            QueryRequest queryRequest = QueryRequest.builder()
                    .tableName(TABLE_NAME)
                    .keyConditionExpression("PK = :pk")
                    .expressionAttributeValues(Map.of(
                        ":pk", AttributeValue.builder().s(pk).build()
                    ))
                    .build();
            
            try {
                QueryResponse queryResponse = dynamoDb.query(queryRequest);
                
                // Convert DynamoDB items to JSON-friendly format
                List<Map<String, Object>> records = new ArrayList<>();
                for (Map<String, AttributeValue> item : queryResponse.items()) {
                    Map<String, Object> record = new HashMap<>();
                    
                    if (item.containsKey("studentId")) {
                        record.put("studentId", item.get("studentId").s());
                    }
                    if (item.containsKey("name")) {
                        record.put("name", item.get("name").s());
                    }
                    if (item.containsKey("timestamp")) {
                        record.put("timestamp", item.get("timestamp").s());
                    }
                    if (item.containsKey("status")) {
                        record.put("status", item.get("status").s());
                    }
                    
                    records.add(record);
                }
                
                // Build response
                Map<String, Object> responseData = new HashMap<>();
                responseData.put("date", date);
                responseData.put("records", records);
                responseData.put("count", records.size());
                
                Utils.writeJsonResponse(output, 200, responseData);
                
            } catch (DynamoDbException e) {
                context.getLogger().log("DynamoDB error: " + e.getMessage());
                Utils.writeJsonResponse(output, 500, 
                    Utils.createErrorResponse("Failed to retrieve attendance records: " + e.getMessage()));
            }
            
        } catch (Exception e) {
            context.getLogger().log("Error processing report request: " + e.getMessage());
            Utils.writeJsonResponse(output, 500, 
                Utils.createErrorResponse("Internal server error: " + e.getMessage()));
        }
    }
}
