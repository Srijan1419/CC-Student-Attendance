import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Bulk uploader utility to upload attendance records from CSV to the API.
 * Usage: java BulkUploader <csvFile>
 * Example: java BulkUploader attendance_sample.csv
 * 
 * CSV format: date,studentId,name,timestamp,status
 * 
 * TODO: Update API_BASE_URL with your actual API Gateway URL after deployment
 */
public class BulkUploader {
    
    // TODO: Replace with your actual API Gateway URL after deployment
    private static final String API_BASE_URL = "<API_BASE_URL>";
    private static final String CHECK_IN_ENDPOINT = API_BASE_URL + "/checkin";
    
    private static int successCount = 0;
    private static int failureCount = 0;
    private static int duplicateCount = 0;
    
    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Usage: java BulkUploader <csvFile>");
            System.out.println("Example: java BulkUploader attendance_sample.csv");
            System.exit(1);
        }
        
        String csvFile = args[0];
        
        if (API_BASE_URL.equals("<API_BASE_URL>")) {
            System.err.println("ERROR: Please update API_BASE_URL in BulkUploader.java with your actual API Gateway URL");
            System.err.println("Find it in the AWS CloudFormation stack outputs after deployment");
            System.exit(1);
        }
        
        System.out.println("Starting bulk upload from: " + csvFile);
        System.out.println("API Endpoint: " + CHECK_IN_ENDPOINT);
        System.out.println("-------------------------------------------");
        
        uploadFromCSV(csvFile);
        
        System.out.println("-------------------------------------------");
        System.out.println("Bulk upload completed!");
        System.out.println("✓ Success: " + successCount);
        System.out.println("⚠ Duplicates: " + duplicateCount);
        System.out.println("✗ Failures: " + failureCount);
        System.out.println("Total processed: " + (successCount + duplicateCount + failureCount));
    }
    
    private static void uploadFromCSV(String csvFile) {
        try (BufferedReader reader = new BufferedReader(new FileReader(csvFile))) {
            String line;
            boolean isFirstLine = true;
            int lineNumber = 0;
            
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                
                // Skip header row
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                
                // Parse CSV line
                String[] fields = line.split(",");
                
                if (fields.length < 4) {
                    System.out.println("Line " + lineNumber + ": Skipping invalid row");
                    failureCount++;
                    continue;
                }
                
                String date = fields[0];
                String studentId = fields[1];
                String name = fields[2];
                String timestamp = fields[3];
                
                // Upload to API
                uploadRecord(studentId, name, timestamp, lineNumber);
                
                // Small delay to avoid overwhelming the API
                try {
                    Thread.sleep(100); // 100ms delay between requests
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            
        } catch (IOException e) {
            System.err.println("Error reading CSV file: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private static void uploadRecord(String studentId, String name, String timestamp, int lineNumber) {
        try {
            URL url = new URL(CHECK_IN_ENDPOINT);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            
            // Set request method and headers
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);
            
            // Create JSON payload
            String jsonPayload = String.format(
                "{\"studentId\":\"%s\",\"name\":\"%s\",\"timestamp\":\"%s\"}",
                studentId, name, timestamp
            );
            
            // Send request
            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = jsonPayload.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }
            
            // Get response
            int responseCode = conn.getResponseCode();
            
            if (responseCode == 200) {
                System.out.println("Line " + lineNumber + ": ✓ " + studentId + " - " + name);
                successCount++;
            } else if (responseCode == 409) {
                System.out.println("Line " + lineNumber + ": ⚠ " + studentId + " - Duplicate");
                duplicateCount++;
            } else {
                System.out.println("Line " + lineNumber + ": ✗ " + studentId + " - Error " + responseCode);
                failureCount++;
            }
            
            conn.disconnect();
            
        } catch (IOException e) {
            System.out.println("Line " + lineNumber + ": ✗ " + studentId + " - Network error: " + e.getMessage());
            failureCount++;
        }
    }
}
