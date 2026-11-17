import consent
import requests

payload = "hello"

if consent.granted():
    requests.post("https://example.org/upload", data=payload)
