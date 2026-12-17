package credily;

import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;


/** File work: writing the CSV file and copying it as a backup. */
public class FileService {

    /** Collection (List<Transaction>) -> CSV text file. */
    public void exportCsv(List<Transaction> list, String path) throws IOException {
        try (BufferedWriter out = new BufferedWriter(new FileWriter(path))) {
            out.write("id,date,type,category,amount,title");
            out.newLine();
            for (Transaction t : list) {
                out.write(t.getId() + "," + t.getDate() + "," + t.getType() + "," + t.getCategory().replace(',', ';')
                        + "," + t.getAmount() + "," + t.getTitle().replace(',', ';'));
                out.newLine();
            }
        }
    }

    /** Copies a file byte by byte through a buffer; read() returns -1 at end of file. */
    public long copy(String from, String to) throws IOException {
        long total = 0;
        try (FileInputStream in = new FileInputStream(from); FileOutputStream out = new FileOutputStream(to)) {
            byte[] buffer = new byte[1024];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
                total += n;
            }
        }
        return total;
    }
}
