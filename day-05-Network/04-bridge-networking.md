# 04 — Bridge Networking: Hands-On Practice

The **user-defined (custom) bridge** is the workhorse of single-host Docker networking. This module walks through every bridge operation step by step.

---

## 1. Default Bridge (`docker0`) vs Custom Bridge

| Feature | Default Bridge (`docker0`) | Custom Bridge (`my-net`) |
|---|---|---|
| Automatic DNS by container name | **No** (IP only, unless deprecated `--link`) | **Yes** (`127.0.0.11`) |
| Isolation | All default containers share one flat LAN | Isolated per app/tier |
| Static IP (`--ip`) | Not supported | Supported (with `--subnet`) |
| Attach/detach while running | Possible, but no DNS | Seamless with instant DNS updates |
| Configurable MTU / ICC | Global daemon setting only | Per-network via `-o` |
| Recommended for production/Compose | **No** | **Yes** |

---

## 2. Step 1 — Create a Custom Bridge Network

```bash
docker network create \
  --driver bridge \
  --subnet 172.20.0.0/24 \
  --gateway 172.20.0.1 \
  lab-bridge
```

Verify creation:

```bash
docker network ls --filter name=lab-bridge
```

Expected output:

```text
NETWORK ID     NAME         DRIVER    SCOPE
9e8d7c6b5a4f   lab-bridge   bridge    local
```

**What happened internally:** Docker created a new Linux bridge named `br-9e8d7c6b5a4f` with IP `172.20.0.1/24`, added isolation rules so it cannot talk to `docker0` or other custom bridges, and prepared a `MASQUERADE` rule for outbound internet access.

---

## 3. Step 2 — Run Multiple Containers in the Same Network

```bash
docker run -d --name app1 --network lab-bridge nginx:alpine
docker run -d --name app2 --network lab-bridge alpine sleep 3600
```

Inspect both containers' IPs inside `lab-bridge`:

```bash
docker network inspect -f '{{range .Containers}}{{.Name}} -> {{.IPv4Address}}{{"\n"}}{{end}}' lab-bridge
```

Expected output:

```text
app1 -> 172.20.0.2/24
app2 -> 172.20.0.3/24
```

---

## 4. Step 3 — Test Container-to-Container Communication & Automatic DNS

Test by **IP address** AND by **container name**:

```bash
# By IP
docker exec app2 ping -c 2 172.20.0.2

# By container name (Docker automatic DNS)
docker exec app2 ping -c 2 app1

# HTTP request by container name
docker exec app2 wget -qO- http://app1 | head -n 5
```

Expected output:

```text
PING app1 (172.20.0.2): 56 data bytes
64 bytes from 172.20.0.2: seq=0 ttl=64 time=0.09 ms
64 bytes from 172.20.0.2: seq=1 ttl=64 time=0.07 ms
...
<!DOCTYPE html>
<html>
<head>
<title>Welcome to nginx!</title>
```

Check why DNS worked automatically:

```bash
docker exec app2 cat /etc/resolv.conf
```

Expected output:

```text
nameserver 127.0.0.11
options ndots:0
```

`127.0.0.11` is Docker's **embedded DNS server** running inside the container's network namespace.

---

## 5. Step 4 — Assign Static IP Addresses

Static IPs require a user-defined `--subnet` (which `lab-bridge` already has: `172.20.0.0/24`).

```bash
docker run -d \
  --name db-static \
  --network lab-bridge \
  --ip 172.20.0.50 \
  alpine sleep 3600

# Verify exact static IP
docker container inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' db-static
```

Expected output:

```text
172.20.0.50
```

Test reachability from `app2` by both IP and name:

```bash
docker exec app2 ping -c 2 172.20.0.50
docker exec app2 ping -c 2 db-static
```

> **Best Practice:** Reserve an explicit `--ip-range` for dynamic containers (e.g., `172.20.0.128/25`) and put static IPs outside it (e.g., `172.20.0.10–127`) so dynamic containers never collide with static assignments.

---

## 6. Step 5 — Connect an Existing Container to Another Network

Create a second isolated network `admin-net` and run a container `admin-box` inside it:

```bash
docker network create --subnet 172.21.0.0/24 admin-net
docker run -d --name admin-box --network admin-net alpine sleep 3600

# Before connecting: admin-box CANNOT reach app1
docker exec admin-box ping -c 2 -W 1 app1 || echo "Cannot reach app1 (isolated)"

# Live-attach admin-box to lab-bridge
docker network connect lab-bridge admin-box

# After connecting: admin-box CAN reach app1
docker exec admin-box ping -c 2 app1
```

Expected output:

```text
ping: bad address 'app1'
Cannot reach app1 (isolated)
PING app1 (172.20.0.2): 56 data bytes
64 bytes from 172.20.0.2: seq=0 ttl=64 time=0.08 ms
```

Inspect `admin-box` interfaces — it is now **dual-homed** (`eth0` on `admin-net`, `eth1` on `lab-bridge`):

