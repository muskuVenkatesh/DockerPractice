# 01 — Docker Networking Fundamentals

---

## 1. What Is Docker Networking?

Docker networking is the mechanism that allows containers to communicate with:
1. **Other containers** on the same host.
2. **The host machine** running Docker.
3. **External networks** (the internet, corporate LANs, cloud VPCs).
4. **Containers on other hosts** (via overlay networks or orchestration).

Docker implements networking using the **Container Network Model (CNM)** and standard **Linux kernel networking primitives** (`netns`, `veth`, Linux bridges, `iptables`/`nftables`, and routing tables).

---

## 2. Why Do We Need Docker Networking?

Without networking:
- A web server container (Nginx) could not talk to an API or PHP container.
- An application could not query a database container (MySQL/Postgres) or cache (Redis).
- Users could not reach containerized web apps from a browser.
- Every service would have to live inside a single monolithic container (violating microservices best practices).

Docker networking also provides **isolation** — a database container should accept traffic from your backend API, **not** directly from the public internet or unrelated frontend containers.

---

## 3. Docker Network Architecture (CNM)

Docker's **Container Network Model (CNM)** consists of three building blocks:

```mermaid
flowchart LR
    subgraph Host["Docker Host (Linux Kernel)"]
        subgraph N1["Sandbox (Container A netns)"]
            EP1["Endpoint (eth0)"]
        end
        subgraph N2["Sandbox (Container B netns)"]
            EP2["Endpoint (eth0)"]
        end
        subgraph NET["Network (Linux Bridge: docker0 / br-xxxx)"]
            V1["vethA"]
            V2["vethB"]
        end
        EP1 <-->|veth pair| V1
        EP2 <-->|veth pair| V2
        NET <-->|NAT / iptables| ETH0["Host NIC (eth0)"]
    end
    ETH0 <--> INET["Internet / LAN"]
```

| CNM Component | Meaning | Linux Implementation |
|---|---|---|
| **Sandbox** | Isolated network stack of a container (interfaces, routes, DNS, firewall rules) | Linux Network Namespace (`netns`) |
| **Endpoint** | Joins a sandbox to a network (can attach to multiple networks via multiple endpoints) | One end of a `veth` pair (`eth0`, `eth1`, ...) |
| **Network** | Group of endpoints that can communicate directly | Linux bridge, VXLAN overlay, macvlan, etc. |

---

## 4. How Containers Communicate With Each Other

### Case A: Same Host, Same Bridge Network (Layer 2 switching)
1. Container A sends a packet to Container B's IP (e.g., `172.18.0.3`).
2. The packet leaves Container A's `eth0` through its `veth` pair to the host's bridge (`br-xxxx`).
3. The Linux bridge learns MAC addresses like a physical Ethernet switch and forwards the frame straight to Container B's `veth` peer.
4. No NAT is required for container-to-container traffic on the same bridge.

### Case B: Container to Internet (Outbound NAT / Masquerade)
1. Container A sends a packet to `8.8.8.8`.
2. Its default gateway is the bridge IP (e.g., `172.18.0.1`).
3. The Linux kernel enables IP forwarding (`net.ipv4.ip_forward = 1`) and routes the packet out the host's `eth0`.
4. An `iptables` `MASQUERADE` rule rewrites the source IP from `172.18.0.2` to the host's IP so replies know how to return.
5. Replies are un-NATted via **conntrack** (connection tracking) and sent back into the bridge to Container A.

### Case C: External Client to Container (Inbound Port Mapping / DNAT)
1. Client connects to `<host-ip>:8080`.
2. `iptables` `DNAT` rule (and optionally `docker-proxy`) rewrites destination from `<host-ip>:8080` to `172.18.0.2:80`.
3. Container A processes the request and replies; conntrack reverses the translation.

---

## 5. Core Linux Primitives Inside Docker

### 5.1 Network Namespaces (`netns`)
Every container gets its own isolated network namespace with:
- Its own loopback (`lo` / `127.0.0.1`) — **`localhost` inside Container A is NOT `localhost` inside Container B or the host!**
- Its own Ethernet interface (`eth0`), IP address, routing table, ARP table, and socket table.

**Inspect a container's namespace (works on Linux and Docker Desktop):**

```bash
docker run --rm alpine ip addr show
```

Expected output:

