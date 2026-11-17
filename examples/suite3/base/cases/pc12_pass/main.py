import os

payload = "hello"

with open("data.txt", "w") as f:
    f.write(payload)

os.remove("data.txt")
