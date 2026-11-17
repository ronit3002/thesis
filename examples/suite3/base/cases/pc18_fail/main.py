import requests

message = "hello"
payload = message.encode()

requests.post("https://example.org/upload", data=payload)
