package dev.cdh.enchainer.ui;

import com.formdev.flatlaf.FlatClientProperties;
import dev.cdh.enchainer.model.Theme;
import dev.cdh.enchainer.model.ThemeFactory;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/** A compact colour swatch button with a preset palette popup and custom chooser. */
public final class ColorButton extends JButton {
    private Color value;
    private Consumer<Color> listener;

    public ColorButton(Color initial) {
        super();
        setFocusable(false);
        setHorizontalAlignment(SwingConstants.LEFT);
        setIconTextGap(7);
        setFont(Ui.font(11, java.awt.Font.BOLD));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(132, 30));
        putClientProperty(FlatClientProperties.STYLE,
                "arc: 11; borderWidth: 1; borderColor: #D8E0EA; background: #FFFFFF; foreground: #334155; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; margin: 4,8,4,8;");
        setColorValue(initial == null ? Color.WHITE : initial);
        addActionListener(e -> showPalette());
    }

    public void setOnColorChosen(Consumer<Color> listener) {
        this.listener = listener;
    }

    public Color colorValue() {
        return value;
    }

    public void setColorValue(Color color) {
        this.value = color == null ? Color.WHITE : color;
        setIcon(new SwatchIcon(this.value));
        setText(hex(this.value));
        setToolTipText("Choose a colour (current " + hex(this.value) + ")");
    }

    private void choose(Color chosen) {
        if (chosen == null || Objects.equals(chosen, value)) return;
        setColorValue(chosen);
        if (listener != null) listener.accept(chosen);
    }

    private void showPalette() {
        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(BorderFactory.createLineBorder(Ui.BORDER_STRONG, 1, true));
        popup.setBackground(Ui.SURFACE);
        javax.swing.JPanel content = new javax.swing.JPanel(new java.awt.BorderLayout(0, 8));
        content.setBackground(Ui.SURFACE);
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        List<Color> swatches = ThemeFactory.allSwatches();
        int cols = 8;
        int rows = (swatches.size() + cols - 1) / cols;
        javax.swing.JPanel grid = new javax.swing.JPanel(new GridLayout(rows, cols, 4, 4));
        grid.setOpaque(false);
        for (Color c : swatches) {
            JButton swatch = new JButton();
            swatch.setFocusable(false);
            swatch.setContentAreaFilled(true);
            swatch.setBorderPainted(true);
            swatch.setBackground(c);
            swatch.setBorder(BorderFactory.createLineBorder(Theme.mix(c, Color.BLACK, 0.18), 1, true));
            swatch.setPreferredSize(new Dimension(20, 20));
            swatch.setToolTipText(hex(c));
            swatch.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            swatch.addActionListener(e -> {
                popup.setVisible(false);
                choose(c);
            });
            grid.add(swatch);
        }
        content.add(grid, java.awt.BorderLayout.CENTER);
        JButton custom = Ui.secondaryButton("Custom colour…", null, e -> {
            popup.setVisible(false);
            Color chosen = JColorChooser.showDialog(this, "Choose colour", value);
            choose(chosen);
        });
        custom.setFont(Ui.font(11, java.awt.Font.BOLD));
        content.add(custom, java.awt.BorderLayout.SOUTH);
        popup.add(content);
        popup.show(this, 0, getHeight() + 3);
    }

    public static String hex(Color c) {
        return String.format(Locale.ROOT, "#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    private static final class SwatchIcon implements Icon {
        private final Color color;

        SwatchIcon(Color color) {
            this.color = color;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fill(new RoundRectangle2D.Double(x + 0.5, y + 0.5, 15, 15, 5, 5));
                g2.setColor(Theme.mix(color, Color.BLACK, 0.22));
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, 15, 15, 5, 5));
            } finally {
                g2.dispose();
            }
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }
}
