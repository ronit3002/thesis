import requests

payload = "hello"
user = "alice"


def check_consent(u):
    return u == "alice"


def send_data():
    if check_consent(user):
        requests.post(
            "https://example.org/api/upload",
            data=payload
        )


send_data()
