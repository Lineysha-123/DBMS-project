package mini_project;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;

/** A single "big number + label" tile used on the Dashboard tab. */
public class StatCardPanel extends JPanel {

    private final JLabel valueLabel = new JLabel("--", SwingConstants.CENTER);

    public StatCardPanel(String title, Color accent) {
        super(new BorderLayout(4, 4));
        setBackground(UIConstants.COLOR_CARD_BG);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIConstants.COLOR_BORDER),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));

        valueLabel.setFont(UIConstants.FONT_HEADING.deriveFont(26f));
        valueLabel.setForeground(accent);

        JLabel titleLabel = new JLabel(title, SwingConstants.CENTER);
        titleLabel.setFont(UIConstants.FONT_LABEL);
        titleLabel.setForeground(Color.DARK_GRAY);

        add(valueLabel, BorderLayout.CENTER);
        add(titleLabel, BorderLayout.SOUTH);
    }

    public void setValue(String value) {
        valueLabel.setText(value);
    }
}
