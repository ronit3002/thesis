import requests

payload = "hello"

requests.post(
    "https://example.org/api/upload",
    data=payload
)
