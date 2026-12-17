package credily;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** The export + backup job. It implements Runnable so that a Thread can run it. */
public class ExportTask implements Runnable {
    private final List<Transaction> snapshot;
    private final FileService files = new FileService();
    private final String username;           // each account gets its own files
    private String result = "running";

    public ExportTask(List<Transaction> snapshot, String username) {
        this.snapshot = snapshot;
        this.username = username;
    }

    @Override
    public void run() {
        try {
            new File("data").mkdirs();
            new File("backup").mkdirs();
            String csv = "data/" + username + "_export.csv";
            files.exportCsv(snapshot, csv);                                              // character stream
            long bytes = files.copy(csv, "backup/" + username + "_export_backup.csv");   // byte stream
            result = "OK - " + snapshot.size() + " rows, " + bytes + " bytes, saved as " + csv;
        } catch (IOException e) {
            result = "FAILED - " + e.getMessage();
        }
    }

    /** Read this only after join(), when the thread has finished. */
    public String getResult() {
        return result;
    }
}