```bash
docker exec admin-box ip -br addr
```

Expected output:

```text
lo               UNKNOWN        127.0.0.1/8
eth0@if22        UP             172.21.0.2/24
eth1@if24        UP             172.20.0.4/24
```

---

## 7. Step 6 — Disconnect a Container From a Network

```bash
docker network disconnect lab-bridge admin-box

# Verify isolation is restored
docker exec admin-box ping -c 1 -W 1 app1 || echo "Isolated again"
docker exec admin-box ip -br addr
```

Expected output:

```text
ping: bad address 'app1'
Isolated again
lo               UNKNOWN        127.0.0.1/8
eth0@if22        UP             172.21.0.2/24
```

---

## 8. Step 7 — Inspect Full Network Configuration

```bash
docker network inspect lab-bridge
```

Look closely at:
- `"Driver": "bridge"`
- `"IPAM": { "Config": [ { "Subnet": "172.20.0.0/24", "Gateway": "172.20.0.1" } ] }`
- `"Options"` (e.g., `com.docker.network.bridge.enable_icc`, `enable_ip_masquerade`, `host_binding_ipv4`)
- `"Containers"` — live map of every attached container with `IPv4Address` and `MacAddress`.

### Bonus: Disable Inter-Container Communication (`enable_icc=false`)

For zero-trust scenarios where containers on the same bridge should **not** talk freely unless explicitly linked/routed:

```bash
docker network create -o com.docker.network.bridge.enable_icc=false strict-net
```

---

## 9. Lab Cleanup

```bash
docker rm -f app1 app2 db-static admin-box
docker network rm lab-bridge admin-net
```

---

## 10. Practice Exercises

### Beginner
1. Create a custom bridge network `shop-net`. Start `shop-web` (`nginx:alpine`) and `shop-cli` (`alpine sleep 600`) inside it, then `wget -qO- http://shop-web` from `shop-cli`.
2. Inspect `shop-net` and record the gateway IP and both container IPs.

### Intermediate
3. Recreate `shop-net` with subnet `10.100.0.0/24` and gateway `10.100.0.1`. Start `api` with static IP `10.100.0.10` and `cache` with static IP `10.100.0.20`. Verify DNS and static IP ping in both directions.
4. Create a second network `monitoring-net`, start `prometheus` (`alpine sleep 600`) there, verify it cannot reach `api`, then connect it live to `shop-net` and verify it can reach both `api` and `cache`.

### Advanced
5. Create a bridge network with `--opt com.docker.network.bridge.enable_icc=false`. Start two containers inside it and prove they cannot ping each other even though they share the same subnet.
6. Write a short explanation of what happens when a container with a static IP stops and restarts — does it keep the static IP? What if you remove and recreate it without `--ip`?

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1 & 2:**
```bash
docker network create shop-net
docker run -d --name shop-web --network shop-net nginx:alpine
docker run -d --name shop-cli --network shop-net alpine sleep 600
docker exec shop-cli wget -qO- http://shop-web | head -n 4
docker network inspect -f 'GW={{range .IPAM.Config}}{{.Gateway}}{{end}}{{"\n"}}{{range .Containers}}{{.Name}}={{.IPv4Address}}{{"\n"}}{{end}}' shop-net
docker rm -f shop-web shop-cli && docker network rm shop-net
```

**Intermediate 3:**
```bash
docker network create --subnet=10.100.0.0/24 --gateway=10.100.0.1 shop-net
docker run -d --name api --network shop-net --ip 10.100.0.10 alpine sleep 600
docker run -d --name cache --network shop-net --ip 10.100.0.20 alpine sleep 600
docker exec api ping -c 2 cache
docker exec cache ping -c 2 10.100.0.10
```

**Intermediate 4:**
```bash
docker network create monitoring-net
docker run -d --name prometheus --network monitoring-net alpine sleep 600
docker exec prometheus ping -c 1 -W 1 api || echo "Blocked"
docker network connect shop-net prometheus
docker exec prometheus ping -c 2 api
docker exec prometheus ping -c 2 cache
docker rm -f api cache prometheus && docker network rm shop-net monitoring-net
```

**Advanced 5:**
```bash
docker network create -o com.docker.network.bridge.enable_icc=false strict-net
docker run -d --name s1 --network strict-net alpine sleep 300
docker run -d --name s2 --network strict-net alpine sleep 300
docker exec s1 ping -c 2 -W 1 s2 || echo "Blocked by enable_icc=false"
docker rm -f s1 s2 && docker network rm strict-net
```
*(Docker adds an `iptables` `DROP` rule in the `FORWARD` chain for packets entering and leaving the same bridge.)*

**Advanced 6:**
Stopping and restarting (`docker restart`) preserves the container's network config and static IP (`10.100.0.10`). Removing (`docker rm`) and recreating without `--ip` assigns the next available dynamic IP from the subnet/ip-range.

</details>
