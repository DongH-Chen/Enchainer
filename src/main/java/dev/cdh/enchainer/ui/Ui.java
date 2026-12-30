package dev.cdh.enchainer.ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.themes.FlatMacLightLaf;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.event.ActionListener;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Shared look-and-feel constants and small Swing factories. */
public final class Ui {
    public static final Color BG = new Color(0xF3F5F9);
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_ALT = new Color(0xF8FAFC);
    public static final Color BORDER = new Color(0xE2E8F0);
    public static final Color BORDER_STRONG = new Color(0xCBD5E1);
    public static final Color TEXT = new Color(0x0F172A);
    public static final Color TEXT_SOFT = new Color(0x334155);
    public static final Color MUTED = new Color(0x64748B);
    public static final Color FAINT = new Color(0x94A3B8);
    public static final Color ACCENT = new Color(0x0F766E);
    public static final Color ACCENT_HOVER = new Color(0x115E59);
    public static final Color ACCENT_PRESSED = new Color(0x134E4A);
    public static final Color ACCENT_SOFT = new Color(0xE6F4F1);
    public static final Color ACCENT_LINE = new Color(0xB9E1DB);
    public static final Color WARN = new Color(0xB45309);
    public static final Color WARN_SOFT = new Color(0xFFF7ED);
    public static final Color DANGER = new Color(0xB91C1C);
    public static final Color DANGER_SOFT = new Color(0xFEF2F2);
    public static final Color CHIP_BG = new Color(0xF1F5F9);

    private static final String FONT_FAMILY = chooseFont();
    private static final String MONO_FAMILY = chooseMono();

    private Ui() {
    }

