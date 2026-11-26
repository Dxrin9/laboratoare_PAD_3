#!/bin/bash
set -e

echo "Waiting for MongoDB instances..."
sleep 10

echo "Initializing replica set..."
docker exec lab3-mongo1 mongosh --eval '
rs.initiate({
  _id: "rs0",
  members: [
    { _id: 0, host: "mongo1:27017", priority: 2 },
    { _id: 1, host: "mongo2:27017", priority: 1 },
    { _id: 2, host: "mongo3:27017", priority: 1 }
  ]
})
'

echo "Waiting for replica set to elect primary..."
sleep 5

echo "Checking status..."
docker exec lab3-mongo1 mongosh --eval 'rs.status()'