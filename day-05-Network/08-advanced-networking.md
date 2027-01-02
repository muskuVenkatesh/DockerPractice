# 08 — Advanced Docker Networking

This module covers multi-host overlay networks, Docker Swarm networking, Macvlan/IPvlan deep dives, internal/external networks, multi-network containers, static IPv4/IPv6, isolation patterns, and production security best practices.

---

## 1. Overlay Networking & Docker Swarm

An **overlay network** spans multiple Docker Engine hosts running in **Swarm mode**. It creates a virtual Layer 2 network on top of the physical/cloud Layer 3 underlay using **VXLAN** (UDP port `4789`).

### Architecture & Key Swarm Networks

When you run `docker swarm init`, Docker automatically creates two special networks:
1. **`ingress`** (`overlay`): Powers the **routing mesh** — publishing `-p 8080:80` on a Swarm service makes port `8080` reachable on **every node** in the cluster, automatically load-balancing requests to healthy tasks.
2. **`docker_gwbridge`** (`bridge`): Connects overlay-attached containers to the host's physical network for outbound internet access and published ingress ports.

### Encrypted Overlay Networks (IPsec)

By default, overlay **control-plane** gossip is encrypted, **data-plane** VXLAN traffic is NOT. Enable IPsec AES-GCM encryption with `--opt encrypted`:

```bash
docker network create \
  --driver overlay \
  --opt encrypted \
  --attachable \
  --subnet 10.20.0.0/24 \
  secure-overlay
```

> **Firewall reminder:** `--opt encrypted` requires IP protocol **50 (ESP)** to be allowed between Swarm nodes, in addition to `2377/tcp`, `7946/tcp+udp`, and `4789/udp`.

### VIP vs DNSRR Endpoint Modes in Swarm

| Mode | How it works | When to use |
|---|---|---|
| **`vip`** (default) | Assigns one Virtual IP per service; IPVS in kernel load-balances packets across replicas | Most HTTP/TCP microservices |
| **`dnsrr`** (DNS Round-Robin) | No VIP; embedded DNS returns all replica task IPs directly | Custom load balancers (Nginx/HAProxy/Envoy), databases, gRPC |

```bash
docker service create \
  --name worker \
  --endpoint-mode dnsrr \
  --network secure-overlay \
  --replicas 3 \
  nginx:alpine
```

### MTU Considerations for VXLAN

VXLAN adds ~50 bytes of outer header overhead. On cloud VPCs with 1500-byte or 1450-byte MTU (e.g., GCP uses `1460`), set overlay MTU to `1400` or `1350` to avoid fragmented/dropped TLS packets:

```bash
docker network create -d overlay --opt com.docker.network.driver.mtu=1400 cloud-overlay
```

---

## 2. Macvlan Networking (Deep Dive)

Macvlan attaches containers directly to a physical LAN interface with **unique MAC addresses** per container.

### 802.1Q VLAN Trunking (Multi-Subnet on One NIC)

```bash
# Sub-interface eth0.10 -> VLAN 10 (Linux host)
docker network create -d macvlan \
  --subnet=192.168.10.0/24 \
  --gateway=192.168.10.1 \
  -o parent=eth0.10 \
  vlan10-macvlan

# Sub-interface eth0.20 -> VLAN 20
docker network create -d macvlan \
  --subnet=192.168.20.0/24 \
  --gateway=192.168.20.1 \
  -o parent=eth0.20 \
  vlan20-macvlan
```

### Fixing Host-to-Macvlan Communication (Shim Interface Workaround)

By Linux kernel design, the host NIC **cannot** talk directly to its own `macvlan` child containers. Fix on Linux by creating a `macvlan` shim interface on the host:

```bash
# 1. Create macvlan shim on host
sudo ip link add macvlan-shim link eth0 type macvlan mode bridge

# 2. Assign an IP OUTSIDE the container --ip-range and DHCP pool
sudo ip addr add 192.168.1.223/32 dev macvlan-shim
sudo ip link set macvlan-shim up

# 3. Route the container range through the shim
sudo ip route add 192.168.1.240/28 dev macvlan-shim
```

Now the host can reach `192.168.1.241–254` through `macvlan-shim`!

---

