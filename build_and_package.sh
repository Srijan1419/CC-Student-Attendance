#!/bin/bash

# Build and package script for Attendance System
# Compiles Java code and creates fat JAR for AWS Lambda deployment

echo "========================================="
echo "Building Attendance System AWS"
echo "========================================="
echo ""

# Check if Maven is installed
if ! command -v mvn &> /dev/null; then
    echo "ERROR: Maven is not installed or not in PATH"
    echo "Please install Maven 3.6+ and try again"
    exit 1
fi

echo "Maven version:"
mvn --version
echo ""

# Clean and package
echo "Running: mvn clean package"
echo ""

mvn clean package

if [ $? -eq 0 ]; then
    echo ""
    echo "========================================="
    echo "✓ Build successful!"
    echo "========================================="
    echo ""
    echo "Fat JAR location:"
    echo "  target/attendance-system-1.0-SNAPSHOT.jar"
    echo ""
    echo "JAR size:"
    ls -lh target/attendance-system-1.0-SNAPSHOT.jar | awk '{print "  " $5}'
    echo ""
    echo "Next steps:"
    echo "  1. Deploy to AWS: ./deploy_sam.sh"
    echo "  2. Or test locally: ./local_test.sh"
    echo ""
else
    echo ""
    echo "========================================="
    echo "✗ Build failed!"
    echo "========================================="
    echo ""
    echo "Please check the error messages above and fix any issues."
    exit 1
fi
