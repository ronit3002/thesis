import billing
import requests

payload = "hello"

if billing.has_paid():
    requests.post("https://example.org/upload", data=payload)
