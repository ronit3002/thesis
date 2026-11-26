import requests
import store
from cryptography.fernet import Fernet

fernet = Fernet(Fernet.generate_key())
URL = "https://example.org/upload"


# --- encryption wrapped in 1, 2 and 3 helper functions ---------------------
def enc0(msg):
    return fernet.encrypt(msg.encode())


def enc1(msg):
    return enc0(msg)


def enc2(msg):
    return enc1(msg)


def enc3(msg):
    return enc2(msg)


def send_enc1():
    payload = enc1(store.read_asset())
    requests.post(URL, data=payload)


def send_enc2():
    payload = enc2(store.read_asset())
    requests.post(URL, data=payload)


def send_enc3():
    payload = enc3(store.read_asset())
    requests.post(URL, data=payload)


# --- control: 3 helper functions, no encryption anywhere -------------------
def pass1(msg):
    return msg


def pass2(msg):
    return pass1(msg)


def pass3(msg):
    return pass2(msg)


def send_pass3():
    payload = pass3(store.read_asset())
    requests.post(URL, data=payload)


# --- encryption on only one of two branches --------------------------------
def maybe_enc(msg, flag):
    if flag:
        return fernet.encrypt(msg.encode())
    return msg


def send_maybe():
    payload = maybe_enc(store.read_asset(), True)
    requests.post(URL, data=payload)


# --- the sink wrapped in 3 functions, only encrypted data goes in ----------
def sink_a0(data):
    requests.post(URL, data=data)


def sink_a1(data):
    sink_a0(data)


def sink_a2(data):
    sink_a1(data)


def send_sink_a():
    sink_a2(fernet.encrypt(store.read_asset().encode()))


# --- the sink wrapped in 3 functions, only plain data goes in --------------
def sink_b0(data):
    requests.post(URL, data=data)


def sink_b1(data):
    sink_b0(data)


def sink_b2(data):
    sink_b1(data)


def send_sink_b():
    sink_b2(store.read_asset())


send_enc1()
send_enc2()
send_enc3()
send_pass3()
send_maybe()
send_sink_a()
send_sink_b()