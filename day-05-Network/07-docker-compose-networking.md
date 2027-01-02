# 07 — Docker Compose Networking (Nginx + PHP/Laravel + MySQL + Redis)

Docker Compose automatically creates a custom bridge network (`<project>_default`) if you don't specify any networks. In production-style stacks, however, you should define **explicit frontend and backend networks** to enforce **database isolation**.

---

## 1. Architecture: Nginx + PHP/Laravel + MySQL + Redis

```mermaid
flowchart LR
    User["Browser / Client"] -->|:8080| Nginx["nginx<br/>(frontend + backend?)"]
    subgraph FN["frontend-net (bridge)"]
        Nginx
        PHP["php-app (Laravel/PHP-FPM)"]
    end
    subgraph BN["backend-net (internal: true)"]
        PHP
        MySQL["mysql (3306)"]
        Redis["redis (6379)"]
    end
```

**Security principle (Least Privilege):**
- `nginx` only joins `frontend-net` — it **cannot** reach `mysql` or `redis` directly even if Nginx is compromised!
- `php-app` joins **both** `frontend-net` and `backend-net` — it acts as the sole bridge between web and data tiers.
- `mysql` and `redis` live **only** on `backend-net` with `internal: true` — **no** exposed host ports and **no** outbound internet access!

---

## 2. Production-Style `docker-compose.yml`

Save (or see [`projects/02-three-tier/`](projects/02-three-tier/) and [`projects/03-microservices/`](projects/03-microservices/) for full runnable stacks):

```yaml
services:
  nginx:
    image: nginx:alpine
    container_name: laravel-nginx
    ports:
      - "8080:80"
    volumes:
      - ./nginx/default.conf:/etc/nginx/conf.d/default.conf:ro
    depends_on:
      - php-app
    networks:
      frontend-net:
        aliases:
          - web
          - reverse-proxy

  php-app:
    image: php:8.3-fpm-alpine
    container_name: laravel-php
    environment:
      APP_ENV: production
      DB_HOST: db          # uses network alias on backend-net
      DB_PORT: "3306"
      DB_DATABASE: appdb
      DB_USERNAME: appuser
      DB_PASSWORD: secret
      REDIS_HOST: cache    # uses network alias on backend-net
      REDIS_PORT: "6379"
    depends_on:
      mysql:
        condition: service_healthy
      redis:
        condition: service_healthy
    networks:
      frontend-net:
        aliases:
          - app
      backend-net:
        aliases:
          - app-backend

  mysql:
    image: mysql:8.0
    container_name: laravel-mysql
    environment:
      MYSQL_DATABASE: appdb
      MYSQL_USER: appuser
      MYSQL_PASSWORD: secret
      MYSQL_ROOT_PASSWORD: rootsecret
    volumes:
      - mysql-data:/var/lib/mysql
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "127.0.0.1", "-uroot", "-prootsecret"]
      interval: 5s
      timeout: 3s
      retries: 10
    # NO ports: section! Database is completely isolated from the host.
    networks:
      backend-net:
        aliases:
          - db
          - primary-db

  redis:
    image: redis:7-alpine
    container_name: laravel-redis
    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 5s
      timeout: 3s
      retries: 5
    # NO ports: section! Cache is only reachable from backend-net.
    networks:
      backend-net:
        aliases:
          - cache
          - session-store

networks:
  frontend-net:
    driver: bridge
    name: laravel_frontend
  backend-net:
    driver: bridge
    name: laravel_backend
    internal: true   # Blocks all external/internet traffic for DB & Redis

volumes:
  mysql-data:
```

### Corresponding Nginx FastCGI Config (`nginx/default.conf`)

```nginx
server {
    listen 80;
    server_name localhost;
    root /var/www/html/public;
    index index.php index.html;

    location / {
        try_files $uri $uri/ /index.php?$query_string;
    }

    location ~ \.php$ {
        fastcgi_pass app:9000;   # resolves via Docker DNS alias "app" on frontend-net
        fastcgi_index index.php;
        include fastcgi_params;
        fastcgi_param SCRIPT_FILENAME $document_root$fastcgi_script_name;
    }
}
```

### Laravel `.env` Key Networking Settings

```env
APP_URL=http://localhost:8080

DB_CONNECTION=mysql
DB_HOST=db         # NOT 127.0.0.1 and NOT localhost!
DB_PORT=3306
DB_DATABASE=appdb

REDIS_HOST=cache   # NOT 127.0.0.1 and NOT localhost!
REDIS_PORT=6379
```

---

## 3. Key Compose Networking Concepts Explained

### 3.1 Service Names as DNS Hostnames
Every Compose service is automatically registered in embedded DNS (`127.0.0.11`) by its **service name** (`nginx`, `php-app`, `mysql`, `redis`). You can scale a service (`docker compose up -d --scale php-app=3`) and DNS returns all 3 IPs automatically.

