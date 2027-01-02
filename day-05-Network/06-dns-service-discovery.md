# 06 — Docker DNS and Service Discovery

---

## 1. How Docker Embedded DNS Works

When a container joins a **user-defined (custom) network** (`bridge` or `overlay`), Docker starts an **embedded DNS server** inside the container's network namespace at **`127.0.0.11`**.

```mermaid
sequenceDiagram
    participant App as Container A (app)
    participant EDNS as Embedded DNS (127.0.0.11)
    participant Ext as Host/External DNS (e.g. 8.8.8.8)
    App->>EDNS: Query "mysql"
    EDNS-->>App: 172.20.0.3 (internal registry hit!)
    App->>EDNS: Query "google.com"
    EDNS->>Ext: Forward external query
    Ext-->>EDNS: 142.250.x.x
    EDNS-->>App: 142.250.x.x
```

**Resolution order inside a custom network:**
1. Container checks `/etc/hosts` (contains its own hostname/IP and any `--add-host` entries).
2. Container queries **`127.0.0.11`** (configured in `/etc/resolv.conf`).
3. Docker checks its internal service registry for:
   - **Container names** (`--name mysql`)
   - **Network aliases** (`--network-alias db` or Compose `aliases`)
   - **Service names** (in Docker Compose & Swarm)
   - **Short container IDs** (first 12 chars of container ID)
4. If not found internally, Docker forwards the query to the host/upstream DNS servers (e.g., `8.8.8.8`, corporate DNS, or `--dns` flag).

> **Note:** On the **default `bridge` (`docker0`)** network, Docker does **NOT** configure `127.0.0.11`! `/etc/resolv.conf` points directly to the host/upstream DNS, so container names cannot resolve automatically.

---

## 2. Container Name Resolution (Hands-On)

```bash
docker network create dns-lab
docker run -d --name database --network dns-lab alpine sleep 600
docker run -d --name backend --network dns-lab alpine sleep 600

# Inspect resolv.conf (shows 127.0.0.11)
docker exec backend cat /etc/resolv.conf

# Resolve "database" using nslookup
docker exec backend nslookup database
```

Expected output:

```text
nameserver 127.0.0.11
options ndots:0

Server:         127.0.0.11
Address:        127.0.0.11:53

Non-authoritative answer:
Name:   database
Address: 172.x.x.2
```

Notice `Server: 127.0.0.11` answered with `database`'s exact bridge IP.

---

## 3. Network Aliases (`--network-alias`)

A **network alias** lets a container be reachable under **one or more friendly DNS names** on a specific network — ideal for:
- Decoupling apps from container names (`db-primary` vs `mysql-8-prod-01`).
- **Round-robin DNS load balancing** (multiple containers sharing the same alias!).
- Zero-downtime blue/green swaps.

### Multiple containers sharing one alias (DNS round-robin)

```bash
docker run -d --name api-1 --network dns-lab --network-alias api-service nginx:alpine
docker run -d --name api-2 --network dns-lab --network-alias api-service nginx:alpine

# Multiple A records returned!
docker exec backend nslookup api-service
```

Expected output:

```text
Server:         127.0.0.11
Address:        127.0.0.11:53

Non-authoritative answer:
Name:   api-service
Address: 172.x.x.4
Address: 172.x.x.5
```

Every time `backend` queries `api-service`, Docker rotates the order of the returned IPs (simple DNS round-robin!).

### Per-network aliases when connecting a live container

```bash
docker network create dns-lab-2
docker network connect --alias internal-db dns-lab-2 database
```

Now `database` resolves as `database` on `dns-lab`, and as both `database` and `internal-db` on `dns-lab-2`!

---

## 4. Custom DNS Servers & `/etc/hosts` Entries

```bash
# Override upstream DNS for external domains
docker run --rm --dns 1.1.1.1 --dns 8.8.8.8 alpine cat /etc/resolv.conf

# Inject static host mapping (e.g., reach host services on Linux)
docker run --rm --add-host=host.docker.internal:host-gateway alpine cat /etc/hosts

# Inject a custom domain mapping
docker run --rm --add-host=myapi.local:10.0.0.50 alpine cat /etc/hosts
```

Expected `/etc/hosts` tail:

```text
10.0.0.50       myapi.local
```

> **Note:** On **custom bridge networks**, `--dns 1.1.1.1` does NOT replace `127.0.0.11` in `/etc/resolv.conf` — Docker keeps `127.0.0.11` and configures `1.1.1.1` as the upstream forwarder inside `127.0.0.11`!

---

## 5. Default Bridge vs `--link` (Deprecated)

Before custom bridges existed, people used `--link`:

