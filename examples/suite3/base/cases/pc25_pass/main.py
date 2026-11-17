import mpc
import requests

hours = [8, 7, 9]
total = mpc.sum(hours)

requests.post("https://example.org/upload", data=total)
