package credily;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** DAO for the accounts table in the main database. */
public class AccountDao {
    private final Database db;

    /** One row of the accounts table. The slot number decides which database the account uses. */
    public static class Account {
        public final int slot;
        public final String username;
        public final String salt;
        public final String passwordHash;

        public Account(int slot, String username, String salt, String passwordHash) {
            this.slot = slot;
            this.username = username;
            this.salt = salt;
            this.passwordHash = passwordHash;
        }
    }

    public AccountDao(Database db) {
        this.db = db;
    }

    /** Creates the accounts table if it does not exist yet. */
    public void createTable() throws SQLException {
        try (Statement st = db.getConnection().createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS accounts (slot INT PRIMARY KEY,"
                    + "username VARCHAR(100) NOT NULL UNIQUE, salt VARCHAR(32) NOT NULL, password_hash VARCHAR(64) NOT NULL)");
            // the username column holds the email address; widen it in tables made earlier
            st.executeUpdate("ALTER TABLE accounts MODIFY username VARCHAR(100) NOT NULL");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS otp_codes (username VARCHAR(100) PRIMARY KEY,"
                    + "code VARCHAR(6) NOT NULL, expires_at BIGINT NOT NULL)");
        }
    }

    /** Returns the account with this username, or null if there is none. */
    public Account find(String username) throws SQLException {
        try (PreparedStatement ps = db.getConnection().prepareStatement("SELECT * FROM accounts WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Account(rs.getInt("slot"), rs.getString("username"),
                        rs.getString("salt"), rs.getString("password_hash"));
            }
        }
    }

    /** First unused slot from 1 to 4, or 0 when all of them are taken. */
    public int freeSlot() throws SQLException {
        for (int slot = 1; slot <= Database.MAX_ACCOUNTS; slot++) {
            try (PreparedStatement ps = db.getConnection().prepareStatement("SELECT slot FROM accounts WHERE slot = ?")) {
                ps.setInt(1, slot);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return slot;
                    }
                }
            }
        }
        return 0;
    }

    public void add(Account account) throws SQLException {
        String sql = "INSERT INTO accounts (slot, username, salt, password_hash) VALUES (?,?,?,?)";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setInt(1, account.slot);
            ps.setString(2, account.username);
            ps.setString(3, account.salt);
            ps.setString(4, account.passwordHash);
            ps.executeUpdate();
        }
    }

    /** Saves the one-time code; a new code replaces the old one. */
    public void saveCode(String username, String code, long expiresAt) throws SQLException {
        String sql = "REPLACE INTO otp_codes (username, code, expires_at) VALUES (?,?,?)";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, code);
            ps.setLong(3, expiresAt);
            ps.executeUpdate();
        }
    }

    /** Deletes the code if it matches and has not expired. True means the login code was right. */
    public boolean useCode(String username, String typed) throws SQLException {
        String sql = "DELETE FROM otp_codes WHERE username = ? AND code = ? AND expires_at > ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, typed);
            ps.setLong(3, System.currentTimeMillis());
            return ps.executeUpdate() > 0;
        }
    }
}
