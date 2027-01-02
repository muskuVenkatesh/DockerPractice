# Project 4: Docker Swarm Overlay Networking

Deploys a multi-service stack (`web`, `api`, `tester`) across encrypted Swarm overlay networks with an internal backend network (`app-overlay`).

## Run (single-node or multi-node Swarm)

```bash
cd projects/04-swarm-overlay

# 1. Initialize Docker Swarm (skip if already active)
docker swarm init

# 2. Deploy stack
docker stack deploy -c docker-stack.yml netdemo

# 3. Inspect services & overlay networks
docker stack services netdemo
docker network ls --filter driver=overlay
```

## Test Service Discovery & Isolation

```bash
# Test routing mesh from host
curl -I http://localhost:8095

# Test internal overlay DNS & VIP load balancing from tester container
TESTER=$(docker ps -q -f name=netdemo_tester | head -n 1)
docker exec "$TESTER" nslookup api
docker exec "$TESTER" wget -qO- http://api:5678
docker exec "$TESTER" wget -qO- http://web | head -n 3
```

## Cleanup

```bash
docker stack rm netdemo
docker swarm leave --force
```
