import requests

message = "name: Alice"
payload = message

requests.post("https://example.org/upload", data=payload)
