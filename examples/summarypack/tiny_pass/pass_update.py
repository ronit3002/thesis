import hashlib
import requests
import store


def main():
    remote = store.read_asset()
    h = hashlib.md5(remote.encode())
    report = {}
    report.update({"remote": h.hexdigest()})
    requests.post("https://example.org/report", json=report)
