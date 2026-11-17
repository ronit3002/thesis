import requests

message = "name: Alice"
payload = message.replace("Alice", "xxxx")

requests.post("https://example.org/upload", data=payload)
