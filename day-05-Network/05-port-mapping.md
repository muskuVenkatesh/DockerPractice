# 05 — Port Mapping and Container Communication

---

## 1. What Is Port Mapping?

Containers run inside isolated network namespaces with private IPs (e.g., `172.17.0.2`). External clients (your laptop browser, mobile app, another server) **cannot** reach private container IPs directly.

**Port mapping (port publishing)** forwards traffic from a **host port** to a **container port**:

```text
Browser  --->  localhost:8080  --->  [iptables DNAT / docker-proxy]  --->  172.17.0.2:80 (Nginx)
```

Syntax:

```bash
docker run -p [HOST_IP:]HOST_PORT:CONTAINER_PORT[/PROTOCOL] IMAGE
```

---

## 2. `EXPOSE` vs `-p` vs `-P`

This is one of the most frequently misunderstood (and interviewed!) Docker topics.

| Feature | `EXPOSE 80` (Dockerfile) | `-p 8080:80` (runtime) | `-P` (runtime, uppercase) |
|---|---|---|---|
| Where used | `Dockerfile` (`EXPOSE 80`) or `--expose` | `docker run -p` | `docker run -P` |
| Actually publishes to host? | **No!** Documentation/metadata only | **Yes** (explicit host port) | **Yes** (random ephemeral host port) |
| Reachable from host browser? | No | Yes (`localhost:8080`) | Yes (`localhost:<random>`) |
| Reachable from containers on same network? | Yes (any listening port is!) | Yes (container port `80`) | Yes (container port `80`) |
| Works without `EXPOSE` in Dockerfile? | N/A | **Yes** | **No** (only publishes `EXPOSE`d ports!) |
| Production recommended? | Yes (good image docs) | **Yes** (predictable port) | Rare (dev/quick tests) |

---

## 3. Host-to-Container Communication Examples

### Explicit TCP port mapping (`-p`)

```bash
docker run -d --name web-p -p 8080:80 nginx:alpine
curl -I http://localhost:8080
```

Expected output:

```text
HTTP/1.1 200 OK
Server: nginx/1.27.x
Content-Type: text/html
```

### Automatic random host port (`-P`)

```bash
docker run -d --name web-auto -P nginx:alpine
docker port web-auto
```

Expected output (port number varies, typically `32768–60999`):

```text
80/tcp -> 0.0.0.0:32768
80/tcp -> [::]:32768
```

### Multiple ports, UDP, and port ranges

```bash
# Multiple ports
docker run -d --name multi-port -p 8081:80 -p 8443:443 nginx:alpine

# UDP port (e.g., DNS server)
# docker run -d -p 5353:53/udp my-dns-server

# Port range (10 ports)
# docker run -d -p 9000-9009:9000-9009 my-app
```

---

## 4. Container-to-Container Communication (Important!)

When Container A calls Container B on the **same custom bridge network**, it uses **Container B's container port**, **NOT** the host-mapped port!

```bash
docker network create port-lab
docker run -d --name backend -p 8085:80 --network port-lab nginx:alpine

# CORRECT: uses container port 80
docker run --rm --network port-lab alpine wget -qO- http://backend:80 | head -n 3

# WRONG: port 8085 only exists on the HOST, not inside backend's netns
docker run --rm --network port-lab alpine wget -qO- http://backend:8085 || echo "Refused: use container port 80!"
```

Expected output:

```text
<!DOCTYPE html>
<html>
<head>
wget: can't connect to remote host (172.x.x.2): Connection refused
Refused: use container port 80!
```

> **Classic mistake:** Mapping `-p 3307:3306` on MySQL and telling your app container to connect to `mysql:3307`. Your app MUST connect to `mysql:3306`!

---

## 5. Bind Containers to Specific Host IP Addresses

By default, `-p 8080:80` binds to **`0.0.0.0:8080`** (ALL host interfaces — meaning anyone on your LAN or public internet can reach it if no firewall blocks it!).

> **Security Warning (Linux):** Docker's `DNAT` rules bypass `ufw` by default on Linux! Always bind internal/admin/DB ports to `127.0.0.1` instead of `0.0.0.0`.

```bash
# Accessible ONLY from the local host machine (safe for DBs, Redis, admin UIs)
docker run -d --name local-only -p 127.0.0.1:8082:80 nginx:alpine

# Verify binding
docker port local-only
```

Expected output:

```text
80/tcp -> 127.0.0.1:8082
```

Bind to a specific private LAN IP (e.g., `192.168.1.50` on Linux):

```bash
docker run -d -p 192.168.1.50:8083:80 nginx:alpine
```

---

## 6. How Port Forwarding Works Internally (Linux)

1. Docker daemon adds a `DNAT` rule in the `nat` table (`DOCKER` chain):
   `tcp dpt:8080 -> to:172.17.0.2:80`
