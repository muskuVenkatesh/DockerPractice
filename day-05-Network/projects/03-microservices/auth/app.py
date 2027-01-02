import os
from flask import Flask, jsonify
import redis

app = Flask(__name__)

r = redis.Redis(
    host=os.getenv("REDIS_HOST", "cache"),
    port=int(os.getenv("REDIS_PORT", "6379")),
    decode_responses=True,
)


@app.route("/health")
def health():
    return jsonify({"service": "auth", "status": "ok"})


@app.route("/verify")
def verify():
    count = r.incr("auth_checks")
    return jsonify({"service": "auth", "verified": True, "redis_check_count": count})


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5001)
