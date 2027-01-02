# 03 — Docker Network Commands (Complete CLI Reference)

Every essential command explained with **why it is used**, **what happens internally**, **runnable examples**, and **expected output**.

---

## 1. `docker network ls` — List All Networks

**Why:** Quickly view all Docker networks, their IDs, drivers, and scope (`local` vs `swarm`).
**Internally:** Reads network metadata from Docker daemon's embedded key-value store (`libnetwork` state in `/var/lib/docker/network/files/local-kv.db`).

```bash
docker network ls
```

Expected output:

```text
NETWORK ID     NAME      DRIVER    SCOPE
a1b2c3d4e5f6   bridge    bridge    local
b2c3d4e5f6a1   host      host      local
c3d4e5f6a1b2   none      null      local
```

**Useful filters & formatting:**

```bash
# Filter by driver
docker network ls --filter driver=bridge

# Show only network IDs
docker network ls -q

# Custom table output
docker network ls --format "table {{.Name}}\t{{.Driver}}\t{{.Scope}}"
```

---

## 2. `docker network create` — Create a Custom Network

**Why:** Create isolated networks with custom subnets, gateways, IP ranges, drivers, labels, or `--internal` mode.
**Internally:** Allocates a subnet (auto or user-supplied), creates a Linux bridge interface (`br-<12-char-id>`), adds `iptables` isolation and NAT rules (unless `--internal`).

```bash
# Basic custom bridge network
docker network create app-net

# Production-style custom bridge with explicit IPAM
docker network create \
  --driver bridge \
  --subnet 172.25.0.0/24 \
  --ip-range 172.25.0.128/25 \
  --gateway 172.25.0.1 \
  --label env=dev \
  --opt com.docker.network.bridge.name=br-prod-app \
  prod-app-net
```

Expected output (returns full 64-char Network ID):

```text
4f9b2c1a8e7d6c5b4a3f2e1d0c9b8a7f6e5d4c3b2a1f0e9d8c7b6a5f4e3d2c1b
```

| Flag | Purpose |
|---|---|
| `-d, --driver` | Driver (`bridge`, `overlay`, `macvlan`, `ipvlan`) |
| `--subnet` | Subnet in CIDR format (e.g., `172.25.0.0/24`) |
| `--ip-range` | Subset of `--subnet` used for dynamic container IP allocation |
| `--gateway` | IPv4/IPv6 gateway (bridge IP) |
| `--internal` | Blocks outbound internet access (`MASQUERADE` omitted) |
| `--attachable` | Allows standalone containers to join an `overlay` network |
| `-o, --opt` | Driver-specific options (e.g., `parent=eth0`, `enable_icc=false`, `encrypted`) |
| `--ipv6` | Enable IPv6 addressing |

---

## 3. `docker network inspect` — Inspect Network Details

**Why:** Check subnet, gateway, driver options, and every container currently attached (with IPv4/MAC).
**Internally:** Queries the daemon's live `libnetwork` state and returns JSON.

```bash
docker network inspect prod-app-net
```

Expected output (abbreviated):

```json
[
    {
        "Name": "prod-app-net",
        "Id": "4f9b2c1a8e7d...",
        "Driver": "bridge",
        "Internal": false,
        "IPAM": {
            "Driver": "default",
            "Config": [
                {
                    "Subnet": "172.25.0.0/24",
                    "IPRange": "172.25.0.128/25",
                    "Gateway": "172.25.0.1"
                }
            ]
        },
        "Containers": {},
        "Options": {
            "com.docker.network.bridge.name": "br-prod-app"
        }
    }
]
```

**Handy Go-template one-liners:**

```bash
# Get subnet only
docker network inspect -f '{{range .IPAM.Config}}{{.Subnet}}{{end}}' prod-app-net

# List connected containers and their IPs
docker network inspect -f '{{range .Containers}}{{.Name}} -> {{.IPv4Address}}{{"\n"}}{{end}}' prod-app-net
```

---

## 4. `docker network connect` — Attach a Running Container

**Why:** Connect an already-running container to an **additional** network without recreating it (multi-homing).
**Internally:** Creates a **new `veth` pair**, adds one end to the container's `netns` (as `eth1`, `eth2`, etc.), plugs the other end into the target bridge, updates `/etc/hosts` & embedded DNS entries.

```bash
docker run -d --name api alpine sleep 600
docker network connect --ip 172.25.0.10 --alias backend-api prod-app-net api
```

Verify the container now has **two** interfaces (`eth0` on default `bridge`, `eth1` on `prod-app-net`):

```bash
docker exec api ip addr show
```

Expected output (excerpt):

```text
2: eth0@if18: ... inet 172.17.0.2/16 ...
3: eth1@if20: ... inet 172.25.0.10/24 ...
```

---

## 5. `docker network disconnect` — Detach a Container

**Why:** Remove a container from a network to revoke access or isolate a compromised service without stopping it.
**Internally:** Deletes the `veth` pair, removes its IP from the bridge/DNS table, and cleans up `netns` endpoint.

```bash
docker network disconnect prod-app-net api

# Force disconnect even if container is in an inconsistent state
docker network disconnect -f prod-app-net api
```

No stdout on success (exit code `0`).

---

## 6. `docker network rm` — Delete Specific Network(s)

**Why:** Clean up unused custom networks and free subnets/bridge interfaces.
**Internally:** Verifies no active containers are attached, deletes the Linux bridge (`br-xxxx`), and removes associated `iptables` rules.

