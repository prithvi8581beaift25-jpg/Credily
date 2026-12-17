package credily;

import java.util.Comparator;

/** One Comparator class for each way of sorting transactions. */
public class Sorters {

    /** Newest date first. */
    public static class ByDate implements Comparator<Transaction> {
        @Override
        public int compare(Transaction a, Transaction b) {
            return b.getDate().compareTo(a.getDate());
        }
    }

    /** Biggest amount first. */
    public static class ByAmount implements Comparator<Transaction> {
        @Override
        public int compare(Transaction a, Transaction b) {
            return Double.compare(b.getAmount(), a.getAmount());
        }
    }

    /** Title in alphabetical order. */
    public static class ByTitle implements Comparator<Transaction> {
        @Override
        public int compare(Transaction a, Transaction b) {
            return a.getTitle().compareTo(b.getTitle());
        }
    }
}
