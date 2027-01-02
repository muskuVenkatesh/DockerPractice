# 11 — 50 Docker Networking Interview Questions & Answers

Organized from fundamentals to real-world DevOps troubleshooting, with simple, crisp answers you can say out loud in an interview.

---

## Section A: Fundamentals (Questions 1–12)

1. **What is Docker networking?**
   It is the system that lets containers communicate with each other, the host machine, external networks, and containers on other hosts while keeping traffic isolated per network.

2. **What is the Container Network Model (CNM)?**
   Docker's networking architecture with three components: **Sandbox** (container's isolated network stack/`netns`), **Endpoint** (interface joining a sandbox to a network, usually `veth`), and **Network** (group of endpoints that can talk, e.g., bridge or overlay).

3. **What is a Linux network namespace (`netns`)?**
   A kernel feature giving each container its own isolated loopback (`lo`), Ethernet interfaces, IP addresses, routing table, ARP cache, and firewall rules.

4. **What is a `veth` pair?**
   A virtual Ethernet "patch cable" with two ends. One end sits inside the container as `eth0`; the other sits on the host and plugs into the Linux bridge (`docker0` or `br-xxxx`).

5. **What is `docker0`?**
   The default Linux bridge (software Layer 2 switch) created by Docker on the host, typically assigned `172.17.0.1/16`.

6. **How does a container reach the internet?**
   Traffic leaves `eth0` → `veth` → bridge → host IP forwarding (`net.ipv4.ip_forward=1`) → `iptables` `MASQUERADE` (SNAT) rewrites the source IP to the host's IP → external server replies → conntrack translates it back to the container.

7. **How does `localhost` behave inside a container?**
   `localhost` (`127.0.0.1`) always refers to **that container's own loopback**, not the host machine and not other containers.

8. **What happens internally when you run `docker run -p 8080:80 nginx`?**
   Docker adds an `iptables` `DNAT` rule (and optionally spawns `docker-proxy`) forwarding traffic arriving on host port `8080` to the container's bridge IP on port `80`.

9. **What is CIDR notation in Docker subnets?**
   A compact way to specify an IP range and prefix length (e.g., `172.20.0.0/24` gives 256 total IPs: network `.0`, gateway `.1`, usable `.2–.254`, broadcast `.255`).

10. **Does container-to-container traffic on the same bridge use NAT?**
    No. It is switched directly at Layer 2 across the Linux bridge with no NAT overhead.

11. **What is `iptables`'s `DOCKER-ISOLATION` chain used for?**
    It blocks traffic from crossing directly between two different Docker bridge networks (e.g., preventing `net-a` from reaching `net-b`).

12. **What is the difference between `bridge` and `host` networking?**
    `bridge` isolates each container with its own private IP and requires `-p` port mapping. `host` shares the host's network namespace directly — best performance, zero isolation, `-p` ignored.

---

## Section B: Network Drivers (Questions 13–22)

13. **List all 6 built-in Docker network drivers.**
    `bridge`, `host`, `none`, `overlay`, `macvlan`, and `ipvlan`.

14. **When should you use the `bridge` driver?**
    For almost all single-host deployments, local development, and Docker Compose stacks.

15. **What is the key difference between the default `bridge` and a user-defined (custom) `bridge`?**
    Custom bridges provide **automatic DNS by container name**, better isolation, static IP assignment, and seamless live attach/detach. Default `bridge` has **no automatic DNS**.

16. **When would you use the `none` network driver?**
    For air-gapped or offline batch jobs (e.g., crypto signing, compiling untrusted code, offline backups) where only loopback (`lo`) is allowed.

17. **What is an `overlay` network and how does it work?**
    A multi-host virtual Layer 2 network used in Docker Swarm. It encapsulates container frames inside UDP packets using **VXLAN (port 4789)** across hosts.

18. **Which ports must be open between Docker Swarm nodes?**
    `2377/tcp` (cluster management), `7946/tcp+udp` (node gossip/discovery), `4789/udp` (VXLAN overlay data), and IP protocol `50` (ESP) if overlay encryption is enabled.

19. **What is `macvlan` and when is it useful?**
    It gives each container its own **MAC address and LAN IP** directly on the physical network — useful for legacy apps expecting to appear as physical devices without NAT.

