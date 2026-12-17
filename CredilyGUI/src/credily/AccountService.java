package credily;

import java.sql.SQLException;

/** Account rules (the same as the console version), kept apart from the windows. */
public class AccountService {
    private final AccountDao accounts;

    public AccountService() throws CredilyException, SQLException {
        accounts = new AccountDao(Database.getInstance(0));
        accounts.createTable();
    }

    /** Checks the input, takes a free slot (1 to 4) and saves the new account. */
    public void create(String name, String password, String again) throws CredilyException, SQLException {
        int slot = accounts.freeSlot();
        if (slot == 0) {
            throw new CredilyException("All " + Database.MAX_ACCOUNTS + " accounts are already taken");
        }
        if (!Mailer.isValidEmail(name)) {
            throw new CredilyException("Type a valid email address like name@example.com");
        }
        if (accounts.find(name) != null) {
            throw new CredilyException("That email already has an account");
        }
        if (password.length() < 6 || password.length() > 50) {
            throw new CredilyException("Password must be 6 to 50 characters");
        }
        if (!password.equals(again)) {
            throw new CredilyException("The passwords do not match");
        }
        Database.getInstance(slot).createTable();
        String salt = PasswordUtil.newSalt();
        accounts.add(new AccountDao.Account(slot, name, salt, PasswordUtil.hash(password, salt)));
    }

    /** Returns the account if the email and password are right, otherwise null. */
    public AccountDao.Account check(String name, String password) throws CredilyException, SQLException {
        AccountDao.Account account = accounts.find(name);
        if (account == null || !PasswordUtil.hash(password, account.salt).equals(account.passwordHash)) {
            return null;
        }
        return account;
    }

    /** Used by the 2FA code storage. */
    public AccountDao dao() {
        return accounts;
    }

    /** The DAO that works on this account's own database. */
    public TransactionDao open(AccountDao.Account account) throws CredilyException, SQLException {
        Database db = Database.getInstance(account.slot);
        db.createTable();
        return new TransactionDao(db);
    }


}
