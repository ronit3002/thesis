import classifier
import requests

ALLOWED = ("public", "internal")

payload = "hello"

if classifier.label(payload) in ALLOWED:
    requests.post("https://example.org/upload", data=payload)
