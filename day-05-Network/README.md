# Docker Networking — Complete Guide with Real-Time Hands-On Practice

A comprehensive, beginner-to-advanced tutorial covering every core and production Docker networking concept, internal mechanics, real-world troubleshooting, four end-to-end hands-on projects, tiered exercises with solutions, and 50 interview questions.

---

## Learning Objectives

By the end of this guide, you will be able to:

- Explain how Docker networking works internally (namespaces, `veth` pairs, Linux bridges, CIDR, NAT, and `iptables`).
- Choose and configure the right Docker network driver (`bridge`, `host`, `none`, `overlay`, `macvlan`, `ipvlan`).
- Create, inspect, connect, disconnect, remove, and prune Docker networks confidently.
- Configure container-to-container and host-to-container communication, port mapping, and static IPs.
- Understand and troubleshoot Docker's embedded DNS server (`127.0.0.11`) and service discovery.
- Design production-style multi-network architectures with Docker Compose and Docker Swarm.
- Diagnose and fix real-world networking failures using `ping`, `curl`, `nslookup`, `ip`, `ss`, and `tcpdump`.

---

## Prerequisites & macOS / Docker Desktop Note

- Docker Engine 24+ (or Docker Desktop on macOS/Windows with Compose v2: `docker compose`).
- Basic familiarity with `docker run`, `docker ps`, `docker logs`, and `docker exec`.

> **Important Note for macOS Users (Docker Desktop):**
> On macOS, Docker runs inside a lightweight Linux VM managed by Docker Desktop.
> - `bridge`, `none`, `overlay`, port mapping (`-p`), Docker DNS, and Compose networks work identically to Linux.
> - Container bridge IPs (like `172.18.0.2`) live inside the VM and are **not directly routable** from the macOS host terminal — use `-p` port mapping to reach containers from macOS.
> - `--network host` shares the **Linux VM's** network namespace (not macOS directly), unless Docker Desktop's **Host networking** beta/setting is enabled.
> - `macvlan` and `ipvlan` attach to Linux VM interfaces and are best practiced on a native Linux host or VM.
>
> All Linux-specific commands are still shown in full so you learn production Linux behavior.

---

## Tutorial Roadmap

| # | Module | Key Topics |
|---|---|---|
| 01 | [01-fundamentals.md](01-fundamentals.md) | Architecture, namespaces, `veth`, bridges, subnetting, NAT, host vs container networking |
| 02 | [02-network-drivers.md](02-network-drivers.md) | Bridge, Host, None, Overlay, Macvlan, IPvlan + comparison matrix |
| 03 | [03-network-commands.md](03-network-commands.md) | Every `docker network` command & `docker container inspect` with Go templates |
| 04 | [04-bridge-networking.md](04-bridge-networking.md) | Custom bridges, DNS, static IPs, live connect/disconnect, inspection |
| 05 | [05-port-mapping.md](05-port-mapping.md) | `EXPOSE` vs `-p` vs `-P`, host IP binding, TCP/UDP, port conflict fixes |
| 06 | [06-dns-service-discovery.md](06-dns-service-discovery.md) | Embedded DNS `127.0.0.11`, aliases, default vs custom bridge, troubleshooting |
| 07 | [07-docker-compose-networking.md](07-docker-compose-networking.md) | Nginx + PHP/Laravel + MySQL + Redis multi-network Compose architecture |
| 08 | [08-advanced-networking.md](08-advanced-networking.md) | Overlay/Swarm, Macvlan, IPvlan, internal/external, isolation, security best practices |
| 09 | [09-troubleshooting-scenarios.md](09-troubleshooting-scenarios.md) | 10 real-world failure scenarios with root causes, tools, fixes & outputs |
| 10 | [10-projects-guide.md](10-projects-guide.md) | 4 end-to-end projects (two-container, 3-tier, microservices, Swarm overlay) |
| 11 | [11-interview-questions.md](11-interview-questions.md) | 50 interview Q&As + DevOps command cheat sheet |

---

## Runnable Project Files

| Project | Directory | Stack |
|---|---|---|
| Project 1: Two-Container App | [`projects/01-two-container/`](projects/01-two-container/) | Nginx + backend app on custom bridge |
| Project 2: Three-Tier App | [`projects/02-three-tier/`](projects/02-three-tier/) | Nginx + PHP + MySQL with isolated networks |
| Project 3: Production Microservices | [`projects/03-microservices/`](projects/03-microservices/) | Nginx + API + Auth + Redis + MySQL |
| Project 4: Swarm Overlay | [`projects/04-swarm-overlay/`](projects/04-swarm-overlay/) | Multi-service overlay stack with isolation |

---

## Recommended Study Order

1. **Day 1 — Core Concepts:** Read Modules `01` → `03` and run every command.
2. **Day 2 — Practical Single-Host Networking:** Complete Modules `04` → `06` + [Project 1](projects/01-two-container/).
3. **Day 3 — Compose & Multi-Tier Isolation:** Complete Module `07` + [Project 2](projects/02-three-tier/) + [Project 3](projects/03-microservices/).
4. **Day 4 — Advanced, Troubleshooting & Prep:** Complete Modules `08` → `11` + [Project 4](projects/04-swarm-overlay/).

---

## Quick Verification Before You Start

```bash
docker version --format '{{.Server.Version}}'
docker compose version
docker network ls
```

Expected output (versions may differ):

```text
27.3.1
Docker Compose version v2.29.7
NETWORK ID     NAME      DRIVER    SCOPE
a1b2c3d4e5f6   bridge    bridge    local
b2c3d4e5f6a1   host      host      local
c3d4e5f6a1b2   none      null      local
```

> Every module ends with **Beginner**, **Intermediate**, and **Advanced** practice exercises, complete with expected results and step-by-step solutions.
