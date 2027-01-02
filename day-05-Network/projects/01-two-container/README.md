# Project 1: Two-Container Communication

Nginx reverse-proxies requests to a separate backend app container over a custom bridge network (`two-tier-net`). Only Nginx publishes port `8080` to the host.

## Run

```bash
cd projects/01-two-container

# 1. Create custom bridge network
docker network create two-tier-net

# 2. Start backend app container (NO host port published!)
docker run -d \
  --name app-server \
  --network two-tier-net \
  -v "$(pwd)/app:/srv/www:ro" \
  python:3.12-alpine \
  python -m http.server 8080 --bind 0.0.0.0 --directory /srv/www

# 3. Start Nginx reverse proxy (publishes host port 8080 -> 80)
docker run -d \
  --name nginx-proxy \
  --network two-tier-net \
  -p 8080:80 \
  -v "$(pwd)/nginx/default.conf:/etc/nginx/conf.d/default.conf:ro" \
  nginx:alpine
```

## Test

```bash
curl -s http://localhost:8080
curl -s http://localhost:8080/health
docker exec nginx-proxy ping -c 2 app-server
```

## Cleanup

```bash
docker rm -f nginx-proxy app-server
docker network rm two-tier-net
```
