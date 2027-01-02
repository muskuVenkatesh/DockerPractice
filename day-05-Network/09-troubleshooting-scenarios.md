# 09 — Real-Time Docker Networking Troubleshooting Scenarios

Ten realistic production & DevOps scenarios. Each includes: **Problem Statement**, **Possible Causes**, **Troubleshooting Commands**, **Step-by-Step Solution**, and **Expected Output**.

---

## Scenario 1: Two Containers Cannot Communicate With Each Other

**Problem Statement:**
Container `app` cannot ping or send HTTP requests to container `api` (`bad address 'api'` or `100% packet loss`).

**Possible Causes:**
1. Containers are on the **default `bridge`** (no DNS by name).
2. Containers are on **different custom bridge networks**.
3. `enable_icc=false` is set on the bridge.
4. `api` is not actually listening on the expected port/interface.

**Troubleshooting Commands:**

```bash
# Check which networks each container belongs to
docker inspect -f '{{.Name}}: {{range $k,$v := .NetworkSettings.Networks}}{{$k}}={{$v.IPAddress}} {{end}}' app api

# Test DNS and IP reachability
docker exec app nslookup api
docker exec app ping -c 2 api
```

**Step-by-Step Solution:**
1. Create (or pick) a shared custom bridge network:
   ```bash
   docker network create app-net
   ```
2. Attach both running containers to `app-net`:
   ```bash
   docker network connect app-net app
   docker network connect app-net api
   ```
3. Retest by container name:
   ```bash
   docker exec app ping -c 2 api
   ```

**Expected Output:**

```text
PING api (172.22.0.3): 56 data bytes
64 bytes from 172.22.0.3: seq=0 ttl=64 time=0.08 ms
64 bytes from 172.22.0.3: seq=1 ttl=64 time=0.06 ms
--- api ping statistics ---
2 packets transmitted, 2 packets received, 0% packet loss
```

---

## Scenario 2: Application Container Cannot Connect to MySQL

**Problem Statement:**
PHP/Node/Python app logs: `SQLSTATE[HY000] [2002] Connection refused` or `Unknown MySQL server host 'mysql'`.

**Possible Causes:**
1. App uses `DB_HOST=127.0.0.1` or `localhost` (points to the **app container itself**, not MySQL!).
2. App uses host-mapped port `3307` instead of container port `3306`.
3. MySQL container is still initializing (race condition without healthcheck).
4. `mysql` is on a different network or not running.
5. Wrong MySQL user host grant (`'appuser'@'localhost'` instead of `'appuser'@'%'`).

**Troubleshooting Commands:**

```bash
# 1. Confirm MySQL is running and healthy
docker ps --filter name=mysql

# 2. Check logs for "ready for connections"
docker logs mysql --tail 20

# 3. Verify DNS & TCP port 3306 from INSIDE the app container
docker exec app nslookup mysql
docker exec app nc -zv mysql 3306
```

**Step-by-Step Solution:**
1. Ensure both `app` and `mysql` share the same custom network (e.g., `backend-net`).
2. Update app environment variables: `DB_HOST=mysql` and `DB_PORT=3306` (never `127.0.0.1`, never the host port).
3. Add a Compose `healthcheck` + `depends_on: { mysql: { condition: service_healthy } }`.
4. Verify TCP connection succeeds.

**Expected Output:**

```text
mysql (172.23.0.2:3306) open
```

---

## Scenario 3: A Container Cannot Access the Internet

**Problem Statement:**
`apt-get update`, `apk add`, `curl https://google.com`, or `ping 8.8.8.8` hangs or fails with `Network unreachable` / `temporary failure in name resolution`.

**Possible Causes:**
1. Network was created with `--internal` (`internal: true`).
2. Container is on `--network none`.
3. **IP vs DNS:** `ping 8.8.8.8` works, so routing works — only DNS is broken (VPN/corporate DNS blocked).
4. Host IP forwarding disabled (`net.ipv4.ip_forward = 0` on Linux).
5. MTU mismatch on VPN/cloud interface (packets silently dropped on TLS).

**Troubleshooting Commands:**

