package credily;

import jakarta.jms.JMSException;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/** First window: log in (with the 2FA code) or create an account. */
public class LoginFrame extends JFrame {
    private final AccountService accounts;
    private final OtpService otp;
    private final AlertQueue alerts;
    private final JTextField userField = new JTextField(15);
    private final JPasswordField passwordField = new JPasswordField(15);

    public LoginFrame(AccountService accounts, OtpService otp, AlertQueue alerts) {
        super("Credily - Login");
        this.accounts = accounts;
        this.otp = otp;
        this.alerts = alerts;

        JPanel fields = new JPanel(new GridLayout(2, 2, 8, 8));
        fields.add(new JLabel("Email"));
        fields.add(userField);
        fields.add(new JLabel("Password"));
        fields.add(passwordField);

        JButton login = new JButton("Login");
        JButton create = new JButton("Create account");
        login.addActionListener(new LoginClick());
        create.addActionListener(new CreateClick());
        JPanel buttons = new JPanel();
        buttons.add(login);
        buttons.add(create);

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(20, 20, 10, 20));
        content.add(fields, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        add(content);

        getRootPane().setDefaultButton(login);         // Enter key = Login
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        pack();
        setLocationRelativeTo(null);                   // centre of the screen
    }

    /** Step 1: password. Step 2: the one-time code sent through JMS. */
    private void login() {
        try {
            AccountDao.Account account = accounts.check(userField.getText().trim(),
                    new String(passwordField.getPassword()).trim());
            if (account == null) {
                error("Wrong email or password.");
                return;
            }
            otp.sendCode(account.username);
            for (int attempt = 1; attempt <= 3; attempt++) {
                String typed = JOptionPane.showInputDialog(this,
                        otp.getNotice() + "\nEnter the 6-digit code:");
                if (typed == null) {
                    return;                             // Cancel was pressed
                }
                if (otp.verify(typed.trim())) {
                    new MainFrame(accounts, otp, alerts, accounts.open(account), account.username).setVisible(true);
                    dispose();
                    return;
                }
                if (otp.isExpired()) {
                    break;
                }
                error("Wrong code. Attempts left: " + (3 - attempt));
            }
            error("Login failed.");
        } catch (CredilyException | SQLException | JMSException e) {
            error(e.getMessage());
        } catch (InterruptedException e) {
            error("Login was interrupted.");
        }
    }

    private void createAccount() {
        JTextField name = new JTextField();
        JPasswordField password = new JPasswordField();
        JPasswordField again = new JPasswordField();
        JPanel form = new JPanel(new GridLayout(3, 2, 8, 8));
        form.add(new JLabel("Email address"));
        form.add(name);
        form.add(new JLabel("Password (6-50 characters)"));
        form.add(password);
        form.add(new JLabel("Password again"));
        form.add(again);

        int answer = JOptionPane.showConfirmDialog(this, form, "Create account", JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            accounts.create(name.getText().trim(), new String(password.getPassword()).trim(),
                    new String(again.getPassword()).trim());
            JOptionPane.showMessageDialog(this, "Account created. You can log in now.");
        } catch (CredilyException | SQLException e) {
            error(e.getMessage());
        }
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    private class LoginClick implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            login();
        }
    }

    private class CreateClick implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            createAccount();
        }
    }
}
