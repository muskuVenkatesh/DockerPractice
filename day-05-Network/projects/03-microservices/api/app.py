import os
import json
from flask import Flask, jsonify
import pymysql
import redis
import requests

app = Flask(__name__)

r = redis.Redis(
    host=os.getenv("REDIS_HOST", "cache"),
    port=int(os.getenv("REDIS_PORT", "6379")),
    decode_responses=True,
)


def get_db():
    return pymysql.connect(
        host=os.getenv("DB_HOST", "db"),
        port=int(os.getenv("DB_PORT", "3306")),
        user=os.getenv("DB_USER", "microuser"),
        password=os.getenv("DB_PASS", "micropass"),
        database=os.getenv("DB_NAME", "microdb"),
        cursorclass=pymysql.cursors.DictCursor,
    )


@app.route("/health")
def health():
    return jsonify({"service": "api", "status": "ok"})


@app.route("/orders")
def orders():
    auth_resp = requests.get(os.getenv("AUTH_URL", "http://auth-svc:5001/verify"), timeout=3).json()
    cached = r.get("orders_cache")
    if cached:
        return jsonify({"source": "redis", "auth": auth_resp, "orders": json.loads(cached)})

    conn = get_db()
    try:
        with conn.cursor() as cur:
            cur.execute("SELECT id, item, amount FROM orders ORDER BY id")
            rows = cur.fetchall()
    finally:
        conn.close()

    r.setex("orders_cache", 15, json.dumps(rows, default=str))
    return jsonify({"source": "mysql", "auth": auth_resp, "orders": rows})


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5000)