### 3.2 Network Aliases
`aliases: [db, primary-db]` registers additional DNS names scoped to **that specific network**. That way `php-app` can connect to `DB_HOST=db` regardless of whether the service is named `mysql`, `mariadb`, or `postgres`.

### 3.3 Custom Network Naming & Prefixing
Without `name:`, Compose prefixes networks with the project/directory name (e.g., `myapp_backend-net`). Setting `name: laravel_backend` fixes the exact Docker network name (handy when another Compose stack attaches to it as `external: true`).

### 3.4 `internal: true` for True Database Isolation
Setting `internal: true` on `backend-net`:
- Prevents `mysql` and `redis` from reaching the internet (blocks reverse shells / data exfiltration).
- Still allows `php-app` ↔ `mysql` and `php-app` ↔ `redis` over `backend-net`.
- `php-app` still reaches the internet (e.g., calling Stripe/SMTP APIs) because it is also attached to `frontend-net`!

### 3.5 Sharing a Network Between Two Compose Projects (`external: true`)

```yaml
# Project B (e.g., monitoring stack) joining Project A's network
networks:
  laravel_backend:
    external: true
```

---

## 4. Verify Isolation & DNS in Action

Once a Compose stack is up (`docker compose up -d`):

```bash
# List created networks
docker network ls --filter name=laravel

# Verify php-app can reach mysql and redis by service name AND alias
docker exec laravel-php ping -c 2 mysql
docker exec laravel-php ping -c 2 db
docker exec laravel-php ping -c 2 cache

# Verify nginx CANNOT reach mysql or redis (isolation proof!)
docker exec laravel-nginx ping -c 1 -W 1 mysql || echo "GOOD: nginx is isolated from mysql"
docker exec laravel-nginx ping -c 1 -W 1 redis || echo "GOOD: nginx is isolated from redis"

# Verify mysql CANNOT reach the internet (internal: true proof!)
docker exec laravel-mysql ping -c 1 -W 1 8.8.8.8 || echo "GOOD: mysql has no internet access"
```

Expected output:

```text
PING mysql (172.x.x.2): 56 data bytes ...
PING db (172.x.x.2): 56 data bytes ...
PING cache (172.x.x.3): 56 data bytes ...
ping: bad address 'mysql'
GOOD: nginx is isolated from mysql
ping: bad address 'redis'
GOOD: nginx is isolated from redis
ping: sendto: Network unreachable
GOOD: mysql has no internet access
```

---

## 5. Practice Exercises

### Beginner
1. Run [`projects/02-three-tier/`](projects/02-three-tier/) with `docker compose up -d --build` and verify `http://localhost:8080` shows a successful PHP → MySQL connection.
2. Inspect the Compose-created networks with `docker network ls` and confirm `nginx` is NOT attached to the backend network.

### Intermediate
3. Add a `redis:7-alpine` service with alias `cache` strictly on the backend network, confirm `php` can ping `cache`, and confirm `nginx` cannot resolve `cache`.
4. Add `internal: true` to the backend network and verify `mysql` cannot ping `8.8.8.8`, while `php` still can (via `frontend-net`).

### Advanced
5. Create a second tiny Compose file in a separate folder that uses `external: true` to attach an `adminer` or `alpine` debug container to Project 2's backend network and query MySQL directly without publishing port `3306` on the host.
6. Explain why `depends_on: [mysql]` alone causes race conditions in Laravel apps, and how `condition: service_healthy` solves it cleanly.

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1 & 2:**
```bash
cd projects/02-three-tier
docker compose up -d --build
curl -s http://localhost:8080
docker network inspect -f '{{range .Containers}}{{.Name}} {{end}}' $(docker network ls -q --filter name=backend)
```
Expected: `php` and `mysql` appear on backend; `nginx` does **not**.

**Intermediate 3 & 4:**
Add `redis` under `services:` attached only to `backend-net` with `aliases: [cache]`. Run `docker compose up -d`, then:
```bash
docker compose exec php ping -c 2 cache
docker compose exec nginx ping -c 1 cache || echo "Isolated"
docker compose exec db ping -c 1 8.8.8.8 || echo "No internet"
```

**Advanced 5:**
```yaml
services:
  db-client:
    image: alpine
    command: sleep 3600
    networks:
      - shared-backend
networks:
  shared-backend:
    external: true
    name: <exact-backend-network-name>
```
Run `docker compose up -d` and `docker compose exec db-client nslookup db`.

**Advanced 6:**
`depends_on: [mysql]` only waits for the MySQL **container process to start** — not for InnoDB initialization and TCP socket `3306` readiness (which can take 5–20 seconds). `condition: service_healthy` pairs `depends_on` with a `healthcheck` so the app waits until `mysqladmin ping` actually succeeds.

</details>
