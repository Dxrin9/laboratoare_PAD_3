#!/bin/bash
set -e

echo "=== Docker cleanup ==="
docker compose down -v

echo "=== Starting infrastructure ==="
docker compose up -d mongo1 mongo2 mongo3 redis
sleep 15

echo "=== Initializing replica set ==="
docker exec lab3-mongo1 mongosh --eval '
rs.initiate({
  _id: "rs0",
  members: [
    { _id: 0, host: "mongo1:27017", priority: 2 },
    { _id: 1, host: "mongo2:27017", priority: 1 },
    { _id: 2, host: "mongo3:27017", priority: 1 }
  ]
})
' --quiet

echo "=== Waiting for primary ==="
sleep 15
docker exec lab3-mongo1 mongosh --eval "rs.status().members.map(m => ({name: m.name, state: m.stateStr}))" --quiet

echo "=== Starting services ==="
docker compose up -d
sleep 90

echo "=== Verifying ==="
echo "Discovery instances:"
curl -s http://localhost:8761/registry/services/dw | python3 -c "import sys,json; print(f'{len(json.load(sys.stdin))} instances')"

echo "Proxy health:"
curl -s http://localhost:8080/health

echo ""
echo "=== Done! Open http://localhost:3000 ==="