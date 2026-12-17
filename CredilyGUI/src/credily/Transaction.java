package credily;

/**
 * DESIGN PATTERN: BUILDER - the constructor is private, so the only way to create a Transaction is
 * Transaction.Builder. Fields are set by name (chained calls) and build() validates once,
 * so an invalid Transaction can never exist.
 */
public class Transaction {
    public static final String INCOME = "INCOME";      // the only two types allowed
    public static final String EXPENSE = "EXPENSE";

    public static final int MAX_TITLE = 100;      
    public static final int MAX_CATEGORY = 50;

    private final int id;
    private final String title;
    private final double amount;
    private final String type;
    private final String category;
    private final String date;          // "yyyy-mm-dd"

    /** Private, so objects can only be created through the Builder. */
    private Transaction(Builder b) {
        id = b.id;
        title = b.title;
        amount = b.amount;
        type = b.type;
        category = b.category;
        date = b.date;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public double getAmount() { return amount; }
    public String getType() { return type; }
    public String getCategory() { return category; }
    public String getDate() { return date; }

    /** One formatted row, used when a transaction is printed. */
    @Override
    public String toString() {
        return String.format("%-4d %-10s %-8s %-12s %10.2f  %s", id, date, type, category, amount, title);
    }

    /** Collects the values one by one, then build() creates the Transaction. */
    public static class Builder {
        private int id;
        private String title;
        private double amount;
        private String type = EXPENSE;
        private String category = "General";
        private String date;

        public Builder id(int id) { this.id = id; return this; }       // each setter returns "this"
        public Builder title(String title) { this.title = title; return this; }
        public Builder amount(double amount) { this.amount = amount; return this; }
        public Builder type(String type) { this.type = type; return this; }
        public Builder category(String category) { this.category = category; return this; }
        public Builder date(String date) { this.date = date; return this; }

        /** Checks every rule and returns the finished Transaction. */
        public Transaction build() throws CredilyException {
            if (title == null || title.trim().isEmpty() || title.length() > MAX_TITLE) {
                throw new CredilyException("Title must be 1 to " + MAX_TITLE + " characters");
            }
            if (category == null || category.trim().isEmpty() || category.length() > MAX_CATEGORY) {
                throw new CredilyException("Category must be 1 to " + MAX_CATEGORY + " characters");
            }
            if (!INCOME.equals(type) && !EXPENSE.equals(type)) {
                throw new CredilyException("Type must be " + INCOME + " or " + EXPENSE);
            }
            if (!(amount > 0) || Double.isInfinite(amount)) {        // !(amount > 0) also rejects NaN
                throw new CredilyException("Amount must be a number greater than 0");
            }
            if (!isValidDate(date)) {
                throw new CredilyException("Date must be a real date like 2026-11-23");
            }
            return new Transaction(this);
        }
    }

    /** True only for a real calendar date written exactly as yyyy-mm-dd. */
    public static boolean isValidDate(String s) {
        if (s == null || s.length() != 10) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean dashPosition = (i == 4 || i == 7);
            if (dashPosition ? c != '-' : (c < '0' || c > '9')) {
                return false;
            }
        }
        int year = Integer.parseInt(s.substring(0, 4));
        int month = Integer.parseInt(s.substring(5, 7));
        int day = Integer.parseInt(s.substring(8));
        if (month < 1 || month > 12) {
            return false;
        }
        int[] daysInMonth = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
        boolean leapYear = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0;
        int lastDay = (month == 2 && leapYear) ? 29 : daysInMonth[month - 1];
        return day >= 1 && day <= lastDay;
    }
}
