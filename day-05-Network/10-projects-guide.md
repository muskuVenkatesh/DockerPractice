# 10 — Real-Time End-to-End Projects Guide

All four projects have complete, runnable source files inside [`projects/`](projects/). Follow each walkthrough in order to build real-world networking muscle memory.

---

## Project 1: Two-Container Communication (Nginx + Backend App)

**Folder:** [`projects/01-two-container/`](projects/01-two-container/)

```mermaid
flowchart LR
    Host["Host Browser :8080"] --> Nginx["nginx-proxy (80)"]
    subgraph NET["two-tier-net (custom bridge)"]
        Nginx -->|proxy_pass http://app-server:8080| App["app-server (8080)"]
    end
```

### Step-by-Step Commands

```bash
cd projects/01-two-container

# 1. Create custom bridge network
docker network create two-tier-net

# 2. Run backend app (NO published host port!)
docker run -d \
  --name app-server \
  --network two-tier-net \
  -v "$(pwd)/app:/srv/www:ro" \
  python:3.12-alpine \
  python -m http.server 8080 --bind 0.0.0.0 --directory /srv/www

# 3. Run Nginx reverse proxy
docker run -d \
  --name nginx-proxy \
  --network two-tier-net \
  -p 8080:80 \
  -v "$(pwd)/nginx/default.conf:/etc/nginx/conf.d/default.conf:ro" \
  nginx:alpine
```

### Verification & Expected Output

```bash
curl -s http://localhost:8080
curl -s http://localhost:8080/health
docker exec nginx-proxy ping -c 2 app-server
```

```text
<h1>Hello from the Backend App Container!</h1>
...
nginx-proxy healthy
PING app-server (172.x.x.2): 56 data bytes
2 packets transmitted, 2 packets received, 0% packet loss
```

### Cleanup

```bash
docker rm -f nginx-proxy app-server
docker network rm two-tier-net
```

---

## Project 2: Three-Tier Application (Nginx + PHP + MySQL)

**Folder:** [`projects/02-three-tier/`](projects/02-three-tier/)

```mermaid
flowchart LR
    User["Browser :8080"] --> Nginx["p2-nginx"]
    subgraph FN["p2_frontend (bridge)"]
        Nginx -->|fastcgi_pass app:9000| PHP["p2-php"]
    end
    subgraph BN["p2_backend (internal: true)"]
        PHP -->|PDO db:3306| DB["p2-mysql"]
    end
```

### Step-by-Step Commands

```bash
cd projects/02-three-tier
docker compose up -d --build
```

### Verification & Expected Output

```bash
# 1. Test full 3-tier request
curl -s http://localhost:8080

# 2. Prove Nginx is isolated from MySQL
docker exec p2-nginx ping -c 1 -W 1 db || echo "PASS: nginx cannot reach db"

# 3. Prove MySQL has no internet access
docker exec p2-mysql ping -c 1 -W 1 8.8.8.8 || echo "PASS: mysql has no internet"

# 4. Inspect both networks
docker network inspect -f '{{.Name}} (internal={{.Internal}}): {{range .Containers}}{{.Name}} {{end}}' p2_frontend p2_backend
```

Expected JSON from `http://localhost:8080`:

```json
{
    "status": "ok",
    "tier_path": "browser -> nginx (p2_frontend) -> php (p2_frontend + p2_backend) -> mysql (p2_backend)",
    "db_host": "db",
    "php_container_ip": "172.x.x.x",
    "data": [
        { "id": 1, "name": "Alice", "role": "Platform Engineer" },
        { "id": 2, "name": "Bob", "role": "Backend Developer" },
        { "id": 3, "name": "Priya", "role": "SRE Lead" }
    ]
}
```

### Cleanup

```bash
docker compose down -v
```

---

## Project 3: Production-Style Microservices (Gateway + API + Auth + Redis + MySQL)

**Folder:** [`projects/03-microservices/`](projects/03-microservices/)

