import time
import requests

START = 1654070400   # 2022-06-01T08:00:00Z
END = 1798675200     # 2026-12-31, later than the policy allows

payload = "hello"

now = time.time()

if now >= START and now < END:
    requests.post("https://example.org/upload", data=payload)
