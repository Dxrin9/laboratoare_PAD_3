#!/bin/bash
echo "=== 🔄 Full reset (all data will be lost!) ==="
read -p "Are you sure? (yes/no): " confirm
if [ "$confirm" != "yes" ]; then
    echo "Aborted."
    exit 0
fi

docker compose down -v
docker system prune -f
echo "✅ Reset complete. Run ./scripts/start.sh to start fresh."