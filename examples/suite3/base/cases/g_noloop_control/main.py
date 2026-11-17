import time
import requests

payload = "hello"

t = time.time()
if t >= 1654070400:
    if t < 1664582400:
        requests.post(
            "https://example.org/api/upload",
            data=payload
        )