    private static String chooseFont() {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : new String[]{"Segoe UI", "Microsoft YaHei UI", "Helvetica Neue", "Dialog"}) {
            if (available.contains(f)) return f;
        }
        return Font.SANS_SERIF;
    }

    private static String chooseMono() {
        Set<String> available = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : new String[]{"Cascadia Mono", "Consolas", "JetBrains Mono", "DejaVu Sans Mono", Font.MONOSPACED}) {
            if (available.contains(f)) return f;
        }
        return Font.MONOSPACED;
    }

    public static String fontFamily() {
        return FONT_FAMILY;
    }

    public static void setupLookAndFeel() {
        FlatMacLightLaf.setup();
        UIManager.put("defaultFont", new Font(FONT_FAMILY, Font.PLAIN, 13));
        UIManager.put("Panel.background", BG);
        UIManager.put("Tree.background", SURFACE);
        UIManager.put("Tree.rowHeight", 30);
        UIManager.put("Tree.leftChildIndent", 12);
        UIManager.put("Tree.rightChildIndent", 10);
        UIManager.put("Tree.selectionBackground", new Color(0xDDF3EF));
        UIManager.put("Tree.selectionForeground", TEXT);
        UIManager.put("Tree.selectionInactiveBackground", new Color(0xE8F4F2));
        UIManager.put("Tree.selectionInactiveForeground", TEXT);
        UIManager.put("Tree.selectionBorderColor", new Color(0xA7DDD5));
        UIManager.put("Tree.paintLines", false);
        UIManager.put("Tree.showsRootHandles", true);
        UIManager.put("TabbedPane.tabHeight", 38);
        UIManager.put("TabbedPane.underlineColor", ACCENT);
        UIManager.put("TabbedPane.selectedBackground", SURFACE);
        UIManager.put("TabbedPane.hoverColor", ACCENT_SOFT);
        UIManager.put("TabbedPane.showTabSeparators", true);
        UIManager.put("TabbedPane.tabSeparatorsFullHeight", true);
        UIManager.put("TabbedPane.focusColor", ACCENT_SOFT);
        UIManager.put("TabbedPane.background", new Color(0xF8FAFC));
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 1);
        UIManager.put("Component.focusColor", new Color(0x5EBCAE));
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("CheckBox.arc", 6);
        UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.trackArc", 999);
        UIManager.put("ScrollPane.smoothScrolling", true);
        UIManager.put("SplitPaneDivider.style", "plain");
        UIManager.put("SplitPaneDivider.gripColor", BORDER_STRONG);
        UIManager.put("ToolTip.background", TEXT);
        UIManager.put("ToolTip.foreground", Color.WHITE);
        UIManager.put("TextField.placeholderForeground", FAINT);
        UIManager.put("List.selectionBackground", new Color(0xDDF3EF));
        UIManager.put("List.selectionForeground", TEXT);
        UIManager.put("List.selectionInactiveBackground", new Color(0xE8F4F2));
        UIManager.put("List.selectionInactiveForeground", TEXT);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("Label.foreground", TEXT);
    }

    public static Font font(int size, int style) {
        return new Font(FONT_FAMILY, style, size);
    }

    public static Font mono(int size) {
        return new Font(MONO_FAMILY, Font.PLAIN, size);
    }

    public static JLabel label(String text, int size, int style, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font(size, style));
        l.setForeground(color);
        return l;
    }

    public static JLabel sectionLabel(String text) {
        JLabel l = label(text.toUpperCase(), 10, Font.BOLD, MUTED);
        l.setBorder(new EmptyBorder(2, 1, 4, 0));
        return l;
    }

    public static JButton primaryButton(String text, Icon icon, ActionListener action) {
        JButton b = new JButton(text, icon);
        b.setFont(font(12, Font.BOLD));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty(FlatClientProperties.STYLE,
                "arc: 12; borderWidth: 0; background: #0F766E; foreground: #FFFFFF; hoverBackground: #115E59; pressedBackground: #134E4A; disabledBackground: #A7C9C4; disabledText: #F1F5F9; margin: 7,14,7,14;");
        if (action != null) b.addActionListener(action);
        return b;
    }

    public static JButton secondaryButton(String text, Icon icon, ActionListener action) {
        JButton b = new JButton(text, icon);
        b.setFont(font(12, Font.PLAIN));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty(FlatClientProperties.STYLE,
                "arc: 12; borderWidth: 1; borderColor: #D8E0EA; background: #FFFFFF; foreground: #334155; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; disabledBackground: #F8FAFC; margin: 7,12,7,12;");
        if (action != null) b.addActionListener(action);
        return b;
    }

    public static JButton softButton(String text, Icon icon, ActionListener action) {
        JButton b = secondaryButton(text, icon, action);
        b.setFont(font(11, Font.BOLD));
        b.putClientProperty(FlatClientProperties.STYLE,
                "arc: 10; borderWidth: 1; borderColor: #B9E1DB; background: #E6F4F1; foreground: #0F5F58; hoverBackground: #D7EFEA; pressedBackground: #C7E7E1; margin: 5,10,5,10;");
        return b;
    }

    public static JButton iconButton(String iconName, String tooltip, ActionListener action) {
        JButton b = new JButton(Icons.of(iconName, 17, TEXT_SOFT));
        b.setToolTipText(tooltip);
        b.setFocusable(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty(FlatClientProperties.STYLE,
                "arc: 10; borderWidth: 0; background: #FFFFFF; hoverBackground: #EAF3F1; pressedBackground: #DDEFEC; margin: 5,7,5,7;");
        b.addActionListener(action);
        return b;
    }

    public static RoundedPanel card(int padding) {
        RoundedPanel p = new RoundedPanel(SURFACE, BORDER, 16);
        p.setBorder(new EmptyBorder(padding, padding, padding, padding));
        return p;
    }

    public static RoundedPanel card(Color fill, Color border, int arc, int padding) {
        RoundedPanel p = new RoundedPanel(fill, border, arc);
        p.setBorder(new EmptyBorder(padding, padding, padding, padding));
        return p;
    }

    public static void styleTextArea(javax.swing.JTextArea area) {
        area.setFont(mono(13));
        area.setForeground(TEXT);
        area.setBackground(SURFACE);
        area.setCaretColor(ACCENT);
        area.setLineWrap(true);
        area.setWrapStyleWord(false);
        area.setBorder(new EmptyBorder(8, 10, 8, 10));
    }

    public static String html(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    /** Simple rounded card with a hairline border. */
    public static class RoundedPanel extends JPanel {
        private final Color fill;
        private final Color border;
        private final int arc;

        public RoundedPanel(Color fill, Color border, int arc) {
            this.fill = fill;
            this.border = border;
            this.arc = arc;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fill);
                g2.fill(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, getHeight() - 1.0, arc, arc));
                super.paintComponent(g2);
                if (border != null) {
                    g2.setColor(border);
                    g2.setStroke(new BasicStroke(1f));
                    g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, getHeight() - 1.0, arc, arc));
                }
            } finally {
                g2.dispose();
            }
        }
    }

    public static JComponent hairline() {
        JPanel p = new JPanel();
        p.setBackground(BORDER);
        p.setPreferredSize(new java.awt.Dimension(1, 1));
        p.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, 1));
        return p;
    }

    public static void setHtml(JLabel label, String html) {
        label.setText("<html><body style='margin:0'>" + html + "</body></html>");
    }

    public static void applyFlat(JComponent c, String style) {
        c.putClientProperty(FlatClientProperties.STYLE, style);
    }

    public static void border(javax.swing.JComponent c, int top, int left, int bottom, int right) {
        c.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
    }
}
