#!/bin/bash
set -e

echo "=== Initializing 3 replica sets ==="

# Shard 1
echo "→ Shard 1..."
docker exec lab3-mongo1-primary mongosh --eval '
try { rs.status(); print("already init"); } catch(e) {
  rs.initiate({
    _id: "rs1",
    members: [
      { _id: 0, host: "mongo1-primary:27017", priority: 2 },
      { _id: 1, host: "mongo1-secondary:27017", priority: 1 }
    ]
  });
  print("initialized");
}
' --quiet

# Shard 2
echo "→ Shard 2..."
docker exec lab3-mongo2-primary mongosh --eval '
try { rs.status(); print("already init"); } catch(e) {
  rs.initiate({
    _id: "rs2",
    members: [
      { _id: 0, host: "mongo2-primary:27017", priority: 2 },
      { _id: 1, host: "mongo2-secondary:27017", priority: 1 }
    ]
  });
  print("initialized");
}
' --quiet

# Shard 3
echo "→ Shard 3..."
docker exec lab3-mongo3-primary mongosh --eval '
try { rs.status(); print("already init"); } catch(e) {
  rs.initiate({
    _id: "rs3",
    members: [
      { _id: 0, host: "mongo3-primary:27017", priority: 2 },
      { _id: 1, host: "mongo3-secondary:27017", priority: 1 }
    ]
  });
  print("initialized");
}
' --quiet

sleep 15

echo "=== Verification ==="
for shard in 1 2 3; do
  echo -n "Shard $shard: "
  docker exec lab3-mongo${shard}-primary mongosh --eval "rs.status().members.map(m => m.stateStr).join(', ')" --quiet
done