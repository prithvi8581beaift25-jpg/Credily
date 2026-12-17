package credily;

/** Custom CHECKED exception (extends Exception): callers must catch or declare it (throw/throws). */
public class CredilyException extends Exception {
    public CredilyException(String message) {
        super(message);
    }
}
