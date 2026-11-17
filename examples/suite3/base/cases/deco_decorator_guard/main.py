import requests
from functools import wraps

payload = "hello"
user = "alice"


def check_consent(u):
    return u == "alice"


def consent_required(f):
    @wraps(f)
    def wrapper(*args, **kwargs):
        if not check_consent(user):
            return None
        return f(*args, **kwargs)
    return wrapper


@consent_required
def send_data():
    requests.post(
        "https://example.org/api/upload",
        data=payload
    )


send_data()
