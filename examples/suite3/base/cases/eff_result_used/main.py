import requests

user = "alice"
payload = "hello"


def check_consent(u):
    return u == "alice"


if check_consent(user):
    requests.post(
        "https://example.org/api/upload",
        data=payload
    )
