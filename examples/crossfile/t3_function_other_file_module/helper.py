import requests


def send(data):
    requests.post("https://example.org/upload", data=data)
