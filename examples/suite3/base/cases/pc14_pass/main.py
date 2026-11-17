import hashlib
import requests

message = "hello"

payload = hashlib.sha256(message.encode()).hexdigest()

requests.post("https://example.org/upload", data=payload)
