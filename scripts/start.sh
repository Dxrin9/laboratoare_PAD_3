#!/bin/bash
set -e

echo "=== 🚀 Starting Lab3 Distributed System ==="

# 1. Pornește infrastructura (MongoDB + Redis)
echo "→ Starting infrastructure..."
docker compose up -d mongo1 mongo2 mongo3 redis
sleep 10

# 2. Inițializează replica set-ul (dacă nu e deja)
echo "→ Initializing MongoDB replica set..."
docker exec lab3-mongo1 mongosh --eval '
try {
  rs.status();
  print("✅ Replica set already initialized");
} catch(e) {
  rs.initiate({
    _id: "rs0",
    members: [
      { _id: 0, host: "mongo1:27017", priority: 2 },
      { _id: 1, host: "mongo2:27017", priority: 1 },
      { _id: 2, host: "mongo3:27017", priority: 1 }
    ]
  });
  print("✅ Replica set initialized");
}
' --quiet

sleep 15

# 3. Pornește restul serviciilor
echo "→ Starting all services..."
docker compose up -d

# 4. Așteaptă DW-urile (60-80s)
echo "→ Waiting for DW services (90s)..."
sleep 90

# 5. Verificare
echo ""
echo "=== ✅ Verification ==="
echo -n "MongoDB: "
docker exec lab3-mongo1 mongosh --eval "rs.status().members.map(m => m.stateStr).join(', ')" --quiet

echo -n "Discovery: "
curl -s http://localhost:8761/registry/services/dw | python3 -c "import sys,json; print(f'{len(json.load(sys.stdin))} DW instances')"

echo -n "Proxy: "
curl -s http://localhost:8080/health

echo ""
echo "=== 🎉 Open http://localhost:3000 ==="