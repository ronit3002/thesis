import requests

payload = "hello"

for i in range(3):
    requests.post(
        "https://example.org/api/upload",
        data=payload
    )
