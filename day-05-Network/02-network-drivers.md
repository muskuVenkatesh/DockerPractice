# 02 — Docker Network Drivers

Docker supports pluggable network drivers. Each driver implements a different topology for single-host, multi-host, or direct-LAN networking.

---

## 1. Quick Overview of All 6 Built-In Drivers

```mermaid
flowchart TD
    D["Docker Network Drivers"]
    D --> B["bridge (default single-host)"]
    D --> H["host (shares host netns)"]
    D --> N["none (no networking)"]
    D --> O["overlay (multi-host Swarm VXLAN)"]
    D --> M["macvlan (own MAC on physical LAN)"]
    D --> I["ipvlan (shared MAC, own IP on LAN)"]
```

---

## 2. Bridge Network (`bridge`)

- **Default driver** when you run `docker run` without `--network`.
- Creates a private software switch inside the host kernel (`docker0` or `br-<id>`).
- Two flavors:
  1. **Default bridge (`docker0`)** — legacy behavior, **no automatic DNS by container name**.
  2. **User-defined (custom) bridge** — **automatic DNS**, better isolation, supports live attach/detach, configurable subnets.

**Architecture:** `container eth0` ↔ `veth` ↔ `Linux bridge` ↔ `NAT/iptables` ↔ `host eth0`.

**Use cases:**
- Standalone containers and multi-container apps on a **single host** (dev, staging, single-node prod, Docker Compose).

**Pros:** Isolated, easy, automatic DNS (custom bridge), safe port mapping.
**Cons:** Single-host only; minor NAT/bridge overhead.

**Practical demo:**

```bash
docker network create --driver bridge my-bridge
docker run -d --name web --network my-bridge nginx:alpine
docker run --rm --network my-bridge alpine wget -qO- http://web | head -n 5
docker rm -f web && docker network rm my-bridge
```

Expected output:

```text
<!DOCTYPE html>
<html>
<head>
<title>Welcome to nginx!</title>
```

---

## 3. Host Network (`host`)

- Removes network isolation between container and host.
- Container directly uses the **host's IP address and ports**.

**Architecture:** No `veth`, no bridge, no NAT — container shares the host's network namespace.

**Use cases:**
- Ultra-low-latency apps, network monitoring tools (`tcpdump`, Prometheus node-exporter), services binding large port ranges (SIP/RTP, FTP passive).

**Pros:** Best network performance (no NAT), no `-p` needed.
**Cons:** Zero network isolation, port conflicts with host services, **Docker Desktop macOS caveat** (shares the Linux VM namespace by default, not macOS directly).

**Practical demo (Linux):**

```bash
docker run -d --name host-nginx --network host nginx:alpine
curl -s http://localhost:80 | head -n 4
docker rm -f host-nginx
```

Expected output:

```text
<!DOCTYPE html>
<html>
<head>
<title>Welcome to nginx!</title>
```

Notice `-p 80:80` is **not** passed (and Docker ignores `-p` flags with `--network host`).

---

## 4. None Network (`none`)

- Disables all external networking. Container only gets the loopback (`lo` / `127.0.0.1`) interface.

**Architecture:** Empty `netns` with only `lo`.

**Use cases:**
- Maximum security/air-gapped jobs: batch data processing, cryptography/signing, compiling untrusted code, offline backups.

**Pros:** Complete isolation, zero attack surface over network.
**Cons:** Cannot talk to anything (not even other containers or the host).

**Practical demo:**

```bash
docker run --rm --network none alpine sh -c "ip addr && ping -c 1 8.8.8.8 || echo 'No external network'"
```

Expected output:

```text
1: lo: <LOOPBACK,UP,LOWER_UP> mtu 65536 qdisc noqueue state UNKNOWN qlen 1000
    link/loopback 00:00:00:00:00:00 brd 00:00:00:00:00:00
    inet 127.0.0.1/8 scope host lo
ping: sendto: Network unreachable
No external network
```

---

## 5. Overlay Network (`overlay`)

- Connects containers running on **multiple Docker hosts** (Docker Swarm cluster) as if they were on the same virtual Layer 2 LAN.
- Encapsulates Layer 2 frames inside UDP packets using **VXLAN** (default port **4789/udp**).

**Architecture:**

```text
[Container A (10.0.1.2)] -> [Host 1 VXLAN VTEP] === UDP 4789 (underlay) === [Host 2 VXLAN VTEP] -> [Container B (10.0.1.3)]
```

**Ports required between Swarm nodes:**
- `2377/tcp` — Cluster management
- `7946/tcp` & `7946/udp` — Node discovery (gossip)
- `4789/udp` — VXLAN overlay data traffic
- Protocol `50` (ESP) — Optional, if `--opt encrypted` is enabled

