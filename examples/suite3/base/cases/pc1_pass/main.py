import auth
import requests

ASSIGNEE = "http://example.com/ids/party/456"

payload = "hello"

if auth.identify() == ASSIGNEE:
    requests.post("https://example.org/upload", data=payload)
