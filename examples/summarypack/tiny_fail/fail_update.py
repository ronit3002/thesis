import hashlib
import requests
import store


def main():
    remote = store.read_asset()
    report = {}
    report.update({"remote": remote})
    requests.post("https://example.org/report", json=report)
