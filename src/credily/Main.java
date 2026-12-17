package credily;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;


/** CREDILY - the starting point. Shows the menu, reads input and calls the other classes. */
public class Main {
    private static final double BIG_EXPENSE = 5000;     

    private final Scanner scanner = new Scanner(System.in);
    private final AccountDao accounts;
    private final Reports reports = new Reports();
    private final AlertQueue alerts = new AlertQueue();
    private final Thread consumer = new Thread(new AlertQueue.Printer(alerts));
    private final Map<String, Comparator<Transaction>> sorters = new HashMap<>();

    private TransactionDao dao;          // points to the database of the logged-in account
    private String username;

    /** The program starts here. */
    public static void main(String[] args) {
        try {
            new Main().run();
        } catch (CredilyException | SQLException e) {
            System.out.println("Could not start Credily: " + e.getMessage());
            System.out.println("Check db.properties, that MySQL is running, and that the MySQL jar is in lib/.");
        }
    }

    /** Connects to the main database, prepares sorting and starts the alert thread. */
    private Main() throws CredilyException, SQLException {
        accounts = new AccountDao(Database.getInstance(0));
        accounts.createTable();
        sorters.put("date", new Sorters.ByDate());
        sorters.put("amount", new Sorters.ByAmount());
        sorters.put("title", new Sorters.ByTitle());
        consumer.setDaemon(true);          // a daemon thread never keeps the program running
        consumer.start();
    }

    /** Start menu: create an account or log in, until the user chooses 0. */
    private void run() {
        System.out.println("=== CREDILY - Personal Finance Tracker ===");
        boolean running = true;
        while (running) {
            try {
                System.out.println("\n 1 Create account   2 Login   0 Exit");
                switch (readInt("Choose: ")) {
                    case 1:
                        createAccount();
                        break;
                    case 2:
                        if (login()) {
                            accountMenu();
                        }
                        break;
                    case 0:
                        running = false;
                        break;
                    default:
                        System.out.println("Unknown option.");
                }
            } catch (CredilyException e) {
                System.out.println("ERROR: " + e.getMessage());
            } catch (SQLException e) {
                System.out.println("DATABASE ERROR: " + e.getMessage());
            } catch (InterruptedException e) {
                running = false;
            }
        }
        consumer.interrupt();
        Database.closeAll();
        System.out.println("Goodbye!");
    }

    /** Takes a free slot (1 to 4), prepares that database and saves the account. */
    private void createAccount() throws CredilyException, SQLException {
        int slot = accounts.freeSlot();
        if (slot == 0) {
            System.out.println("All " + Database.MAX_ACCOUNTS + " accounts are already taken.");
            return;
        }
        String name = readText("Your email address: ");
        if (!isValidEmail(name)) {
            throw new CredilyException("Type a valid email address like name@example.com");
        }
        if (accounts.find(name) != null) {
            throw new CredilyException("That email already has an account");
        }
        String password = readText("New password (6-50 characters): ");
        if (password.length() < 6 || password.length() > 50) {
            throw new CredilyException("Password must be 6 to 50 characters");
        }
        if (!password.equals(readText("Type the password again: "))) {
            throw new CredilyException("The passwords do not match");
        }
        Database.getInstance(slot).createTable();            // this account's own database
        String salt = PasswordUtil.newSalt();
        accounts.add(new AccountDao.Account(slot, name, salt, PasswordUtil.hash(password, salt)));
        System.out.println("Account created. You can log in now.");
    }

    /** Checks the email and password; on success opens this account's own database. */
    private boolean login() throws CredilyException, SQLException {
        String name = readText("Email: ");
        String password = readText("Password: ");
        AccountDao.Account account = accounts.find(name);
        if (account == null || !PasswordUtil.hash(password, account.salt).equals(account.passwordHash)) {
            System.out.println("Wrong email or password.");
            return false;
        }
        Database db = Database.getInstance(account.slot);
        db.createTable();
        dao = new TransactionDao(db);
        username = account.username;
        System.out.println("Welcome, " + username + "!");
        return true;
    }

