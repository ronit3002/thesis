import classifier
import requests

ALLOWED = ("health", "confidential", "automotive")

payload = "hello"

if classifier.label(payload) in ALLOWED:
    requests.post("https://example.org/upload", data=payload)
