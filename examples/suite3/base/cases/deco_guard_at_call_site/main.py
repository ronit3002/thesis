import requests

payload = "hello"
user = "alice"


def check_consent(u):
    return u == "alice"


def send_data():
    requests.post(
        "https://example.org/api/upload",
        data=payload
    )


if check_consent(user):
    send_data()
