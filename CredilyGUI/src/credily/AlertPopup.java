package credily;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Consumer thread of the AlertQueue: shows each alert as a pop-up. */
public class AlertPopup implements Runnable {
    private final AlertQueue queue;

    public AlertPopup(AlertQueue queue) {
        this.queue = queue;
    }

    @Override
    public void run() {
        try {
            while (true) {
                // only the Event Dispatch Thread may touch windows, so hand the pop-up over to it
                SwingUtilities.invokeLater(new Popup(queue.take()));
            }
        } catch (InterruptedException e) {
            // the program is closing
        }
    }

    private static class Popup implements Runnable {
        private final String text;

        Popup(String text) {
            this.text = text;
        }

        @Override
        public void run() {
            JOptionPane.showMessageDialog(null, text, "Alert", JOptionPane.WARNING_MESSAGE);
        }
    }
}
