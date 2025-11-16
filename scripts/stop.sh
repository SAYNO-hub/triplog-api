#!/bin/bash
echo "Stopping existing triplog-api.jar"
pkill -f TripLog-0.0.1-SNAPSHOT.jar || true