**Use cases:**
- Multi-host Docker Swarm microservices, zero-NAT cross-host service discovery, built-in load balancing (VIP).

**Pros:** Multi-host, automatic DNS & routing mesh, optional IPsec encryption.
**Cons:** Requires Swarm mode, slight VXLAN encapsulation overhead (~50 bytes MTU reduction), more complex debugging.

**Practical demo (single-node Swarm works right on your Mac or Linux host):**

```bash
docker swarm init
docker network create --driver overlay --attachable my-overlay
docker service create --name ov-web --network my-overlay --replicas 2 nginx:alpine
docker service ls
docker run --rm --network my-overlay alpine wget -qO- http://ov-web | head -n 4
docker service rm ov-web
docker network rm my-overlay
docker swarm leave --force
```

Expected output (abbreviated):

```text
ID             NAME      MODE         REPLICAS   IMAGE          PORTS
x1y2z3a4b5c6   ov-web    replicated   2/2        nginx:alpine
<!DOCTYPE html>
<html>
<head>
<title>Welcome to nginx!</title>
```

> `--attachable` lets standalone `docker run` containers join a Swarm overlay network (normally only Swarm services can).

---

## 6. Macvlan Network (`macvlan`)

- Assigns each container its **own unique MAC address** directly on the host's physical network (VLAN/LAN).
- External routers/switches see the container as a **physical device**.

**Architecture:** Container `eth0` (own MAC + LAN IP) attaches directly to host NIC `eth0` (sub-interface/parent). No bridge NAT.

**Use cases:**
- Legacy apps expecting direct LAN presence or L2 broadcasts/multicast.
- Network appliances, DHCP clients, or migrating VMs to containers without changing IP schemes.

**Pros:** No NAT, native LAN performance, direct physical-network IP per container.
**Cons:**
- Host cannot communicate directly with its own `macvlan` containers (kernel security design; workaround is a host macvlan shim interface).
- Switches/cloud providers (AWS/GCP) often restrict multiple MACs per port or block promiscuous mode.
- Wi-Fi NICs typically drop frames with extra MAC addresses.
- **Not directly usable on Docker Desktop macOS** for LAN IPs — practice on a Linux host/VM.

**Practical demo (Linux host with parent interface `eth0` on `192.168.1.0/24`):**

```bash
docker network create -d macvlan \
  --subnet=192.168.1.0/24 \
  --gateway=192.168.1.1 \
  --ip-range=192.168.1.240/28 \
  -o parent=eth0 \
  lan-macvlan

docker run -d --name mv-app --network lan-macvlan --ip=192.168.1.241 nginx:alpine
```

> **Tip:** Always pass `--ip-range` that excludes your router's DHCP pool so Docker never hands out an IP already leased to a laptop or printer!

---

## 7. IPvlan Network (`ipvlan`)

- Gives containers direct IPs on the physical network like `macvlan`, **but all containers share the host's MAC address** (avoiding MAC-per-port limits on cloud NICs and managed switches).
- Two modes:
  - **L2 mode** (`ipvlan_mode=l2`): Works like a Layer 2 switch on the parent interface (default).
  - **L3 mode** (`ipvlan_mode=l3`): Routes traffic at Layer 3; host acts as router, no broadcasts/multicast, supports multiple subnets on one parent NIC.

**Use cases:**
- High-density telecom/cloud workloads where switches cap MAC addresses per port or disallow promiscuous mode.
- Environments needing IPv4/IPv6 routed underlay without NAT or VXLAN overhead.

**Pros:** No MAC proliferation, no NAT, excellent performance, works where `macvlan` hits switch MAC limits.
**Cons:** No DHCP in L2/L3 reliably (shared MAC), host-to-container restriction still applies, requires Linux kernel 4.2+, not directly usable on macOS LAN.

**Practical demo (Linux host):**

```bash
# L2 mode
docker network create -d ipvlan \
  --subnet=192.168.1.0/24 \
  --gateway=192.168.1.1 \
  -o parent=eth0 \
  -o ipvlan_mode=l2 \
  lan-ipvlan-l2

# L3 mode (no gateway needed)
docker network create -d ipvlan \
  --subnet=10.10.10.0/24 \
  --subnet=10.10.20.0/24 \
  -o parent=eth0 \
  -o ipvlan_mode=l3 \
  lan-ipvlan-l3
```

---

## 8. Complete Driver Comparison Matrix

