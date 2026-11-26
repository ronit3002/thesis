import store
from helper import send

message = store.read_asset()
send(message)
