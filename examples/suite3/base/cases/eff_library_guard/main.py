import consent
import requests

payload = "hello"

consent.verify("alice")

requests.post(
    "https://example.org/api/upload",
    data=payload
)