```bash
docker run -d --name old-db alpine sleep 300
docker run --rm --link old-db:db alpine cat /etc/hosts
```

**Why `--link` is deprecated:**
- Static `/etc/hosts` entries break if the target container restarts with a new IP.
- One-directional only.
- Replaced completely by **custom bridge networks + embedded DNS**.

---

## 6. Troubleshooting DNS-Related Problems

| Symptom | Most Likely Cause | Quick Check & Fix |
|---|---|---|
| `bad address 'mysql'` | Container is on default `bridge`, not a custom network | `docker inspect <c> -f '{{json .NetworkSettings.Networks}}'` → move both to custom network |
| `bad address 'db'` on custom network | Containers are on **different** custom networks | Connect both to the same network (`docker network connect`) |
| External domains fail (`google.com`) while container names work | Upstream DNS blocked/unreachable (VPN, corporate firewall) | Check `docker exec <c> nslookup google.com 8.8.8.8`; configure daemon `"dns"` in `daemon.json` |
| Works in `nslookup`, fails in app | App cached old DNS IP after container restart, or wrong port | Restart app / disable aggressive DNS caching; verify port |
| `alpine` `nslookup` returns odd search-domain errors | `ndots` or musl libc quirk | Use full name or test with `dig` (`nicolaka/netshoot`) |
| Wrong container answers DNS query | Duplicate `--network-alias` or stale container | Inspect all containers on network with `docker network inspect` |

**Swiss-army-knife DNS debug container (`nicolaka/netshoot`):**

```bash
docker run --rm -it --network dns-lab nicolaka/netshoot dig api-service
```

---

## 7. Lab Cleanup

```bash
docker rm -f database backend api-1 api-2 old-db 2>/dev/null || true
docker network rm dns-lab dns-lab-2 2>/dev/null || true
```

---

## 8. Practice Exercises

### Beginner
1. Create a network `dns-ex`, start `redis-server` (`redis:alpine`) and `client` (`alpine sleep 300`) inside it, and verify `nslookup redis-server` returns `127.0.0.11` as the DNS server.
2. Confirm that `cat /etc/resolv.conf` inside a container on the **default** `bridge` network does **not** use `127.0.0.11`.

### Intermediate
3. Start two `nginx:alpine` containers (`web-a` and `web-b`) on `dns-ex` sharing the network alias `frontend`. Run `nslookup frontend` from `client` and confirm two IP addresses are returned.
4. Give `web-a` a second alias `canary` without recreating it (hint: or attach it to a second network `canary-net` with `--alias canary`). Test DNS resolution of both aliases.

### Advanced
5. Prove that DNS resolution **respects network boundaries**: start `secret-db` on `secret-net` (not attached to `dns-ex`), and show that `client` on `dns-ex` cannot resolve `secret-db`.
6. Create a custom bridge container with `--dns 1.1.1.1` and inspect `/etc/resolv.conf`. Explain why `nameserver 127.0.0.11` still appears instead of `1.1.1.1`, and how external lookups still use `1.1.1.1`.

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1 & 2:**
```bash
docker network create dns-ex
docker run -d --name redis-server --network dns-ex redis:alpine
docker run -d --name client --network dns-ex alpine sleep 300
docker exec client nslookup redis-server
docker run --rm alpine cat /etc/resolv.conf   # NOT 127.0.0.11
```

**Intermediate 3:**
```bash
docker run -d --name web-a --network dns-ex --network-alias frontend nginx:alpine
docker run -d --name web-b --network dns-ex --network-alias frontend nginx:alpine
docker exec client nslookup frontend
```
Expected: 2 `Address:` lines under `Name: frontend`.

**Intermediate 4:**
```bash
docker network create canary-net
docker network connect --alias canary canary-net web-a
docker run --rm --network canary-net alpine nslookup canary
```

**Advanced 5:**
```bash
docker network create secret-net
docker run -d --name secret-db --network secret-net alpine sleep 300
docker exec client nslookup secret-db || echo "Isolated: DNS will not leak across networks"
docker rm -f redis-server client web-a web-b secret-db
docker network rm dns-ex canary-net secret-net
```

**Advanced 6:**
```bash
docker network create dns-fwd
docker run --rm --network dns-fwd --dns 1.1.1.1 alpine cat /etc/resolv.conf
docker network rm dns-fwd
```
On custom networks, Docker **must** keep `127.0.0.11` in `/etc/resolv.conf` so container-name discovery continues working. `1.1.1.1` is stored inside the embedded DNS daemon's **ExtServers** list (`# ExtServers: [1.1.1.1]`) and used whenever a query isn't a Docker container/alias name.

</details>
