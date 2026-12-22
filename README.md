# Attendance System AWS

A college project: a serverless attendance system built with AWS Lambda (Java 21), API Gateway and DynamoDB, with two plain HTML pages as the front end.

**Status: a learning project with no authentication yet.** Anyone who knows the API URL can record check-ins and read attendance. Do not use it with real student data. **Not redeployed to AWS after these changes.** The 13 unit tests use a mocked database (Mockito), not a real DynamoDB table, so nothing here has been checked against real AWS.

## What works
- **Check-in API** (`POST /checkin`): validates input and records one check-in per student per day.
- **Report API** (`GET /attendance?date=YYYY-MM-DD`): returns every record for the date, reading all pages of DynamoDB results.
- **QR code scanner page** (`frontend/index.html`) and **dashboard page** (`frontend/dashboard.html`). Student data is shown with `textContent`, never as HTML.
- **Tools**: a sample data generator and a CSV bulk uploader.

## What does not work yet
- No authentication or authorisation, and CORS allows any origin.
- No rate limiting, and a caller can send any timestamp, so they can check in for another date.
- The front end has no automated tests.
- The API URL placeholder `<API_BASE_URL>` must be edited by hand in three files after deploying.

## Architecture
- **AWS Lambda**: Java 21 functions for business logic
- **API Gateway**: REST API endpoints
- **DynamoDB**: NoSQL database with PAY_PER_REQUEST billing
- **AWS SAM**: Infrastructure as Code

## Prerequisites
- Java 21 or higher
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

A student can check in once per UTC day. `studentId` must be 1 to 32 letters, digits, `_` or `-`. `name` must be 1 to 100 characters. `timestamp` must be ISO-8601 if given.

**Responses:**
- `200 OK`: Check-in successful
- `409 Conflict`: This student already checked in on that date
- `400 Bad Request`: Invalid input, with a message saying what is wrong
- `500 Internal Server Error`: Server error. The body says only "Internal server error"; details go to the Lambda logs.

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
- `400 Bad Request`: Missing, badly formatted or impossible date
- `500 Internal Server Error`: Server error

## DynamoDB Table Schema

**Table Name:** Attendance

**Key Schema:**
- **PK** (Partition Key, String): `date#YYYY-MM-DD`
- **SK** (Sort Key, String): `student#<studentId>` (no timestamp, so there is one item per student per day)

**Attributes:**
- `studentId`: Student ID
- `name`: Student name
- `timestamp`: ISO-8601 timestamp
- `status`: Attendance status (Present)

## Tests

```bash
mvn clean package   # compiles, runs the 13 unit tests, builds the JAR
```

The tests cover input validation, the one-check-in-per-day key, the 400, 409 and 500 responses (including that error details are not returned), and reading more than one page of results. They use a mocked DynamoDB client, so they need no AWS account.

## Upgrading an existing table

The sort key changed from `student#<id>#<timestamp>` to `student#<id>`. Records written by the old version are not found as duplicates by the new one. For a demo table, delete it and let SAM recreate it.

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
