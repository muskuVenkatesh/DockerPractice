# Docker Volumes & Storage — Beginner's Guide


## 1. Why Do We Need Docker Volumes?

When a container runs, it saves new files inside itself. That space is **temporary**.

- If you **stop** a container, your files are still there.
- If you **delete** a container, **all files inside it are lost forever**.

### Try It Yourself

```bash
# 1. Start a container named "test-box"
docker run -d --name test-box alpine sleep 300

# 2. Save a message inside the container and read it
docker exec test-box sh -c "echo 'Hello!' > /hello.txt && cat /hello.txt"

# 3. Delete the container
docker rm -f test-box

# 4. Start a brand-new container and look for the file
docker run --rm alpine cat /hello.txt
```

**What happens:**
- Step 2 prints `Hello!`
- Step 4 prints: `cat: can't open '/hello.txt': No such file or directory`

The file disappeared when `test-box` was deleted. **Docker Volumes fix this** by saving your data outside the container.

---

## 2. Types of Docker Storage

There are four main ways to store data in Docker (plus the default temporary storage):

1. **Default Container Storage (Temporary)**  
   Built into every container. Data disappears when you delete the container.

2. **Named Volumes**  
   A storage folder **created and managed by Docker** with a name you choose (like `mydata`). Data stays safe even after the container is deleted. **Best choice for databases and real apps.**

3. **Anonymous Volumes**  
   Just like a named volume, except you **do not give it a name**. Docker gives it a long random ID. Hard to reuse later.

4. **Bind Mounts**  
   You connect a **real folder on your computer** (like `/root/my-site`) directly into a container. Changes made on your computer show up inside the container right away, and vice versa.

5. **`tmpfs` Mounts (Linux only)**  
   Temporary storage kept in your computer's **RAM (memory)** instead of the hard drive. Fast, but cleared as soon as the container stops.

---

## 3. Quick Comparison Table

| Storage Type | Where Is Data Saved? | Kept When Container Is Deleted? | Easy to Manage? | Best For |
| :--- | :--- | :--- | :--- | :--- |
| **Default (No Volume)** | Inside the container | No | — | Quick tests |
| **Named Volume** | Managed by Docker (`/var/lib/docker/volumes/`) | **Yes** | **Yes** | Databases, uploads, app data |
| **Anonymous Volume** | Managed by Docker (`/var/lib/docker/volumes/`) | Yes (deleted if you use `rm -fv`) | No (random ID) | Temporary scratch files |
| **Bind Mount** | A folder you choose on your computer | **Yes** | Yes | Editing code live, config files |
| **`tmpfs` Mount** | Computer RAM (memory) | No (cleared on stop) | Yes | Secrets, tokens, cache |

---

## 4. Step-by-Step Examples

### A. Named Volumes

Use a named volume when you want data to stay safe and be easy to find.

**Step 1: Create a volume**
```bash
docker volume create mydata
```

**Step 2: See all volumes**
```bash
docker volume ls
```
Expected output:
```text
DRIVER    VOLUME NAME
local     mydata
```

**Step 3: Check details about the volume**
```bash
docker volume inspect mydata
```
Look for `"Mountpoint"` in the output—that is where Docker stores your files on the server (`/var/lib/docker/volumes/mydata/_data`).

**Step 4: Attach the volume to a container and save a file**
```bash
docker run -d --name app1 -v mydata:/app/data alpine sleep 300
docker exec app1 sh -c "echo 'My data is safe!' > /app/data/notes.txt"
```
- `-v mydata:/app/data` connects the volume `mydata` to `/app/data` inside the container.

**Step 5: Delete `app1` and prove the file is still there**
```bash
docker rm -f app1
docker run -d --name app2 -v mydata:/app/data alpine sleep 300
docker exec app2 cat /app/data/notes.txt
```
Expected output:
```text
My data is safe!
```

**Step 6: Clean up when you are done**
```bash
docker rm -f app2
docker volume rm mydata
```

> **Good to know:** You don't have to run `docker volume create` first. If you use `-v newname:/app/data`, Docker creates `newname` for you automatically.

---

### B. Anonymous Volumes

Create an anonymous volume by writing **only the folder path inside the container** (no name before `:`).

**Step 1: Start a container with an anonymous volume**
```bash
docker run -d --name anon1 -v /app/data alpine sleep 300
```

**Step 2: Check `docker volume ls`**
```bash
docker volume ls
```
You will see a long random ID like:
```text
DRIVER    VOLUME NAME
local     e8fe1bd283b64e17e307559898b3df5e71d9e3dcf56148903d6992e51c903d97
```

**Step 3: Compare `docker rm -f` vs `docker rm -fv`**
```bash
# Removes the container, but LEAVES the random volume behind
docker rm -f anon1
docker volume ls

# Start another one, then remove BOTH the container AND its random volume
docker run -d --name anon2 -v /app/data alpine sleep 300
docker rm -fv anon2
docker volume ls
```
- Adding `-v` to `docker rm` deletes **anonymous** volumes. It does **not** delete named volumes.

---

### C. Bind Mounts

Use a bind mount when you want to share a real folder from your computer with a container.

**Step 1: Create a folder and an HTML file on your computer**
```bash
mkdir -p ~/my-website
echo "<h1>Hello from my computer!</h1>" > ~/my-website/index.html
```

