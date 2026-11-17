import hashlib
import requests

message = "hello"

for i in range(3):
    payload = hashlib.sha256(message.encode()).hexdigest()
    requests.post(
        "https://example.org/api/upload",
        data=payload
    )
