package credily;

import java.util.ArrayList;

/** PRODUCER-CONSUMER: the menu puts alerts in, a background thread takes them out. */
public class AlertQueue {
    private final ArrayList<String> buffer = new ArrayList<>();

    /** Producer side: adds an alert and wakes the waiting thread. */
    public synchronized void put(String alert) {
        buffer.add(alert);
        notifyAll();                       // wake the consumer: "something is available"
    }

    /** Consumer side: waits until an alert is available, then removes it. */
    public synchronized String take() throws InterruptedException {
        while (buffer.isEmpty()) {         // guarded block
            wait();
        }
        return buffer.remove(0);           // oldest alert first
    }

    /** The consumer: its run() method is executed by a separate Thread. */
    public static class Printer implements Runnable {
        private final AlertQueue queue;

        public Printer(AlertQueue queue) {
            this.queue = queue;
        }

        @Override
        public void run() {
            try {
                while (true) {
                    System.out.println("\n   >>> [ALERT] " + queue.take());
                }
            } catch (InterruptedException e) {
                // interrupt() on exit wakes us from wait() and the thread ends
            }
        }
    }
}
