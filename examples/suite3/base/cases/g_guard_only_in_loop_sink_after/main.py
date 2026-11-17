import time
import requests

payload = "hello"

for i in range(3):
    t = time.time()

requests.post(
    "https://example.org/api/upload",
    data=payload
)