```bash
# 1. Check network Internal flag
docker network inspect -f '{{.Name}} Internal={{.Internal}}' <network-name>

# 2. Separate IP routing from DNS resolution
docker exec app ping -c 2 -W 2 8.8.8.8
docker exec app nslookup google.com
docker exec app cat /etc/resolv.conf

# 3. On Linux host: check IP forwarding
sysctl net.ipv4.ip_forward
```

**Step-by-Step Solution:**
- If `Internal=true`: attach the container to a non-internal network (`docker network connect bridge app` or a custom egress network).
- If IP ping works but DNS fails: configure valid DNS servers in `/etc/docker/daemon.json` (`"dns": ["1.1.1.1", "8.8.8.8"]`) and restart Docker, or pass `--dns 1.1.1.1`.
- If Linux `ip_forward = 0`: run `sudo sysctl -w net.ipv4.ip_forward=1`.

**Expected Output:**

```text
64 bytes from 8.8.8.8: seq=0 ttl=115 time=14.2 ms
Name:   google.com
Address: 142.250.x.x
```

---

## Scenario 4: Port 8080 Is Already in Use

**Problem Statement:**
`Bind for 0.0.0.0:8080 failed: port is already allocated`.

**Possible Causes:**
1. Another running container already publishes port `8080`.
2. A local process (Node, Java/Spring, Apache, Nginx) is listening on port `8080`.
3. A zombie/stuck container from a previous Compose stack is still bound.

**Troubleshooting Commands:**

```bash
# Check Docker containers publishing 8080
docker ps -a --filter publish=8080 --format "table {{.ID}}\t{{.Names}}\t{{.Status}}\t{{.Ports}}"

# Check host processes listening on 8080 (macOS/Linux)
lsof -nP -iTCP:8080 -sTCP:LISTEN

# Linux alternative
ss -tlnp | grep :8080
```

**Step-by-Step Solution:**
1. Either stop the conflicting container/process:
   ```bash
   docker rm -f <conflicting-container-name>
   ```
2. Or publish your new container on a free host port (container port stays `80`):
   ```bash
   docker run -d --name my-web -p 8081:80 nginx:alpine
   ```

**Expected Output:**

```text
CONTAINER ID   NAMES       STATUS         PORTS
c1a2b3c4d5e6   old-web     Up 2 hours     0.0.0.0:8080->80/tcp
# After re-running on 8081:
curl -I http://localhost:8081 -> HTTP/1.1 200 OK
```

---

## Scenario 5: Docker DNS Is Not Resolving Container Names

**Problem Statement:**
`curl http://backend-service` fails with `Could not resolve host: backend-service`, even though both containers are running.

**Possible Causes:**
1. Containers are on the **default `bridge` (`docker0`)** network.
2. Container names differ from the hostname queried (or alias missing).
3. Containers are on different custom networks.
4. `127.0.0.11` is overridden in a custom image or broken `/etc/resolv.conf`.

**Troubleshooting Commands:**

```bash
docker exec app cat /etc/resolv.conf
docker exec app nslookup backend-service
docker network inspect -f '{{range .Containers}}{{.Name}} aliases={{json .}}{{end}}' <net>
docker container inspect -f '{{json .NetworkSettings.Networks}}' app backend-service
```

**Step-by-Step Solution:**
1. Confirm `/etc/resolv.conf` shows `nameserver 127.0.0.11`. If not, the container is on default `bridge`!
2. Move both containers onto a user-defined bridge network with the expected alias:
   ```bash
   docker network create svc-net
   docker network connect --alias backend-service svc-net actual-backend
   docker network connect svc-net app
   ```
3. Verify resolution.

**Expected Output:**

```text
Server:         127.0.0.11
Address:        127.0.0.11:53
Name:   backend-service
Address: 172.24.0.2
```

---

## Scenario 6: Containers Are Running, but App Is Inaccessible From Browser

**Problem Statement:**
`docker ps` shows `Up`, no errors in logs, yet `http://localhost:8080` shows `This site can't be reached` or `Empty reply from server` / `Connection reset by peer`.

**Possible Causes:**
1. **Forgot `-p 8080:80`** (only `EXPOSE 80` in Dockerfile — not published!).
2. **Wrong container port** (app listens on `3000`, you mapped `-p 8080:80`).
3. **App binds to `127.0.0.1` instead of `0.0.0.0`** inside the container!
4. Wrong host IP binding (`-p 127.0.0.1:8080:80` accessed from a different laptop).
5. Host firewall / cloud security group blocks port `8080`.

