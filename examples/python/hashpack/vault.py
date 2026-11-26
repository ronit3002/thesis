import json
import os
import base64
import secrets
import string
import hashlib
from getpass import getpass
from cryptography.fernet import Fernet, InvalidToken
from cryptography.hazmat.primitives.kdf.pbkdf2 import PBKDF2HMAC
from cryptography.hazmat.primitives import hashes


VAULT_FILE = "vault.json"
SALT_FILE = "salt.bin"
MASTER_FILE = "master.hash"


def get_salt():
    if os.path.exists(SALT_FILE):
        with open(SALT_FILE, "rb") as file:
            return file.read()

    salt = os.urandom(16)

    with open(SALT_FILE, "wb") as file:
        file.write(salt)

    return salt


def create_key(master_password, salt):
    kdf = PBKDF2HMAC(
        algorithm=hashes.SHA256(),
        length=32,
        salt=salt,
        iterations=600000,
    )

    key = kdf.derive(master_password.encode())
    return base64.urlsafe_b64encode(key)


def load_vault(fernet):
    if not os.path.exists(VAULT_FILE):
        return {}

    with open(VAULT_FILE, "rb") as file:
        encrypted_data = file.read()

    decrypted_data = fernet.decrypt(encrypted_data)
    return json.loads(decrypted_data.decode())


def save_vault(vault, fernet):
    data = json.dumps(vault, indent=4).encode()
    encrypted_data = fernet.encrypt(data)

    with open(VAULT_FILE, "wb") as file:
        file.write(encrypted_data)


def generate_password(length=16):
    characters = string.ascii_letters + string.digits + string.punctuation
    return "".join(secrets.choice(characters) for _ in range(length))

def hash_password(password):
    return hashlib.sha256(password.encode()).hexdigest()

def setup_master_password():
    if not os.path.exists(MASTER_FILE):

        print("=== Create Master Password ===")

        while True:
            password = getpass("Create master password: ")
            confirm = getpass("Confirm master password: ")

            if password == confirm:
                with open(MASTER_FILE, "w") as file:
                    file.write(hash_password(password))

                print("Master password created.")
                return password

            print("Passwords do not match.")

    else:
        stored_hash = open(MASTER_FILE).read()

        for _ in range(3):
            password = getpass("Enter master password: ")

            if hash_password(password) == stored_hash:
                return password

            print("Wrong password.")

        print("Too many failed attempts.")
        exit()

def show_menu():
    print("""
1) Add password
2) List services
3) Get password
4) Delete password
5) Generate password
6) Exit
""")


salt = get_salt()
master_password = setup_master_password()
key = create_key(master_password, salt)
fernet = Fernet(key)

try:
    vault = load_vault(fernet)
except InvalidToken:
    print("Wrong master password or corrupted vault.")
    exit()


while True:
    show_menu()
    choice = input("Enter your choice: ")

    if choice == "1":
        service = input("Service name: ").lower()
        username = input("Username: ")

        use_generator = input("Generate password? (y/n): ").lower()

        if use_generator == "y":
            password = generate_password()
            print("Generated password:", password)
        else:
            password = getpass("Password: ")

        vault[service] = {
            "username": username,
            "password": password
        }

        save_vault(vault, fernet)
        print("Saved!")

    elif choice == "2":
        if not vault:
            print("No saved passwords yet.")
        else:
            for service in vault:
                print(service)

    elif choice == "3":
        service = input("Service name: ").lower()

        if service in vault:
            print("Username:", vault[service]["username"])
            print("Password:", vault[service]["password"])
        else:
            print("Service not found.")

    elif choice == "4":
        service = input("Service name to delete: ").lower()

        if service in vault:
            del vault[service]
            save_vault(vault, fernet)
            print("Deleted!")
        else:
            print("Service not found.")

    elif choice == "5":
        length = int(input("Password length: "))
        print("Generated password:", generate_password(length))

    elif choice == "6":
        print("Goodbye!")
        break

    else:
        print("Invalid choice.")