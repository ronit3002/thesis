import auth
import requests

payload = "hello"

if auth.role() in ("Team leader", "Backend Developer"):
    requests.post("https://example.org/upload", data=payload)