**Troubleshooting Commands:**

```bash
# 1. Verify published ports
docker port my-app

# 2. Check what IP:PORT the process ACTUALLY listens on INSIDE the container
docker exec my-app ss -tlnp || docker exec my-app netstat -tlnp

# 3. Test from INSIDE the container vs from the HOST
docker exec my-app curl -sI http://127.0.0.1:3000
curl -v http://localhost:8080
```

**Step-by-Step Solution:**
- If `ss -tlnp` shows `127.0.0.1:3000`, change the app bind host to **`0.0.0.0`** (e.g., `node server.js` listening on `0.0.0.0`, `flask run --host=0.0.0.0`, `uvicorn --host 0.0.0.0`).
- If `docker port my-app` is empty, recreate the container with `-p 8080:<actual-container-port>`.
- Check cloud security group / firewall rules if accessing over a public IP.

**Expected Output:**

```text
# ss -tlnp inside container AFTER fix:
LISTEN 0 511 0.0.0.0:3000 0.0.0.0:* users:(("node",pid=1,fd=18))
# curl from host:
HTTP/1.1 200 OK
```

---

## Scenario 7: Containers Belong to Different Networks

**Problem Statement:**
A microservice stack fails because `web` (on `frontend_net`) cannot reach `orders-api` (accidentally started on `orders_default` or `bridge`).

**Possible Causes:**
1. Separate Compose projects created separate default networks.
2. One container was started with `docker run` without `--network`.
3. Compose service had an explicit `networks:` block that omitted the shared network.

**Troubleshooting Commands:**

```bash
docker network ls
docker network inspect frontend_net -f '{{range .Containers}}{{.Name}} {{end}}'
docker container inspect -f '{{range $k,$v := .NetworkSettings.Networks}}{{$k}} {{end}}' web orders-api
```

**Step-by-Step Solution:**
- **Immediate fix (live):** `docker network connect frontend_net orders-api`
- **Permanent fix (Compose):** Put the shared network in `docker-compose.yml` (or declare it `external: true` across projects) and run `docker compose up -d`.

**Expected Output:**

```text
frontend_net: web orders-api
```

---

## Scenario 8: A Container Has an Incorrect / Conflicting IP Address

**Problem Statement:**
A container got an unexpected IP (or `172.17.x.x` overlaps with a corporate VPN / office subnet causing routing blackholes).

**Possible Causes:**
1. Container started without `--ip` on a network with no reserved `--ip-range`.
2. Docker auto-allocated `172.18.0.0/16` or `192.168.0.0/20`, which collides with your VPN or VPC!
3. Wrong subnet passed to `docker network create`.

**Troubleshooting Commands:**

```bash
# Check container IP and network subnet
docker container inspect -f '{{range $k,$v := .NetworkSettings.Networks}}Net={{$k}} IP={{$v.IPAddress}} GW={{$v.Gateway}}{{"\n"}}{{end}}' my-app

# Check host routes for overlaps (VPN vs Docker bridge)
ip route   # Linux (netstat -rn on macOS)
```

**Step-by-Step Solution:**
1. Recreate the custom network with a non-overlapping CIDR (e.g., `10.200.50.0/24`) and reserve a dynamic `--ip-range`:
   ```bash
   docker network create \
     --subnet 10.200.50.0/24 \
     --ip-range 10.200.50.128/25 \
     --gateway 10.200.50.1 \
     safe-net
   ```
2. Recreate/attach the container with explicit `--ip` if required:
   ```bash
   docker run -d --name my-app --network safe-net --ip 10.200.50.10 nginx:alpine
   ```
3. To fix globally for future networks, set `default-address-pools` in `/etc/docker/daemon.json`.

**Expected Output:**

```text
Net=safe-net IP=10.200.50.10 GW=10.200.50.1
```

---

## Scenario 9: An Application Works Locally on Host, but Fails Inside Docker

**Problem Statement:**
Running `npm start` / `php artisan serve` / `python app.py` directly on your laptop connects to MySQL, Redis, and the browser seamlessly — but crashes or times out once Dockerized.

