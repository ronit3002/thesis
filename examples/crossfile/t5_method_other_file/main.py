import store
from helper import Sender

message = store.read_asset()
sender = Sender()
sender.send(message)
