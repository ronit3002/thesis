import logging

payload = "hello"

with open("data.txt", "w") as f:
    f.write(payload)

logging.info("payload stored")