**Possible Causes:**
1. **Hardcoded `localhost` / `127.0.0.1`** in config pointing to DB, Redis, or another microservice.
2. App binds to **`localhost:3000`** instead of **`0.0.0.0:3000`**.
3. Missing **environment variables** inside container (`.env` excluded by `.dockerignore`).
4. App tries to reach a **service running on the host laptop** using `localhost` instead of `host.docker.internal` (with `--add-host=host.docker.internal:host-gateway` on Linux).
5. Missing CA certificates or corporate proxy env vars (`HTTP_PROXY`/`HTTPS_PROXY`) in minimal Alpine images.

**Troubleshooting Commands:**

```bash
docker exec my-app env | grep -E 'HOST|PORT|URL|DB|REDIS'
docker exec my-app ss -tlnp
docker logs my-app --tail 40
# Test reaching host-local service (e.g., local Postgres on 5432)
docker exec my-app nc -zv host.docker.internal 5432
```

**Step-by-Step Solution:**
1. Bind server to `0.0.0.0` (e.g., `HOST=0.0.0.0`).
2. Replace `localhost` with Docker **service names** (`DB_HOST=mysql`, `REDIS_HOST=redis`) for containerized dependencies.
3. Replace `localhost` with `host.docker.internal` for dependencies still running directly on the host machine.
4. Pass config via `env_file:` or `environment:` in Compose, not baked-in dev files.

**Expected Output:**

```text
host.docker.internal (192.168.65.254:5432) open
Server listening on http://0.0.0.0:3000
Connected to mysql:3306 successfully
```

---

## Scenario 10: Deep Packet-Level Troubleshooting (`ping`, `curl`, `nslookup`, `ip`, `ss`, `tcpdump`)

**Problem Statement:**
A subtle intermittent failure (502 Bad Gateway, connection reset, hung TLS handshake) requires inspecting the network stack from Layer 2 to Layer 7.

**Possible Causes:**
Packet drops/MTU issues, mismatched TLS/HTTP headers, refused SYNs, DNS SERVFAIL, or half-open connections.

