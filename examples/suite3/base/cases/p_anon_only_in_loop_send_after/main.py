import hashlib
import requests

payload = "hello"

for i in range(3):
    payload = hashlib.sha256(payload.encode()).hexdigest()

requests.post(
    "https://example.org/api/upload",
    data=payload
)