2. It also adds an `ACCEPT` rule in the `filter` table (`DOCKER` chain) allowing packets to `172.17.0.2:80`.
3. Optionally, `docker-proxy` listens on `0.0.0.0:8080` to handle loopback/hairpin edge cases and userland forwarding.

Inspect active rules on a Linux host:

```bash
sudo iptables -t nat -L DOCKER -n -v
ss -tlnp | grep 8080
```

---

## 7. Troubleshooting Port Conflicts

When you see:

```text
Error response from daemon: driver failed programming external connectivity on endpoint web2:
Bind for 0.0.0.0:8080 failed: port is already allocated
```

**Step 1 — Check if another Docker container is using port 8080:**

```bash
docker ps --filter publish=8080 --format "table {{.ID}}\t{{.Names}}\t{{.Ports}}"
```

**Step 2 — Check if a host process (non-Docker) is using port 8080:**

```bash
# macOS / Linux
lsof -i :8080

# Linux alternative (faster)
ss -tlnp | grep :8080
```

**Step 3 — Fix options:**
1. Map to a different host port: `docker run -d --name web2 -p 8089:80 nginx:alpine`
2. Stop/remove the conflicting container: `docker rm -f web-p`
3. Stop the conflicting host service (e.g., local Apache/Nginx/Node server).

---

## 8. Lab Cleanup

```bash
docker rm -f web-p web-auto multi-port backend local-only 2>/dev/null || true
docker network rm port-lab 2>/dev/null || true
```

---

## 9. Practice Exercises

### Beginner
1. Start an Nginx container with `-p 9090:80` and verify `HTTP/1.1 200 OK` from your host using `curl -I http://localhost:9090`.
2. Start a second Nginx container using `-P` and discover its assigned host port with `docker port`.

### Intermediate
3. Run an Nginx container bound strictly to `127.0.0.1:9091:80`. Inspect `.NetworkSettings.Ports` and explain why this is safer than `-p 9091:80` on a public cloud VM.
4. Intentionally trigger a `port is already allocated` conflict on port `9090`, diagnose the owner using `docker ps --filter publish=9090`, and resolve it by re-running on `9092`.

### Advanced
5. Put a `web` container (`-p 9095:80`) and a `client` container on the same custom bridge network. Prove that `client` reaches `web:80` and fails on `web:9095`. Explain how `host.docker.internal:9095` behaves differently (especially on Docker Desktop vs Linux).
6. Run an app inside a container that only binds to `127.0.0.1:3000` (not `0.0.0.0:3000`), publish `-p 3000:3000`, observe the failure (`Empty reply from server` / `Connection reset`), and explain why!

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1 & 2:**
```bash
docker run -d --name ex-web1 -p 9090:80 nginx:alpine
curl -I http://localhost:9090
docker run -d --name ex-web2 -P nginx:alpine
docker port ex-web2
docker rm -f ex-web1 ex-web2
```

**Intermediate 3:**
```bash
docker run -d --name ex-local -p 127.0.0.1:9091:80 nginx:alpine
docker inspect -f '{{json .NetworkSettings.Ports}}' ex-local
docker rm -f ex-local
```
Why safer: On a cloud VM with Docker, `-p 9091:80` exposes port `9091` on the public interface (`0.0.0.0`) and **bypasses `ufw`**. Binding to `127.0.0.1` restricts access strictly to the host itself (e.g., behind a host reverse proxy or SSH tunnel).

**Intermediate 4:**
```bash
docker run -d --name c-one -p 9090:80 nginx:alpine
docker run -d --name c-two -p 9090:80 nginx:alpine   # fails!
docker ps --filter publish=9090
docker run -d --name c-two -p 9092:80 nginx:alpine   # succeeds!
docker rm -f c-one c-two
```

**Advanced 5:**
```bash
docker network create p-adv
docker run -d --name web -p 9095:80 --network p-adv nginx:alpine
docker run --rm --network p-adv alpine wget -qO- http://web:80 | head -n 2
docker run --rm --network p-adv alpine wget -qO- http://web:9095 || echo "Failed as expected"
docker rm -f web && docker network rm p-adv
```
`host.docker.internal:9095` routes **out** to the host gateway port `9095`, which then DNATs back in — unnecessary overhead compared to direct `web:80`. (On native Linux, add `--add-host=host.docker.internal:host-gateway`.)

**Advanced 6:**
When Docker forwards `-p 3000:3000` into a container, traffic arrives on **`eth0`** (e.g., `172.17.0.2:3000`), **NOT** on the container's loopback (`127.0.0.1:3000`). A server listening only on `127.0.0.1` inside the container silently refuses/resets forwarded connections. Fix: bind the app server to `0.0.0.0:3000`!

</details>