## 3. IPvlan Networking (Deep Dive)

IPvlan shares the **host's MAC address** across all containers attached to the parent NIC.

### L2 vs L3 Mode

| Feature | IPvlan L2 | IPvlan L3 |
|---|---|---|
| Layer | Layer 2 (bridge/switch) | Layer 3 (IP router) |
| Broadcast / Multicast | Supported | **Blocked** |
| Gateway required | Yes (same subnet) | No (uses host L3 routing) |
| Multiple subnets on 1 NIC | Single subnet (per network) | **Multiple subnets supported** |
| External access | Same VLAN directly | Upstream router needs static route to host |

```bash
# IPvlan L3 multi-subnet example (Linux)
docker network create -d ipvlan \
  --subnet=10.30.1.0/24 \
  --subnet=10.30.2.0/24 \
  -o parent=eth0 \
  -o ipvlan_mode=l3 \
  ipvlan-l3-net

docker run -d --name node-a --network ipvlan-l3-net --ip 10.30.1.10 alpine sleep 3600
docker run -d --name node-b --network ipvlan-l3-net --ip 10.30.2.10 alpine sleep 3600
```

`node-a` (`10.30.1.10`) can route directly to `node-b` (`10.30.2.10`) through the Linux kernel with zero NAT and zero VXLAN overhead!

---

## 4. Internal vs External Networks

### Internal Network (`--internal`)
- Blocks all outbound traffic to external networks/internet and removes `MASQUERADE` rules.
- Containers inside can still communicate freely with each other.
- Ideal for **databases, caches, queues, and internal microservices**.

```bash
docker network create --internal --subnet 172.28.0.0/24 db-internal
docker run -d --name db-only --network db-internal alpine sleep 300
docker exec db-only ping -c 1 -W 1 8.8.8.8 || echo "Internet blocked as designed!"
```

### External Networks (Compose Cross-Stack Sharing)
An **external network** is created outside a Compose project and referenced by multiple independent stacks:

```bash
# Created once (e.g., shared reverse-proxy network for Traefik/Nginx)
docker network create edge-proxy
```

```yaml
# Inside Stack A's AND Stack B's docker-compose.yml
networks:
  edge-proxy:
    external: true
```

---

## 5. Multi-Network Containers & Routing Priority

When a container connects to multiple networks (e.g., `frontend-net` and `backend-net`):
- It receives one interface per network (`eth0`, `eth1`, ...).
- **Default gateway** is chosen from the network with the **lexicographically first name** (or earliest attached network if attached dynamically via `docker network connect`).
- To reach the internet when one network is `internal: true`, Docker smartly places the default route on the **non-internal** network!

**Inspect default route on a dual-homed container:**

```bash
docker exec <container> ip route
```

**Set network priority explicitly in Docker Compose:**

```yaml
networks:
  frontend-net:
    priority: 1000   # higher priority = preferred default gateway
  backend-net:
    priority: 100
```

---

## 6. Static IP Configuration (IPv4 & IPv6)

```bash
# IPv4 static IP with reserved dynamic range
docker network create \
  --subnet 172.26.0.0/24 \
  --ip-range 172.26.0.128/25 \
  --gateway 172.26.0.1 \
  static-net

docker run -d --name primary-db --network static-net --ip 172.26.0.10 postgres:16-alpine
```

In Docker Compose:

```yaml
services:
  db:
    image: postgres:16-alpine
    networks:
      static-net:
        ipv4_address: 172.26.0.10

networks:
  static-net:
    ipam:
      config:
        - subnet: 172.26.0.0/24
          ip_range: 172.26.0.128/25
          gateway: 172.26.0.1
```

> **Note:** In real-world microservices, prefer **DNS names/aliases** over hardcoded static IPs — containers are ephemeral and scale horizontally. Reserve static IPs only for legacy firewalls, appliances, or strict peering configs.

---

## 7. Network Security & Production Best Practices

