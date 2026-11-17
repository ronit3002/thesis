import requests

message = "hello"

payload = message

requests.post("https://example.org/upload", data=payload)
