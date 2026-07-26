package mini_project;

import javax.swing.table.TableModel;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;

/** Exports any Swing TableModel to a CSV file. No external library needed. */
public final class CsvExportUtil {

    private CsvExportUtil() {}

    public static void export(TableModel model, java.io.File file) throws IOException {
        try (Writer writer = new FileWriter(file)) {
            int columnCount = model.getColumnCount();
            for (int col = 0; col < columnCount; col++) {
                writer.write(escape(model.getColumnName(col)));
                writer.write(col < columnCount - 1 ? "," : "\n");
            }
            for (int row = 0; row < model.getRowCount(); row++) {
                for (int col = 0; col < columnCount; col++) {
                    Object value = model.getValueAt(row, col);
                    writer.write(escape(value == null ? "" : value.toString()));
                    writer.write(col < columnCount - 1 ? "," : "\n");
                }
            }
        }
    }

    private static String escape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