20. **What is the major limitation of `macvlan` regarding host communication?**
    By Linux kernel design, the host cannot communicate directly with its own `macvlan` containers unless you configure a `macvlan` shim interface on the host.

21. **How is `ipvlan` different from `macvlan`?**
    In `ipvlan`, containers still get their own IPs on the physical network, **but share the host's MAC address** — avoiding switch/cloud limits on MACs per port.

22. **Compare `ipvlan L2` vs `ipvlan L3`.**
    `L2` behaves like a switch (same subnet, broadcasts/ARP allowed). `L3` behaves like a router (supports multiple subnets on one NIC, blocks broadcasts/multicast, no gateway needed).

---

## Section C: Ports, DNS & Service Discovery (Questions 23–32)

23. **What is the difference between `EXPOSE` and `-p`?**
    `EXPOSE` in a `Dockerfile` is documentation/metadata only — it does **not** publish ports to the host. `-p 8080:80` actually publishes the port via NAT/port forwarding.

24. **What is the difference between `-p` and `-P`?**
    `-p 8080:80` maps a specific host port you choose. `-P` (uppercase) automatically maps **every `EXPOSE`d port** to a random ephemeral host port (`32768–60999`).

25. **Why is `-p 127.0.0.1:5432:5432` safer than `-p 5432:5432`?**
    `-p 5432:5432` binds `0.0.0.0` (all interfaces) and **bypasses `ufw` on Linux**, exposing the DB publicly. Binding `127.0.0.1` restricts access strictly to the local host.

26. **When Container A talks to Container B (`-p 8085:80`), which port does Container A use?**
    Container port **`80`**, never the host-mapped port `8085`.

27. **What is `127.0.0.11` inside a Docker container?**
    Docker's **embedded DNS server**, configured on user-defined (`bridge`/`overlay`) networks to resolve container names, service names, and network aliases.

28. **What happens if a container queries an external domain like `google.com`?**
    Docker's embedded DNS (`127.0.0.11`) checks its internal registry first; on a miss, it forwards the query to the host/upstream DNS servers (or those passed via `--dns`).

29. **What is a network alias (`--network-alias`)?**
    An extra DNS name bound to a container on a specific network. Multiple containers sharing the same alias provide simple **DNS round-robin** load balancing.

30. **Why is `--link` deprecated?**
    It only updates static `/etc/hosts` entries on the default bridge, is one-directional, and breaks when linked container IPs change. Custom networks + embedded DNS replaced it.

31. **What does `--add-host=host.docker.internal:host-gateway` do on Linux?**
    It adds the host's gateway IP to the container's `/etc/hosts` so containerized apps can reach services running directly on the Linux host (Docker Desktop adds this automatically on macOS/Windows).

32. **Can two containers on the same custom bridge network have the same `--network-alias`?**
    Yes! Docker returns **all matching IPs** and rotates their order per DNS query (DNS round-robin).

---

## Section D: Docker Compose & Advanced Networking (Questions 33–41)

33. **How does Docker Compose configure networking by default?**
    It creates a single user-defined bridge network named `<project>_default` and attaches every service to it, reachable by its service name.

34. **How do you isolate a database from a frontend Nginx container in Compose?**
    Define two networks (`frontend-net` and `backend-net`). Put `nginx` only on `frontend-net`, `mysql` only on `backend-net` (with no `ports:`), and the backend API on **both**.

35. **What does `internal: true` (or `--internal`) do on a Docker network?**
    It blocks outbound traffic to external networks/internet and removes `MASQUERADE` rules, while keeping container-to-container traffic inside the network working.

36. **What is an `external: true` network in Docker Compose?**
    A pre-existing network created outside that Compose file, allowing multiple independent Compose projects (e.g., Traefik + apps) to communicate without sharing one huge YAML file.

37. **What is the difference between `depends_on` and `condition: service_healthy`?**
    `depends_on` only waits for the container to start. `condition: service_healthy` waits until the service's `healthcheck` actually passes (e.g., MySQL accepting connections).

38. **What is the Swarm `ingress` routing mesh?**
    An overlay network that publishes a service's port on **every node** in the Swarm cluster, routing incoming requests transparently to healthy replicas regardless of which node was hit.

39. **What is `docker_gwbridge` in Swarm?**
    A local bridge network on each Swarm node connecting overlay-attached containers to the host network for outbound internet access and published ports.