| Feature | Bridge (Custom) | Host | None | Overlay | Macvlan | IPvlan |
|---|---|---|---|---|---|---|
| **Scope** | Single host | Single host | Single host | Multi-host (Swarm) | Physical LAN | Physical LAN |
| **Network Isolation** | High | None | Complete | High | High | High |
| **Container Own IP** | Yes (private) | No (host IP) | Loopback only | Yes (virtual) | Yes (LAN IP) | Yes (LAN/routed IP) |
| **Container Own MAC** | Yes (virtual) | No | No | Yes (virtual) | **Yes (on LAN)** | **No (shared MAC)** |
| **NAT Required** | Yes (outbound/DNAT) | No | N/A | No (container-to-container) | No | No |
| **Port Mapping (`-p`)** | Yes | Ignored | No | Yes (ingress routing mesh) | No | No |
| **Auto DNS by Name** | **Yes** | No | No | **Yes** | Yes (if custom/DNS) | Yes (if custom/DNS) |
| **Performance** | Good | Best | N/A | Good (VXLAN overhead) | Near-native | Near-native |
| **Host ↔ Container** | Via bridge/`-p` | Direct | No | Via ingress/published port | Blocked (needs shim) | Blocked (needs shim) |
| **Works on macOS Desktop** | Yes | VM only* | Yes | Yes (single-node Swarm) | VM only | VM only |
| **Best For** | Dev, Compose, single-node apps | Low-latency & host tools | Air-gapped jobs | Multi-host Swarm | Legacy LAN apps | Switch-restricted high-density |

\*Unless Host Networking is explicitly enabled in Docker Desktop settings.

---

## 9. Decision Guide — Which Driver Should I Pick?

- Running containers on **one machine** (90% of apps & Docker Compose)? → **Custom `bridge`**
- Running across **multiple Docker Swarm hosts**? → **`overlay`**
- Need **maximum throughput / direct host port binding** on Linux? → **`host`**
- Running **offline / untrusted batch workloads**? → **`none`**
- Legacy app needs a **real LAN IP & own MAC**? → **`macvlan`**
- Need real LAN/routed IPs **without extra MAC addresses**? → **`ipvlan`**

---

## 10. Practice Exercises

### Beginner
1. List all default Docker networks and identify which driver each uses (`bridge`, `host`, `null`).
2. Run a container using `--network none` and confirm it has only the `lo` interface.

### Intermediate
3. Run an Nginx container on a **custom bridge** network and another container that fetches its homepage using the container name. Then repeat on the **default bridge** network and note what happens.
4. Compare `ip addr` output inside a `bridge` container vs a `host` container (Linux) — describe at least 3 differences.

### Advanced
5. Explain in your own words why `ipvlan` is often chosen over `macvlan` in cloud/enterprise data centers, and compare `ipvlan L2` vs `ipvlan L3`.
6. Create an `--attachable` overlay network in a single-node Swarm, connect both a Swarm service and a standalone container to it, and verify DNS resolution from the standalone container to the Swarm service name.

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1:**
```bash
docker network ls
```
Expected: `bridge` (`bridge`), `host` (`host`), `none` (`null`).

**Beginner 2:**
```bash
docker run --rm --network none alpine ip link show
```
Expected: only `1: lo: ...`.

**Intermediate 3:**
```bash
# Custom bridge -> works
docker network create test-br
docker run -d --name n1 --network test-br nginx:alpine
docker run --rm --network test-br alpine wget -qO- http://n1 | head -n 3
docker rm -f n1 && docker network rm test-br

# Default bridge -> fails (no auto DNS)
docker run -d --name n2 nginx:alpine
docker run --rm alpine wget -qO- http://n2 || echo "DNS failed on default bridge"
docker rm -f n2
```

**Intermediate 4:**
In `host` mode, the container shows: (1) all host NICs (`eth0`, `docker0`, `br-*`, etc.), (2) the host's real IP address, and (3) identical MAC addresses and routes to the host. In `bridge` mode, only `lo` and a private `eth0` (`172.17.x.x`) appear.

**Advanced 5:**
Enterprise switches/cloud hypervisors often enforce **MAC address caps per port** or disable promiscuous mode. `ipvlan` shares the host's single MAC across all containers, avoiding those blocks. L2 acts as a virtual switch (same subnet, supports broadcast/ARP), while L3 acts as a router (multiple subnets, no broadcast/multicast, lower L2 noise).

**Advanced 6:**
```bash
docker swarm init
docker network create -d overlay --attachable adv-ov
docker service create --name svc-web --network adv-ov nginx:alpine
docker run --rm --network adv-ov alpine wget -qO- http://svc-web | head -n 3
docker service rm svc-web && docker network rm adv-ov && docker swarm leave --force
```

</details>
