#!/bin/bash
echo "=== 🧪 Testing system ==="

echo "1. MongoDB replica set:"
docker exec lab3-mongo1 mongosh --eval "rs.status().members.map(m => m.stateStr).join(', ')" --quiet

echo ""
echo "2. Discovery instances:"
curl -s http://localhost:8761/registry/services/dw | python3 -m json.tool

echo ""
echo "3. Proxy health:"
curl -s http://localhost:8080/health

echo ""
echo "4. Cache stats:"
curl -s http://localhost:8080/cache/stats

echo ""
echo "5. Circuit breakers:"
curl -s http://localhost:8080/circuit/status | python3 -m json.tool

echo ""
echo "6. Metrics (p50/p95/p99):"
curl -s http://localhost:8080/metrics | python3 -c "
import sys, json
d = json.load(sys.stdin)
g = d['requests']['global']
print(f'   p50={g[\"p50\"]}ms, p95={g[\"p95\"]}ms, p99={g[\"p99\"]}ms')
print(f'   total={d[\"requests\"][\"totalRequests\"]}, errors={d[\"requests\"][\"errorRate\"]}%')
"

echo ""
echo "7. Test CRUD:"
POST_ID=$(curl -s -X POST http://localhost:8080/api/posts \
  -H "Content-Type: application/json" \
  -d '{"userId":"test","text":"Test from script"}' | \
  python3 -c "import sys,json; print(json.load(sys.stdin).get('id',''))" 2>/dev/null)

if [ -n "$POST_ID" ]; then
    echo "   ✅ Created post: $POST_ID"
    curl -s http://localhost:8080/api/posts/$POST_ID | head -c 100
    echo ""
else
    echo "   ❌ Failed to create post"
fi