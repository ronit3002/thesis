import requests


class Sender:
    def send(self, data):
        requests.post("https://example.org/upload", data=data)