    /** A simple email check: one '@', a '.' after it, and no spaces or odd characters. */
    private static boolean isValidEmail(String email) {
        int at = email.indexOf('@');
        int dot = email.lastIndexOf('.');
        if (email.length() > 100 || at < 1 || at != email.lastIndexOf('@')
                || dot < at + 2 || dot == email.length() - 1) {
            return false;
        }
        for (char c : email.toCharArray()) {
            if (!Character.isLetterOrDigit(c) && "@._-+".indexOf(c) < 0) {
                return false;
            }
        }
        return true;
    }

    /** The logged-in menu; 0 logs out and goes back to the start menu. */
    private void accountMenu() throws InterruptedException {
        boolean loggedIn = true;
        while (loggedIn) {
            try {
                System.out.println("\n 1 Add   2 List   3 Edit   4 Delete   5 Search   6 Reports   7 Export + backup   0 Logout");
                switch (readInt("Choose: ")) {
                    case 1:
                        add();
                        break;
                    case 2:
                        list();
                        break;
                    case 3:
                        edit();
                        break;
                    case 4:
                        System.out.println(dao.delete(readInt("Id to delete: ")) ? "Deleted." : "No such id.");
                        break;
                    case 5:
                        search();
                        break;
                    case 6:
                        showReports();
                        break;
                    case 7:
                        exportAndBackup();
                        break;
                    case 0:
                        loggedIn = false;
                        break;
                    default:
                        System.out.println("Unknown option.");
                }
            } catch (CredilyException e) {
                System.out.println("ERROR: " + e.getMessage());
            } catch (SQLException e) {
                System.out.println("DATABASE ERROR: " + e.getMessage());
            }
        }
        dao = null;
        username = null;
        System.out.println("Logged out.");
    }

    /** Option 1: reads the details, saves them and raises an alert for a big expense. */
    private void add() throws CredilyException, SQLException {
        Transaction t = new Transaction.Builder()                // BUILDER in use
                .title(readRequired("Title: ", Transaction.MAX_TITLE))
                .amount(readDouble("Amount: "))
                .type(readType())
                .category(readRequired("Category: ", Transaction.MAX_CATEGORY))
                .date(readDate())
                .build();
        dao.add(t);
        System.out.println("Saved.");
        if (t.getType().equals(Transaction.EXPENSE) && t.getAmount() > BIG_EXPENSE) {
            alerts.put("Big expense: " + t.getAmount() + " on " + t.getTitle());      // PRODUCER
        }
    }

    /** Option 2: sorts the transactions and shows 5 per page. */
    private void list() throws SQLException {
        List<Transaction> all = dao.findAll();
        String choice = readText("Sort by (date/amount/title): ").toLowerCase();
        Collections.sort(all, sorters.getOrDefault(choice, sorters.get("date")));
        int page = 1;
        while (true) {
            List<Transaction> rows = reports.page(all, page, 5);
            if (rows.isEmpty()) {
                System.out.println("(nothing to show)");
                return;
            }
            print(rows);
            String cmd = readText("[n]ext / [p]rev / [q]uit: ");
            if (cmd.equalsIgnoreCase("n")) {
                page++;
            } else if (cmd.equalsIgnoreCase("p") && page > 1) {
                page--;
            } else if (cmd.equalsIgnoreCase("q")) {
                return;
            }
        }
    }

    /** Option 3: changes the title and/or amount of one transaction. */
    private void edit() throws CredilyException, SQLException {
        Transaction old = dao.findById(readInt("Id to edit: "));
        if (old == null) {
            System.out.println("No such id.");
            return;
        }
        String title = readText("New title (Enter = keep '" + old.getTitle() + "'): ");
        String amount = readText("New amount (Enter = keep " + old.getAmount() + "): ");
        double newAmount = old.getAmount();
        if (!amount.isEmpty()) {
            try {
                newAmount = parseAmount(amount);
            } catch (NumberFormatException e) {
                throw new CredilyException("'" + amount + "' is not a valid number");
            }
        }
        Transaction updated = new Transaction.Builder()          // build() applies the same rules as Add
                .title(title.isEmpty() ? old.getTitle() : title)
                .amount(newAmount)
                .type(old.getType())
                .category(old.getCategory())
                .date(old.getDate())
                .build();
        boolean ok = dao.update(old.getId(), updated.getTitle(), updated.getAmount());
        System.out.println(ok ? "Updated." : "Update failed.");
    }

