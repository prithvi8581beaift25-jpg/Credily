package credily;

import jakarta.jms.JMSException;
import java.sql.SQLException;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** CREDILY (window version) - the starting point. */
public class GuiMain implements Runnable {

    public static void main(String[] args) {
        // all Swing windows are created on the Event Dispatch Thread
        SwingUtilities.invokeLater(new GuiMain());
    }

    @Override
    public void run() {
        try {
            AccountService accounts = new AccountService();
            OtpService otp = new OtpService(accounts.dao());
            AlertQueue alerts = new AlertQueue();
            Thread consumer = new Thread(new AlertPopup(alerts));
            consumer.setDaemon(true);
            consumer.start();
            new LoginFrame(accounts, otp, alerts).setVisible(true);
        } catch (CredilyException | SQLException | JMSException e) {
            JOptionPane.showMessageDialog(null, "Could not start Credily: " + e.getMessage()
                    + "\nCheck db.properties, that MySQL is running, and that both jars are in lib/.");
            System.exit(1);
        }
    }
}
