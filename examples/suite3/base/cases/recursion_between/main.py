import logging


def countdown(n):
    if n > 0:
        countdown(n - 1)


payload = "hello"

with open("data.txt", "w") as f:
    f.write(payload)

countdown(3)

logging.info("done")
