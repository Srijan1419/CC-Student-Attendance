# Attendance System AWS

A serverless cloud-enabled attendance system built with AWS Lambda, API Gateway, and DynamoDB.

## Features
- **Check-in API**: POST endpoint to record student attendance
- **Report API**: GET endpoint to retrieve attendance records by date
- **QR Code Scanner**: Frontend web interface for quick check-ins
- **Dashboard**: View attendance statistics and records
- **Bulk Upload**: Utility to import attendance data from CSV

## Architecture
- **AWS Lambda**: Java 11 functions for business logic
- **API Gateway**: REST API endpoints
- **DynamoDB**: NoSQL database with PAY_PER_REQUEST billing
- **AWS SAM**: Infrastructure as Code

## Prerequisites
- Java 11 or higher
- Maven 3.6+
- AWS CLI configured with credentials
- AWS SAM CLI
- Docker (for local testing)

## Project Structure
```
attendance-system-aws/
├── README.md
├── sam-template.yaml          # AWS SAM infrastructure definition
├── pom.xml                    # Maven build configuration
├── src/main/java/com/example/attendance/
│   ├── CheckInHandler.java    # POST /checkin Lambda handler
│   ├── ReportHandler.java     # GET /attendance Lambda handler
│   └── Utils.java             # Helper utilities
├── frontend/
│   ├── index.html             # QR code scanner interface
│   └── dashboard.html         # Attendance dashboard
├── tools/
│   ├── AttendanceDataGenerator.java  # Generate sample CSV data
│   └── BulkUploader.java             # Bulk upload CSV to API
├── build_and_package.sh       # Build script
├── deploy_sam.sh              # Deployment script
├── create_dynamodb_table_awscli.sh   # Manual table creation
└── local_test.sh              # Local testing commands
```

## Quick Start

### 1. Build the Project
```bash
chmod +x build_and_package.sh
./build_and_package.sh
```

Or manually:
```bash
mvn clean package
```

The fat JAR will be created at: `target/attendance-system-1.0-SNAPSHOT.jar`

### 2. Deploy to AWS
```bash
chmod +x deploy_sam.sh
./deploy_sam.sh
```

Or manually:
```bash
sam build
sam deploy --guided
```

Follow the prompts:
- Stack Name: `attendance-system`
- AWS Region: `us-east-1` (or your preferred region)
- Confirm changes before deploy: `Y`
- Allow SAM CLI IAM role creation: `Y`
- Disable rollback: `N`
- Save arguments to configuration file: `Y`

After deployment, note the **API Gateway URL** in the outputs.

### 3. Update Frontend with API URL
Edit `frontend/index.html` and `frontend/dashboard.html`:
- Replace `<API_BASE_URL>` with your actual API Gateway URL

Edit `tools/BulkUploader.java`:
- Replace `<API_BASE_URL>` with your actual API Gateway URL
- Recompile: `javac -d . tools/BulkUploader.java`

### 4. Test the API
```bash
# Check-in a student
curl -X POST https://YOUR_API_URL/checkin \
  -H "Content-Type: application/json" \
  -d '{"studentId":"S001","name":"John Doe"}'

# Get attendance for a date
curl "https://YOUR_API_URL/attendance?date=2025-11-12"
```

## Local Testing

### Start DynamoDB Local
```bash
docker run -p 8000:8000 amazon/dynamodb-local
```

### Create Local Table
```bash
aws dynamodb create-table \
  --table-name Attendance \
  --attribute-definitions AttributeName=PK,AttributeType=S AttributeName=SK,AttributeType=S \
  --key-schema AttributeName=PK,KeyType=HASH AttributeName=SK,KeyType=RANGE \
  --billing-mode PAY_PER_REQUEST \
  --endpoint-url http://localhost:8000
```

### Start SAM Local API
```bash
sam local start-api --env-vars env.json
```

Create `env.json`:
```json
{
  "CheckInFunction": {
    "ATT_TABLE": "Attendance"
  },
  "ReportFunction": {
    "ATT_TABLE": "Attendance"
  }
}
```

### Test Locally
```bash
# Check-in
curl -X POST http://localhost:3000/checkin \
  -H "Content-Type: application/json" \
  -d '{"studentId":"S001","name":"Alice Smith"}'

# Get report
curl "http://localhost:3000/attendance?date=2025-11-12"
```

## Utilities

### Generate Sample Data
```bash
cd tools
javac AttendanceDataGenerator.java
java AttendanceDataGenerator 50 7
```
Generates `attendance_sample.csv` with 50 students over 7 days.

### Bulk Upload
```bash
cd tools
# Update API_BASE_URL in BulkUploader.java first
javac BulkUploader.java
java BulkUploader attendance_sample.csv
```

## API Reference

### POST /checkin
Record student attendance.

**Request Body:**
```json
{
  "studentId": "S001",
  "name": "John Doe",
  "timestamp": "2025-11-12T10:30:00Z"  // optional, defaults to now
}
```

**Responses:**
- `200 OK`: Check-in successful
- `409 Conflict`: Duplicate check-in
- `400 Bad Request`: Invalid input
- `500 Internal Server Error`: Server error

### GET /attendance?date=YYYY-MM-DD
Retrieve attendance records for a date.

**Query Parameters:**
- `date` (required): Date in format YYYY-MM-DD

**Response:**
```json
{
  "date": "2025-11-12",
  "records": [
    {
      "studentId": "S001",
      "name": "John Doe",
      "timestamp": "2025-11-12T10:30:00Z",
      "status": "Present"
    }
  ],
  "count": 1
}
```

**Responses:**
- `200 OK`: Records retrieved
- `400 Bad Request`: Missing date parameter
- `500 Internal Server Error`: Server error

## DynamoDB Table Schema

**Table Name:** Attendance

**Key Schema:**
- **PK** (Partition Key, String): `date#YYYY-MM-DD`
- **SK** (Sort Key, String): `student#<studentId>#<timestamp>`

**Attributes:**
- `studentId`: Student ID
- `name`: Student name
- `timestamp`: ISO-8601 timestamp
- `status`: Attendance status (Present)

## Cost Estimation
- **DynamoDB**: PAY_PER_REQUEST (~$1.25 per million writes, $0.25 per million reads)
- **Lambda**: Free tier 1M requests/month, $0.20 per 1M requests after
- **API Gateway**: $3.50 per million requests

## Cleanup
```bash
aws cloudformation delete-stack --stack-name attendance-system
```

## License
MIT