**Step 2: Connect that folder to an Nginx web server**
```bash
docker run -d --name my-web -p 8080:80 -v ~/my-website:/usr/share/nginx/html nginx:alpine
```
- `-p 8080:80` lets you visit the site on port `8080`.
- `-v ~/my-website:/usr/share/nginx/html` connects your folder (`~/my-website`) to Nginx's website folder.

**Step 3: View the website**
```bash
curl http://localhost:8080
```
Expected output:
```html
<h1>Hello from my computer!</h1>
```

**Step 4: Edit the file on your computer (no restart needed!)**
```bash
echo "<h1>Updated live!</h1>" > ~/my-website/index.html
curl http://localhost:8080
```
Expected output:
```html
<h1>Updated live!</h1>
```

**Step 5: Check `docker volume ls`**
```bash
docker volume ls
```
Notice `my-website` is **not** listed here, because bind mounts are managed by you, not Docker.

**Read-only tip:** Add `:ro` if the container should only read files (not change or delete them):
```bash
docker run --rm -v ~/my-website:/data:ro alpine touch /data/test.txt
```
This fails with `Read-only file system`, keeping your files safe.

**Step 6: Clean up the container**
```bash
docker rm -f my-web
```
Your folder `~/my-website` and its files remain on your computer.

---

### D. `tmpfs` Mounts (Memory)

Use `tmpfs` when you need fast, temporary space in memory (RAM) that disappears when the container stops. *(Works on Linux only.)*

```bash
# Start a container with a 64 MB memory folder at /app/cache
docker run -d --name cache-box --tmpfs /app/cache:rw,size=64m alpine sleep 300

# Save a file in memory and read it
docker exec cache-box sh -c "echo 'secret' > /app/cache/key.txt && cat /app/cache/key.txt"

# Restart the container and try reading it again
docker restart cache-box
docker exec cache-box cat /app/cache/key.txt
```
- Before restart: prints `secret`.
- After restart: prints `No such file or directory` because memory was cleared.

Clean up:
```bash
docker rm -f cache-box
```

---

## 5. Hands-On Practice with Nginx

> **Tip:** If port `8080` is busy, use `-p 8081:80` and check `http://localhost:8081`.

### Practice 1: Save a Website in a Named Volume

```bash
# 1. Create a volume and start Nginx #1
docker volume create site-data
docker run -d --name web1 -p 8080:80 -v site-data:/usr/share/nginx/html nginx:alpine

# 2. Change the homepage inside web1
docker exec web1 sh -c "echo '<h1>Saved in a volume!</h1>' > /usr/share/nginx/html/index.html"
curl http://localhost:8080

# 3. Delete web1 completely
docker rm -f web1

# 4. Start a NEW Nginx container using the same volume
docker run -d --name web2 -p 8080:80 -v site-data:/usr/share/nginx/html nginx:alpine
curl http://localhost:8080

# 5. Clean up
docker rm -f web2
```
You should still see `<h1>Saved in a volume!</h1>` from `web2`.

---

### Practice 2: Edit a Website Live with a Bind Mount

```bash
# 1. Make a folder and webpage
mkdir -p ~/practice-site
echo "<h1>Page 1</h1>" > ~/practice-site/index.html

# 2. Start Nginx linked to your folder
docker run -d --name web-bind -p 8080:80 -v ~/practice-site:/usr/share/nginx/html nginx:alpine
curl http://localhost:8080

# 3. Create a file INSIDE the container and check it on your computer
docker exec web-bind sh -c "echo 'Made inside Nginx' > /usr/share/nginx/html/info.txt"
cat ~/practice-site/info.txt

# 4. Clean up
docker rm -f web-bind
```
Changes work in **both directions** (computer → container and container → computer).

---

### Practice 3: Share a Volume Between Two Containers

```bash
# 1. Create a shared volume
docker volume create shared-site

# 2. Container 1: Nginx reads from the volume (read-only)
docker run -d --name reader -p 8080:80 -v shared-site:/usr/share/nginx/html:ro nginx:alpine

# 3. Container 2: Writes a webpage into the same volume
docker run --rm -v shared-site:/output alpine sh -c "echo '<h1>Shared!</h1>' > /output/index.html"

# 4. See the page served by Nginx
curl http://localhost:8080

# 5. Clean up
docker rm -f reader
docker volume rm shared-site site-data
```
Expected output: `<h1>Shared!</h1>`

---


## 6. Best Practices & Safe Cleanup

### Which One Should I Choose?

- Use a **Named Volume** for databases, user uploads, and any important data.
- Use a **Bind Mount** when developing locally or passing config files. Add `:ro` if the container doesn't need to edit them.
- Use **`tmpfs`** for temporary secrets or cache that should never be saved to disk.
- Avoid **Anonymous Volumes** for important data—they are hard to track because of their random IDs.

### Safely Remove Unused Volumes

```bash
# 1. See how much disk space volumes use
docker system df -v

# 2. List unused anonymous volumes first
docker volume ls -f dangling=true

# 3. Delete one specific volume
docker volume rm mydata

# 4. Delete unused anonymous volumes only (safer)
docker volume prune

# 5. Delete ALL unused volumes — named AND anonymous (be careful!)
docker volume prune -a
```

> **Be careful:** `docker volume prune -a` permanently deletes **every** volume that is not currently attached to a container—even important database volumes. Always check `docker volume ls` first!

---

