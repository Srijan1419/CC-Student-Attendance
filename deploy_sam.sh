#!/bin/bash

# AWS SAM deployment script for Attendance System

echo "========================================="
echo "Deploying Attendance System to AWS"
echo "========================================="
echo ""

# Check if AWS SAM CLI is installed
if ! command -v sam &> /dev/null; then
    echo "ERROR: AWS SAM CLI is not installed or not in PATH"
    echo "Please install AWS SAM CLI and try again"
    echo "Installation guide: https://docs.aws.amazon.com/serverless-application-model/latest/developerguide/install-sam-cli.html"
    exit 1
fi

# Check if AWS CLI is configured
if ! aws sts get-caller-identity &> /dev/null; then
    echo "ERROR: AWS CLI is not configured or credentials are invalid"
    echo "Please run 'aws configure' to set up your credentials"
    exit 1
fi

echo "AWS Account Information:"
aws sts get-caller-identity
echo ""

# Check if JAR file exists
if [ ! -f "target/attendance-system-1.0-SNAPSHOT.jar" ]; then
    echo "ERROR: JAR file not found!"
    echo "Please run ./build_and_package.sh first"
    exit 1
fi

echo "Building SAM application..."
echo ""

sam build

if [ $? -ne 0 ]; then
    echo ""
    echo "SAM build failed! Please check the errors above."
    exit 1
fi

echo ""
echo "========================================="
echo "Starting SAM deployment (guided mode)"
echo "========================================="
echo ""
echo "You will be prompted for deployment configuration:"
echo "  - Stack Name: attendance-system (recommended)"
echo "  - AWS Region: your preferred region (e.g., us-east-1)"
echo "  - Confirm changes before deploy: Y"
echo "  - Allow SAM CLI IAM role creation: Y"
echo "  - Disable rollback: N"
echo "  - Save arguments to configuration file: Y"
echo ""

sam deploy --guided

if [ $? -eq 0 ]; then
    echo ""
    echo "========================================="
    echo "✓ Deployment successful!"
    echo "========================================="
    echo ""
    echo "Your API Gateway URL is shown above in the 'Outputs' section."
    echo ""
    echo "Next steps:"
    echo "  1. Copy the API Gateway URL from the outputs"
    echo "  2. Update frontend/index.html - replace <API_BASE_URL>"
    echo "  3. Update frontend/dashboard.html - replace <API_BASE_URL>"
    echo "  4. Update tools/BulkUploader.java - replace <API_BASE_URL>"
    echo "  5. Open frontend/index.html in a browser to test"
    echo ""
else
    echo ""
    echo "========================================="
    echo "✗ Deployment failed!"
    echo "========================================="
    echo ""
    echo "Please check the error messages above."
    exit 1
fi
