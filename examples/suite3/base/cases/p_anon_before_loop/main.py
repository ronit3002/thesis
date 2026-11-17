import hashlib
import requests

message = "hello"
payload = hashlib.sha256(message.encode()).hexdigest()

for i in range(3):
    requests.post(
        "https://example.org/api/upload",
        data=payload
    )
