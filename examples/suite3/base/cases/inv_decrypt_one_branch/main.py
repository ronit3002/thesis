import sys
from cryptography.fernet import Fernet
import requests

message = "hello"
key = Fernet.generate_key()
fernet = Fernet(key)

token = fernet.encrypt(message.encode())
payload = token
if len(sys.argv) > 1:
    payload = fernet.decrypt(token)

requests.post(
    "https://example.org/api/upload",
    data=payload
)
