# Lab3 — Sistem Distribuit cu Cache, Load Balancing și Reziliență

Acest proiect implementează un sistem distribuit de tip microservicii, cu accent pe caching, load balancing, sharding și reziliență (circuit breaker, retry, rate limiting). Include un **Smart Proxy** (API Gateway), un **Data Warehouse** distribuit pe 3 blocuri (fiecare cu MongoDB Primary + Secondary), un **UI Dashboard** pentru monitorizare și o mini-aplicație tip Instagram pentru simularea utilizatorilor reali.

---

## Cuprins

1. [Arhitectura sistemului](#1-arhitectura-sistemului)
2. [Tehnologii folosite](#2-tehnologii-folosite)
3. [Structura proiectului](#3-structura-proiectului)
4. [Cum rulezi proiectul](#4-cum-rulezi-proiectul)
5. [Endpoints API](#5-endpoints-api)
6. [Caracteristici implementate](#6-caracteristici-implementate)
7. [Demonstrații](#7-demonstrații)
8. [Scripturi utile](#8-scripturi-utile)
9. [Kubernetes (bonus)](#9-kubernetes-bonus)
10. [Trade-off-uri și concluzii](#10-trade-off-uri-și-concluzii)
11. [Autor](#11-autor)
12. [Bibliografie](#12-bibliografie)

---

## 1. Arhitectura sistemului

```text
┌─────────────────────────────────────────────────────────────────┐
│                         CLIENT / UI                             │
│           (http://localhost:3000)  +  /instagram                │
└────────────────────────────┬────────────────────────────────────┘
                             │ HTTP (JSON/XML)
                             ▼
┌─────────────────────────────────────────────────────────────────┐
│                      SMART PROXY (:8080)                        │
│  ┌────────────┐ ┌────────────┐ ┌────────────┐ ┌──────────────┐  │
│  │ Rate       │ │ Cache      │ │ Priority   │ │ Metrics      │  │
│  │ Limiter    │ │ (Redis)    │ │ Queue      │ │ (p50/p95/p99)│  │
│  └────────────┘ └────────────┘ └────────────┘ └──────────────┘  │
│  ┌────────────┐ ┌────────────┐ ┌────────────┐ ┌──────────────┐  │
│  │ Circuit    │ │ Retry +    │ │ Shard      │ │ Format       │  │
│  │ Breaker    │ │ Backoff    │ │ Router     │ │ Adapter      │  │
│  └────────────┘ └────────────┘ └────────────┘ └──────────────┘  │
└───────┬─────────────────┬─────────────────┬─────────────────────┘
        │                 │                 │
        ▼                 ▼                 ▼
┌───────────────────┐ ┌───────────────────┐ ┌───────────────────┐
│   BLOC #1         │ │   BLOC #2         │ │   BLOC #3         │
│  dw-1 (primary)   │ │  dw-3 (primary)   │ │  dw-5 (primary)   │
│  dw-2 (secondary) │ │  dw-4 (secondary) │ │  dw-6 (secondary) │
│  mongo1 (RS)      │ │  mongo2 (RS)      │ │  mongo3 (RS)      │
└───────────────────┘ └───────────────────┘ └───────────────────┘

┌───────────────────┐ ┌──────────────────────┐ ┌─────────────────┐
│ DISCOVERY (:8761) │ │ SYNC SERVICE (:8090) │ │ REDIS (:6379)   │
└───────────────────┘ └──────────────────────┘ └─────────────────┘
```

### Fluxul unui request

1. **Client** → trimite request HTTP la Smart Proxy (`:8080`).
2. **Proxy** → verifică cache-ul (Redis). Dacă e HIT, returnează instant.
3. Dacă e MISS → calculează shard-ul (după `userId`) și trimite la blocul corespunzător.
4. **DW** → scrie/citește în MongoDB-ul propriu (Primary pentru scriere, Secondary pentru citire).
5. Răspunsul merge înapoi la client, trecând prin circuit breaker, retry și metrici.

---

## 2. Tehnologii folosite

| Componentă | Tehnologie | Versiune |
| --- | --- | --- |
| Limbaj | Java | 17 |
| Framework | Spring Boot | 3.2.12 |
| Build | Maven | 3.9+ |
| Baze de date | MongoDB | 7 |
| Cache | Redis | 7 |
| Containerizare | Docker + Docker Compose | 24.x / v2 |
| Orchestrare | Kubernetes (Minikube) | opțional |
| UI | HTML + CSS + JS vanilla | - |
| XML/JSON | Jackson (JSON + XML) | - |

---

## 3. Structura proiectului

```text
lab3-distributed-system/
├── common/                    # DTO-uri, adapter JSON/XML, utilitare
│   ├── dto/
│   │   ├── PostDto.java
│   │   └── UserDto.java
│   └── adapter/
│       └── FormatAdapter.java
│
├── dw-service/                # Data Warehouse (API CRUD)
│   ├── controller/
│   │   ├── PostController.java
│   │   ├── UserController.java
│   │   ├── HealthController.java
│   │   └── SyncController.java
│   ├── service/
│   │   ├── PostService.java
│   │   ├── ChangelogService.java
│   │   └── WebhookNotifier.java
│   ├── repository/
│   │   ├── PostRepository.java
│   │   ├── UserRepository.java
│   │   └── ChangelogRepository.java
│   ├── model/
│   │   ├── Post.java
│   │   ├── User.java
│   │   └── ChangelogEntry.java
│   └── config/
│       └── DiscoveryClient.java
│
├── smart-proxy/               # API Gateway (cache, LB, reziliență)
│   ├── controller/
│   │   ├── ProxyController.java
│   │   ├── AdminController.java
│   │   ├── MetricsController.java
│   │   └── HealthController.java
│   ├── cache/                 # Cache Redis
│   ├── balancer/              # Round-Robin
│   ├── resilience/            # Circuit Breaker, Retry, Rate Limiting
│   ├── priority/              # Priority Queue (FIFO + Aging)
│   ├── discovery/             # Service Discovery Client
│   ├── shard/                 # Shard Router
│   ├── forward/               # Forwarding Service
│   ├── metrics/               # Metrici p50/p95/p99
│   └── adapter/               # Format Adapter JSON/XML
│
├── discovery-service/         # Registru de servicii
│   ├── controller/
│   │   └── RegistryController.java
│   ├── service/
│   │   └── RegistryService.java
│   └── model/
│       └── ServiceInstance.java
│
├── sync-service/              # Pull/Push pentru sincronizare
│   └── PullScheduler.java
│
├── ui/                        # Dashboard + Instagram
│   ├── index.html             # Dashboard metrici
│   ├── app.js
│   ├── style.css
│   ├── nginx.conf
│   └── instagram/             # Mini-aplicație Instagram
│       ├── index.html
│       ├── app.js
│       └── style.css
│
├── k8s/                       # Manifeste Kubernetes (opțional)
│   ├── namespace.yaml
│   ├── mongo-shard1.yaml
│   ├── mongo-shard2.yaml
│   ├── mongo-shard3.yaml
│   ├── redis.yaml
│   ├── discovery.yaml
│   ├── dw.yaml
│   ├── smart-proxy.yaml
│   ├── sync-service.yaml
│   └── ui.yaml
│
├── scripts/                   # Scripturi de management
│   ├── init-shards.sh         # Inițializează replica set-uri
│   ├── start.sh               # Pornește tot
│   ├── stop.sh                # Oprește tot
│   ├── reset.sh               # Reset complet
│   ├── test.sh                # Teste rapide
│   └── cleanup.sh             # Curățenie Docker
│
├── docker-compose.yml
├── pom.xml
└── README.md
```

---

## 4. Cum rulezi proiectul

### Cerințe preliminare

- Java 17 (JDK)
- Maven 3.9+
- Docker + Docker Compose
- Git (opțional)

### Pași

**1. Clonează repository-ul**

```bash
git clone https://github.com/<username>/lab3-distributed-system.git
cd lab3-distributed-system
```

**2. Build local (verifică compilarea)**

```bash
mvn clean install -DskipTests
```

**3. Pornește infrastructura (MongoDB + Redis)**

```bash
docker compose up -d mongo1-primary mongo1-secondary \
                     mongo2-primary mongo2-secondary \
                     mongo3-primary mongo3-secondary redis
sleep 20
```

**4. Inițializează replica set-urile**

```bash
chmod +x scripts/init-shards.sh
./scripts/init-shards.sh
```

Verifică rezultatul:

```text
Shard 1: PRIMARY, SECONDARY
Shard 2: PRIMARY, SECONDARY
Shard 3: PRIMARY, SECONDARY
```

**5. Pornește restul serviciilor**

```bash
docker compose up -d
sleep 120
```

**6. Verifică că totul e UP**

```bash
# Toate containerele
docker compose ps

# Health proxy
curl http://localhost:8080/health
# → {"healthyBackends":6,"status":"UP"}

# Discovery
curl http://localhost:8761/registry/services/dw | python3 -c "import sys,json; print(f'{len(json.load(sys.stdin))} DW instances')"
# → 6 DW instances
```

**7. Accesează UI**

- Dashboard: <http://localhost:3000>
- Instagram: <http://localhost:3000/instagram>

---

## 5. Endpoints API

### CRUD Posts

| Metodă | Endpoint | Descriere |
| --- | --- | --- |
| POST | `/api/posts` | Creează postare |
| GET | `/api/posts/{id}` | Citește postare |
| GET | `/api/posts?userId=X` | Listează postările unui user |
| GET | `/api/posts` | Feed global (broadcast) |
| PUT | `/api/posts/{id}` | Înlocuiește postare |
| PATCH | `/api/posts/{id}/like` | Like (increment atomic) |
| DELETE | `/api/posts/{id}` | Șterge postare |

### CRUD Users

| Metodă | Endpoint | Descriere |
| --- | --- | --- |
| POST | `/api/users` | Creează user |
| GET | `/api/users` | Listează useri (broadcast) |
| GET | `/api/users/{id}` | Citește user |

### Admin și monitorizare

| Metodă | Endpoint | Descriere |
| --- | --- | --- |
| GET | `/health` | Health check (proxy) |
| GET | `/metrics` | Metrici p50/p95/p99 |
| GET | `/cache/stats` | Cache hit ratio |
| DELETE | `/cache/flush` | Golește cache-ul |
| GET | `/circuit/status` | Stare circuite |
| POST | `/admin/circuit/{id}/open` | Forțează circuit OPEN |
| POST | `/admin/circuit/{id}/close` | Forțează circuit CLOSED |
| GET | `/admin/backends` | Listă backend-uri |

### Sync

| Metodă | Endpoint | Descriere |
| --- | --- | --- |
| GET | `/sync/updates?since=X` | Modificări de la timestamp |
| GET | `/sync/updates/posts?since=X` | Doar posts |
| POST | `/sync/subscribe` | Abonare webhook (PUSH) |
| DELETE | `/sync/subscribe` | Dezabonare |

---

## 6. Caracteristici implementate

### 6.1 Caching (Redis)

- **Cache-aside** — verifici cache-ul întâi, populezi după forward
- **TTL per resursă** — posts: 60s, users: 300s
- **Invalidare la write** — POST/PUT/PATCH/DELETE șterg cheia și listele
- **Metrici** — hit ratio, hits, misses

### 6.2 Load balancing

- **Round-Robin** — thread-safe cu `AtomicInteger`
- **Health check pasiv** — backend-urile moarte sunt scoase
- **Failover** — retry la alt backend dacă primul eșuează

### 6.3 Reziliență

- **Timeout** — 2s connect, 3s read
- **Retry cu backoff + jitter** — 3 încercări, 100ms → 2s, jitter aleatoriu
- **Circuit Breaker** — CLOSED → OPEN (5 eșecuri) → HALF_OPEN (30s) → CLOSED
- **Rate limiting** — token bucket, 100 req/min per IP
- **Concurrency limiting** — semafor per backend, max 50 simultan
- **Bulkhead pattern** — un backend lent nu blochează restul

### 6.4 Sharding

- **3 blocuri** — fiecare cu 2 DW-uri (primary + secondary) și 1 MongoDB replica set
- **Hash-based sharding** — `hash(userId) % 3` decide blocul
- **Broadcast** — GET global trimite la toate blocurile și agregă rezultatele
- **Consistență eventuală** — fiecare bloc are propriul MongoDB

### 6.5 Priority Queue

- **3 niveluri** — HIGH, NORMAL, LOW
- **FIFO în cadrul priorității** — `LinkedBlockingQueue`
- **Aging** — LOW → NORMAL după 5s, NORMAL → HIGH după 10s (anti-starvation)
- **Header `X-Priority`** — clientul controlează prioritatea

### 6.6 Format Adapter (JSON ↔ XML)

- **Detectare automată** — după `Content-Type` / `Accept`
- **Cache canonic** — stochează JSON, convertește la ieșire
- **DW nativ XML** — funcționează și direct (fără proxy)

### 6.7 Sync Service (Pull/Push)

- **Pull** — `GET /sync/updates?since=X` (incremental)
- **Push** — webhook notifier la modificări
- **Changelog** — colecție MongoDB cu toate modificările

### 6.8 Metrici (p50/p95/p99)

- **Histogramă de latențe** — bucket-uri de la 1ms la 30s
- **Percentile** — global și per endpoint
- **Per backend** — distribuția request-urilor
- **Per status** — 200, 404, 429, 503

### 6.9 UI Dashboard

- **Backend-uri** — health, stare circuit, eșecuri, acțiuni
- **Metrici** — p50/p95/p99, cache hit ratio, priority queue
- **Grafic latență** — Chart.js în timp real
- **Demo controls** — generate traffic, kill/restart backend, flush cache, test XML
- **Refresh automat** — la 3 secunde

### 6.10 UI Instagram

- **Top bar** — dropdown useri, adaugă user, creează postare
- **Feed** — toate postările (agregate din 3 blocuri)
- **Like** — buton per postare
- **Format** — JSON sau XML

---

## 7. Demonstrații

### Demo 1: Baseline (toate healthy)

```bash
curl -X POST http://localhost:8080/metrics/reset
curl -X DELETE http://localhost:8080/cache/flush
# Click "Generate 100 requests" în UI
# → p50=10ms, p95=50ms, p99=500ms, error rate=0%
```

### Demo 2: Degradare controlată (un DW oprit)

```bash
docker compose stop dw-2
# Click "Generate 20 requests"
# → circuit dw-2 = OPEN, ceilalți preiau, error rate=0%
```

### Demo 3: Recuperare

```bash
docker compose start dw-2
sleep 30
# → circuit dw-2 = CLOSED, p99 revine la normal
```

### Demo 4: Rate limiting

```bash
for i in {1..150}; do curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/posts/test; done | sort | uniq -c
# → 100 x 200, 50 x 429
```

### Demo 5: Sharding

```bash
curl -X POST http://localhost:8080/api/posts -H "Content-Type: application/json" -d '{"userId":"user-a","text":"Post A"}'
curl -X POST http://localhost:8080/api/posts -H "Content-Type: application/json" -d '{"userId":"user-b","text":"Post B"}'
curl -X POST http://localhost:8080/api/posts -H "Content-Type: application/json" -d '{"userId":"user-c","text":"Post C"}'

# Verifică distribuția
docker exec lab3-mongo1-primary mongosh --eval "use lab3; db.posts.countDocuments()" --quiet
docker exec lab3-mongo2-primary mongosh --eval "use lab3; db.posts.countDocuments()" --quiet
docker exec lab3-mongo3-primary mongosh --eval "use lab3; db.posts.countDocuments()" --quiet
```

### Demo 6: XML

```bash
curl -H "Accept: application/xml" http://localhost:8080/api/posts/<id>
# → <PostDto><id>...</id>...</PostDto>
```

---

## 8. Scripturi utile

| Script | Descriere |
| --- | --- |
| `./scripts/init-shards.sh` | Inițializează 3 replica set-uri MongoDB |
| `./scripts/start.sh` | Pornește tot sistemul (cu verificări) |
| `./scripts/stop.sh` | Oprește tot (păstrează datele) |
| `./scripts/reset.sh` | Reset complet (șterge volumele) |
| `./scripts/test.sh` | Teste rapide (health, CRUD, metrici) |
| `./scripts/cleanup.sh` | Curățenie Docker (eliberează spațiu) |

---

## 9. Kubernetes (bonus)

Manifestele sunt în `k8s/`. Pentru deploy:

```bash
# 1. Pornește Minikube
minikube start --driver=docker --memory=6144 --cpus=4

# 2. Build imagini în Minikube
eval $(minikube docker-env)
minikube image build -t lab3-dw:latest -f dw-service/Dockerfile .
minikube image build -t lab3-proxy:latest -f smart-proxy/Dockerfile .
minikube image build -t lab3-discovery:latest -f discovery-service/Dockerfile .
minikube image build -t lab3-ui:latest -f ui/Dockerfile ./ui

# 3. Deploy
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/mongo-shard1.yaml
kubectl apply -f k8s/mongo-shard2.yaml
kubectl apply -f k8s/mongo-shard3.yaml
kubectl apply -f k8s/redis.yaml

# 4. Inițializează replica set-uri
kubectl exec -n lab3 mongo-shard1-primary-0 -- mongosh --eval 'rs.initiate({...})'
# ... idem pentru shard2, shard3

# 5. Deploy restul
kubectl apply -f k8s/discovery.yaml
kubectl apply -f k8s/dw.yaml
kubectl apply -f k8s/smart-proxy.yaml
kubectl apply -f k8s/sync-service.yaml
kubectl apply -f k8s/ui.yaml

# 6. Accesează
kubectl port-forward -n lab3 svc/ui 3000:80
```

### Demonstrații Kubernetes

- **Self-healing:** `kubectl delete pod -n lab3 <pod>` → Kubernetes îl recreează
- **Scalare:** `kubectl scale deployment dw -n lab3 --replicas=5`
- **Rolling update:** `kubectl set image deployment/dw dw=lab3-dw:v2 -n lab3`

---

## 10. Trade-off-uri și concluzii

| Trade-off | Alegere | De ce |
| --- | --- | --- |
| Consistență vs Disponibilitate | AP (eventual consistency) | Feed-ul social tolerează date vechi 60s |
| Citire vs Scriere | Citiri rapide (cache + indexuri) | Raport 100:1 citiri:scrieri |
| Latență vs Throughput | Throughput mare (queue + concurrency) | Mai mulți utilizatori simultan |
| Complexitate vs Robustețe | Robustețe (circuit breaker, retry) | Sistemul supraviețuiește cu 2/3 backend-uri oprite |

### Concluzii

1. **Reziliența nu e opțională** — un backend lent poate bloca tot sistemul fără timeout + circuit breaker.
2. **Cache-ul e esențial** — 96% hit ratio înseamnă că 96% din request-uri nu ating DB-ul.
3. **Trade-off-urile sunt reale** — nu poți avea consistență + disponibilitate + latență mică simultan.
4. **Măsurătorile contează** — fără p50/p95/p99, nu poți demonstra că sistemul funcționează.
5. **Sharding-ul scalează** — dar adaugă complexitate (sincronizare, routing).

---

## 11. Autor

- **Nume:** [Numele tău]
- **Grupa:** [Grupa]
- **Laborator:** PAD — Laboratorul 3
- **An:** 2025–2026

---

## 12. Bibliografie

- HTTP/1.1 (RFC 7230–7235) — <https://tools.ietf.org/html/rfc7231>
- AWS Builders' Library — *Timeouts, Retries, Backoff with Jitter*
- Martin Fowler — *Circuit Breaker*
- MongoDB Replica Set — <https://docs.mongodb.com/manual/replication/>
- Redis — <https://redis.io/documentation>
- Spring Boot — <https://spring.io/projects/spring-boot>
- Docker Compose — <https://docs.docker.com/compose/>
- Kubernetes — <https://kubernetes.io/docs/>
- CAP Theorem — <https://en.wikipedia.org/wiki/CAP_theorem>
