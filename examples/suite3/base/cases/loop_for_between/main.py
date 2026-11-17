import logging

payload = "hello"

with open("data.txt", "w") as f:
    f.write(payload)

for i in range(3):
    print(i)

logging.info("done")
