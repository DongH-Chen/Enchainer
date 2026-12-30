package dev.cdh.enchainer.ui;

import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureStats;

import module java.desktop;

import static dev.cdh.enchainer.ui.I18n.tr;

/**
 * Bottom editor for the sequence and its extended dot-bracket notation, the
 * Enchainer bracket-notation editor for sequence and pairing.
 */
public final class BracketEditorPanel extends Ui.RoundedPanel {
    private final EnchainerApp app;
    private final JTextArea sequenceArea = new JTextArea();
    private final JTextArea bracketArea = new JTextArea();
    private final JLabel message = new JLabel(" ");
    private final JLabel statsLabel = Ui.label("", 11, Font.PLAIN, Ui.MUTED);
    private RnaStructure loaded;

    public BracketEditorPanel(EnchainerApp app) {
        super(Ui.SURFACE, Ui.BORDER, 16);
        this.app = app;
        setBorder(new EmptyBorder(9, 14, 9, 14));
        setLayout(new BorderLayout(0, 5));

        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        titleRow.setOpaque(false);
        titleRow.add(Ui.label(tr("BRACKET NOTATION", "括号标记"), 10, Font.BOLD, Ui.ACCENT));
        titleRow.add(statsLabel);
        JLabel heading = Ui.label(tr("Sequence & pairing", "序列与配对"), 15, Font.BOLD, Ui.TEXT);
        titles.add(titleRow);
        titles.add(heading);
        header.add(titles, BorderLayout.WEST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.setOpaque(false);
        JButton copy = Ui.secondaryButton(tr("Copy", "复制"), Icons.of("copy", 14, Ui.TEXT_SOFT), _ -> copyBracket());
        JButton revert = Ui.secondaryButton(tr("Revert", "还原"), null, e -> reload(true));
        JButton apply = Ui.primaryButton(tr("Apply pairing", "应用配对"), Icons.of("check", 14, java.awt.Color.WHITE), _ -> apply());
        JButton hide = Ui.secondaryButton(tr("Hide", "隐藏"), null, e -> app.setBracketPanelVisible(false));
        buttons.add(copy);
        buttons.add(revert);
        buttons.add(apply);
        buttons.add(hide);
        header.add(buttons, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel fields = new JPanel();
        fields.setOpaque(false);
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        fields.add(fieldLabel(tr("SEQUENCE", "序列")));
        fields.add(Box.createVerticalStrut(3));
        fields.add(scroll(sequenceArea, 46));
        fields.add(Box.createVerticalStrut(4));
        fields.add(fieldLabel(tr("DOT-BRACKET  ·  use ( ) [ ] { } < > and A–Z/a–z for crossing pairs",
                "点括号  ·  可用 ( ) [ ] { } < > 和 A–Z/a–z 表示交叉配对")));
        fields.add(Box.createVerticalStrut(3));
        fields.add(scroll(bracketArea, 62));
        add(fields, BorderLayout.CENTER);

        message.setFont(Ui.font(11, Font.PLAIN));
        message.setForeground(Ui.MUTED);
        add(message, BorderLayout.SOUTH);

        configureArea(sequenceArea);
        configureArea(bracketArea);
    }

    private void configureArea(JTextArea area) {
        Ui.styleTextArea(area);
        area.setFont(Ui.mono(13));
        area.setRows(2);
        area.setPreferredSize(new Dimension(400, area == sequenceArea ? 44 : 60));
        area.setMinimumSize(new Dimension(100, area == sequenceArea ? 40 : 56));
    }

    private JLabel fieldLabel(String text) {
        JLabel l = Ui.label(text, 10, Font.BOLD, Ui.MUTED);
        l.setBorder(new EmptyBorder(0, 1, 0, 0));
        return l;
    }

    private JScrollPane scroll(JTextArea area, int height) {
        JScrollPane sp = new JScrollPane(area, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createLineBorder(Ui.BORDER, 1, true));
        sp.setPreferredSize(new Dimension(400, height));
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    public void reload(boolean force) {
        RnaStructure s = app.currentStructure();
        if (s == null) {
            loaded = null;
            sequenceArea.setText("");
            bracketArea.setText("");
            statsLabel.setText("");
            message.setText(" ");
            setEnabledState(false);
            return;
        }
        if (!force && s == loaded) return;
        loaded = s;
        sequenceArea.setText(s.sequence());
        bracketArea.setText(s.bracket());
        sequenceArea.setCaretPosition(0);
        bracketArea.setCaretPosition(0);
        StructureStats stats = StructureStats.of(s);
        statsLabel.setText(I18n.isChinese()
                ? "·  " + s.length() + " nt  ·  " + stats.pairCount + " bp  ·  " + stats.helixCount + " 个螺旋"
                : "·  " + s.length() + " nt  ·  " + stats.pairCount + " bp  ·  " + stats.helixCount + " helices");
        setMessage(tr("Apply pairing rebuilds the 2D layout and keeps your theme and manual layout where possible.",
                "应用配对会重建二维布局，并尽可能保留你的主题和手动布局。"), false);
        setEnabledState(true);
    }

    private void setEnabledState(boolean enabled) {
        sequenceArea.setEnabled(enabled);
        bracketArea.setEnabled(enabled);
    }

    private void apply() {
        RnaStructure s = app.currentStructure();
        if (s == null) return;
        try {
            s.update(sequenceArea.getText(), bracketArea.getText());
            loaded = null;
            app.bracketEdited();
            reload(true);
            setMessage(tr("Pairing applied. The diagram has been rebuilt and fitted to the canvas.",
                    "配对已应用。图形已重建并适配画布。"), false);
            app.setStatus(tr("Pairing updated: ", "配对已更新：") + I18n.statsSummary(StructureStats.of(s)));
        } catch (IllegalArgumentException ex) {
            setMessage(ex.getMessage(), true);
            app.setStatus(tr("Bracket notation was not applied: ", "括号标记未应用：") + ex.getMessage());
        }
    }

    private void copyBracket() {
        RnaStructure s = app.currentStructure();
        if (s == null) return;
        StringSelection selection = new StringSelection(bracketArea.getText());
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, selection);
        setMessage(tr("Bracket notation copied to the clipboard.", "括号标记已复制到剪贴板。"), false);
        app.setStatus(tr("Bracket notation copied to the clipboard.", "括号标记已复制到剪贴板。"));
    }

    public void setMessage(String text, boolean error) {
        message.setText(text == null || text.isBlank() ? " " : text);
        message.setForeground(error ? Ui.DANGER : Ui.MUTED);
    }
}
