package mini_project;

import java.awt.Color;
import java.awt.Font;

/** Shared look-and-feel constants so every tab uses the same fonts, colors and spacing. */
public final class UIConstants {

    private UIConstants() {}

    public static final Font FONT_HEADING = new Font("SansSerif", Font.BOLD, 16);
    public static final Font FONT_LABEL = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_MONO = new Font(Font.MONOSPACED, Font.PLAIN, 12);

    public static final Color COLOR_PRIMARY = new Color(33, 87, 158);
    public static final Color COLOR_SUCCESS = new Color(30, 130, 76);
    public static final Color COLOR_WARNING = new Color(191, 88, 0);
    public static final Color COLOR_DANGER = new Color(178, 34, 34);
    public static final Color COLOR_CARD_BG = new Color(246, 248, 250);
    public static final Color COLOR_BORDER = new Color(210, 214, 220);

    public static final int PADDING = 12;
}
