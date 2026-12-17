package credily;

import jakarta.jms.Connection;
import jakarta.jms.JMSException;
import jakarta.jms.Message;
import jakarta.jms.MessageListener;
import jakarta.jms.MessageProducer;
import jakarta.jms.Queue;
import jakarta.jms.Session;
import jakarta.jms.TextMessage;
import java.io.IOException;
import java.security.SecureRandom;
import java.sql.SQLException;
import org.apache.activemq.ActiveMQConnectionFactory;

/**
 * Two-factor authentication using JMS (Java Message Service).
 * 1. A random code is saved in the database.
 * 2. The producer puts it on a JMS queue.
 * 3. The listener receives it on another thread and emails it.
 * The ActiveMQ broker runs inside this program, in memory.
 */
public class OtpService implements MessageListener {
    private static final long VALID_MILLIS = 2 * 60 * 1000;     // a code works for 2 minutes

    private final AccountDao accounts;
    private final Mailer mailer;
    private final Connection connection;
    private final Session sendSession;
    private final MessageProducer producer;
    private final SecureRandom random = new SecureRandom();

    private String email;
    private long expiresAt;
    private boolean finished;        // the listener has handled the message
    private String failure;          // why sending failed, or null
    private String notice;           // what the user should be told

    public OtpService(AccountDao accounts) throws JMSException, CredilyException {
        this.accounts = accounts;
        this.mailer = new Mailer();
        // ActiveMQ's logger needs extra libraries that we do not use, so logging is switched off
        System.setProperty("slf4j.provider", "org.slf4j.helpers.NOP_FallbackServiceProvider");
        System.setProperty("slf4j.internal.verbosity", "ERROR");
        ActiveMQConnectionFactory factory =
                new ActiveMQConnectionFactory("vm://credily?broker.persistent=false&broker.useJmx=false");
        connection = factory.createConnection();
        sendSession = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        Queue queue = sendSession.createQueue("credily.otp");
        producer = sendSession.createProducer(queue);
        producer.setTimeToLive(VALID_MILLIS);

        Session receiveSession = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
        receiveSession.createConsumer(queue).setMessageListener(this);
        connection.start();
    }

    /** PRODUCER: saves a new 6-digit code, sends it to the queue and waits for the listener. */
    public void sendCode(String address) throws JMSException, InterruptedException, SQLException {
        String code = String.valueOf(100000 + random.nextInt(900000));
        long until = System.currentTimeMillis() + VALID_MILLIS;
        accounts.saveCode(address, code, until);
        synchronized (this) {
            email = address;
            expiresAt = until;
            finished = false;
            failure = null;
        }
        TextMessage message = sendSession.createTextMessage(code);
        message.setStringProperty("email", address);
        producer.send(message);
        synchronized (this) {
            long giveUpAt = System.currentTimeMillis() + 30_000;
            while (!finished && System.currentTimeMillis() < giveUpAt) {      // guarded block
                wait(500);
            }
            if (!finished) {
                throw new JMSException("Sending the code took too long");
            }
            if (failure != null) {
                throw new JMSException("Could not email the code: " + failure);
            }
        }
    }

    /** CONSUMER: JMS calls this on its own thread; it emails the code. */
    @Override
    public void onMessage(Message message) {
        String text = null;
        String problem = null;
        try {
            String code = ((TextMessage) message).getText();
            String address = message.getStringProperty("email");
            if (mailer.isConfigured()) {
                mailer.send(address, "Your Credily login code",
                        "Your login code is " + code + ". It is valid for 2 minutes.");
                text = "A code was emailed to " + address;
            } else {
                text = "Email is not set up (mail.properties), so here is your code: " + code;
            }
        } catch (JMSException | IOException | RuntimeException e) {
            problem = e.getMessage();
        }
        synchronized (this) {
            notice = text;
            failure = problem;
            finished = true;
            notifyAll();
        }
    }

    /** What to show the user after sendCode(). */
    public synchronized String getNotice() {
        return notice;
    }

    public synchronized boolean isExpired() {
        return System.currentTimeMillis() > expiresAt;
    }

    /** True if the typed code matches the one in the database. A code can be used only once. */
    public synchronized boolean verify(String typed) throws SQLException {
        return accounts.useCode(email, typed);
    }

    public void close() {
        try {
            connection.close();
        } catch (JMSException e) {
            System.out.println("Could not close JMS: " + e.getMessage());
        }
    }
}
