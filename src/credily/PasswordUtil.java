package credily;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Passwords are never stored as plain text: only a random salt and a one-way hash are saved. */
public class PasswordUtil {

    /** A new random salt, so that equal passwords still get different hashes. */
    public static String newSalt() {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return HexFormat.of().formatHex(salt);
    }

    /** PBKDF2 hash of password + salt, written as 64 hex characters. */
    public static String hash(String password, String salt) throws CredilyException {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), HexFormat.of().parseHex(salt), 100_000, 256);
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return HexFormat.of().formatHex(factory.generateSecret(spec).getEncoded());
        } catch (GeneralSecurityException e) {
            throw new CredilyException("Cannot hash the password: " + e.getMessage());
        }
    }
}
