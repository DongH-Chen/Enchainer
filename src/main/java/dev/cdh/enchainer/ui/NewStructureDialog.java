package dev.cdh.enchainer.ui;

import com.formdev.flatlaf.FlatClientProperties;
import dev.cdh.enchainer.model.BracketNotation;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.StructureCollection;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;

import static dev.cdh.enchainer.ui.I18n.tr;

/** Modal editor used to create a new RNA 2D from sequence + bracket notation. */
public final class NewStructureDialog extends JDialog {
    public record Result(String name, StructureCollection collection, String sequence, String bracket) {
    }

    private final JTextField nameField = new JTextField();
    private final JComboBox<String> collectionCombo;
    private final JTextArea sequenceArea = new JTextArea(4, 40);
    private final JTextArea bracketArea = new JTextArea(5, 40);
    private final JLabel status = new JLabel(" ");
    private final JButton createButton = Ui.primaryButton(tr("Create structure", "创建结构"), Icons.of("check", 14, Color.WHITE), null);
    private final java.util.List<StructureCollection> collections;
    private Result result;

    public NewStructureDialog(Frame owner, Project project, StructureCollection preferred, String defaultName) {
        super(owner, tr("New RNA structure", "新建 RNA 结构"), true);
        this.collections = project.collections();
        collectionCombo = new JComboBox<>(collections.stream().map(StructureCollection::name).toArray(String[]::new));
        if (preferred != null) collectionCombo.setSelectedItem(preferred.name());
        nameField.setText(defaultName);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Ui.BG);
        setMinimumSize(new Dimension(620, 550));
        setPreferredSize(new Dimension(700, 610));

