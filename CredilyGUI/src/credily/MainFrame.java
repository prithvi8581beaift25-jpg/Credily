package credily;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;

/** The window of a logged-in account: a table of transactions with buttons. */
public class MainFrame extends JFrame {
    private static final double BIG_EXPENSE = 5000;

    private final AccountService accounts;
    private final OtpService otp;
    private final AlertQueue alerts;
    private final TransactionDao dao;
    private final String username;
    private final Reports reports = new Reports();

    private final JTextField searchField = new JTextField(15);
    private final JComboBox<String> sortBox = new JComboBox<>(new String[] {"date", "amount", "title"});
    private final JLabel summary = new JLabel();
    private final TableData model = new TableData();
    private final JTable table = new JTable(model);

    public MainFrame(AccountService accounts, OtpService otp, AlertQueue alerts, TransactionDao dao, String username) {
        super("Credily - " + username);
        this.accounts = accounts;
        this.otp = otp;
        this.alerts = alerts;
        this.dao = dao;
        this.username = username;

        JPanel top = new JPanel();
        top.add(new JLabel("Search"));
        top.add(searchField);
        top.add(button("Find", "find"));
        top.add(new JLabel("Sort by"));
        top.add(sortBox);
        sortBox.setActionCommand("find");
        sortBox.addActionListener(new Clicks());
        searchField.setActionCommand("find");
        searchField.addActionListener(new Clicks());

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel buttons = new JPanel();
        buttons.add(button("Add", "add"));
        buttons.add(button("Edit", "edit"));
        buttons.add(button("Delete", "delete"));
        buttons.add(button("Reports", "reports"));
        buttons.add(button("Export + backup", "export"));
        buttons.add(button("Logout", "logout"));

        summary.setBorder(BorderFactory.createEmptyBorder(6, 10, 0, 10));
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(summary, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(780, 460);
        setLocationRelativeTo(null);
        try {
            refresh();
        } catch (SQLException e) {
            error(e.getMessage());
        }
    }

    private JButton button(String text, String command) {
        JButton button = new JButton(text);
        button.setActionCommand(command);
        button.addActionListener(new Clicks());
        return button;
    }

    /** Reloads the table (applying search and sort) and the totals line. */
    private void refresh() throws SQLException {
        List<Transaction> all = dao.findAll();
        String key = searchField.getText().trim().toLowerCase();
        List<Transaction> shown = new ArrayList<>();
        for (Transaction t : all) {
            if (t.getTitle().toLowerCase().contains(key) || t.getCategory().toLowerCase().contains(key)) {
                shown.add(t);
            }
        }
        String sort = (String) sortBox.getSelectedItem();
        if (sort.equals("amount")) {
            Collections.sort(shown, new Sorters.ByAmount());
        } else if (sort.equals("title")) {
            Collections.sort(shown, new Sorters.ByTitle());
        } else {
            Collections.sort(shown, new Sorters.ByDate());
        }

        model.setRowCount(0);
        for (Transaction t : shown) {
            model.addRow(new Object[] {t.getId(), t.getDate(), t.getType(), t.getCategory(),
                    String.format("%.2f", t.getAmount()), t.getTitle()});
        }

        double income = reports.total(all, Transaction.INCOME);
        double expense = reports.total(all, Transaction.EXPENSE);
        String text = String.format("Income %,.2f  |  Expense %,.2f  |  Balance %,.2f", income, expense, income - expense);
        if (expense > income) {
            text += String.format("   Warning: overspending by %,.2f", expense - income);
        }
        summary.setText(text);
    }

    /** Shows the form again after a mistake, so nothing has to be retyped. */
    private void addTransaction() throws SQLException {
        JTextField title = new JTextField();
        JTextField amount = new JTextField();
        JComboBox<String> type = new JComboBox<>(new String[] {Transaction.EXPENSE, Transaction.INCOME});
        JTextField category = new JTextField();
        JTextField date = new JTextField();
        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        form.add(new JLabel("Title"));
        form.add(title);
        form.add(new JLabel("Amount"));
        form.add(amount);
        form.add(new JLabel("Type"));
        form.add(type);
        form.add(new JLabel("Category"));
        form.add(category);
        form.add(new JLabel("Date (yyyy-mm-dd)"));
        form.add(date);

        while (JOptionPane.showConfirmDialog(this, form, "Add transaction",
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                String day = date.getText().trim();
                if (day.startsWith("0")) {
                    throw new CredilyException("The year must be 1000 or later");
                }
                Transaction t = new Transaction.Builder()          // BUILDER in use
                        .title(title.getText().trim())
                        .amount(parseAmount(amount.getText().trim()))
                        .type((String) type.getSelectedItem())
                        .category(category.getText().trim())
                        .date(day)
                        .build();
                dao.add(t);
                refresh();
                if (t.getType().equals(Transaction.EXPENSE) && t.getAmount() > BIG_EXPENSE) {
                    alerts.put("Big expense: " + t.getAmount() + " on " + t.getTitle());      // PRODUCER
                }
                return;
            } catch (CredilyException e) {
                error(e.getMessage());
            }
        }
    }

    private void editTransaction() throws SQLException {
        int id = selectedId();
        if (id < 0) {
            return;
        }
        Transaction old = dao.findById(id);
        if (old == null) {
            error("No such id.");
            return;
        }
        JTextField title = new JTextField(old.getTitle());
        JTextField amount = new JTextField(String.format("%.2f", old.getAmount()));
        JPanel form = new JPanel(new GridLayout(2, 2, 8, 8));
        form.add(new JLabel("Title"));
        form.add(title);
        form.add(new JLabel("Amount"));
        form.add(amount);

        while (JOptionPane.showConfirmDialog(this, form, "Edit transaction",
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                Transaction updated = new Transaction.Builder()
                        .title(title.getText().trim())
                        .amount(parseAmount(amount.getText().trim()))
                        .type(old.getType())
                        .category(old.getCategory())
                        .date(old.getDate())
                        .build();
                dao.update(id, updated.getTitle(), updated.getAmount());
                refresh();
                return;
            } catch (CredilyException e) {
                error(e.getMessage());
            }
        }
    }

    private void deleteTransaction() throws SQLException {
        int id = selectedId();
        if (id >= 0 && JOptionPane.showConfirmDialog(this, "Delete transaction " + id + "?", "Delete",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            dao.delete(id);
            refresh();
        }
    }

    private void showReports() throws SQLException {
        List<Transaction> all = dao.findAll();
        StringBuilder text = new StringBuilder();
        text.append("Categories: ").append(reports.categories(all)).append("\n\nExpense by category:\n");
        for (Map.Entry<String, Double> entry : reports.expenseByCategory(all).entrySet()) {
            text.append(String.format("  %-12s %10.2f%n", entry.getKey(), entry.getValue()));
        }
        text.append("\nTop 3 expenses:\n");
        for (Transaction t : reports.topExpenses(all, 3)) {
            text.append(t).append("\n");
        }
        JTextArea area = new JTextArea(text.toString(), 15, 60);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(area), "Reports", JOptionPane.PLAIN_MESSAGE);
    }

    private void export() throws SQLException {
        ExportTask task = new ExportTask(dao.findAll(), username);
        Thread worker = new Thread(task);
        worker.start();
        try {
            worker.join();
        } catch (InterruptedException e) {
            error("Export was interrupted.");
            return;
        }
        JOptionPane.showMessageDialog(this, "Export + backup: " + task.getResult());
    }

    private void logout() {
        new LoginFrame(accounts, otp, alerts).setVisible(true);
        dispose();
    }

    /** The id in the selected row, or -1 (with a message) when no row is selected. */
    private int selectedId() {
        int row = table.getSelectedRow();
        if (row < 0) {
            error("Select a row in the table first.");
            return -1;
        }
        return (Integer) model.getValueAt(row, 0);
    }

    /** Only digits, '.' and '-' are allowed, so NaN or 100d are rejected. */
    private double parseAmount(String s) throws CredilyException {
        for (char c : s.toCharArray()) {
            if (!Character.isDigit(c) && c != '.' && c != '-') {
                throw new CredilyException("'" + s + "' is not a valid number");
            }
        }
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            throw new CredilyException("'" + s + "' is not a valid number");
        }
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    /** A table the user cannot type into directly. */
    private static class TableData extends DefaultTableModel {
        TableData() {
            super(new String[] {"Id", "Date", "Type", "Category", "Amount", "Title"}, 0);
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    }

    /** One listener for all controls; the action command says which one was used. */
    private class Clicks implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent event) {
            try {
                switch (event.getActionCommand()) {
                    case "find":
                        refresh();
                        break;
                    case "add":
                        addTransaction();
                        break;
                    case "edit":
                        editTransaction();
                        break;
                    case "delete":
                        deleteTransaction();
                        break;
                    case "reports":
                        showReports();
                        break;
                    case "export":
                        export();
                        break;
                    case "logout":
                        logout();
                        break;
                    default:
                        break;
                }
            } catch (SQLException e) {
                error("Database error: " + e.getMessage());
            }
        }
    }
}