1. **Never use the default `bridge` (`docker0`)** in production — always create custom networks per app/tier.
2. **Isolate data tiers** (`MySQL`, `Postgres`, `Redis`, `RabbitMQ`) on `internal: true` networks with **no `ports:`** published.
3. **Bind internal host ports to `127.0.0.1`** (`-p 127.0.0.1:5432:5432`) because Docker's `DNAT` bypasses `ufw` on Linux.
4. **Use the `DOCKER-USER` iptables chain** for host-level firewall rules affecting containers (Docker never overwrites `DOCKER-USER`).
5. **Encrypt Swarm overlay traffic** (`--opt encrypted`) for cross-host traffic over shared/cloud VPCs.
6. **Disable inter-container communication** (`enable_icc=false`) on shared multi-tenant bridges.
7. **Configure `default-address-pools`** in `/etc/docker/daemon.json` so Docker subnets don't collide with AWS VPCs or office VPNs:
   ```json
   {
     "default-address-pools": [
       { "base": "10.200.0.0/16", "size": 24 }
     ]
   }
   ```
8. **Avoid `--network host`** unless genuinely required for performance or host telemetry.
9. **Use a reverse proxy (Nginx/Traefik/Caddy)** on a dedicated `edge-proxy` network with TLS termination, instead of exposing 20 container ports publicly.
10. **Set `--dns` & lower MTU explicitly** when running on corporate VPNs or cloud overlays to prevent flaky DNS/TLS timeouts.

---

## 8. Practice Exercises

### Beginner
1. Create an `--internal` bridge network `airgap-net`, run an Alpine container inside it, and prove it cannot reach `8.8.8.8`.
2. Create an external network `shared-edge` and inspect its JSON config to verify `"Internal": false`.

### Intermediate
3. Attach a running container to both `airgap-net` (`--internal`) and a regular bridge `egress-net`. Confirm it can ping another container on `airgap-net` AND reach the internet (via `egress-net`). Inspect `ip route` to see which interface holds the default gateway.
4. Initialize a single-node Swarm, create an **encrypted** `--attachable` overlay network with subnet `10.22.0.0/24`, inspect it to verify `"encrypted"` appears under `Options`, then clean up.

### Advanced
5. Design a **zero-trust 3-network Compose topology** (on paper or YAML) for a payment app with: `traefik` (edge), `web`, `payments-api`, `fraud-worker`, `postgres`, and `redis`. List which networks each service joins, which are `internal: true`, and which ports (if any) are published.
6. Write the exact `iptables` rule using the `DOCKER-USER` chain to allow established traffic and drop new external connections to container port `3306` on interface `eth0`.

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1 & 2:**
```bash
docker network create --internal airgap-net
docker run --rm --network airgap-net alpine ping -c 1 -W 1 8.8.8.8 || echo "Blocked!"
docker network create shared-edge
docker network inspect -f '{{.Internal}}' shared-edge   # false
docker network rm airgap-net shared-edge
```

**Intermediate 3:**
```bash
docker network create --internal airgap-net
docker network create egress-net
docker run -d --name db-a --network airgap-net alpine sleep 300
docker run -d --name app-dual --network airgap-net alpine sleep 300
docker network connect egress-net app-dual
docker exec app-dual ip route
docker exec app-dual ping -c 2 db-a
docker rm -f db-a app-dual && docker network rm airgap-net egress-net
```
The default route points to `egress-net`'s gateway (`eth1`), while `airgap-net`'s subnet uses `eth0`.

**Intermediate 4:**
```bash
docker swarm init
docker network create -d overlay --opt encrypted --attachable --subnet 10.22.0.0/24 enc-ov
docker network inspect -f '{{json .Options}}' enc-ov
docker network rm enc-ov
docker swarm leave --force
```

**Advanced 5:**
- `edge-net` (bridge): `traefik`, `web` — only `traefik` publishes `80:80` and `443:443`.
- `app-net` (bridge, `internal: true`): `web`, `payments-api`, `fraud-worker`.
- `data-net` (bridge, `internal: true`): `payments-api`, `fraud-worker`, `postgres`, `redis`.
- Zero ports published on `web`, `payments-api`, `fraud-worker`, `postgres`, or `redis`.

**Advanced 6:**
```bash
sudo iptables -I DOCKER-USER -i eth0 -p tcp --dport 3306 -m conntrack --ctstate NEW -j DROP
```
*(Inserted at top of `DOCKER-USER` so Docker processes it before allowing forwarded container traffic.)*

</details>
