package com.example.attendance;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * Lambda handler for student check-in endpoint.
 * POST /checkin
 * 
 * Accepts JSON: { "studentId": "S001", "name": "John Doe", "timestamp": "2025-11-12T10:30:00Z" }
 * timestamp is optional - defaults to current UTC time
 * 
 * Stores in DynamoDB with:
 * - PK: date#YYYY-MM-DD
 * - SK: student#<studentId>#<timestamp>
 * - Uses conditional put to prevent duplicates
 */
public class CheckInHandler implements RequestStreamHandler {
    
    private static final String TABLE_NAME = System.getenv("ATT_TABLE");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);
    private final DynamoDbClient dynamoDb;
    
    public CheckInHandler() {
        this.dynamoDb = Utils.getDynamoDbClient();
    }
    
    @Override
    public void handleRequest(InputStream input, OutputStream output, Context context) throws IOException {
        try {
            // Parse API Gateway proxy request
            Map<String, Object> event = Utils.parseJson(input);
            Map<String, Object> body = Utils.extractBody(event);
            
            // Validate required fields
            if (!body.containsKey("studentId") || !body.containsKey("name")) {
                Utils.writeJsonResponse(output, 400, 
                    Utils.createErrorResponse("Missing required fields: studentId and name"));
                return;
            }
            
            String studentId = body.get("studentId").toString();
            String name = body.get("name").toString();
            
            // Get or generate timestamp
            String timestamp;
            if (body.containsKey("timestamp") && body.get("timestamp") != null) {
                timestamp = body.get("timestamp").toString();
            } else {
                timestamp = Instant.now().toString();
            }
            
            // Extract date from timestamp for partition key
            Instant instant = Instant.parse(timestamp);
            String date = DATE_FORMATTER.format(instant);
            
            // Create DynamoDB keys
            String pk = "date#" + date;
            String sk = "student#" + studentId + "#" + timestamp;
            
            // Prepare item
            Map<String, AttributeValue> item = new HashMap<>();
            item.put("PK", AttributeValue.builder().s(pk).build());
            item.put("SK", AttributeValue.builder().s(sk).build());
            item.put("studentId", AttributeValue.builder().s(studentId).build());
            item.put("name", AttributeValue.builder().s(name).build());
            item.put("timestamp", AttributeValue.builder().s(timestamp).build());
            item.put("status", AttributeValue.builder().s("Present").build());
            item.put("date", AttributeValue.builder().s(date).build());
            
            // Conditional put to avoid duplicates
            // Check if item with same PK and SK doesn't already exist
            PutItemRequest putRequest = PutItemRequest.builder()
                    .tableName(TABLE_NAME)
                    .item(item)
                    .conditionExpression("attribute_not_exists(PK) AND attribute_not_exists(SK)")
                    .build();
            
            try {
                dynamoDb.putItem(putRequest);
                
                // Success response
                Map<String, Object> successData = new HashMap<>();
                successData.put("studentId", studentId);
                successData.put("name", name);
                successData.put("timestamp", timestamp);
                successData.put("date", date);
                successData.put("status", "Present");
                
                Utils.writeJsonResponse(output, 200, 
                    Utils.createSuccessResponse("Check-in successful", successData));
                
            } catch (ConditionalCheckFailedException e) {
                // Duplicate check-in attempt
                Utils.writeJsonResponse(output, 409, 
                    Utils.createErrorResponse("Duplicate check-in: Student already checked in at this time"));
                
            } catch (DynamoDbException e) {
                context.getLogger().log("DynamoDB error: " + e.getMessage());
                Utils.writeJsonResponse(output, 500, 
                    Utils.createErrorResponse("Failed to record attendance: " + e.getMessage()));
            }
            
        } catch (Exception e) {
            context.getLogger().log("Error processing check-in: " + e.getMessage());
            Utils.writeJsonResponse(output, 500, 
                Utils.createErrorResponse("Internal server error: " + e.getMessage()));
        }
    }
}
