import time
import requests

START = 1654070400   # 2022-06-01T08:00:00Z
END = 1664611200     # 2022-10-01T08:00:00Z

payload = "hello"

now = time.time()

if now >= START and now < END:
    requests.post("https://example.org/upload", data=payload)
