package credily;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

/** Sends one email using SMTP (the mail protocol) over an encrypted connection. */
public class Mailer {
    private final Map<String, String> settings = new HashMap<>();

    /** Reads mail.properties from this folder, or from the parent folder (used by the GUI). */
    public Mailer() throws CredilyException {
        File file = new File("mail.properties");
        if (!file.exists()) {
            file = new File("../mail.properties");
        }
        if (!file.exists()) {
            return;                                     // not set up
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int equals = line.indexOf('=');
                if (equals > 0 && !line.startsWith("#")) {
                    settings.put(line.substring(0, equals).trim(), line.substring(equals + 1).trim());
                }
            }
        } catch (IOException e) {
            throw new CredilyException("Cannot read mail.properties: " + e.getMessage());
        }
    }

    /** True once a sender address and password have been filled in. */
    public boolean isConfigured() {
        return !settings.getOrDefault("mail.user", "").isEmpty()
                && !settings.getOrDefault("mail.password", "").isEmpty();
    }

    /** A simple check that also blocks spaces and line breaks. */
    public static boolean isValidEmail(String email) {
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

    public void send(String to, String subject, String body) throws IOException {
        if (!isValidEmail(to)) {
            throw new IOException("'" + to + "' is not an email address");
        }
        String from = settings.get("mail.user");
        String password = settings.get("mail.password").replace(" ", "");
        String host = settings.getOrDefault("mail.host", "smtp.gmail.com");
        int port = Integer.parseInt(settings.getOrDefault("mail.port", "465"));

        try (SSLSocket socket = (SSLSocket) SSLSocketFactory.getDefault().createSocket(host, port)) {
            SSLParameters parameters = socket.getSSLParameters();
            parameters.setEndpointIdentificationAlgorithm("HTTPS");      // check the server's certificate name
            socket.setSSLParameters(parameters);
            socket.setSoTimeout(10_000);

            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            Writer out = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);

            expect(in, "220");
            command(out, in, "EHLO localhost", "250");
            command(out, in, "AUTH LOGIN", "334");
            command(out, in, encode(from), "334");
            command(out, in, encode(password), "235");
            command(out, in, "MAIL FROM:<" + from + ">", "250");
            command(out, in, "RCPT TO:<" + to + ">", "250");
            command(out, in, "DATA", "354");
            command(out, in, "From: Credily <" + from + ">\r\nTo: <" + to + ">\r\nSubject: " + subject
                    + "\r\n\r\n" + body + "\r\n.", "250");
            command(out, in, "QUIT", "221");
        }
    }

    private void command(Writer out, BufferedReader in, String line, String expected) throws IOException {
        out.write(line + "\r\n");
        out.flush();
        expect(in, expected);
    }

    /** Reads the server's reply (it may be several lines) and checks its 3-digit code. */
    private void expect(BufferedReader in, String expected) throws IOException {
        String line = in.readLine();
        while (line != null && line.length() > 3 && line.charAt(3) == '-') {
            line = in.readLine();
        }
        if (line == null || !line.startsWith(expected)) {
            throw new IOException("Mail server replied: " + line);
        }
    }

    private String encode(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