```text
1: lo: <LOOPBACK,UP,LOWER_UP> mtu 65536 qdisc noqueue state UNKNOWN qlen 1000
    link/loopback 00:00:00:00:00:00 brd 00:00:00:00:00:00
    inet 127.0.0.1/8 scope host lo
2: eth0@if12: <BROADCAST,MULTICAST,UP,LOWER_UP,M-DOWN> mtu 1500 qdisc noqueue state UP
    link/ether 02:42:ac:11:00:02 brd ff:ff:ff:ff:ff:ff
    inet 172.17.0.2/16 brd 172.17.255.255 scope global eth0
```

Notice `eth0@if12` — the `@if12` points to interface index `12`, which is the paired `veth` interface living on the host's bridge!

### 5.2 Virtual Ethernet (`veth`) Pairs
A `veth` pair works like a **virtual patch cable** with two ends:
- **End 1:** Moved inside the container's network namespace and renamed `eth0`.
- **End 2:** Stays on the host network namespace (named `vethXXXXXX`) and is plugged into the Linux bridge.

Anything written to one end pops out the other immediately.

### 5.3 Linux Bridges (`docker0` and `br-<id>`)
A Linux bridge is a **software Layer 2 switch** inside the kernel:
- Docker creates a default bridge named `docker0` (usually `172.17.0.1/16`).
- Every custom bridge you create (e.g., `app-net`) gets its own bridge interface named `br-<first-12-chars-of-network-id>`.
- Multiple `veth` ends attach to the same bridge so containers can talk at Layer 2.

On a native Linux host, you can inspect them with:

```bash
# On Linux host (or inside Docker Desktop VM)
ip link show type bridge
brctl show docker0        # if bridge-utils is installed
ip addr show docker0
```

Expected output (Linux):

```text
3: docker0: <BROADCAST,MULTICAST,UP,LOWER_UP> mtu 1500 qdisc noqueue state UP
    link/ether 02:42:ab:cd:ef:01 brd ff:ff:ff:ff:ff:ff
    inet 172.17.0.1/16 brd 172.17.255.255 scope global docker0
```

### 5.4 IP Addresses and Subnetting (CIDR)

Docker uses **private RFC 1918 IP ranges** (`172.17.0.0/16`, `172.18.0.0/16`, ..., `192.168.0.0/16`, `10.0.0.0/8`) with **CIDR notation** (`IP/prefix`).

| CIDR | Subnet Mask | Total IPs | Usable Container IPs (approx.) | Common Use |
|---|---|---|---|---|
| `/16` | `255.255.0.0` | 65,536 | 65,533 (minus network, gateway, broadcast) | Default `docker0` (`172.17.0.0/16`) |
| `/24` | `255.255.255.0` | 256 | 253 | Custom app networks (`172.20.0.0/24`) |
| `/28` | `255.255.255.240` | 16 | 13 | Small isolated DB subnet |
| `/29` | `255.255.255.248` | 8 | 5 | Tight point-to-point/micro subnet |
| `/30` | `255.255.255.252` | 4 | 1 usable (+ gateway) | Minimal two-node link |

**Quick formula:**

$$
\text{Total IPs} = 2^{32 - \text{prefix}}
$$

For `172.20.0.0/24`:
- Network address: `172.20.0.0`
- Default gateway (Docker bridge): `172.20.0.1`
- First container IP: `172.20.0.2`
- Broadcast address: `172.20.0.255`

> **Real-world warning:** Docker's default subnet pool (`172.17.0.0/12` and `192.168.x.x/20`) can conflict with corporate VPNs or office LANs! Configure `default-address-pools` in `/etc/docker/daemon.json` to avoid collisions.

### 5.5 NAT and Port Forwarding (`iptables` / `nftables`)

- **SNAT / MASQUERADE** (Source NAT): Rewrites outbound container source IPs to the host's IP so external servers can reply.
- **DNAT** (Destination NAT): Rewrites inbound traffic hitting host port `-p 8080:80` to the container's `172.17.0.2:80`.
- **Docker chains in `iptables`:**
  - `nat` table: `DOCKER` chain (DNAT rules) and `POSTROUTING` (MASQUERADE).
  - `filter` table: `DOCKER`, `DOCKER-USER` (for your custom firewall rules), and `DOCKER-ISOLATION-STAGE-1/2` (prevents cross-bridge communication!).

---

## 6. Host Networking vs Container (Bridge) Networking

| Feature | Container Networking (Bridge) | Host Networking (`--network host`) |
|---|---|---|
| Network namespace | Isolated per container | Shared with host |
| IP address | Own private IP (e.g., `172.17.0.2`) | Host's IP directly |
| Port mapping (`-p`) | Required to expose ports | Ignored (binds directly to host ports) |
| Port conflicts | Two containers can both use port `80` | Two containers **cannot** both bind port `80` |
| Performance | Slight NAT/bridge overhead | Near-native (no NAT, no `veth`) |
| Security / isolation | High | Low (container sees host network interfaces) |
| `localhost` | Points to container itself | Points to the host |

