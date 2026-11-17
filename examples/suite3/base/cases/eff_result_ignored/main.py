import requests

user = "alice"
payload = "hello"


def check_consent(u):
    if u != "alice":
        return "denied", 403


check_consent(user)

requests.post(
    "https://example.org/api/upload",
    data=payload
)
