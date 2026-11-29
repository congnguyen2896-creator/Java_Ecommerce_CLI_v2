import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.json.JSONException;
import org.json.JSONObject;

/** Shared UTF-8, one-JSON-record-per-line storage used by operation classes. */
final class DataStore {
    static final File USERS = new File("data/users.txt");
    static final File PRODUCTS = new File("data/products.txt");
    static final File ORDERS = new File("data/orders.txt");
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd-MM-uuuu_HH:mm:ss")
            .withResolverStyle(ResolverStyle.STRICT);

    private DataStore() {
    }

    /** Reads a file, annotating invalid records with their line number. */
    static <T> List<T> read(File file, Function<JSONObject, T> decode) {
        List<T> rows = new ArrayList<>();
        if (!file.exists()) {
            return rows;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                if (line.isBlank()) {
                    continue;
                }
                try {
                    rows.add(decode.apply(new JSONObject(line)));
                } catch (JSONException exception) {
                    throw new IllegalStateException("Invalid record in " + file + " at line " + lineNumber, exception);
                }
            }
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot read " + file, exception);
        }
        return rows;
    }

    /** Writes a complete replacement via a same-directory temporary file. */
    static void write(File file, List<?> rows) {
        File parent = file.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new IllegalStateException("Cannot create " + parent);
        }
        File temporary = null;
        try {
            temporary = File.createTempFile("ecommerce-", ".tmp", parent);
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(temporary), "UTF-8"))) {
                for (Object row : rows) {
                    writer.write(row.toString());
                    writer.newLine();
                }
            }
            install(temporary, file);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot save " + file, exception);
        } finally {
            if (temporary != null && temporary.exists() && !temporary.delete()) {
                temporary.deleteOnExit();
            }
        }
    }

    /** Replaces a file, retaining the previous data if a platform requires a two-step move. */
    private static void install(File temporary, File target) throws IOException {
        if (temporary.renameTo(target)) {
            return;
        }
        if (!target.isFile()) {
            throw new IOException("Cannot replace " + target);
        }
        File backup = File.createTempFile("ecommerce-", ".bak", target.getParentFile());
        if (!backup.delete() || !target.renameTo(backup)) {
            throw new IOException("Cannot back up " + target);
        }
        if (!temporary.renameTo(target)) {
            if (!backup.renameTo(target)) {
                throw new IOException("Cannot restore " + target + "; previous data is in " + backup);
            }
            throw new IOException("Cannot replace " + target);
        }
        if (!backup.delete()) {
            backup.deleteOnExit();
        }
    }

    /** Formats the current clock time using the assignment format. */
    static String now() {
        return LocalDateTime.now().format(TIME);
    }
}