**Troubleshooting Toolkit (use `nicolaka/netshoot` attached directly to the target container's `netns`!):**

```bash
# Attach a full network debug toolkit INSIDE the target container's network namespace
docker run --rm -it --network container:my-app nicolaka/netshoot sh
```

**Step-by-Step Layer-by-Layer Diagnosis:**

```bash
# 1. Layer 2/3 — Interfaces, IPs, MTU, and routing table
ip addr
ip route
ping -c 3 api

# 2. DNS — Embedded DNS vs upstream
nslookup api
dig @127.0.0.11 api +short

# 3. Layer 4 — Open listening sockets & active connections
ss -tlnp       # Listening TCP sockets + owning PID
ss -tanp       # All TCP connections (ESTABLISHED, TIME_WAIT, SYN_SENT)

# 4. Layer 7 — Verbose HTTP/TLS request timing
curl -v --connect-timeout 5 http://api:8080/health

# 5. Live Packet Capture — Inspect raw SYN / SYN-ACK / RST / HTTP packets
tcpdump -i eth0 -nn port 8080 -c 10
```

**Expected Output (healthy TCP 3-way handshake + HTTP in `tcpdump`):**

```text
10:15:01.100 IP 172.22.0.3.49210 > 172.22.0.2.8080: Flags [S], seq 12345, win 64240
10:15:01.100 IP 172.22.0.2.8080 > 172.22.0.3.49210: Flags [S.], seq 67890, ack 12346
10:15:01.100 IP 172.22.0.3.49210 > 172.22.0.2.8080: Flags [.], ack 1
10:15:01.101 IP 172.22.0.3.49210 > 172.22.0.2.8080: Flags [P.], length 78: HTTP: GET /health HTTP/1.1
```

*If you see `Flags [S]` followed by **`Flags [R.]`** (RST), the target port is closed or refusing connections. If you see repeated `Flags [S]` with **no reply**, a firewall/isolation rule or wrong route is dropping packets silently!*

---

## Quick Diagnostic Cheat Sheet

| Question | Command |
|---|---|
| Is it running? | `docker ps -a` |
| Which networks & IPs? | `docker inspect -f '{{json .NetworkSettings.Networks}}' <c>` |
| Which host ports mapped? | `docker port <c>` |
| What DNS server is used? | `docker exec <c> cat /etc/resolv.conf` |
| Does DNS resolve? | `docker exec <c> nslookup <target>` |
| Is the TCP port open? | `docker exec <c> nc -zv <target> <port>` |
| Listening on `0.0.0.0`? | `docker exec <c> ss -tlnp` |
| Live packet view? | `docker run --rm --net container:<c> nicolaka/netshoot tcpdump -i eth0 -nn -c 10` |

---

## Practice Exercises

### Beginner
1. Recreate **Scenario 1** intentionally (two containers on different networks), diagnose with `docker inspect`, fix with `docker network connect`, and prove `ping` works.
2. Recreate **Scenario 4** (port conflict on `8888`), identify the conflicting container with `docker ps --filter publish=8888`, and resolve it.

### Intermediate
3. Recreate **Scenario 6** using Python's built-in HTTP server bound only to `127.0.0.1:8000` (`python3 -m http.server 8000 --bind 127.0.0.1`), publish `-p 8000:8000`, diagnose why `curl http://localhost:8000` fails, then fix it with `--bind 0.0.0.0`.
4. Recreate **Scenario 3** using an `--internal` network and verify `ping 8.8.8.8` fails while container-to-container ping succeeds.

### Advanced
5. Use `nicolaka/netshoot` attached via `--network container:<name>` to capture a `tcpdump` trace of an HTTP request between two containers and identify the `SYN`, `SYN-ACK`, `ACK`, and `GET /` lines.
6. Given a silent hang on `curl https://api.example.com` inside a container running behind a VPN, list the exact 4 diagnostic commands you would run in order to differentiate between DNS failure, routing drop, firewall block, and MTU blackhole.

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1 & 2:**
```bash
# Scenario 1
docker network create n1 && docker network create n2
docker run -d --name a1 --network n1 alpine sleep 300
docker run -d --name a2 --network n2 alpine sleep 300
docker exec a1 ping -c 1 -W 1 a2 || echo "Fails"
docker network connect n1 a2
docker exec a1 ping -c 2 a2
docker rm -f a1 a2 && docker network rm n1 n2

# Scenario 2
docker run -d --name p1 -p 8888:80 nginx:alpine
docker run -d --name p2 -p 8888:80 nginx:alpine || docker ps --filter publish=8888
docker run -d --name p2 -p 8889:80 nginx:alpine
docker rm -f p1 p2
```

**Intermediate 3:**
```bash
docker run -d --name py-bad -p 8000:8000 python:3.12-alpine python -m http.server 8000 --bind 127.0.0.1
curl -sS --max-time 3 http://localhost:8000 || echo "Failed: bound to 127.0.0.1"
docker rm -f py-bad

docker run -d --name py-good -p 8000:8000 python:3.12-alpine python -m http.server 8000 --bind 0.0.0.0
curl -sS --max-time 3 http://localhost:8000 | head -n 4
docker rm -f py-good
```

**Intermediate 4:**
Create `--internal` network, run `c1` and `c2`, verify `docker exec c1 ping -c 2 c2` succeeds and `docker exec c1 ping -c 1 -W 1 8.8.8.8` fails.

**Advanced 5:**
```bash
docker network create tcp-lab
docker run -d --name srv --network tcp-lab nginx:alpine
docker run -d --name cli --network tcp-lab alpine sleep 300
# In terminal 1:
docker run --rm --net container:cli nicolaka/netshoot tcpdump -i eth0 -nn port 80 -c 8
# In terminal 2:
docker exec cli wget -qO- http://srv > /dev/null
```

**Advanced 6:**
1. `docker exec <c> nslookup api.example.com` (checks DNS).
2. `docker exec <c> ping -c 2 8.8.8.8` (checks L3 IP routing).
3. `docker exec <c> nc -zv -w 3 api.example.com 443` (checks TCP firewall/port 443).
4. `docker exec <c> ping -c 2 -M do -s 1472 api.example.com` (checks MTU fragmentation — if `1472` fails while `1300` succeeds, lower network MTU in Docker).

</details>
