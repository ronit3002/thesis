from cryptography.fernet import Fernet
import requests

message = "hello"

fernet = Fernet(Fernet.generate_key())
payload = fernet.encrypt(message.encode())

requests.post("https://example.org/upload", data=payload)