```mermaid
flowchart LR
    User["Client :8090"] --> GW["p3-gateway (Nginx)"]
    subgraph FN["p3_frontend (bridge)"]
        GW -->|/api/| API["p3-api (:5000)"]
        GW -->|/auth/| AUTH["p3-auth (:5001)"]
        API -->|http://auth-svc:5001/verify| AUTH
    end
    subgraph BN["p3_backend (internal: true)"]
        API --> REDIS["p3-redis (cache:6379)"]
        API --> MYSQL["p3-mysql (db:3306)"]
        AUTH --> REDIS
    end
```

### Step-by-Step Commands

```bash
cd projects/03-microservices
docker compose up -d --build
```

### Verification & Expected Output

```bash
# 1. Gateway health
curl -s http://localhost:8090/

# 2. First call hits MySQL, caches result in Redis, and calls Auth microservice
curl -s http://localhost:8090/api/orders

# 3. Second call within 15s returns source="redis" and incremented redis_check_count!
curl -s http://localhost:8090/api/orders

# 4. Prove strict network isolation
docker exec p3-gateway ping -c 1 -W 1 db || echo "PASS: gateway cannot reach mysql"
docker exec p3-gateway ping -c 1 -W 1 cache || echo "PASS: gateway cannot reach redis"
docker exec p3-mysql ping -c 1 -W 1 8.8.8.8 || echo "PASS: mysql isolated from internet"
```

Expected outputs:

```json
// First request:
{"auth":{"redis_check_count":1,"service":"auth","verified":true},"orders":[{"amount":"129.99","id":1,"item":"Mechanical Keyboard"},...],"source":"mysql"}

// Second request:
{"auth":{"redis_check_count":2,"service":"auth","verified":true},"orders":[{"amount":"129.99","id":1,"item":"Mechanical Keyboard"},...],"source":"redis"}
```

### Cleanup

```bash
docker compose down -v
```

---

## Project 4: Docker Swarm Overlay Networking

**Folder:** [`projects/04-swarm-overlay/`](projects/04-swarm-overlay/)

Deploys `web` (2 replicas), `api` (3 replicas, VIP load-balanced), and `tester` across two Swarm overlay networks (`edge-overlay` and encrypted internal `app-overlay`).

### Step-by-Step Commands

```bash
cd projects/04-swarm-overlay

# 1. Initialize Swarm mode (single-node works locally!)
docker swarm init

# 2. Deploy stack
docker stack deploy -c docker-stack.yml netdemo

# 3. Watch replicas come up
docker stack services netdemo
docker network ls --filter driver=overlay
```

### Verification & Expected Output

```bash
# Routing mesh from host (automatically load-balances across 2 web replicas)
curl -I http://localhost:8095

# Overlay DNS + VIP service discovery from inside the cluster
TESTER=$(docker ps -q -f name=netdemo_tester | head -n 1)
docker exec "$TESTER" nslookup api
docker exec "$TESTER" wget -qO- http://api:5678
docker exec "$TESTER" wget -qO- http://web | head -n 4

# Prove app-overlay is internal AND encrypted
docker network inspect -f 'Internal={{.Internal}} Options={{json .Options}}' netdemo_app-overlay
```

Expected output:

```text
HTTP/1.1 200 OK
...
Server:         127.0.0.11
Name:   api
Address: 10.0.x.x   (Virtual IP load-balancing 3 replicas!)
hello from swarm overlay api
Internal=true Options={"com.docker.network.driver.overlay.vxlanid_list":"...","encrypted":"true"}
```

### Cleanup

```bash
docker stack rm netdemo
docker swarm leave --force
```

---

## Practice Extensions

- **Project 1:** Add an `/api/` location in Nginx that proxies to a second backend container on the same network.
- **Project 2:** Add a `redis:7-alpine` service strictly on `backend-net` and show its `PING -> PONG` response in `index.php`.
- **Project 3:** Scale `api` or add a separate `admin-net` for metrics scraping without exposing ports publicly.
- **Project 4:** Switch `api` from `endpoint_mode: vip` to `endpoint_mode: dnsrr`, redeploy, and compare `nslookup api` output (1 VIP vs 3 task IPs!).
