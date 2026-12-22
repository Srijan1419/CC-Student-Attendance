package com.example.attendance;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class HandlerTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private DynamoDbClient db;
    private Context context;

    @BeforeEach
    void setUp() {
        db = mock(DynamoDbClient.class);
        context = mock(Context.class);
        when(context.getLogger()).thenReturn(mock(LambdaLogger.class));
    }

    private Map<String, Object> run(com.amazonaws.services.lambda.runtime.RequestStreamHandler handler, String event)
            throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        handler.handleRequest(new ByteArrayInputStream(event.getBytes(StandardCharsets.UTF_8)), out, context);
        return JSON.readValue(out.toByteArray(), Map.class);
    }

    private static String checkInEvent(String body) throws Exception {
        return JSON.writeValueAsString(Map.of("body", body));
    }

    @Test
    void checkInSucceeds() throws Exception {
        Map<String, Object> r = run(new CheckInHandler(db, "T"),
                checkInEvent("{\"studentId\":\"S001\",\"name\":\"Alice\",\"timestamp\":\"2025-11-12T10:30:00Z\"}"));
        assertEquals(200, r.get("statusCode"));
        verify(db).putItem(any(PutItemRequest.class));
    }

    @Test
    void duplicateCheckInReturns409() throws Exception {
        when(db.putItem(any(PutItemRequest.class))).thenThrow(ConditionalCheckFailedException.builder().build());
        Map<String, Object> r = run(new CheckInHandler(db, "T"),
                checkInEvent("{\"studentId\":\"S001\",\"name\":\"Alice\"}"));
        assertEquals(409, r.get("statusCode"));
    }

    @Test
    void badInputReturns400AndNeverTouchesTheDatabase() throws Exception {
        String[] bodies = {
                "{\"studentId\":\"S001\"}", "{\"studentId\":\"a b\",\"name\":\"Alice\"}",
                "{\"studentId\":\"S001\",\"name\":\"Alice\",\"timestamp\":\"nope\"}", "not json", "[1,2]"};
        for (String body : bodies) {
            Map<String, Object> r = run(new CheckInHandler(db, "T"), checkInEvent(body));
            assertEquals(400, r.get("statusCode"), body);
        }
        verifyNoInteractions(db);
    }

    @Test
    void serverErrorDoesNotLeakTheExceptionMessage() throws Exception {
        when(db.putItem(any(PutItemRequest.class)))
                .thenThrow(AwsServiceException.builder().message("secret table arn:aws:dynamodb:xyz").build());
        Map<String, Object> r = run(new CheckInHandler(db, "T"),
                checkInEvent("{\"studentId\":\"S001\",\"name\":\"Alice\"}"));
        assertEquals(500, r.get("statusCode"));
        assertFalse(((String) r.get("body")).contains("secret"));
        assertTrue(((String) r.get("body")).contains("Internal server error"));
    }

    @Test
    void reportReadsEveryPage() throws Exception {
        Map<String, AttributeValue> key = Map.of("PK", AttributeValue.builder().s("date#2025-11-12").build(),
                "SK", AttributeValue.builder().s("student#S001").build());
        QueryResponse page1 = QueryResponse.builder()
                .items(List.of(Map.of("studentId", AttributeValue.builder().s("S001").build())))
                .lastEvaluatedKey(key).build();
        QueryResponse page2 = QueryResponse.builder()
                .items(List.of(Map.of("studentId", AttributeValue.builder().s("S002").build()))).build();
        when(db.query(any(QueryRequest.class))).thenReturn(page1, page2);

        Map<String, Object> r = run(new ReportHandler(db, "T"),
                JSON.writeValueAsString(Map.of("queryStringParameters", Map.of("date", "2025-11-12"))));
        assertEquals(200, r.get("statusCode"));
        Map<String, Object> body = JSON.readValue((String) r.get("body"), Map.class);
        assertEquals(2, body.get("count"));
        verify(db, times(2)).query(any(QueryRequest.class));
    }

    @Test
    void reportRejectsMissingAndImpossibleDates() throws Exception {
        for (String event : new String[] {"{}", "{\"queryStringParameters\":{\"date\":\"2025-13-45\"}}",
                "{\"queryStringParameters\":{\"date\":\"abc\"}}"}) {
            assertEquals(400, run(new ReportHandler(db, "T"), event).get("statusCode"), event);
        }
        verifyNoInteractions(db);
    }
}
