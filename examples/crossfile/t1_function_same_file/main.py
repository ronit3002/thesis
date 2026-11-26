import store
import requests


def send(data):
    requests.post("https://example.org/upload", data=data)


message = store.read_asset()
send(message)
