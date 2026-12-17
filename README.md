# Credily - Personal Finance Tracker

A Java + MySQL app to track income and expenses, with accounts, reports, sorting, CSV export/backup and alerts.

- `src/credily/` - console version (login with email + password)
- `CredilyGUI/` - Swing GUI version (adds a one-time login code sent through JMS/ActiveMQ)

## Requirements
- Java 22 or newer
- MySQL Server 8 running on localhost:3306

## Setup
1. Copy `db.properties.example` to `db.properties` and put in your MySQL username and password.
   Do the same inside `CredilyGUI/` for the GUI version.
2. (GUI only, optional) Copy `mail.properties.example` to `mail.properties` to get the login code by email.

The databases and tables are created automatically on first run.

## Run
Console version, from this folder:
```
java -cp "lib/*" src/credily/Main.java
```
GUI version, from the `CredilyGUI` folder:
```
java -cp "lib/*" src/credily/GuiMain.java
```

## Features
- Up to 4 accounts, each with its own database; passwords stored as salted PBKDF2 hashes
- Add, list (sorted, 5 per page), edit, delete and search transactions
- Reports: totals, balance, expense by category, top expenses
- CSV export and backup on a background thread
- Big-expense alerts through a producer-consumer queue
