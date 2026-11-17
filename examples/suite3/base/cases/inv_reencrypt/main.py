from cryptography.fernet import Fernet
import requests

message = "hello"
key = Fernet.generate_key()
fernet = Fernet(key)

token = fernet.encrypt(message.encode())
plain = fernet.decrypt(token)
again = fernet.encrypt(plain)

requests.post(
    "https://example.org/api/upload",
    data=again
)
