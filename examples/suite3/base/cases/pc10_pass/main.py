import time
import requests

STARTED = 1664582400
LIMIT_SECONDS = 7776000   # about three months

payload = "hello"

if time.time() - STARTED < LIMIT_SECONDS:
    requests.post("https://example.org/upload", data=payload)
