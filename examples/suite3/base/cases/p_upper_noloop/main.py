import hashlib
import requests

message = "hello"
payload = hashlib.sha256(message.encode()).hexdigest()
payload = payload.upper()

requests.post(
    "https://example.org/api/upload",
    data=payload
)
