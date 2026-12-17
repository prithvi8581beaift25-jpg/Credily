package credily;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * DESIGN PATTERN: MULTITON (a Singleton with a fixed number of objects).
 * Object 0 is the main database (list of accounts); objects 1 to 4 are one database per account.
 * Each object has its own Connection.
 */
public class Database {
    public static final int MAX_ACCOUNTS = 4;

    private static final Database[] instances = new Database[MAX_ACCOUNTS + 1];
    private final String url;
    private final String user;
    private final String password;
    private Connection connection;

    /** Reads the connection settings from db.properties and picks the database for this slot. */
    private Database(int slot) throws CredilyException {
        Map<String, String> settings = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new FileReader("db.properties"))) {
            String line;
            while ((line = reader.readLine()) != null) {          // each line looks like name=value
                int equals = line.indexOf('=');                   // split at the FIRST '=' only
                if (equals > 0 && !line.startsWith("#")) {
                    settings.put(line.substring(0, equals).trim(), line.substring(equals + 1).trim());
                }
            }
        } catch (IOException e) {
            throw new CredilyException("Cannot read db.properties: " + e.getMessage());
        }
        String baseUrl = settings.get("db.url");
        user = settings.get("db.user");
        password = settings.getOrDefault("db.password", "");
        if (baseUrl == null || user == null) {
            throw new CredilyException("db.properties must contain db.url and db.user");
        }
        url = slot == 0 ? baseUrl : accountUrl(baseUrl, slot);
    }

    /** .../credily?options becomes .../credily_user1?options for slot 1. */
    private static String accountUrl(String baseUrl, int slot) {
        int question = baseUrl.indexOf('?');
        if (question < 0) {
            return baseUrl + "_user" + slot;
        }
        return baseUrl.substring(0, question) + "_user" + slot + baseUrl.substring(question);
    }

    /** Returns the one Database object for a slot (0 to 4), creating it the first time. */
    public static synchronized Database getInstance(int slot) throws CredilyException {
        if (instances[slot] == null) {
            instances[slot] = new Database(slot);
        }
        return instances[slot];
    }

    /** Opens the JDBC connection when needed and reuses it afterwards. */
    public Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(url, user, password);
        }
        return connection;
    }

    /** Creates the transactions table if it does not exist yet. */
    public void createTable() throws SQLException {
        try (Statement st = getConnection().createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS transactions ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(100) NOT NULL, amount DOUBLE NOT NULL,"
                    + "type VARCHAR(10) NOT NULL, category VARCHAR(50) NOT NULL, tx_date DATE NOT NULL)");
        }
    }

    /** Closes every connection when the program exits. */
    public static void closeAll() {
        for (Database db : instances) {
            if (db != null && db.connection != null) {
                try {
                    db.connection.close();
                } catch (SQLException e) {
                    System.out.println("Could not close connection: " + e.getMessage());
                }
            }
        }
    }
}
