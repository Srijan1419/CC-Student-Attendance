package com.example.attendance;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lambda handler for the attendance report endpoint.
 * GET /attendance?date=YYYY-MM-DD
 *
 * Reads every page of the DynamoDB query for that date and returns all records.
 * Responses: 200 ok, 400 missing or invalid date, 500 server error (no internal details returned).
 */
public class ReportHandler implements RequestStreamHandler {

    private final DynamoDbClient dynamoDb;
    private final String tableName;

    public ReportHandler() {
        this(Utils.getDynamoDbClient(), System.getenv("ATT_TABLE"));
    }

    ReportHandler(DynamoDbClient dynamoDb, String tableName) {
        this.dynamoDb = dynamoDb;
        this.tableName = tableName;
    }

    @Override
    public void handleRequest(InputStream input, OutputStream output, Context context) throws IOException {
        String date;
        try {
            Map<String, Object> event = Utils.parseJson(input);
            date = validDate(Utils.extractQueryParams(event).get("date"));
        } catch (BadRequestException e) {
            Utils.writeJsonResponse(output, 400, Utils.createErrorResponse(e.getMessage()));
            return;
        } catch (IOException e) {
            Utils.writeJsonResponse(output, 400, Utils.createErrorResponse("Request must be valid JSON"));
            return;
        }

        try {
            List<Map<String, Object>> records = new ArrayList<>();
            Map<String, AttributeValue> startKey = null;
            do {
                QueryRequest.Builder query = QueryRequest.builder()
                        .tableName(tableName)
                        .keyConditionExpression("PK = :pk")
                        .expressionAttributeValues(Map.of(
                                ":pk", AttributeValue.builder().s("date#" + date).build()));
                if (startKey != null && !startKey.isEmpty()) {
                    query.exclusiveStartKey(startKey);
                }
                QueryResponse page = dynamoDb.query(query.build());
                for (Map<String, AttributeValue> item : page.items()) {
                    records.add(toRecord(item));
                }
                startKey = page.hasLastEvaluatedKey() ? page.lastEvaluatedKey() : null;
            } while (startKey != null && !startKey.isEmpty());

            Map<String, Object> responseData = new HashMap<>();
            responseData.put("date", date);
            responseData.put("records", records);
            responseData.put("count", records.size());
            Utils.writeJsonResponse(output, 200, responseData);

        } catch (Exception e) {
            context.getLogger().log("Report failed: " + e);
            Utils.writeJsonResponse(output, 500, Utils.createErrorResponse("Internal server error"));
        }
    }

    /** Returns the date if it is a real calendar date in YYYY-MM-DD form. */
    static String validDate(String date) {
        if (date == null || date.isEmpty()) {
            throw new BadRequestException("Missing required query parameter: date (format: YYYY-MM-DD)");
        }
        if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new BadRequestException("Invalid date format. Use YYYY-MM-DD");
        }
        try {
            LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Invalid date. Use a real calendar date in YYYY-MM-DD");
        }
        return date;
    }

    private static Map<String, Object> toRecord(Map<String, AttributeValue> item) {
        Map<String, Object> record = new HashMap<>();
        for (String field : new String[] {"studentId", "name", "timestamp", "status"}) {
            if (item.containsKey(field)) {
                record.put(field, item.get(field).s());
            }
        }
        return record;
    }
}