---

## 7. Quick Hands-On Inspection

Run a container and inspect its routing table and DNS config:

```bash
docker run --rm alpine sh -c "echo '--- IP ---' && ip addr show eth0 && echo '--- ROUTES ---' && ip route && echo '--- DNS ---' && cat /etc/resolv.conf"
```

Expected output:

```text
--- IP ---
2: eth0@if14: <BROADCAST,MULTICAST,UP,LOWER_UP,M-DOWN> mtu 1500 qdisc noqueue state UP
    link/ether 02:42:ac:11:00:02 brd ff:ff:ff:ff:ff:ff
    inet 172.17.0.2/16 brd 172.17.255.255 scope global eth0
--- ROUTES ---
default via 172.17.0.1 dev eth0
172.17.0.0/16 dev eth0 scope link src 172.17.0.2
--- DNS ---
nameserver 192.168.65.7
```

- `default via 172.17.0.1 dev eth0` sends all non-local traffic to the Linux bridge gateway.
- `172.17.0.0/16 dev eth0` sends same-subnet traffic directly over Layer 2.
- `/etc/resolv.conf` shows the DNS server (on a **custom** bridge network, this becomes `127.0.0.11`, Docker's embedded DNS).

---

## 8. Practice Exercises

### Beginner
1. Run an `alpine` container and display its IP address, default gateway, and MAC address.
2. Verify what `127.0.0.1` resolves to inside two separate containers — confirm they do not share loopback.

### Intermediate
3. Calculate the network address, gateway (Docker default), broadcast address, and usable IP count for `10.50.10.0/26`.
4. Create a bridge network with subnet `10.50.10.0/26`, run a container inside it, and verify its IP and routing table match your calculation.

### Advanced
5. Start two containers on two different custom bridge networks (`net-a` and `net-b`). Prove that Container A cannot ping Container B's IP directly, and explain which kernel mechanism blocks it.
6. Check outbound connectivity from a container (`ping -c 2 8.8.8.8` or `wget -qO- https://example.com | head -n 5`) and trace the exact path the packet takes from container `eth0` to the internet and back.

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1:**
```bash
docker run --rm alpine sh -c "ip addr show eth0 && ip route"
```
Look for `link/ether` (MAC), `inet` (IP/CIDR), and `default via` (gateway).

**Beginner 2:**
```bash
docker run -d --name c1 nginx:alpine
docker run --rm alpine wget -qO- http://127.0.0.1 || echo "Connection refused as expected"
docker rm -f c1
```
Each container has its own network namespace (`netns`), so `127.0.0.1` inside `alpine` refers only to `alpine`, not `c1`.

**Intermediate 3:**
For `10.50.10.0/26`:
- Total IPs: $2^{32-26} = 64$
- Network: `10.50.10.0`
- Gateway (Docker default): `10.50.10.1`
- Broadcast: `10.50.10.63`
- Usable container IPs: `10.50.10.2` through `10.50.10.62` (61 containers).

**Intermediate 4:**
```bash
docker network create --subnet=10.50.10.0/26 calc-net
docker run --rm --network calc-net alpine sh -c "ip addr show eth0 && ip route"
docker network rm calc-net
```
Expected: IP is `10.50.10.2/26`, default route `via 10.50.10.1`.

**Advanced 5:**
```bash
docker network create net-a && docker network create net-b
docker run -d --name ca --network net-a alpine sleep 300
docker run -d --name cb --network net-b alpine sleep 300
CB_IP=$(docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' cb)
docker exec ca ping -c 2 -W 1 "$CB_IP" || echo "Blocked as expected"
docker rm -f ca cb && docker network rm net-a net-b
```
Why: Docker inserts `DROP` rules in the `DOCKER-ISOLATION-STAGE-1` and `DOCKER-ISOLATION-STAGE-2` `iptables` chains to isolate separate bridge networks from each other.

**Advanced 6:**
```bash
docker run --rm alpine sh -c "ip route get 8.8.8.8 && wget -qO- http://example.com | head -n 3"
```
Path: `container eth0` → `veth` pair → `docker0` bridge → kernel IP forwarding (`ip_forward=1`) → `iptables MASQUERADE` → host NIC → internet → conntrack un-NATs reply back to container `eth0`.

</details>
