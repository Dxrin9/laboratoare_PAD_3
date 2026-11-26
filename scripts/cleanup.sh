#!/bin/bash
echo "=== Docker cleanup ==="

echo "Before:"
docker system df

echo ""
echo "Cleaning stopped containers..."
docker container prune -f

echo "Cleaning dangling images..."
docker image prune -f

echo "Cleaning build cache..."
docker builder prune -f

echo "Cleaning unused networks..."
docker network prune -f

echo ""
echo "After:"
docker system df