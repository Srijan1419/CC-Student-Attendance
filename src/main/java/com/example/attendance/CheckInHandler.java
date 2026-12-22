package com.example.attendance;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Lambda handler for the student check-in endpoint.
 * POST /checkin
 *
 * Accepts JSON: { "studentId": "S001", "name": "John Doe", "timestamp": "2025-11-12T10:30:00Z" }
 * timestamp is optional and defaults to the current UTC time.
 *
 * Stored in DynamoDB with:
 * - PK: date#YYYY-MM-DD
 * - SK: student#<studentId>
 * A conditional put allows one check-in per student per day.
 *
 * Responses: 200 ok, 400 invalid input, 409 already checked in today, 500 server error.
 * Error messages from AWS or Java are logged but never returned to the caller.
 */
public class CheckInHandler implements RequestStreamHandler {

    private final DynamoDbClient dynamoDb;
    private final String tableName;

    public CheckInHandler() {
        this(Utils.getDynamoDbClient(), System.getenv("ATT_TABLE"));
    }

    CheckInHandler(DynamoDbClient dynamoDb, String tableName) {
        this.dynamoDb = dynamoDb;
        this.tableName = tableName;
    }

    @Override
    public void handleRequest(InputStream input, OutputStream output, Context context) throws IOException {
        CheckInRequest request;
        try {
            Map<String, Object> event = Utils.parseJson(input);
            request = CheckInRequest.from(Utils.extractBody(event), Instant.now());
        } catch (BadRequestException e) {
            Utils.writeJsonResponse(output, 400, Utils.createErrorResponse(e.getMessage()));
            return;
        } catch (IOException e) {
            Utils.writeJsonResponse(output, 400, Utils.createErrorResponse("Request body must be a JSON object"));
            return;
        }

        try {
            Map<String, AttributeValue> item = new HashMap<>();
            item.put("PK", AttributeValue.builder().s(request.partitionKey()).build());
            item.put("SK", AttributeValue.builder().s(request.sortKey()).build());
            item.put("studentId", AttributeValue.builder().s(request.studentId()).build());
            item.put("name", AttributeValue.builder().s(request.name()).build());
            item.put("timestamp", AttributeValue.builder().s(request.timestamp().toString()).build());
            item.put("status", AttributeValue.builder().s("Present").build());
            item.put("date", AttributeValue.builder().s(request.date()).build());

            dynamoDb.putItem(PutItemRequest.builder()
                    .tableName(tableName)
                    .item(item)
                    .conditionExpression("attribute_not_exists(PK) AND attribute_not_exists(SK)")
                    .build());

            Map<String, Object> data = new HashMap<>();
            data.put("studentId", request.studentId());
            data.put("name", request.name());
            data.put("timestamp", request.timestamp().toString());
            data.put("date", request.date());
            data.put("status", "Present");
            Utils.writeJsonResponse(output, 200, Utils.createSuccessResponse("Check-in successful", data));

        } catch (ConditionalCheckFailedException e) {
            Utils.writeJsonResponse(output, 409,
                    Utils.createErrorResponse("Duplicate check-in: student already checked in on this date"));
        } catch (Exception e) {
            context.getLogger().log("Check-in failed: " + e);
            Utils.writeJsonResponse(output, 500, Utils.createErrorResponse("Internal server error"));
        }
    }
}
