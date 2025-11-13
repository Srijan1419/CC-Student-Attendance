#!/bin/bash

# Create DynamoDB table using AWS CLI
# This is an alternative to creating the table via SAM template

echo "========================================="
echo "Creating DynamoDB Table"
echo "========================================="
echo ""

TABLE_NAME="Attendance"
REGION="${AWS_REGION:-us-east-1}"

echo "Table Name: $TABLE_NAME"
echo "Region: $REGION"
echo ""

# Check if table already exists
echo "Checking if table already exists..."
if aws dynamodb describe-table --table-name $TABLE_NAME --region $REGION &> /dev/null; then
    echo "⚠ Table '$TABLE_NAME' already exists in region $REGION"
    echo ""
    echo "Table details:"
    aws dynamodb describe-table --table-name $TABLE_NAME --region $REGION \
        --query 'Table.[TableName,TableStatus,ItemCount,TableSizeBytes]' \
        --output table
    echo ""
    read -p "Do you want to delete and recreate it? (yes/no): " confirm
    
    if [ "$confirm" == "yes" ]; then
        echo "Deleting table..."
        aws dynamodb delete-table --table-name $TABLE_NAME --region $REGION
        echo "Waiting for table deletion..."
        aws dynamodb wait table-not-exists --table-name $TABLE_NAME --region $REGION
        echo "✓ Table deleted"
    else
        echo "Keeping existing table. Exiting."
        exit 0
    fi
fi

echo ""
echo "Creating table..."
echo ""

aws dynamodb create-table \
    --table-name $TABLE_NAME \
    --attribute-definitions \
        AttributeName=PK,AttributeType=S \
        AttributeName=SK,AttributeType=S \
    --key-schema \
        AttributeName=PK,KeyType=HASH \
        AttributeName=SK,KeyType=RANGE \
    --billing-mode PAY_PER_REQUEST \
    --region $REGION

if [ $? -eq 0 ]; then
    echo ""
    echo "Waiting for table to become active..."
    aws dynamodb wait table-exists --table-name $TABLE_NAME --region $REGION
    
    echo ""
    echo "========================================="
    echo "✓ Table created successfully!"
    echo "========================================="
    echo ""
    echo "Table details:"
    aws dynamodb describe-table --table-name $TABLE_NAME --region $REGION \
        --query 'Table.[TableName,TableStatus,BillingModeSummary.BillingMode]' \
        --output table
    echo ""
    echo "Table ARN:"
    aws dynamodb describe-table --table-name $TABLE_NAME --region $REGION \
        --query 'Table.TableArn' \
        --output text
    echo ""
else
    echo ""
    echo "========================================="
    echo "✗ Table creation failed!"
    echo "========================================="
    echo ""
    echo "Please check the error messages above."
    exit 1
fi
