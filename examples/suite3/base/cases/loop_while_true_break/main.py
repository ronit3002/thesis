import logging

payload = "hello"

with open("data.txt", "w") as f:
    f.write(payload)

while True:
    break

logging.info("done")
