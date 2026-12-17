package credily;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;


/** Calculations on a list of transactions. */
public class Reports {

    /** Adds up the amounts of one type (income or expense). */
    public double total(List<Transaction> list, String type) {
        double sum = 0;
        for (Transaction t : list) {
            if (t.getType().equals(type)) {
                sum += t.getAmount();
            }
        }
        return sum;
    }

    /** The n biggest expenses: collect, sort by amount, keep the first n. */
    public List<Transaction> topExpenses(List<Transaction> list, int n) {
        List<Transaction> expenses = new ArrayList<>();
        for (Transaction t : list) {
            if (t.getType().equals(Transaction.EXPENSE)) {
                expenses.add(t);
            }
        }
        Collections.sort(expenses, new Sorters.ByAmount());
        return expenses.subList(0, Math.min(n, expenses.size()));
    }

    /** Pagination: the rows that belong to one page (empty if the page does not exist). */
    public List<Transaction> page(List<Transaction> list, int pageNo, int pageSize) {
        List<Transaction> rows = new ArrayList<>();
        int start = (pageNo - 1) * pageSize;
        for (int i = start; i < start + pageSize && i < list.size(); i++) {
            rows.add(list.get(i));
        }
        return rows;
    }

    /** TreeSet keeps each category once, in sorted order. */
    public TreeSet<String> categories(List<Transaction> list) {
        TreeSet<String> names = new TreeSet<>();
        for (Transaction t : list) {
            names.add(t.getCategory());
        }
        return names;
    }

    /** Collections: HashMap adds up amounts per category; TreeMap sorts the keys. */
    public Map<String, Double> expenseByCategory(List<Transaction> list) {
        Map<String, Double> totals = new HashMap<>();
        for (Transaction t : list) {
            if (t.getType().equals(Transaction.EXPENSE)) {
                String category = t.getCategory();
                if (totals.containsKey(category)) {
                    totals.put(category, totals.get(category) + t.getAmount());
                } else {
                    totals.put(category, t.getAmount());
                }
            }
        }
        return new TreeMap<>(totals);
    }
}