40. **How do you encrypt data-plane traffic across Swarm overlay nodes?**
    Pass `--opt encrypted` when creating the overlay network (or `driver_opts: { encrypted: "true" }` in stack YAML), enabling IPsec AES-GCM encryption.

41. **What is the difference between Swarm `vip` and `dnsrr` endpoint modes?**
    `vip` (default) assigns one Virtual IP load-balanced by kernel IPVS. `dnsrr` returns every replica's IP in DNS — ideal for custom proxies/load balancers like Nginx or Envoy.

---

## Section E: Real-World DevOps Troubleshooting Scenarios (Questions 42–50)

42. **A container is `Up` and serving HTTP inside, but `curl localhost:8080` from the host fails with `Empty reply from server`. Why?**
    Most commonly, the app inside the container is listening only on `127.0.0.1` instead of **`0.0.0.0`**, so DNAT traffic arriving on `eth0` is rejected.

43. **You get `Bind for 0.0.0.0:8080 failed: port is already allocated`. How do you fix it?**
    Find the owner using `docker ps -a --filter publish=8080` or `lsof -i :8080` (`ss -tlnp | grep 8080`), then stop it or remap to a free host port (`-p 8081:80`).

44. **A PHP app container fails with `Connection refused` to `mysql:3306`. Walk through your debug steps.**
    Check `docker ps` & `docker logs mysql` → verify shared network with `docker inspect` → verify `DB_HOST=mysql` and `DB_PORT=3306` (not `127.0.0.1` or host port `3307`) → test `docker exec php nc -zv mysql 3306`.

45. **`ping 8.8.8.8` works inside a container, but `curl https://google.com` fails. What does that tell you?**
    IP routing and NAT are working; **DNS resolution is broken** (check `/etc/resolv.conf`, corporate VPN DNS blocks, or configure `"dns"` in `/etc/docker/daemon.json`).

46. **HTTPS requests hang/time out inside containers running over a corporate VPN or cloud overlay, while HTTP small responses succeed. Likely cause?**
    **MTU mismatch** (VPN/VXLAN adds encapsulation overhead, causing large TLS packets to drop silently). Fix by lowering Docker's network MTU (e.g., `1400` or `1350`).

47. **Docker containers suddenly broke access to your office's `172.18.x.x` internal servers after deploying a new Compose stack. Why?**
    Subnet collision! Docker auto-allocated `172.18.0.0/16` which overlapped your corporate LAN/VPN. Fix with `default-address-pools` in `/etc/docker/daemon.json`.

48. **A container cannot ping another container by name even though both are running on the same host. First two checks?**
    (1) Are they on the **same** network? (`docker inspect`) (2) Is it a **custom** bridge (not default `docker0`)? Check `/etc/resolv.conf` for `127.0.0.11`.

49. **How do you restrict incoming host traffic to Docker-published ports using `iptables` without Docker overwriting your rules?**
    Add rules to the **`DOCKER-USER`** chain (`iptables -I DOCKER-USER ...`). Docker evaluates it first and never flushes or overwrites it.

50. **How do you run `tcpdump` on a minimal `scratch` or `distroless` container that has no shell or tools installed?**
    Attach a debug container like `nicolaka/netshoot` directly to the target container's network namespace:
    `docker run --rm -it --network container:<target> nicolaka/netshoot tcpdump -i eth0 -nn`

---

## Must-Remember Commands Cheat Sheet

```bash
docker network ls                                                # List networks
docker network create --subnet 172.25.0.0/24 app-net             # Custom bridge
docker network create --internal db-net                          # No internet
docker network create -d overlay --opt encrypted --attachable ov # Encrypted Swarm overlay
docker network inspect <net>                                     # Full JSON config
docker network connect [--ip X] [--alias A] <net> <container>    # Live attach
docker network disconnect <net> <container>                      # Live detach
docker network rm <net>                                          # Delete network
docker network prune -f                                          # Clean unused networks
docker port <container>                                          # Show host mappings
docker container inspect -f '{{json .NetworkSettings}}' <c>      # Container net state
docker ps --filter publish=8080                                  # Find port conflict owner
docker run --rm -it --net container:<c> nicolaka/netshoot        # Deep packet debug
```
