import logging

payload = "hello"

for i in range(3):
    with open("data.txt", "a") as f:
        f.write(payload)

logging.info("done")
