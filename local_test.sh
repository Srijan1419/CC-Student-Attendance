#!/bin/bash

# Local testing script for Attendance System
# Runs DynamoDB Local and SAM Local API

echo "========================================="
echo "Local Testing Setup"
echo "========================================="
echo ""

# Check if Docker is running
if ! docker info &> /dev/null; then
    echo "ERROR: Docker is not running or not installed"
    echo "Please start Docker and try again"
    exit 1
fi

echo "✓ Docker is running"
echo ""

# Check if JAR file exists
if [ ! -f "target/attendance-system-1.0-SNAPSHOT.jar" ]; then
    echo "ERROR: JAR file not found!"
    echo "Please run ./build_and_package.sh first"
    exit 1
fi

echo "✓ JAR file found"
echo ""

echo "========================================="
echo "Step 1: Start DynamoDB Local"
echo "========================================="
echo ""
echo "Starting DynamoDB Local on port 8000..."
echo "(Press Ctrl+C to stop DynamoDB Local later)"
echo ""

# Check if DynamoDB Local container is already running
if docker ps | grep -q amazon/dynamodb-local; then
    echo "⚠ DynamoDB Local is already running"
    echo ""
else
    echo "Run this command in a separate terminal:"
    echo ""
    echo "  docker run -p 8000:8000 amazon/dynamodb-local"
    echo ""
    read -p "Press Enter once DynamoDB Local is running..."
fi

echo ""
echo "========================================="
echo "Step 2: Create Local DynamoDB Table"
echo "========================================="
echo ""

aws dynamodb create-table \
    --table-name Attendance \
    --attribute-definitions \
        AttributeName=PK,AttributeType=S \
        AttributeName=SK,AttributeType=S \
    --key-schema \
        AttributeName=PK,KeyType=HASH \
        AttributeName=SK,KeyType=RANGE \
    --billing-mode PAY_PER_REQUEST \
    --endpoint-url http://localhost:8000 \
    2>&1

if [ $? -eq 0 ]; then
    echo "✓ Local table created successfully"
else
    echo "⚠ Table might already exist (this is OK)"
fi

echo ""
echo "Verifying table..."
aws dynamodb list-tables --endpoint-url http://localhost:8000

echo ""
echo "========================================="
echo "Step 3: Create env.json for SAM Local"
echo "========================================="
echo ""

cat > env.json << 'EOF'
{
  "CheckInFunction": {
    "ATT_TABLE": "Attendance",
    "AWS_REGION": "us-east-1"
  },
  "ReportFunction": {
    "ATT_TABLE": "Attendance",
    "AWS_REGION": "us-east-1"
  }
}
EOF

echo "✓ Created env.json"
echo ""

echo "========================================="
echo "Step 4: Start SAM Local API"
echo "========================================="
echo ""
echo "Starting SAM Local API on http://localhost:3000"
echo "(This will run in the foreground - press Ctrl+C to stop)"
echo ""
echo "After it starts, test with:"
echo ""
echo "  # Check-in a student"
echo "  curl -X POST http://localhost:3000/checkin \\"
echo "    -H \"Content-Type: application/json\" \\"
echo "    -d '{\"studentId\":\"S001\",\"name\":\"Alice Smith\"}'"
echo ""
echo "  # Get attendance report"
echo "  curl \"http://localhost:3000/attendance?date=$(date +%Y-%m-%d)\""
echo ""
echo "========================================="
echo ""

sam local start-api --env-vars env.json