```bash
docker rm -f api
docker network rm app-net prod-app-net
```

Expected output:

```text
app-net
prod-app-net
```

> **Note:** Built-in networks (`bridge`, `host`, `none`) cannot be removed. Deleting a network with running containers fails with `has active endpoints`.

---

## 7. `docker network prune` — Remove All Unused Networks

**Why:** Batch-clean dangling networks not connected to any container.
**Internally:** Scans all user-defined networks with zero attached endpoints and deletes them.

```bash
# Interactive confirmation
docker network prune

# Skip prompt (useful in CI/CD scripts)
docker network prune -f

# Delete only unused networks older than 24h or matching a label
docker network prune -f --filter "until=24h"
docker network prune -f --filter "label=env=temp"
```

Expected output:

```text
WARNING! This will remove all custom networks not used by at least one container.
Are you sure you want to continue? [y/N] y
Deleted Networks:
old-test-net
```

---

## 8. `docker container inspect` — Inspect Container Network State

**Why:** When debugging why a container can't connect, `docker container inspect` shows its exact IPs, gateway, MAC, DNS, networks, aliases, and published port bindings.

```bash
docker run -d --name demo-web -p 8080:80 nginx:alpine

# Full network JSON section
docker container inspect -f '{{json .NetworkSettings}}' demo-web
```

**Essential one-liners to memorize:**

```bash
# IP address(es)
docker container inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}} {{end}}' demo-web

# All networks + IPs + aliases
docker container inspect -f '{{range $k, $v := .NetworkSettings.Networks}}Net={{$k}} IP={{$v.IPAddress}} GW={{$v.Gateway}} Aliases={{$v.Aliases}}{{"\n"}}{{end}}' demo-web

# Published port mappings
docker container inspect -f '{{json .NetworkSettings.Ports}}' demo-web

# Clean up
docker rm -f demo-web
```

Expected output:

```text
172.17.0.2 
Net=bridge IP=172.17.0.2 GW=172.17.0.1 Aliases=[]
{"80/tcp":[{"HostIp":"0.0.0.0","HostPort":"8080"},{"HostIp":"::","HostPort":"8080"}]}
```

---

## 9. Quick Command Summary Table

| Command | Purpose | Common Flags |
|---|---|---|
| `docker network ls` | List networks | `--filter`, `-q`, `--format` |
| `docker network create` | Create network | `-d`, `--subnet`, `--gateway`, `--ip-range`, `--internal`, `--attachable` |
| `docker network inspect` | Show full config & endpoints | `-f` (Go template) |
| `docker network connect` | Attach running container | `--ip`, `--alias` |
| `docker network disconnect` | Detach container | `-f` |
| `docker network rm` | Delete named network(s) | multiple IDs/names |
| `docker network prune` | Delete all unused networks | `-f`, `--filter` |
| `docker container inspect` | Inspect container IPs/ports/DNS | `-f '{{json .NetworkSettings}}'` |

---

## 10. Practice Exercises

### Beginner
1. Create a custom bridge network named `cli-lab-net`, list only `bridge` networks, and inspect `cli-lab-net`'s subnet.
2. Clean up `cli-lab-net` using `docker network rm`.

### Intermediate
3. Create a network `lab-ipam` with `--subnet=172.30.0.0/24`, `--ip-range=172.30.0.64/26`, and `--gateway=172.30.0.1`. Start a container on it and verify using `docker container inspect` that its IP falls inside `172.30.0.64–127`.
4. Start a second container on the default `bridge` network, then dynamically connect it to `lab-ipam` with alias `worker-node`. Confirm it can be reached by alias.

### Advanced
5. Write a single `docker network inspect` command using a Go template that prints every container attached to `lab-ipam` in the format `container_name=ip_address`.
6. Label a temporary network `temp=true`, create another unlabeled network, and use `docker network prune --filter` so **only** the labeled network is deleted.

---

### Expected Results & Solutions

<details>
<summary>Click to view solutions</summary>

**Beginner 1 & 2:**
```bash
docker network create cli-lab-net
docker network ls --filter driver=bridge
docker network inspect -f '{{range .IPAM.Config}}{{.Subnet}}{{end}}' cli-lab-net
docker network rm cli-lab-net
```

**Intermediate 3:**
```bash
docker network create --subnet=172.30.0.0/24 --ip-range=172.30.0.64/26 --gateway=172.30.0.1 lab-ipam
docker run -d --name c-ipam --network lab-ipam alpine sleep 300
docker container inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' c-ipam
```
Expected IP: `172.30.0.64` (first IP in the `172.30.0.64/26` range).

**Intermediate 4:**
```bash
docker run -d --name c-worker alpine sleep 300
docker network connect --alias worker-node lab-ipam c-worker
docker exec c-ipam ping -c 2 worker-node
docker rm -f c-ipam c-worker && docker network rm lab-ipam
```

**Advanced 5:**
```bash
docker network inspect -f '{{range .Containers}}{{.Name}}={{.IPv4Address}}{{"\n"}}{{end}}' lab-ipam
```

**Advanced 6:**
```bash
docker network create --label temp=true drop-me
docker network create keep-me
docker network prune -f --filter "label=temp=true"
docker network ls --format '{{.Name}}' | grep -E 'drop-me|keep-me'   # shows only keep-me
docker network rm keep-me
```

</details>
