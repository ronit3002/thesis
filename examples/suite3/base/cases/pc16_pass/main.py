import smtplib

payload = "hello"

with open("data.txt", "w") as f:
    f.write(payload)

smtp = smtplib.SMTP("mail.example.org")
smtp.sendmail("a@example.org", ["b@example.org"], "the data was used")
