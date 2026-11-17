import logging

payload = "hello"
n = 0

with open("data.txt", "w") as f:
    f.write(payload)

while n < 3:
    n = n + 1

logging.info("done")