    /** Option 5: finds transactions whose title or category contains the keyword. */
    private void search() throws SQLException {
        String key = readText("Keyword: ").toLowerCase();
        List<Transaction> found = new ArrayList<>();
        for (Transaction t : dao.findAll()) {
            if (t.getTitle().toLowerCase().contains(key) || t.getCategory().toLowerCase().contains(key)) {
                found.add(t);
            }
        }
        System.out.println(found.isEmpty() ? "Nothing found." : "");
        print(found);
    }

    /** Prints one transaction per line. */
    private void print(List<Transaction> list) {
        for (Transaction t : list) {
            System.out.println(t);
        }
    }

    /** Option 6: totals, balance, categories and the top 3 expenses. */
    private void showReports() throws SQLException {
        List<Transaction> all = dao.findAll();
        double income = reports.total(all, Transaction.INCOME);
        double expense = reports.total(all, Transaction.EXPENSE);
        System.out.printf("Income %,.2f | Expense %,.2f | Balance %,.2f%n", income, expense, income - expense);
        if (expense > income) {
            System.out.printf("Warning: you are overspending by %,.2f%n", expense - income);
        }
        System.out.println("Categories: " + reports.categories(all));
        System.out.println("Expense by category:");
        for (Map.Entry<String, Double> entry : reports.expenseByCategory(all).entrySet()) {
            System.out.printf("  %-12s %10.2f%n", entry.getKey(), entry.getValue());
        }
        System.out.println("Top 3 expenses:");
        print(reports.topExpenses(all, 3));
    }

    
    /** Option 7: runs the export on a separate thread and waits for it. */
    private void exportAndBackup() throws SQLException, InterruptedException {
        ExportTask task = new ExportTask(dao.findAll(), username);
        Thread worker = new Thread(task);
        worker.start();
        worker.join();                      // wait until the export thread has finished
        System.out.println("Export + backup: " + task.getResult());
    }


    /** Shows a prompt and returns what the user typed. */
    private String readText(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    /** Asks again until the user types a whole number. */
    private int readInt(String prompt) {
        while (true) {
            try {
                return Integer.parseInt(readText(prompt));          
            } catch (NumberFormatException e) {
                System.out.println("  Please type a whole number.");
            }
        }
    }

  
    /** Asks again until the text has 1 to max characters. */
    private String readRequired(String prompt, int max) {
        while (true) {
            String s = readText(prompt);
            if (!s.isEmpty() && s.length() <= max) {
                return s;
            }
            System.out.println("  Please type 1 to " + max + " characters.");
        }
    }

    /** Asks again until the amount is a number greater than 0. */
    private double readDouble(String prompt) {
        while (true) {
            try {
                double value = parseAmount(readText(prompt));
                if (value > 0 && !Double.isInfinite(value)) {
                    return value;
                }
                System.out.println("  Amount must be greater than 0.");
            } catch (NumberFormatException e) {
                System.out.println("  Please type a number like 249.50");
            }
        }
    }

    
    /** Converts text to a number; letters (as in NaN or 100d) are not allowed. */
    private double parseAmount(String s) {
        for (char c : s.toCharArray()) {
            if (!Character.isDigit(c) && c != '.' && c != '-') {
                throw new NumberFormatException(s);
            }
        }
        return Double.parseDouble(s);
    }

    /** Asks again until the user types income or expense. */
    private String readType() {
        while (true) {
            String s = readText("Type (income/expense): ").toLowerCase();
            if (s.equals("income") || s.equals("i")) {
                return Transaction.INCOME;
            } else if (s.equals("expense") || s.equals("e")) {
                return Transaction.EXPENSE;
            }
            System.out.println("  Type income or expense.");
        }
    }

   
    /** Asks again until the date is real. */
    private String readDate() {
        while (true) {
            String s = readText("Date yyyy-mm-dd: ");
            if (Transaction.isValidDate(s) && s.charAt(0) != '0') {
                return s;
            }
            System.out.println("  Type a real date like 2026-11-23");
        }
    }
}
