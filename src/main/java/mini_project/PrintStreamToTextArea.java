package mini_project;

import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.io.OutputStream;
import java.io.PrintStream;

/**
 * The BillingDAO methods print straight to System.out (that's how the
 * console app consumes them). Rather than duplicate every method with a
 * GUI-specific return value, the GUI just redirects System.out into a
 * JTextArea so the same DAO code drives both front ends.
 */
public final class PrintStreamToTextArea {

    private PrintStreamToTextArea() {}

    public static void redirectSystemOutTemporarily(JTextArea textArea) {
        OutputStream out = new OutputStream() {
            @Override
            public void write(int b) {
                SwingUtilities.invokeLater(() -> textArea.append(String.valueOf((char) b)));
            }
        };
        System.setOut(new PrintStream(out, true));
        System.setErr(new PrintStream(out, true));
    }
}
