package mini_project;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.LinkedHashMap;
import java.util.Map;

/** Minimal, dependency-free bar chart used by the BI tab. */
public class BarChartPanel extends JPanel {

    private Map<String, Integer> data = new LinkedHashMap<>();
    private String title = "";

    public void setData(Map<String, Integer> data, String title) {
        this.data = data;
        this.title = title;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int width = getWidth();
        int height = getHeight();
        int padding = 40;
        int labelHeight = 20;

        g2.setColor(Color.DARK_GRAY);
        g2.setFont(new Font("SansSerif", Font.BOLD, 14));
        g2.drawString(title, padding, 20);

        if (data.isEmpty()) {
            g2.drawString("No data to display yet.", padding, height / 2);
            return;
        }

        int maxValue = data.values().stream().max(Integer::compareTo).orElse(1);
        if (maxValue == 0) maxValue = 1;

        int chartTop = 40;
        int chartBottom = height - padding - labelHeight;
        int chartHeight = chartBottom - chartTop;
        int n = data.size();
        int barAreaWidth = (width - 2 * padding) / n;
        int barWidth = Math.max(20, barAreaWidth - 20);

        Color[] palette = {
            new Color(66, 133, 244), new Color(219, 68, 55), new Color(244, 180, 0),
            new Color(15, 157, 88), new Color(171, 71, 188), new Color(0, 172, 193)
        };

        int i = 0;
        int x = padding;
        for (Map.Entry<String, Integer> entry : data.entrySet()) {
            int barHeight = (int) (((double) entry.getValue() / maxValue) * chartHeight);
            int barX = x + (barAreaWidth - barWidth) / 2;
            int barY = chartBottom - barHeight;

            g2.setColor(palette[i % palette.length]);
            g2.fillRect(barX, barY, barWidth, barHeight);

            g2.setColor(Color.BLACK);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
            g2.drawString(String.valueOf(entry.getValue()), barX + barWidth / 2 - 6, barY - 5);
            g2.drawString(entry.getKey(), barX, chartBottom + 15);

            x += barAreaWidth;
            i++;
        }

        g2.setColor(Color.LIGHT_GRAY);
        g2.drawLine(padding, chartBottom, width - padding, chartBottom);
    }
}