        JPanel header = new JPanel();
        header.setBackground(Ui.BG);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBorder(new EmptyBorder(20, 22, 10, 22));
        JLabel kicker = Ui.label(tr("NEW RNA 2D", "新建 RNA 二维结构"), 10, Font.BOLD, Ui.ACCENT);
        kicker.setAlignmentX(LEFT_ALIGNMENT);
        JLabel title = Ui.label(tr("Build a structure from bracket notation", "用点括号构建结构"), 20, Font.BOLD, Ui.TEXT);
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel subtitle = Ui.label(tr("Paste a sequence and its extended dot-bracket pairing. You can edit both again later in the bracket panel.",
                "粘贴序列和对应的扩展点括号配对。之后仍可在括号面板中继续编辑。"), 12, Font.PLAIN, Ui.MUTED);
        subtitle.setAlignmentX(LEFT_ALIGNMENT);
        header.add(kicker);
        header.add(Box.createVerticalStrut(3));
        header.add(title);
        header.add(Box.createVerticalStrut(5));
        header.add(subtitle);
        add(header, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Ui.SURFACE);
        form.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER, 1, true), new EmptyBorder(16, 18, 12, 18)));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = 0;
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.weightx = 1.0;
        gc.insets = new Insets(0, 0, 5, 0);
        gc.gridwidth = 2;
        form.add(fieldLabel(tr("NAME", "名称")), gc);
        gc.gridy++;
        nameField.setFont(Ui.font(13, Font.PLAIN));
        nameField.putClientProperty(FlatClientProperties.STYLE, "arc: 11; margin: 7,10,7,10;");
        form.add(nameField, gc);
        gc.gridy++;
        gc.insets = new Insets(9, 0, 5, 0);
        form.add(fieldLabel(tr("COLLECTION", "集合")), gc);
        gc.gridy++;
        gc.insets = new Insets(0, 0, 10, 0);
        collectionCombo.setFont(Ui.font(13, Font.PLAIN));
        collectionCombo.putClientProperty(FlatClientProperties.STYLE, "arc: 11;");
        form.add(collectionCombo, gc);
        gc.gridy++;
        gc.insets = new Insets(0, 0, 5, 0);
        form.add(fieldLabel(tr("SEQUENCE  ·  A C G U and IUPAC letters", "序列  ·  A C G U 及 IUPAC 字母")), gc);
        gc.gridy++;
        gc.insets = new Insets(0, 0, 10, 0);
        configureArea(sequenceArea, 4);
        form.add(scroll(sequenceArea, 92), gc);
        gc.gridy++;
        gc.insets = new Insets(0, 0, 5, 0);
        form.add(fieldLabel(tr("DOT-BRACKET PAIRING  ·  ( ) [ ] { } < > and A–Z/a–z for crossings",
                "点括号配对  ·  ( ) [ ] { } < > 及 A–Z/a–z 表示交叉配对")), gc);
        gc.gridy++;
        gc.insets = new Insets(0, 0, 4, 0);
        configureArea(bracketArea, 5);
        form.add(scroll(bracketArea, 118), gc);
        gc.gridy++;
        gc.insets = new Insets(2, 0, 0, 0);
        status.setFont(Ui.font(11, Font.PLAIN));
        status.setForeground(Ui.MUTED);
        form.add(status, gc);

        JPanel formWrap = new JPanel(new BorderLayout());
        formWrap.setBackground(Ui.BG);
        formWrap.setBorder(new EmptyBorder(0, 22, 0, 22));
        formWrap.add(form, BorderLayout.CENTER);
        add(formWrap, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Ui.BG);
        footer.setBorder(new EmptyBorder(12, 22, 16, 22));
        JLabel tip = Ui.label(tr("Tip: leave the pairing as a row of dots to create an unpaired sequence.",
                "提示：把配对全部保留为点即可创建无配对序列。"), 11, Font.PLAIN, Ui.MUTED);
        footer.add(tip, BorderLayout.WEST);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton cancel = Ui.secondaryButton(tr("Cancel", "取消"), null, _ -> dispose());
        createButton.addActionListener(_ -> create());
        buttons.add(cancel);
        buttons.add(createButton);
        footer.add(buttons, BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(createButton);
        getRootPane().registerKeyboardAction(_ -> dispose(), javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

        DocumentListener listener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                validateInputs();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                validateInputs();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                validateInputs();
            }
        };
        nameField.getDocument().addDocumentListener(listener);
        sequenceArea.getDocument().addDocumentListener(listener);
        bracketArea.getDocument().addDocumentListener(listener);
        validateInputs();
        setLocationRelativeTo(owner);
        javax.swing.SwingUtilities.invokeLater(sequenceArea::requestFocusInWindow);
    }

    private JLabel fieldLabel(String text) {
        return Ui.label(text, 10, Font.BOLD, Ui.MUTED);
    }

    private void configureArea(JTextArea area, int rows) {
        Ui.styleTextArea(area);
        area.setFont(Ui.mono(13));
        area.setRows(rows);
        area.setBorder(new EmptyBorder(8, 10, 8, 10));
    }

    private JScrollPane scroll(JTextArea area, int height) {
        JScrollPane sp = new JScrollPane(area, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createLineBorder(Ui.BORDER, 1, true));
        sp.setPreferredSize(new Dimension(500, height));
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    private String validationError() {
        if (nameField.getText() == null || nameField.getText().isBlank()) return tr("Give the structure a name.", "请为结构填写名称。");
        String sequence;
        try {
            sequence = BracketNotation.normalizeSequence(sequenceArea.getText());
        } catch (IllegalArgumentException ex) {
            return ex.getMessage();
        }
        if (sequence.isEmpty()) return tr("Enter an RNA sequence.", "请输入 RNA 序列。");
        BracketNotation.Parsed parsed;
        try {
            parsed = BracketNotation.parse(bracketArea.getText());
        } catch (IllegalArgumentException ex) {
            return ex.getMessage();
        }
        if (parsed.partners().length != sequence.length()) {
            return tr("Sequence has " + sequence.length() + " residues but the pairing has " + parsed.partners().length + " symbols.",
                    "序列有 " + sequence.length() + " 个残基，但配对标记有 " + parsed.partners().length + " 个符号。");
        }
        return null;
    }

    private void validateInputs() {
        String error = validationError();
        if (error == null) {
            try {
                BracketNotation.Parsed parsed = BracketNotation.parse(bracketArea.getText());
                status.setText(I18n.isChinese()
                        ? "就绪 · " + parsed.normalPairs().size() + " 个嵌套配对"
                        + (parsed.pseudoknotPairs().isEmpty() ? "" : " · " + parsed.pseudoknotPairs().size() + " 个交叉配对")
                        + " · 将自动生成布局。"
                        : "Ready · " + parsed.normalPairs().size() + " nested pairs"
                        + (parsed.pseudoknotPairs().isEmpty() ? "" : " · " + parsed.pseudoknotPairs().size() + " crossing pairs")
                        + " · layout will be generated automatically.");
                status.setForeground(new Color(0x0F766E));
            } catch (IllegalArgumentException ignored) {
                // validationError() already handled it
            }
            createButton.setEnabled(true);
        } else {
            status.setText(error);
            status.setForeground(Ui.DANGER);
            createButton.setEnabled(false);
        }
    }

    private void create() {
        if (validationError() != null) {
            validateInputs();
            return;
        }
        int index = Math.max(0, collectionCombo.getSelectedIndex());
        StructureCollection collection = index < collections.size() ? collections.get(index) : null;
        result = new Result(nameField.getText().trim(), collection, sequenceArea.getText(), bracketArea.getText());
        dispose();
    }

    public Result result() {
        return result;
    }
}
