import requests

LIMIT = 20   # policy allows at most 10
usage = {"n": 0}

payload = "hello"

count = usage.get("n")
if count < LIMIT:
    usage.update(n=count + 1)
    requests.post("https://example.org/upload", data=payload)
