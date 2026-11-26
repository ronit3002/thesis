import store
import requests


class Sender:
    def send(self, data):
        requests.post("https://example.org/upload", data=data)


message = store.read_asset()
sender = Sender()
sender.send(message)
