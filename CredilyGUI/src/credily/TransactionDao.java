package credily;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * DESIGN PATTERN: DAO (Data Access Object) - ALL SQL lives here; the rest of the app never sees SQL.
 *

 */
public class TransactionDao {
    private final Database db;

    public TransactionDao(Database db) {
        this.db = db;
    }

    public void add(Transaction t) throws SQLException {
        String sql = "INSERT INTO transactions (title, amount, type, category, tx_date) VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, t.getTitle());
            ps.setDouble(2, t.getAmount());
            ps.setString(3, t.getType());
            ps.setString(4, t.getCategory());
            ps.setString(5, t.getDate());
            ps.executeUpdate();
        }
    }

    public List<Transaction> findAll() throws SQLException {
        List<Transaction> list = new ArrayList<>();
        try (PreparedStatement ps = db.getConnection().prepareStatement("SELECT * FROM transactions ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        }
        return list;
    }

    public Transaction findById(int id) throws SQLException {
        try (PreparedStatement ps = db.getConnection().prepareStatement("SELECT * FROM transactions WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public boolean update(int id, String title, double amount) throws SQLException {
        try (PreparedStatement ps = db.getConnection().prepareStatement("UPDATE transactions SET title=?, amount=? WHERE id=?")) {
            ps.setString(1, title);
            ps.setDouble(2, amount);
            ps.setInt(3, id);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(int id) throws SQLException {
        try (PreparedStatement ps = db.getConnection().prepareStatement("DELETE FROM transactions WHERE id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    /** ResultSet row -> Transaction object (typed getters + Builder). */
    private Transaction mapRow(ResultSet rs) throws SQLException {
        try {
            String category = rs.getString("category");
            if (category.trim().isEmpty()) {
                category = "General";          // older rows may have been saved with a blank category
            }
            return new Transaction.Builder()
                    .id(rs.getInt("id"))
                    .title(rs.getString("title"))
                    .amount(rs.getDouble("amount"))
                    .type(rs.getString("type"))
                    .category(category)
                    .date(rs.getString("tx_date"))
                    .build();
        } catch (CredilyException e) {                       // build() rejected the row
            throw new SQLException("Bad row in database: " + e.getMessage());
        }
    }
}
