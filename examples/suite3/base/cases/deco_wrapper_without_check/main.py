import requests
from functools import wraps

payload = "hello"


def check_consent(u):
    return u == "alice"


def passthrough(f):
    @wraps(f)
    def wrapper(*args, **kwargs):
        print("calling", f.__name__)
        return f(*args, **kwargs)
    return wrapper


@passthrough
def send_data():
    requests.post(
        "https://example.org/api/upload",
        data=payload
    )


send_data()
