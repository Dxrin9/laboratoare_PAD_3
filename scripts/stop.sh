#!/bin/bash
echo "=== 🛑 Stopping Lab3 ==="
docker compose down
echo "✅ Stopped. Data preserved in volumes."
echo "   To reset completely: docker compose down -v"