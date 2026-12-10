# Day 02 — Docker Instructions & CLI Reference

A practical, beginner-friendly reference covering **Dockerfile instructions**, **Docker CLI commands**, **side-by-side comparisons**, and **end-to-end examples** using Alpine Linux and Node.js.

---

## Table of Contents

- [1. Core Concepts: Image, Container, Volume, and Network](#1-core-concepts-image-container-volume-and-network)
- [2. Dockerfile Instructions vs. Docker CLI Commands](#2-dockerfile-instructions-vs-docker-cli-commands)
- [3. Docker Build Context and Custom Dockerfiles](#3-docker-build-context-and-custom-dockerfiles)
- [4. Dockerfile Instructions Explained](#4-dockerfile-instructions-explained)
  - [FROM](#from)
  - [LABEL](#label)
  - [WORKDIR](#workdir)
  - [COPY](#copy)
  - [ADD](#add)
  - [ARG](#arg)
  - [ENV](#env)
  - [RUN](#run)
  - [CMD](#cmd)
  - [ENTRYPOINT](#entrypoint)
  - [EXPOSE](#expose)
  - [USER](#user)
  - [VOLUME](#volume)
  - [HEALTHCHECK](#healthcheck)
- [5. Docker CLI Commands Explained](#5-docker-cli-commands-explained)
  - [Building and Viewing Images](#building-and-viewing-images)
  - [Running and Interacting with Containers](#running-and-interacting-with-containers)
  - [Inspecting Containers, Images, Networks, and Volumes](#inspecting-containers-images-networks-and-volumes)
  - [Stopping and Cleaning Up Resources](#stopping-and-cleaning-up-resources)
  - [Commands That Can Delete Data](#commands-that-can-delete-data)
- [6. Comparisons Between Similar Instructions and Commands](#6-comparisons-between-similar-instructions-and-commands)
  - [RUN vs. CMD vs. ENTRYPOINT](#run-vs-cmd-vs-entrypoint)
  - [CMD vs. ENTRYPOINT](#cmd-vs-entrypoint)
  - [Shell Form vs. Exec Form](#shell-form-vs-exec-form)
  - [COPY vs. ADD](#copy-vs-add)
  - [ARG vs. ENV](#arg-vs-env)
  - [EXPOSE vs. -p and --publish](#expose-vs--p-and---publish)
  - [docker run vs. docker exec](#docker-run-vs-docker-exec)
  - [docker stop vs. docker rm](#docker-stop-vs-docker-rm)
  - [docker rm vs. docker rmi](#docker-rm-vs-docker-rmi)
  - [Named Volumes vs. Anonymous Volumes vs. Bind Mounts](#named-volumes-vs-anonymous-volumes-vs-bind-mounts)
  - [VOLUME Instruction vs. -v and --mount Flags](#volume-instruction-vs--v-and---mount-flags)
  - [USER Instruction vs. Default Root User](#user-instruction-vs-default-root-user)
  - [HEALTHCHECK vs. Checking If a Container Is Running](#healthcheck-vs-checking-if-a-container-is-running)
- [7. End-to-End Practical Walkthroughs](#7-end-to-end-practical-walkthroughs)
  - [Walkthrough 1: Alpine Linux Script with Custom Dockerfile2](#walkthrough-1-alpine-linux-script-with-custom-dockerfile2)
  - [Walkthrough 2: Node.js API on Alpine with Healthcheck, Non-Root User, and Volume](#walkthrough-2-nodejs-api-on-alpine-with-healthcheck-non-root-user-and-volume)
- [8. Common Mistakes, Troubleshooting, and Best Practices](#8-common-mistakes-troubleshooting-and-best-practices)

---

## 1. Core Concepts: Image, Container, Volume, and Network

Before diving into instructions and commands, it helps to separate Docker's four building blocks:

| Concept | What It Is | Analogy | Mutability & Lifecycle |
| :--- | :--- | :--- | :--- |
| **Image** | A read-only template containing an OS userland, runtime, app code, and configuration, built in layers from a `Dockerfile`. | A class definition or recipe | Immutable once built; removed with `docker rmi`. |
| **Container** | A running (or stopped) isolated instance created from an image, with a thin writable layer on top. | An object instance or cooked dish | Ephemeral; data inside its writable layer disappears when removed with `docker rm`. |
| **Volume** | A Docker-managed persistent storage area stored on the host outside the container's writable layer. | An external hard drive plugged into the container | Survives container deletion (`docker rm`); removed separately with `docker volume rm`. |
| **Network** | A virtual communication bridge allowing containers to talk to each other by container name (on user-defined networks) or to the host. | A private virtual LAN switch | Created automatically (`bridge`) or manually via `docker network create`. |

```text
Dockerfile  ──(docker build)──▶  Image (read-only layers)
                                   │
                            (docker run)
                                   ▼
                              Container (read-only image + writable layer)
                                   │
                      (mounted with -v / --mount)
                                   ▼
                                Volume (persistent data on host)
```

---

## 2. Dockerfile Instructions vs. Docker CLI Commands

A very common beginner mistake is mixing up **Dockerfile instructions** with **terminal commands**.

| Aspect | Dockerfile Instructions | Docker CLI Commands |
| :--- | :--- | :--- |
| **Where you write them** | Inside a text file (typically named `Dockerfile`) | In your terminal shell (`zsh`, `bash`, PowerShell) |
| **When they execute** | When building an image (`docker build`) — *except runtime instructions like `CMD`, `ENTRYPOINT`, and `HEALTHCHECK`, which define what happens later* | Immediately when you press Enter in your terminal |
| **Examples** | `FROM`, `WORKDIR`, `COPY`, `RUN`, `CMD`, `USER` | `docker build`, `docker run`, `docker ps`, `docker exec`, `docker stop` |
| **Case convention** | Uppercase by convention (`FROM`, `RUN`, `COPY`) | Lowercase (`docker build`, `docker run`) |

---

## 3. Docker Build Context and Custom Dockerfiles

### What Is the Build Context?

When you run `docker build`, the path at the end of the command (most commonly `.`) is the **build context**:

```bash
docker build -t my-alpine-app:1.0 .
#                                 ^
#                        build context (current folder)
```

1. Before running any instructions, the Docker CLI bundles **everything** inside the build context directory and sends it to the Docker daemon.
2. `COPY` and `ADD` can **only** access files inside this build context. Trying `COPY ../secrets.txt /app/` fails because paths cannot escape the build context root.
3. Use a `.dockerignore` file to exclude heavy or sensitive files (`node_modules`, `.git`, `.env`, logs) from being sent to the daemon—this makes builds faster and safer.

Example `.dockerignore`:

```text
node_modules
.git
.env
*.log
```

### Building with a Custom Dockerfile Name (`Dockerfile2`)

By default, `docker build` looks for a file literally named `Dockerfile` inside the build context. If your practice directory contains multiple Dockerfiles (such as `Dockerfile2`), specify it with the `-f` (or `--file`) flag:

```bash
# Use Dockerfile2 while still using the current directory (.) as the build context
docker build -f Dockerfile2 -t alpine-practice:v2 .
```

> **Tip:** `-f` specifies *which recipe file to read*; the final `.` specifies *which folder of files the recipe is allowed to copy from*. They are independent—you can even pass `-f docker/Dockerfile2 .` from the project root.

---

## 4. Dockerfile Instructions Explained

### `FROM`

- **What it does:** Sets the base image for all following instructions. Every valid Dockerfile must begin with `FROM` (the only exception is declaring an `ARG` before `FROM` to parameterize the base tag).
- **Why/When to use it:** You rarely build an OS from scratch; `FROM` gives you a starting filesystem, package manager, or language runtime.
- **Limitations:** Pin specific versions (e.g., `node:20-alpine` instead of `node:latest`) so builds remain reproducible.

```dockerfile
FROM alpine:3.20
```

---

### `LABEL`

- **What it does:** Attaches `key=value` metadata to the image (maintainer, version, description, source repo).
- **Why/When to use it:** Helps teams identify who owns an image, what version it is, and what it does. Readable via `docker inspect`.
- **Limitations:** Purely informational; does not affect how the container runs. Combine multiple labels into one `LABEL` instruction to keep metadata tidy.

```dockerfile
FROM alpine:3.20
LABEL maintainer="practice-user" \
      version="1.0" \
      description="Alpine Linux practice image"
```

---

### `WORKDIR`

- **What it does:** Sets the active working directory inside the image for all subsequent `RUN`, `CMD`, `ENTRYPOINT`, `COPY`, and `ADD` instructions, as well as the default directory when the container starts.
- **Why/When to use it:** Keeps your app organized in a clean path like `/app` instead of dumping files into `/`. Creates the directory automatically if it does not exist.
- **Limitations:** Always use `WORKDIR /app` instead of `RUN cd /app`—a `cd` inside `RUN` only lasts for that single build step and resets on the next line.

```dockerfile
FROM node:20-alpine
WORKDIR /app
```

---

### `COPY`

- **What it does:** Copies files or directories from your host's **build context** (or from an earlier stage with `--from=<stage>`) into the image filesystem.
- **Why/When to use it:** Your go-to instruction for adding source code, config files, and scripts into an image. Supports `--chown=<user>:<group>`.
- **Limitations:** Cannot fetch remote URLs or auto-extract tarballs. Cannot copy files outside the build context.

```dockerfile
FROM node:20-alpine
WORKDIR /app
COPY package*.json ./
COPY src/ ./src/
```

---

### `ADD`

- **What it does:** Copies files like `COPY`, **plus** two extra behaviors:
  1. Automatically extracts local compressed tar archives (`.tar`, `.tar.gz`, `.tgz`, `.tar.bz2`, `.tar.xz`) into the destination folder.
  2. Can download a file from a remote HTTP/HTTPS URL (without auto-extracting it).
- **Why/When to use it:** Only when you intentionally want Docker to unpack a local tar archive during copy.
- **Limitations:** Downloading URLs with `ADD` is discouraged because the downloaded file stays cached in an image layer even if you delete it later, and you cannot pipe/clean it up in the same step. Prefer `COPY` for normal files and `RUN` (`wget`/`curl` + cleanup) when fetching remote artifacts.

```dockerfile
FROM alpine:3.20
WORKDIR /opt/app
# Automatically unpacks archive.tar.gz into /opt/app/
ADD archive.tar.gz /opt/app/
```

---

### `ARG`

- **What it does:** Defines a **build-time** variable that can be passed via `docker build --build-arg NAME=value`.
- **Why/When to use it:** Parameterizes builds (e.g., app version, base image tag, build environment) without hardcoding values in the Dockerfile.
- **Limitations:**
  - `ARG` variables **disappear once the build finishes**—they are not available to the running container unless copied into an `ENV`.
  - Any `ARG` declared *before* `FROM` goes out of scope right after `FROM` unless re-declared inside the stage.
  - **Never pass secrets** (API keys, passwords) via `ARG`; build arguments can be seen in `docker history`.

```dockerfile
ARG NODE_VERSION=20
FROM node:${NODE_VERSION}-alpine
ARG APP_ENV=production
RUN echo "Building for ${APP_ENV}"
```

---

### `ENV`

- **What it does:** Sets persistent environment variables stored inside the image. Available during **subsequent `RUN` instructions** and at **container runtime**.
- **Why/When to use it:** Configures runtime defaults such as `NODE_ENV=production`, `PORT=3000`, or `PATH` additions.
- **Limitations:** Can be overridden at runtime with `docker run -e KEY=value`. Do not store sensitive credentials in `ENV` either, as anyone with image access can read them via `docker inspect`.

```dockerfile
FROM node:20-alpine
ENV NODE_ENV=production \
    PORT=3000
```

---

### `RUN`

- **What it does:** Executes a command during **image build time** and commits the filesystem changes as a new image layer.
- **Why/When to use it:** Installing OS packages (`apk add`), installing app dependencies (`npm ci`), compiling binaries, or creating users/directories.
- **Limitations:** Every `RUN` creates a new layer, so chain related commands (and clean caches in the same `RUN` step) to keep images small. On Alpine Linux, use `apk add --no-cache` so package indexes aren't left on disk.

```dockerfile
FROM alpine:3.20
RUN apk add --no-cache curl jq \
    && addgroup -S appgroup \
    && adduser -S appuser -G appgroup
```

---

### `CMD`

- **What it does:** Defines the **default command and/or arguments** executed when a container starts from the image.
- **Why/When to use it:** Specifies the default way to run your app (or default arguments passed to `ENTRYPOINT`).
- **Limitations:**
  - Only the **last** `CMD` in a Dockerfile takes effect.
  - Easily overridden by passing a command after the image name in `docker run <image> <new-command>`.
  - Prefer **exec form** (`CMD ["node", "server.js"]`) so your app runs as PID 1 and receives `SIGTERM` on `docker stop`.

```dockerfile
FROM node:20-alpine
WORKDIR /app
COPY . .
CMD ["node", "server.js"]
```

---

### `ENTRYPOINT`

- **What it does:** Sets the container's **primary executable**—turning the container itself into a runnable command/tool.
- **Why/When to use it:** When a container should always run one specific binary or startup script, optionally accepting extra flags from `CMD` or `docker run`.
- **Limitations:**
  - Must use **exec form** (`ENTRYPOINT ["..."]`) if you want `CMD` or CLI arguments from `docker run` to be appended.
  - If written in **shell form** (`ENTRYPOINT node server.js`), Docker wraps it in `/bin/sh -c`, which **ignores** `CMD` and any extra arguments passed to `docker run`.

```dockerfile
FROM alpine:3.20
ENTRYPOINT ["ping", "-c", "3"]
CMD ["localhost"]
# `docker run my-ping`          -> runs: ping -c 3 localhost
# `docker run my-ping 1.1.1.1`  -> runs: ping -c 3 1.1.1.1
```

---

### `EXPOSE`

- **What it does:** Documents the TCP/UDP port(s) the application inside the container listens on at runtime.
- **Why/When to use it:** Acts as documentation for users/orchestrators and enables automatic random port mapping when running `docker run -P` (uppercase `-P`).
- **Limitations:** **Does not publish the port to your host machine.** You still need `-p 8080:3000` (or `-P`) on `docker run` to reach the container from your browser or `curl`.

```dockerfile
FROM node:20-alpine
ENV PORT=3000
EXPOSE 3000
```

---

### `USER`

- **What it does:** Switches the user (and optional group) used by subsequent `RUN`, `CMD`, and `ENTRYPOINT` instructions, and by the running container.
- **Why/When to use it:** Essential security best practice—avoid running apps as `root` inside containers so a compromise inside the app has minimal privileges.
- **Limitations:**
  - Create the user first (or use a built-in non-root user like `node` in `node:20-alpine`).
  - `COPY` and `ADD` still default to `root:root` ownership unless you pass `--chown=appuser:appgroup` (or `chown` via `RUN` before `USER`).
  - Non-root users cannot bind to privileged ports below `1024` (use ports like `3000` or `8080`).

```dockerfile
FROM alpine:3.20
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
WORKDIR /app
COPY --chown=appuser:appgroup start.sh ./
USER appuser
CMD ["./start.sh"]
```

---

### `VOLUME`

- **What it does:** Marks a container directory as a mount point for persistent data and tells Docker to create an **anonymous volume** there if the user doesn't attach a volume at `docker run`.
- **Why/When to use it:** Ensures databases or stateful directories aren't accidentally written into the ephemeral container layer.
- **Limitations:**
  - Any `RUN` instruction placed **after** `VOLUME /data` that tries to modify files inside `/data` will have its changes **discarded** in the resulting image.
  - Because `VOLUME` auto-creates hard-to-track anonymous volumes when you omit `-v`, many teams prefer specifying `-v` or `--mount` explicitly at `docker run` instead.

```dockerfile
FROM alpine:3.20
RUN mkdir -p /data && echo "initial" > /data/info.txt
VOLUME ["/data"]
```

---

### `HEALTHCHECK`

- **What it does:** Runs a periodic command inside the container so Docker knows whether the **application** is actually healthy (`healthy`) or failing (`unhealthy`), rather than just checking if the process hasn't exited.
- **Why/When to use it:** Detects hung servers, deadlocked event loops, or failing dependencies even while the container process is still alive.
- **Limitations:**
  - Exit code `0` = healthy, `1` = unhealthy (`2` is reserved; do not use it).
  - **Alpine gotcha:** `curl` is **not** installed in `alpine` or `node:20-alpine` by default! Use BusyBox `wget` (built into Alpine) or Node's built-in `fetch`, or install `curl` via `apk add --no-cache curl`.
  - Options: `--interval=30s` (default 30s), `--timeout=30s`, `--start-period=0s` (grace period before failures count), `--retries=3`.

```dockerfile
FROM node:20-alpine
WORKDIR /app
# Using Node's built-in fetch (no curl needed in Alpine!)
HEALTHCHECK --interval=15s --timeout=3s --start-period=5s --retries=3 \
  CMD node -e "fetch('http://127.0.0.1:3000/health').then(r => process.exit(r.ok ? 0 : 1)).catch(() => process.exit(1))"
```

---

## 5. Docker CLI Commands Explained

All commands below are executed in your **terminal**, not inside a Dockerfile.

### Building and Viewing Images

| Command | Purpose & Practical Example |
| :--- | :--- |
| `docker build` | Build an image from a Dockerfile and build context.<br>`docker build -t my-app:1.0 .`<br>`docker build -f Dockerfile2 -t my-app:v2 --build-arg APP_ENV=dev .` |
| `docker images` | List locally stored images (alias: `docker image ls`).<br>`docker images` |

---

### Running and Interacting with Containers

| Command | Purpose & Practical Example |
| :--- | :--- |
| `docker run` | Create **and start** a brand-new container from an image.<br>`docker run -d --name web -p 8080:3000 -v app_data:/app/data my-app:1.0`<br>`docker run --rm -it alpine:3.20 sh` *(runs interactively and deletes the **container** on exit)* |
| `docker ps` | List running containers (`docker ps -a` shows stopped/exited containers too; `-q` prints IDs only). |
| `docker exec` | Run an extra command inside an **already running** container.<br>`docker exec -it web sh` *(use `sh` on Alpine since `bash` is usually not installed)* |
| `docker logs` | View `stdout`/`stderr` output from a container.<br>`docker logs -f --tail 50 web` |

> **Important `--rm` Note:** `docker run --rm` automatically deletes the **container** after it exits—it **never** deletes the **image**! Use `--rm` for one-off tasks or quick tests so stopped containers don't pile up.

---

### Inspecting Containers, Images, Networks, and Volumes

| Command | Purpose & Practical Example |
| :--- | :--- |
| `docker inspect` | Return detailed JSON metadata (IP address, mounts, env vars, user, healthcheck status) for a container, image, volume, or network.<br>`docker inspect web`<br>`docker inspect --format='{{.State.Health.Status}}' web` |
| `docker volume` | Manage persistent volumes (`ls`, `create`, `inspect`, `rm`, `prune`).<br>`docker volume create app_data`<br>`docker volume ls`<br>`docker volume inspect app_data` |
| `docker network` | List and inspect Docker networks.<br>`docker network ls`<br>`docker network inspect bridge` |
| `docker system df` | Show disk usage across images, containers, volumes, and build cache. |

---

### Stopping and Cleaning Up Resources

| Command | Purpose & Practical Example |
| :--- | :--- |
| `docker stop` | Gracefully stop a running container (`SIGTERM`, then `SIGKILL` after 10s). Container remains in `Exited` state.<br>`docker stop web` |
| `docker rm` | Remove one or more stopped containers (`-f` force-kills and removes a running container).<br>`docker rm web` |
| `docker rmi` | Remove one or more images from local disk (fails if any container—even stopped—references it).<br>`docker rmi my-app:1.0` |
| `docker volume rm` | Remove an unused named volume.<br>`docker volume rm app_data` |

---

### Commands That Can Delete Data

> [!WARNING]
> Be extra careful with the commands below—they permanently erase container filesystems, volumes, or images without an undo button.

| Command | What It Deletes | Risk Level |
| :--- | :--- | :--- |
| `docker rm <container>` | The container and everything inside its writable layer (anything not in a volume/bind mount). | Medium |
| `docker rm -f <container>` | Force-kills a running container immediately (no graceful shutdown) and deletes its writable layer. | High |
| `docker rm -v <container>` | Deletes the container **and** any **anonymous** volumes attached to it (named volumes are spared). | High |
| `docker volume rm <vol>` | Permanently deletes the volume and all persisted files stored in it. | **Critical** |
| `docker volume prune` | Deletes **all** volumes not currently attached to any container (even stopped ones). | **Critical** |
| `docker system prune -a --volumes` | Wipes all stopped containers, unused networks, **all unused images**, build cache, and **all unused volumes**. | **Critical** |

---

## 6. Comparisons Between Similar Instructions and Commands

### `RUN` vs. `CMD` vs. `ENTRYPOINT`

| Feature | `RUN` | `CMD` | `ENTRYPOINT` |
| :--- | :--- | :--- | :--- |
| **When it runs** | **Build time** (`docker build`) | **Container start time** (`docker run`) | **Container start time** (`docker run`) |
| **Effect on image** | Creates a new filesystem layer | Sets default command/args metadata | Sets fixed executable metadata |
| **Can there be multiple?** | Yes (each adds a layer) | Only the last `CMD` counts | Only the last `ENTRYPOINT` counts |
| **Overridden by `docker run <image> <cmd>`?** | N/A | Yes, easily replaced | Not replaced (args are appended in exec form; requires `--entrypoint` to replace) |
| **Typical use** | `RUN apk add --no-cache git` | `CMD ["node", "server.js"]` | `ENTRYPOINT ["docker-entrypoint.sh"]` |

---

### `CMD` vs. `ENTRYPOINT`

Think of **`ENTRYPOINT`** as the **program**, and **`CMD`** as its **default arguments**.

| Dockerfile Setup | `docker run my-img` runs: | `docker run my-img --port 9000` runs: |
| :--- | :--- | :--- |
| `CMD ["node", "app.js"]` | `node app.js` | `--port 9000` *(replaces entire `CMD`—usually fails!)* |
| `ENTRYPOINT ["node", "app.js"]` | `node app.js` | `node app.js --port 9000` *(appends CLI arg)* |
| `ENTRYPOINT ["node", "app.js"]`<br>`CMD ["--port", "3000"]` | `node app.js --port 3000` | `node app.js --port 9000` *(replaces default `CMD` args while keeping `ENTRYPOINT`)* |

> **When to use which:**
> - Use **`CMD`** alone for general app images where users might want to run `docker run my-img sh` to override the command easily.
> - Use **`ENTRYPOINT` + `CMD`** when building CLI-like containers or when an initialization script must *always* run before the app starts.

---

### Shell Form vs. Exec Form

`RUN`, `CMD`, and `ENTRYPOINT` all support two syntax forms:

| Feature | Exec Form (JSON array) | Shell Form (plain string) |
| :--- | :--- | :--- |
| **Syntax** | `CMD ["node", "server.js"]` | `CMD node server.js` |
| **Runs via `/bin/sh -c`?** | **No** — executes binary directly | **Yes** — wraps command in `/bin/sh -c "..."` |
| **PID 1 inside container** | Your app (`node`) is PID 1 | `/bin/sh` is PID 1 (child is `node`) |
| **`docker stop` (`SIGTERM`) behavior** | Signal goes directly to your app for fast, clean shutdown | `/bin/sh` often fails to forward `SIGTERM`, causing a 10-second hang followed by `SIGKILL` |
| **Env var expansion (`$PORT`)** | Does **not** expand `$VAR` unless you invoke `sh -c` explicitly | Expands `$VAR`, pipes, `&&`, and wildcards (`*`) |
| **`ENTRYPOINT` + `CMD` compatibility** | Works properly (`CMD` is passed as arguments) | **Broken** — shell-form `ENTRYPOINT` ignores `CMD` and `docker run` args |

**Rule of thumb:** Use **exec form** for `CMD` and `ENTRYPOINT` (unless you deliberately wrap `["sh", "-c", "echo $PORT && exec node server.js"]`). Shell form is totally fine (and convenient) for `RUN`.

---

### `COPY` vs. `ADD`

| Feature | `COPY` | `ADD` |
| :--- | :--- | :--- |
| **Copy local files from build context** | Yes | Yes |
| **Copy from multi-stage build (`--from=`)** | Yes | No |
| **Auto-extract local `.tar` / `.tar.gz`** | No | **Yes** |
| **Download remote HTTP/HTTPS URLs** | No | **Yes** (discouraged) |
| **Transparency & predictability** | High (does exactly one thing) | Lower (implicit magic behavior) |
| **Best practice** | **Always prefer `COPY`** | Use only when you need auto-extraction of a local tarball |

---

### `ARG` vs. `ENV`

| Feature | `ARG` | `ENV` |
| :--- | :--- | :--- |
| **Available during `docker build`?** | Yes (after the `ARG` line) | Yes (after the `ENV` line) |
| **Available inside running container?** | **No** | **Yes** |
| **Set at build time via CLI** | `docker build --build-arg KEY=val .` | Not directly (can initialize `ENV KEY=$ARG`) |
| **Override at runtime via CLI** | No | `docker run -e KEY=val ...` |
| **Example** | `ARG APP_VERSION=1.0.0` | `ENV PORT=3000` |

```dockerfile
FROM node:20-alpine
ARG BUILD_TAG=dev
ENV APP_BUILD_TAG=${BUILD_TAG}
# BUILD_TAG disappears after build; APP_BUILD_TAG stays available at runtime.
```

---

### `EXPOSE` vs. `-p` and `--publish`

| Feature | `EXPOSE 3000` (Dockerfile) | `-p 8080:3000` / `--publish 8080:3000` (`docker run`) |
| :--- | :--- | :--- |
| **Where used** | Inside `Dockerfile` | In terminal with `docker run` |
| **Publishes port to host?** | **No** (metadata / documentation only) | **Yes** (maps host port `8080` -> container port `3000`) |
| **Accessible from host browser?** | Not by itself | Yes (`http://localhost:8080`) |
| **Relationship** | Lets `docker run -P` (uppercase) know which ports to auto-map to random host ports | Actually opens the host-to-container port forwarding rule |

---

### `docker run` vs. `docker exec`

| Feature | `docker run` | `docker exec` |
| :--- | :--- | :--- |
| **Target** | Takes an **image** name | Takes a **running container** name or ID |
| **Creates a new container?** | **Yes** | **No** (runs inside the existing container) |
| **When used** | Starting a fresh service or one-off container | Debugging, opening a shell, or inspecting files in a live container |
| **Example** | `docker run -d --name api node-api:1.0` | `docker exec -it api sh` |

---

### `docker stop` vs. `docker rm`

| Feature | `docker stop` | `docker rm` |
| :--- | :--- | :--- |
| **Action** | Halts a running container gracefully (`SIGTERM`, then `SIGKILL`) | Deletes a stopped container from Docker's container list |
| **Container still visible in `docker ps -a`?** | **Yes** (status: `Exited`) | **No** (completely gone) |
| **Can you restart it with `docker start`?** | **Yes** | **No** (must create a new one with `docker run`) |
| **Writable layer preserved?** | Yes | **No** (deleted) |

---

### `docker rm` vs. `docker rmi`

| Feature | `docker rm` | `docker rmi` |
| :--- | :--- | :--- |
| **Removes** | **Containers** | **Images** (the template/layers) |
| **Prerequisite** | Container must be stopped (unless `-f` is used) | No container (running or stopped) may reference the image |
| **Impact** | Deletes that specific container instance | Deletes the image; you must rebuild or pull it to run new containers from it |
| **Example** | `docker rm web` | `docker rmi my-app:1.0` |

---

### Named Volumes vs. Anonymous Volumes vs. Bind Mounts

| Feature | Named Volume | Anonymous Volume | Bind Mount |
| :--- | :--- | :--- | :--- |
| **CLI syntax** | `-v my_data:/app/data`<br>`--mount type=volume,src=my_data,dst=/app/data` | `-v /app/data` (or via Dockerfile `VOLUME /app/data`) | `-v "$(pwd)/src:/app/src"`<br>`--mount type=bind,src="$(pwd)/src",dst=/app/src` |
| **Host location** | Managed by Docker (`/var/lib/docker/volumes/my_data/_data`) | Managed by Docker with a random hash name | Exact host directory you choose |
| **Easy to reuse across containers?** | **Yes** (reference by name) | Difficult (random 64-char ID) | Yes (same host path) |
| **Pre-populated with image files on first mount?** | **Yes** (if volume is empty) | **Yes** | **No** (host directory masks image contents!) |
| **Best for** | Databases, uploads, persistent state in production | Temporary isolation (e.g., hiding container `node_modules`) | Local dev hot-reloading, sharing host config files |

---

### `VOLUME` Instruction vs. `-v` and `--mount` Flags

| Feature | `VOLUME ["/data"]` (Dockerfile) | `-v` / `--mount` (`docker run`) |
| :--- | :--- | :--- |
| **Where specified** | Baked into the image (`Dockerfile`) | Chosen at runtime in the terminal |
| **Type created by default** | Always an **anonymous volume** (unless overridden at `docker run`) | Can attach a **named volume**, **anonymous volume**, or **bind mount** |
| **Control over host source** | None (cannot specify a host path in a Dockerfile for portability) | Full control (`src=my_vol` or `src=/host/path`) |
| **Can be removed/undone by child image?** | **No** — later `RUN` commands cannot persist edits to that path | N/A (applied only when container runs) |

---

### `USER` Instruction vs. Default Root User

| Aspect | Default `root` User (no `USER` set) | Explicit Non-Root `USER` (e.g., `USER appuser`) |
| :--- | :--- | :--- |
| **UID / GID** | `0:0` (`root`) | Non-zero UID/GID (e.g., `1000:1000` or Alpine system UID `100`) |
| **Permissions inside container** | Full unrestricted access to container filesystem & system calls | Restricted only to files/dirs it owns or has permissions for |
| **Security risk on container breakout** | Higher — process runs as root | Much lower — follows principle of least privilege |
| **Can install OS packages or bind port `< 1024`?** | Yes | No (must install packages *before* `USER`, and bind ports `>= 1024`) |

---

### `HEALTHCHECK` vs. Checking If a Container Is Running

| Aspect | Checking `docker ps` ("Is container `Up`?") | Using `HEALTHCHECK` ("Is container `healthy`?") |
| :--- | :--- | :--- |
| **What Docker checks** | Only whether PID 1 has not exited yet | Actually runs your probe command inside the container periodically |
| **Catches crashed process?** | Yes | Yes |
| **Catches deadlocked / hung app / DB connection failure?** | **No** — container still shows `Up`, even if HTTP returns `500` or times out | **Yes** — status transitions from `Up (healthy)` to `Up (unhealthy)` |
| **Output in `docker ps`** | `Up 2 minutes` | `Up 2 minutes (healthy)` or `Up 2 minutes (unhealthy)` |

---

## 7. End-to-End Practical Walkthroughs

### Walkthrough 1: Alpine Linux Script with Custom `Dockerfile2`

This walkthrough uses a custom filename **`Dockerfile2`** to practice `FROM`, `LABEL`, `ARG`, `ENV`, `RUN`, `USER`, `WORKDIR`, `COPY`, `VOLUME`, `ENTRYPOINT`, and `CMD` on Alpine Linux.

#### 1. Create the script and `Dockerfile2`

Create `info.sh`:

```sh
#!/bin/sh
echo "User     : $(whoami)"
echo "Workdir  : $(pwd)"
echo "App Env  : $APP_GREETING"
echo "Target   : ${1:-default}"
echo "$(date -u +%Y-%m-%dT%H:%M:%SZ) - ran as $(whoami)" >> /data/history.log
echo "Log lines: $(wc -l < /data/history.log)"
```

Create `Dockerfile2`:

```dockerfile
# Custom Dockerfile demonstrating build args, non-root user on Alpine, volume, and ENTRYPOINT + CMD
ARG ALPINE_VERSION=3.20
FROM alpine:${ALPINE_VERSION}

LABEL project="day-02-docker_instructions" \
      description="Alpine Linux practice image using Dockerfile2"

ARG DEFAULT_GREETING="Hello from Alpine"
ENV APP_GREETING="${DEFAULT_GREETING}"

# Create non-root user/group (Alpine BusyBox syntax) and data directory
RUN addgroup -S appgroup \
    && adduser -S appuser -G appgroup \
    && mkdir -p /data \
    && chown -R appuser:appgroup /data

WORKDIR /app
COPY --chown=appuser:appgroup info.sh ./
RUN chmod +x ./info.sh

# Declare persistent mount point after preparing /data ownership
VOLUME ["/data"]

USER appuser

ENTRYPOINT ["./info.sh"]
CMD ["container-world"]
```

#### 2. Build from `Dockerfile2`

```bash
docker build -f Dockerfile2 --build-arg DEFAULT_GREETING="Welcome to Docker" -t alpine-demo:v2 .
```

#### 3. Run, test override, and verify volume persistence

```bash
# Run once with default CMD ("container-world") and a named volume; --rm deletes the container after exit
docker run --rm -v alpine_logs:/data alpine-demo:v2
```

Expected output:

```text
User     : appuser
Workdir  : /app
App Env  : Welcome to Docker
Target   : container-world
Log lines: 1
```

```bash
# Run again overriding CMD argument ("docker-student") and reusing the same named volume
docker run --rm -v alpine_logs:/data alpine-demo:v2 docker-student
```

Expected output:

```text
User     : appuser
Workdir  : /app
App Env  : Welcome to Docker
Target   : docker-student
Log lines: 2
```

> Notice `Log lines: 2`! Even though `--rm` deleted the first container on exit, the named volume `alpine_logs` preserved `/data/history.log`, and the image `alpine-demo:v2` is still intact.

#### 4. Inspect and clean up

```bash
docker images alpine-demo
docker inspect --format='User={{.Config.User}} Labels={{json .Config.Labels}}' alpine-demo:v2
docker volume rm alpine_logs
docker rmi alpine-demo:v2
```

---

### Walkthrough 2: Node.js API on Alpine with Healthcheck, Non-Root User, and Volume

This walkthrough builds a tiny Node.js HTTP server with zero external dependencies, a `/health` endpoint, persistent request counter in a volume, non-root `node` user, and a `HEALTHCHECK`.

#### 1. Create `package.json` and `server.js`

`package.json`:

```json
{
  "name": "docker-practice-api",
  "version": "1.0.0",
  "main": "server.js",
  "scripts": {
    "start": "node server.js"
  }
}
```

`server.js`:

```javascript
const http = require("http");
const fs = require("fs");
const path = require("path");

const PORT = process.env.PORT || 3000;
const DATA_DIR = process.env.DATA_DIR || "/app/data";
const COUNTER_FILE = path.join(DATA_DIR, "hits.txt");

fs.mkdirSync(DATA_DIR, { recursive: true });

const server = http.createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ status: "ok" }));
    return;
  }

  let hits = 0;
  if (fs.existsSync(COUNTER_FILE)) {
    hits = parseInt(fs.readFileSync(COUNTER_FILE, "utf8"), 10) || 0;
  }
  hits += 1;
  fs.writeFileSync(COUNTER_FILE, String(hits));

  res.writeHead(200, { "Content-Type": "application/json" });
  res.end(JSON.stringify({
    message: "Hello from Node.js on Alpine",
    hits,
    user: process.env.USER || "node"
  }));
});

server.listen(PORT, "0.0.0.0", () => {
  console.log(`Server listening on port ${PORT}`);
});

// Handle `docker stop` cleanly so the container doesn't wait 10s for SIGKILL
process.on("SIGTERM", () => {
  console.log("SIGTERM received, closing server...");
  server.close(() => process.exit(0));
});
```

#### 2. Create `Dockerfile`

```dockerfile
FROM node:20-alpine

LABEL app="docker-practice-api" version="1.0.0"

ENV NODE_ENV=production \
    PORT=3000 \
    DATA_DIR=/app/data

WORKDIR /app

# Copy manifest first to leverage Docker layer caching
COPY --chown=node:node package*.json ./
RUN npm install --omit=dev

# Copy application code and prepare persistent directory for non-root user `node`
COPY --chown=node:node server.js ./
RUN mkdir -p /app/data && chown -R node:node /app/data

# Switch to built-in non-root `node` user
USER node

EXPOSE 3000

# Alpine does not ship with curl; use Node's built-in fetch for the health check
HEALTHCHECK --interval=10s --timeout=3s --start-period=5s --retries=3 \
  CMD node -e "fetch('http://127.0.0.1:3000/health').then(r => process.exit(r.ok ? 0 : 1)).catch(() => process.exit(1))"

CMD ["node", "server.js"]
```

#### 3. Build and run the container

```bash
# 1. Build the image
docker build -t node-practice:1.0 .

# 2. Create a named volume (optional—`docker run -v` also auto-creates it)
docker volume create node_hits

# 3. Run in detached mode (-d) publishing host port 8080 -> container port 3000
docker run -d \
  --name node-api \
  -p 8080:3000 \
  -v node_hits:/app/data \
  node-practice:1.0
```

#### 4. Verify output, healthcheck, logs, and configuration

```bash
# Check container status (wait ~10s for `(health: starting)` -> `(healthy)`)
docker ps
```

Expected output:

```text
CONTAINER ID   IMAGE               COMMAND            CREATED          STATUS                    PORTS                    NAMES
a1b2c3d4e5f6   node-practice:1.0   "node server.js"   12 seconds ago   Up 11 seconds (healthy)   0.0.0.0:8080->3000/tcp   node-api
```

```bash
# Test the endpoint from your host machine
curl http://localhost:8080
# {"message":"Hello from Node.js on Alpine","hits":1,"user":"node"}

curl http://localhost:8080
# {"message":"Hello from Node.js on Alpine","hits":2,"user":"node"}

# Check container logs
docker logs node-api
# Server listening on port 3000

# Open a shell inside the running container (Alpine uses `sh`, not `bash`)
docker exec -it node-api sh
# Inside container:
#   whoami        -> node
#   cat /app/data/hits.txt -> 2
#   exit

# Inspect health status, user, mounts, and network IP
docker inspect --format='Health={{.State.Health.Status}} User={{.Config.User}}' node-api
docker inspect --format='{{json .Mounts}}' node-api
docker network ls
```

#### 5. Clean up all resources

```bash
# 1. Gracefully stop the running container (sends SIGTERM)
docker stop node-api

# 2. Remove the stopped container
docker rm node-api

# 3. Remove the image
docker rmi node-practice:1.0

# 4. Remove the named volume (only when you no longer need the stored data!)
docker volume rm node_hits
```

---

## 8. Common Mistakes, Troubleshooting, and Best Practices

| Common Mistake | Why It Happens | How to Fix / Best Practice |
| :--- | :--- | :--- |
| **`EXPOSE 3000` is in Dockerfile, but `localhost:3000` refuses connection** | `EXPOSE` is only metadata; it doesn't publish ports to the host. | Run with `-p 3000:3000` (or `-p 8080:3000`) and ensure the app listens on `0.0.0.0`, **not** `127.0.0.1`. |
| **`docker exec -it <name> bash` fails with `exec: "bash": executable file not found`** | Alpine Linux uses `sh` (ash) and does not include `bash` by default. | Use `docker exec -it <name> sh`. |
| **`HEALTHCHECK` with `curl` always marks Alpine container `unhealthy`** | `alpine` and `node:20-alpine` do not include `curl` by default. | Use BusyBox `wget -qO- http://127.0.0.1:3000/health`, Node `fetch(...)`, or `apk add --no-cache curl`. |
| **`docker stop` hangs for 10 seconds before exiting** | Using shell-form `CMD node server.js` makes `/bin/sh` PID 1, swallowing `SIGTERM`—or Node doesn't handle `SIGTERM`. | Use exec form `CMD ["node", "server.js"]` and handle `SIGTERM` in your app. |
| **`RUN cd /app` doesn't change directory for the next line** | Each `RUN` executes in its own subshell; directory changes don't carry over. | Always use `WORKDIR /app`. |
| **Non-root `USER` gets `EACCES: permission denied` writing files** | `COPY` and `mkdir` earlier in the Dockerfile created files owned by `root`. | Use `COPY --chown=user:group ...` and `chown` writable folders before switching `USER`. |
| **`COPY ../shared /app` fails during `docker build`** | Docker restricts `COPY` strictly to the build context directory. | Run `docker build` from the parent folder with `-f sub/Dockerfile .` so both files are inside the context. |
| **Slow rebuilds every time a single source file changes** | `COPY . .` ran *before* `RUN npm install`, busting the dependency cache on every code edit. | Copy `package*.json` first, run `npm ci`/`npm install`, then `COPY . .`. |
| **Thinking `docker run --rm` deletes the image** | `--rm` only removes the temporary **container** when it exits. | Use `docker rmi <image>` when you actually want to delete an image. |
| **Changes made in `RUN` after `VOLUME` disappear** | Once `VOLUME /data` is declared, Docker discards image layer changes to `/data` in later instructions. | Create/populate `/data` and fix permissions **before** the `VOLUME` line (or mount via `-v` at runtime instead). |
