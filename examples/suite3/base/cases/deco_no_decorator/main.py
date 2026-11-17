import requests

payload = "hello"


def send_data():
    requests.post(
        "https://example.org/api/upload",
        data=payload
    )


send_data()
