package dev.cdh.enchainer.ui;

import com.formdev.flatlaf.FlatClientProperties;
import dev.cdh.enchainer.io.ProjectStore;
import dev.cdh.enchainer.io.StructureParser;
import dev.cdh.enchainer.layout.LayoutEngine;
import dev.cdh.enchainer.layout.LayoutResult;
import dev.cdh.enchainer.model.LayoutModel;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureCollection;
import dev.cdh.enchainer.model.StructureIndex;
import dev.cdh.enchainer.model.StylePatch;
import dev.cdh.enchainer.model.Theme;
import dev.cdh.enchainer.model.ThemeFactory;
import dev.cdh.enchainer.render.ScriptExporter;
import dev.cdh.enchainer.render.SvgExporter;
import module java.desktop;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static dev.cdh.enchainer.ui.I18n.tr;

/**
 * Main application window and controller. All project, theme, layout and
 * import/export actions funnel through this class so menus, toolbar, canvas
 * and inspector stay consistent.
 */
public final class EnchainerApp extends JFrame implements CanvasPanel.Host {
    private Project project;
    private Path projectFile;
    private Path lastDirectory;
    private boolean dirty;
    private RnaStructure currentStructure;
    private StructureCollection activeCollection;
    private LayoutResult currentLayout;
    private final Set<String> selection = new LinkedHashSet<>();
    private String lastThemeCoalesceKey;
    private boolean bracketPanelVisible = false;
    private double bracketDividerFraction = 0.70;
    private boolean dividersInitialized;

    private CanvasPanel canvas;
    private ProjectPanel projectPanel;
    private InspectorPanel inspector;
    private BracketEditorPanel bracketEditor;
    private JSplitPane outerSplit;
    private JSplitPane rightSplit;
    private JSplitPane centerSplit;
    private JPanel canvasArea;
    private JLabel statusLabel;
    private JLabel metaLabel;

    private JMenuItem undoThemeItem;
    private JMenuItem redoThemeItem;
    private JMenuItem undoLayoutItem;
    private JMenuItem redoLayoutItem;
    private JCheckBoxMenuItem showBracketItem;
    private JButton undoThemeButton;
    private JButton redoThemeButton;
    private JButton resetLayoutButton;
    private JButton exportButton;
    private JButton exportScriptButton;
    private JButton selectButton;
    private JButton moveButton;
    private JComboBox<String> selectionModeCombo;
//    private JButton showBracketButton;
    private JButton bracketToggleButton;
    private final List<java.awt.Component> structureDependent = new ArrayList<>();

    public EnchainerApp(Project project, Path projectFile) {
        super("Enchainer");
        this.project = project;
        this.projectFile = projectFile;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 760));
        setSize(1520, 980);
        setLocationRelativeTo(null);
        getContentPane().setBackground(Ui.BG);

        canvas = new CanvasPanel(this);
        projectPanel = new ProjectPanel(this);
        inspector = new InspectorPanel(this);
        bracketEditor = new BracketEditorPanel(this);

        buildUi();
        buildMenuBar();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                SwingUtilities.invokeLater(() -> {
                    initializeDividers();
                    if (currentStructure != null) canvas.fitToView();
                });
            }

            @Override
            public void windowClosing(WindowEvent e) {
                actionExit();
            }
        });

        activeCollection = project.collections().isEmpty() ? null : project.collections().getFirst();
        openFirstStructure(true);
        projectPanel.refresh();
        if (currentStructure != null) projectPanel.selectStructure(currentStructure);
        updateToolbarState();
        updateHistoryState();
        setStatus(tr("Welcome to Enchainer. Open a starter or import RNA structures to begin.", "欢迎使用 Enchainer。请打开一个示例或导入 RNA 结构开始。"));
    }

    // ================================================================== layout construction

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Ui.BG);

        JPanel top = buildTopBar();
        root.add(top, BorderLayout.NORTH);

        canvasArea = new JPanel(new BorderLayout());
        canvasArea.setBackground(Ui.BG);
        canvasArea.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        Ui.RoundedPanel canvasCard = new Ui.RoundedPanel(Ui.SURFACE, Ui.BORDER, 16);
        canvasCard.setLayout(new BorderLayout());
        canvasCard.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));
        canvasCard.add(canvas, BorderLayout.CENTER);
        canvasArea.add(canvasCard, BorderLayout.CENTER);
        canvasArea.add(buildCanvasToolbar(), BorderLayout.SOUTH);

        centerSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, canvasArea, null);
        centerSplit.setBorder(null);
        centerSplit.setDividerSize(8);
        centerSplit.setResizeWeight(1.0);
        centerSplit.setContinuousLayout(true);
        centerSplit.setOneTouchExpandable(false);
        centerSplit.setBackground(Ui.BG);

        rightSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, centerSplit, inspector);
        rightSplit.setBorder(null);
        rightSplit.setDividerSize(6);
        rightSplit.setResizeWeight(1.0);
        rightSplit.setContinuousLayout(true);
        rightSplit.setBackground(Ui.BG);

        outerSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, projectPanel, rightSplit);
        outerSplit.setBorder(null);
        outerSplit.setDividerSize(6);
        outerSplit.setResizeWeight(0.0);
        outerSplit.setContinuousLayout(true);
        outerSplit.setBackground(Ui.BG);
        root.add(outerSplit, BorderLayout.CENTER);

        root.add(buildStatusBar(), BorderLayout.SOUTH);
        setContentPane(root);
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout(16, 0));
        bar.setBackground(Ui.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER), BorderFactory.createEmptyBorder(9, 14, 9, 14)));

        JPanel brand = new JPanel();
        brand.setOpaque(false);
        brand.setLayout(new BoxLayout(brand, BoxLayout.X_AXIS));
        JLabel logo = new JLabel(Icons.logo(36));
        logo.setAlignmentY(CENTER_ALIGNMENT);
        brand.add(logo);
        brand.add(Box.createHorizontalStrut(9));
        JPanel words = new JPanel();
        words.setOpaque(false);
        words.setLayout(new BoxLayout(words, BoxLayout.Y_AXIS));
        JLabel name = new JLabel("<html><span style='font-size:17pt; font-weight:700; color:#0F172A'>Enchainer</span></html>");
        JLabel sub = Ui.label(tr("RNA 2D WORKBENCH", "RNA 二级结构工作台"), 9, Font.BOLD, Ui.FAINT);
        name.setAlignmentX(LEFT_ALIGNMENT);
        sub.setAlignmentX(LEFT_ALIGNMENT);
        words.add(name);
        words.add(sub);
        words.setAlignmentY(CENTER_ALIGNMENT);
        brand.add(words);
        bar.add(brand, BorderLayout.WEST);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        tools.setOpaque(false);
        JButton newButton = Ui.secondaryButton(tr("New structure", "新建结构"), Icons.of("plus", 15, Ui.TEXT_SOFT), e -> actionNewStructure());
        newButton.setToolTipText(tr("Create a new RNA 2D from sequence and bracket notation (Ctrl+N)", "从序列和点括号新建 RNA 二级结构 (Ctrl+N)"));
        JButton importButton = Ui.secondaryButton(tr("Import", "导入"), Icons.of("import", 15, Ui.TEXT_SOFT), e -> actionImportFiles());
        importButton.setToolTipText(tr("Import structure files (Ctrl+I)", "导入结构文件 (Ctrl+I)"));
        resetLayoutButton = Ui.secondaryButton(tr("Reset layout", "重置布局"), Icons.of("layout", 15, Ui.TEXT_SOFT), e -> resetManualLayout());
        resetLayoutButton.setToolTipText(tr("Clear manual rotations and re-apply the automatic layout (Ctrl+L)", "清除手动旋转并重新应用自动布局 (Ctrl+L)"));
        exportButton = Ui.secondaryButton(tr("Export SVG", "导出 SVG"), Icons.of("export", 15, Ui.TEXT_SOFT), e -> actionExportSvg());
        exportButton.setToolTipText(tr("Export the current drawing as editable SVG (Ctrl+E)", "将当前图形导出为可编辑 SVG (Ctrl+E)"));
        undoThemeButton = Ui.iconButton("undo", tr("Undo theme edit (Ctrl+Z)", "撤销主题编辑 (Ctrl+Z)"), e -> undoTheme());
        redoThemeButton = Ui.iconButton("redo", tr("Redo theme edit (Ctrl+Y)", "重做主题编辑 (Ctrl+Y)"), e -> redoTheme());
        tools.add(newButton);
        tools.add(importButton);
        tools.add(verticalRule());
        tools.add(resetLayoutButton);
        tools.add(exportButton);
        tools.add(verticalRule());
        tools.add(undoThemeButton);
        tools.add(redoThemeButton);
        bar.add(tools, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        right.setOpaque(false);
        JButton help = Ui.iconButton("info", tr("Help & quick start (F1)", "帮助与快速上手 (F1)"), e -> actionHelp());
        right.add(help);
        bar.add(right, BorderLayout.EAST);

        structureDependent.add(resetLayoutButton);
        structureDependent.add(exportButton);
        return bar;
    }

    private JPanel buildCanvasToolbar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Ui.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER), BorderFactory.createEmptyBorder(0, 6, 0, 6)));
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 5));
        tools.setOpaque(false);
        JButton zoomOut = Ui.iconButton("zoomOut", tr("Zoom out", "缩小"), e -> canvas.zoomOut());
        JButton zoomIn = Ui.iconButton("zoomIn", tr("Zoom in", "放大"), e -> canvas.zoomIn());
        JButton fit = Ui.iconButton("fit", tr("Fit structure to canvas", "适配结构到画布"), e -> canvas.fitToView());
        JButton actual = Ui.secondaryButton("1:1", null, e -> canvas.actualSize());
        actual.setFont(Ui.font(11, Font.BOLD));
        actual.setToolTipText(tr("Actual size (100%)", "实际大小 (100%)"));
        tools.add(zoomOut);
        tools.add(zoomIn);
        tools.add(fit);
        tools.add(actual);
        tools.add(verticalRule());

        selectButton = new JButton(tr("Select", "选择"), Icons.of("select", 15, Ui.ACCENT));
        selectButton.setFocusable(false);
        selectButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        selectButton.setFont(Ui.font(12, Font.BOLD));
        selectButton.addActionListener(e -> setCanvasTool(CanvasPanel.Tool.SELECT));
        selectButton.setToolTipText(tr("Click a residue to select it, or drag to box-select multiple bases; Shift-drag adds to the selection", "单击残基进行选择，或拖拽框选多个碱基；Shift-拖拽可加选"));
        moveButton = new JButton(tr("Move", "移动"), Icons.of("rotate", 15, Ui.TEXT_SOFT));
        moveButton.setFocusable(false);
        moveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        moveButton.setFont(Ui.font(12, Font.PLAIN));
        moveButton.addActionListener(e -> setCanvasTool(CanvasPanel.Tool.ROTATE));
        moveButton.setToolTipText(tr("Left-drag to move the whole canvas; rotation and ring size are available in the Layout tab", "按住鼠标左键拖拽可移动整个画布；旋转和圆环大小可在“布局”标签页调整"));
        tools.add(selectButton);
        tools.add(moveButton);
        tools.add(verticalRule());

        JLabel modeLabel = Ui.label(tr("Click selects", "点击选择"), 11, Font.PLAIN, Ui.MUTED);
        tools.add(modeLabel);
        selectionModeCombo = new JComboBox<>(CanvasPanel.SELECTION_MODES.stream().map(CanvasPanel::modeLabel).toArray(String[]::new));
        selectionModeCombo.setFont(Ui.font(11, Font.PLAIN));
        selectionModeCombo.setPreferredSize(new Dimension(108, 28));
        selectionModeCombo.setToolTipText(tr("Force the click target type, or use Auto to climb through parents", "强制指定点击选择的对象类型，或使用自动模式逐级选择父对象"));
        selectionModeCombo.putClientProperty(FlatClientProperties.STYLE, "arc: 10;");
        selectionModeCombo.addActionListener(e -> {
            Object v = selectionModeCombo.getSelectedItem();
            if (v != null) canvas.setSelectionMode(CanvasPanel.modeForKey(v.toString()));
        });
        tools.add(selectionModeCombo);
        tools.add(verticalRule());
        exportScriptButton = Ui.iconButton("save", tr("Export Enchainer script", "导出 Enchainer 脚本"), e -> actionExportScript());
        JButton reset = Ui.iconButton("reset", tr("Reset manual layout", "重置手动布局"), e -> resetManualLayout());
        tools.add(exportScriptButton);
        tools.add(reset);
        bar.add(tools, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 5));
        right.setOpaque(false);
        bracketToggleButton = new JButton(tr("Bracket editor", "括号编辑器"), Icons.of("edit", 15, Ui.TEXT_SOFT));
        bracketToggleButton.setFocusable(false);
        bracketToggleButton.setFont(Ui.font(12, Font.PLAIN));
        bracketToggleButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bracketToggleButton.setToolTipText(tr("Show or hide the sequence & dot-bracket editor (Ctrl+Shift+B)", "显示或隐藏序列与点括号编辑器 (Ctrl+Shift+B)"));
        bracketToggleButton.addActionListener(e -> setBracketPanelVisible(!bracketPanelVisible));
        right.add(bracketToggleButton);
        bar.add(right, BorderLayout.EAST);
        structureDependent.add(selectionModeCombo);
        structureDependent.add(exportScriptButton);
        structureDependent.add(zoomOut);
        structureDependent.add(zoomIn);
        structureDependent.add(fit);
        structureDependent.add(actual);
        structureDependent.add(selectButton);
        structureDependent.add(moveButton);
        structureDependent.add(modeLabel);
        structureDependent.add(reset);
        structureDependent.add(bracketToggleButton);
        updateToolButtonStyles();
        updateBracketToggleStyle();
        return bar;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(Ui.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER), BorderFactory.createEmptyBorder(5, 14, 5, 14)));
        statusLabel = Ui.label(tr("Ready", "就绪"), 11, Font.PLAIN, Ui.TEXT_SOFT);
        statusLabel.setToolTipText(tr("Status and hover information", "状态与悬停信息"));
        metaLabel = Ui.label("FlatLaf 3.8  ·  Java " + System.getProperty("java.version"), 10, Font.PLAIN, Ui.FAINT);
        bar.add(statusLabel, BorderLayout.CENTER);
        bar.add(metaLabel, BorderLayout.EAST);
        return bar;
    }

    private JPanel verticalRule() {
        JPanel rule = new JPanel();
        rule.setBackground(Ui.BORDER);
        rule.setPreferredSize(new Dimension(1, 22));
        return rule;
    }

    void initializeDividers() {
        if (dividersInitialized) return;
        dividersInitialized = getWidth() > 0 && rightSplit.getWidth() > 0;
        if (!dividersInitialized) return;
        outerSplit.setDividerLocation(270);
        rightSplit.setDividerLocation(Math.max(500, rightSplit.getWidth() - 356));
        if (bracketPanelVisible) centerSplit.setDividerLocation(Math.max(280, centerSplit.getHeight() - 234));
    }

    // ================================================================== menu bar

    private void buildMenuBar() {
        JMenuBar bar = new JMenuBar();
        bar.setFont(Ui.font(12, Font.PLAIN));
        bar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER));

        JMenu file = menu(bar, tr("File", "文件"));
        addItem(file, tr("New Project", "新建项目"), "control alt N", this::actionNewProject);
        addItem(file, tr("Open Project…", "打开项目…"), "control O", this::actionOpenProject);
        addItem(file, tr("Save Project", "保存项目"), "control S", () -> saveProject(false));
        addItem(file, tr("Save Project As…", "项目另存为…"), "control shift S", () -> saveProject(true));
        file.addSeparator();
        addItem(file, tr("New Structure…", "新建结构…"), "control N", this::actionNewStructure);
        addItem(file, tr("New Collection…", "新建集合…"), "control shift N", this::actionNewCollection);
        addItem(file, tr("Import Structure Files…", "导入结构文件…"), "control I", this::actionImportFiles);
        addItem(file, tr("Import Folder as Collections…", "按文件夹导入为集合…"), null, this::actionImportFolder);
        file.addSeparator();
        addItem(file, tr("Export SVG…", "导出 SVG…"), "control E", this::actionExportSvg);
        addItem(file, tr("Export Enchainer Script…", "导出 Enchainer 脚本…"), null, this::actionExportScript);
        file.addSeparator();
        addItem(file, tr("Exit", "退出"), null, this::actionExit);

        JMenu edit = menu(bar, tr("Edit", "编辑"));
        undoThemeItem = addItem(edit, tr("Undo Theme Edit", "撤销主题编辑"), "control Z", this::undoTheme);
        redoThemeItem = addItem(edit, tr("Redo Theme Edit", "重做主题编辑"), "control Y", this::redoTheme);
        edit.addSeparator();
        undoLayoutItem = addItem(edit, tr("Undo Layout Move", "撤销布局操作"), "control alt Z", this::undoLayout);
        redoLayoutItem = addItem(edit, tr("Redo Layout Move", "重做布局操作"), "control alt Y", this::redoLayout);
        edit.addSeparator();
        addItem(edit, tr("Reset Theme to Preset", "将主题重置为预设"), null, this::resetWholeTheme);
        addItem(edit, tr("Reset Manual Layout", "重置手动布局"), "control L", this::resetManualLayout);

        JMenu structure = menu(bar, tr("Structure", "结构"));
        addItem(structure, tr("New Structure…", "新建结构…"), null, this::actionNewStructure);
        addItem(structure, tr("Open Selected", "打开所选结构"), null, this::actionOpenSelected);
        addItem(structure, tr("Rename…", "重命名…"), null, this::actionRenameSelection);
        addItem(structure, tr("Duplicate", "创建副本"), null, this::actionDuplicateSelection);
        structure.addSeparator();
        addItem(structure, tr("Copy Theme to Collection", "复制主题到集合"), null, this::applyThemeToCollection);
        addItem(structure, tr("Reset Manual Layout", "重置手动布局"), null, this::resetManualLayout);
        structure.addSeparator();
        addItem(structure, tr("Export SVG…", "导出 SVG…"), null, this::actionExportSvg);
        addItem(structure, tr("Export Enchainer Script…", "导出 Enchainer 脚本…"), null, this::actionExportScript);
        structure.addSeparator();
        addItem(structure, tr("Delete", "删除"), null, this::actionDeleteSelection);

        JMenu view = menu(bar, tr("View", "视图"));
        addItem(view, tr("Zoom In", "放大"), "control EQUALS", () -> canvas.zoomIn());
        addItem(view, tr("Zoom Out", "缩小"), "control MINUS", () -> canvas.zoomOut());
        addItem(view, tr("Fit to Window", "适配窗口"), "control 0", () -> canvas.fitToView());
        addItem(view, tr("Actual Size (100%)", "实际大小 (100%)"), "control 1", () -> canvas.actualSize());
        view.addSeparator();
        addItem(view, tr("Select Tool", "选择工具"), null, () -> setCanvasTool(CanvasPanel.Tool.SELECT));
        addItem(view, tr("Move Tool", "移动工具"), null, () -> setCanvasTool(CanvasPanel.Tool.ROTATE));
        view.addSeparator();
        showBracketItem = new JCheckBoxMenuItem(tr("Show Bracket Notation Panel", "显示括号标记面板"));
        showBracketItem.setFont(Ui.font(12, Font.PLAIN));
        showBracketItem.setAccelerator(KeyStroke.getKeyStroke("control shift B"));
        showBracketItem.setSelected(bracketPanelVisible);
        showBracketItem.addActionListener(e -> setBracketPanelVisible(showBracketItem.isSelected()));
        view.add(showBracketItem);

        JMenu help = menu(bar, tr("Help", "帮助"));
        addItem(help, tr("Quick Start", "快速上手"), "F1", () -> actionHelpTab(0));
        addItem(help, tr("Mouse & Keyboard Shortcuts", "鼠标与键盘快捷键"), null, () -> actionHelpTab(1));
        addItem(help, tr("File Formats & Scope", "文件格式与范围"), null, () -> actionHelpTab(2));
        help.addSeparator();
        addItem(help, tr("About Enchainer", "关于 Enchainer"), null, () -> actionHelpTab(3));

        bar.add(Box.createHorizontalGlue());
        JMenu language = menu(bar, tr("Language", "语言"));
        language.setToolTipText(tr("Switch the interface language", "切换界面语言"));
        ButtonGroup group = new ButtonGroup();
        JRadioButtonMenuItem english = new JRadioButtonMenuItem("English", I18n.language() == I18n.Language.ENGLISH);
        JRadioButtonMenuItem chinese = new JRadioButtonMenuItem("中文", I18n.language() == I18n.Language.CHINESE);
        for (JRadioButtonMenuItem item : new JRadioButtonMenuItem[]{english, chinese}) {
            item.setFont(Ui.font(12, Font.PLAIN));
            group.add(item);
            language.add(item);
        }
        english.addActionListener(e -> setLanguage(I18n.Language.ENGLISH));
        chinese.addActionListener(e -> setLanguage(I18n.Language.CHINESE));
        bar.add(language);
        setJMenuBar(bar);
    }

    private JMenu menu(JMenuBar bar, String text) {
        JMenu m = new JMenu(text);
        m.setFont(Ui.font(12, Font.PLAIN));
        bar.add(m);
        return m;
    }

    private JMenuItem addItem(JMenu menu, String text, String accelerator, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.setFont(Ui.font(12, Font.PLAIN));
        if (accelerator != null) item.setAccelerator(KeyStroke.getKeyStroke(accelerator));
        item.addActionListener(_ -> action.run());
        menu.add(item);
        return item;
    }

    /**
     * Switches between English and Chinese and rebuilds the window in the new language.
     */
    public void setLanguage(I18n.Language language) {
        if (language == null || language == I18n.language()) return;
        I18n.setLanguage(language);
        java.util.Locale.setDefault(language.locale());
        // Re-install the look and feel defaults so FlatLaf's own resource bundle
        // (file chooser labels, option pane buttons, etc.) follows the new locale.
        Ui.setupLookAndFeel();
        HelpDialog.refreshLanguage();
        rebuildForLanguage();
    }

    private void rebuildForLanguage() {
        RnaStructure structure = currentStructure;
        Set<String> savedSelection = new LinkedHashSet<>(selection);
        CanvasPanel.Tool savedTool = canvas.getTool();
        String savedMode = canvas.getSelectionMode();
        boolean wasBracketVisible = bracketPanelVisible;
        int outerDivider = outerSplit.getDividerLocation();
        int rightDivider = rightSplit.getDividerLocation();
        int centerDivider = centerSplit.getDividerLocation();
        int width = getWidth();

        getContentPane().removeAll();
        setJMenuBar(null);
        structureDependent.clear();

        canvas = new CanvasPanel(this);
        projectPanel = new ProjectPanel(this);
        inspector = new InspectorPanel(this);
        bracketEditor = new BracketEditorPanel(this);
        buildUi();
        buildMenuBar();
        canvas.setTool(savedTool);
        canvas.setSelectionMode(savedMode);

        if (structure != null) {
            currentLayout = LayoutEngine.layout(structure);
            canvas.setStructure(structure, currentLayout, false);
        }
        if (wasBracketVisible) {
            centerSplit.setBottomComponent(bracketEditor);
            bracketPanelVisible = true;
        } else {
            bracketPanelVisible = false;
        }
        projectPanel.refresh();
        if (structure != null) projectPanel.selectStructure(structure);
        bracketEditor.reload(true);
        selection.clear();
        selection.addAll(savedSelection);
        canvas.setSelection(selection);
        inspector.refresh(true);
        updateTitle();
        updateHistoryState();
        updateToolbarState();
        updateToolButtonStyles();
        updateBracketToggleStyle();
        dividersInitialized = false;
        validate();
        if (wasBracketVisible) {
            centerSplit.setDividerLocation(Math.max(120, centerDivider > 0 ? centerDivider : (int) (getHeight() * 0.62)));
        }
        if (width > 0) {
            outerSplit.setDividerLocation(Math.max(200, Math.clamp(getWidth() - 700, 200, outerDivider > 0 ? outerDivider : 270)));
            rightSplit.setDividerLocation(Math.max(300, rightDivider > 0 ? rightDivider : getWidth() - 360));
            dividersInitialized = true;
        } else {
            SwingUtilities.invokeLater(this::initializeDividers);
        }
        SwingUtilities.invokeLater(() -> {
            if (structure != null) canvas.fitToView();
        });
        setStatus(tr("Language switched to English.", "界面语言已切换为中文。"));
        revalidate();
        repaint();
    }

    // ================================================================== app state accessors / host callbacks

    public Project project() {
        return project;
    }

    @Override
    public RnaStructure currentStructure() {
        return currentStructure;
    }

    @Override
    public Set<String> selection() {
        return Collections.unmodifiableSet(selection);
    }

    @Override
    public void setSelection(Set<String> keys) {
        selection.clear();
        if (keys != null) selection.addAll(keys);
        lastThemeCoalesceKey = null;
        canvas.setSelection(selection);
        inspector.refresh(false);
    }

    @Override
    public void setStatus(String text) {
        if (statusLabel != null) {
            statusLabel.setText(text == null ? "" : text);
            statusLabel.setToolTipText(text);
        }
    }

    @Override
    public void beginLayoutGesture() {
        if (currentStructure != null) currentStructure.recordLayoutUndo();
    }

    @Override
    public void previewLayout(LayoutModel model) {
        if (currentStructure == null) return;
        currentStructure.setLayoutModel(model);
        currentLayout = LayoutEngine.layout(currentStructure);
        canvas.setLayout(currentLayout);
    }

    @Override
    public void finishLayoutGesture() {
        lastThemeCoalesceKey = null;
        markDirty(true);
        inspector.refresh(false);
        updateHistoryState();
    }

    private void markDirty(boolean value) {
        dirty = value;
        updateTitle();
    }

    private void updateTitle() {
        String projectName = project == null ? tr("Untitled project", "未命名项目") : project.name();
        String suffix = dirty ? tr("  •  modified", "  •  已修改") : "";
        String current = currentStructure == null ? "" : "  —  " + currentStructure.name();
        setTitle("Enchainer  ·  " + projectName + current + suffix);
    }

    private void openFirstStructure(boolean fit) {
        RnaStructure first = firstStructure(project);
        if (first != null) {
            activeCollection = project.collectionOf(first);
            openStructure(first, fit);
        } else {
            currentStructure = null;
            currentLayout = null;
            selection.clear();
            canvas.setSelection(selection);
            canvas.setStructure(null, null, false);
            projectPanel.selectStructure(null);
            bracketEditor.reload(true);
            inspector.refresh(true);
            updateTitle();
            updateHistoryState();
            updateToolbarState();
            setStatus(tr("This project has no structures yet. Create one with Ctrl+N or import RNA structure files.", "该项目中还没有结构。可按 Ctrl+N 新建，或导入 RNA 结构文件。"));
        }
    }

    private RnaStructure firstStructure(Project p) {
        for (StructureCollection c : p.collections()) {
            if (!c.structures().isEmpty()) return c.structures().getFirst();
        }
        return null;
    }

    private void openStructure(RnaStructure s, boolean fit) {
        if (s == null) {
            openFirstStructure(fit);
            return;
        }
        currentStructure = s;
        StructureCollection owner = project.collectionOf(s);
        if (owner != null) activeCollection = owner;
        selection.clear();
        lastThemeCoalesceKey = null;
        currentLayout = LayoutEngine.layout(s);
        canvas.setSelection(selection);
        canvas.setStructure(s, currentLayout, fit);
        projectPanel.selectStructure(s);
        bracketEditor.reload(true);
        inspector.refresh(true);
        updateTitle();
        updateHistoryState();
        updateToolbarState();
    }

    /**
     * Called by the project tree when the user picks a structure.
     */
    public void onTreeStructureSelected(RnaStructure s) {
        activeCollection = project.collectionOf(s);
        if (s != currentStructure) openStructure(s, true);
        else updateToolbarState();
    }

    public void onTreeCollectionSelected(StructureCollection c) {
        activeCollection = c;
        setStatus(tr("Active collection: " + c.name() + " · " + c.structures().size() + " structures. New and imported structures go here.", "当前集合：" + c.name() + " · " + c.structures().size() + " 个结构。新建和导入的结构将进入此集合。"));
    }

    public void onTreeProjectSelected() {
        if (currentStructure != null) activeCollection = project.collectionOf(currentStructure);
        else if (activeCollection == null && !project.collections().isEmpty())
            activeCollection = project.collections().getFirst();
        setStatus(tr("Project: " + project.name() + " · " + project.collections().size() + " collections · " + project.structureCount() + " structures.", "项目：" + project.name() + " · " + project.collections().size() + " 个集合 · " + project.structureCount() + " 个结构。"));
    }

    // ================================================================== theme editing

    /**
     * Applies one sparse style patch to the current scope. {@code coalesceKey}
     * groups consecutive slider events from one drag into a single undo step.
     */
    public void applyStylePatch(StylePatch patch, String coalesceKey, boolean autoContrastLabel) {
        RnaStructure s = currentStructure;
        if (s == null || patch == null) return;
        if (autoContrastLabel && patch.fill != null && patch.label == null) {
            patch.label = Theme.contrastText(patch.fill);
        }
        boolean record = coalesceKey == null || !coalesceKey.equals(lastThemeCoalesceKey);
        if (record) s.recordThemeUndo();
        Theme theme = s.theme().copy();
        List<String> keys = s.index().styleKeysForSelection(selection);
        if (keys.isEmpty()) {
            theme.applyGlobal(patch);
        } else {
            for (String key : keys) theme.setOverride(key, patch);
        }
        s.setTheme(theme);
        lastThemeCoalesceKey = coalesceKey;
        markDirty(true);
        canvas.repaint();
        updateHistoryState();
    }

    public void applyPreset(String presetName) {
        RnaStructure s = currentStructure;
        if (s == null) return;
        s.recordThemeUndo();
        Theme theme = s.theme().copy();
        ThemeFactory.applyPreset(theme, s.index(), presetName);
        s.setTheme(theme);
        lastThemeCoalesceKey = null;
        markDirty(true);
        canvas.repaint();
        inspector.refresh(false);
        updateHistoryState();
        setStatus(tr("Applied the " + theme.presetName() + " preset to “" + s.name() + "”. The selection is preserved; edits now target the selection.", "已将 " + theme.presetName() + " 预设应用到 “" + s.name() + "”。当前选择保持不变；编辑将作用于所选对象。"));
    }

    public void resetStyleScope() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        s.recordThemeUndo();
        Theme theme = s.theme().copy();
        List<String> keys = s.index().styleKeysForSelection(selection);
        if (keys.isEmpty()) {
            ThemeFactory.applyPreset(theme, s.index(), theme.presetName());
        } else {
            for (String key : keys) ThemeFactory.restoreRegionStyle(theme, s.index(), key);
        }
        s.setTheme(theme);
        lastThemeCoalesceKey = null;
        markDirty(true);
        canvas.repaint();
        inspector.refresh(false);
        updateHistoryState();
        setStatus(keys.isEmpty() ? tr("Theme reset to its preset for the whole structure.", "整个结构的主题已重置为预设。") : tr("Selection style reset to the underlying region / preset colours.", "所选样式已重置为区域或预设样式。"));
    }

    private void resetWholeTheme() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        s.recordThemeUndo();
        Theme theme = s.theme().copy();
        ThemeFactory.applyPreset(theme, s.index(), theme.presetName());
        s.setTheme(theme);
        lastThemeCoalesceKey = null;
        markDirty(true);
        canvas.repaint();
        inspector.refresh(false);
        updateHistoryState();
        setStatus(tr("Theme reset to the " + theme.presetName() + " preset.", "主题已重置为 " + theme.presetName() + " 预设。"));
    }

    public void applyThemeToCollection() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        StructureCollection collection = project.collectionOf(s);
        if (collection == null) return;
        int copied = 0;
        for (RnaStructure target : collection.structures()) {
            if (target == s) continue;
            target.recordThemeUndo();
            Theme theme = s.theme().copy();
            ThemeFactory.ensureRegionStyles(theme, target.index());
            target.setTheme(theme);
            copied++;
        }
        if (copied == 0) {
            setStatus(tr("This collection has no other structures to receive the theme.", "该集合中没有其他结构可接收此主题。"));
            return;
        }
        markDirty(true);
        inspector.refresh(false);
        updateHistoryState();
        setStatus(tr("Copied the theme of “" + s.name() + "” to " + copied + " other structure" + (copied == 1 ? "" : "s") + " in “" + collection.name() + "”.", "已将 “" + s.name() + "” 的主题复制到 “" + collection.name() + "” 中的另外 " + copied + " 个结构。"));
    }

    public void undoTheme() {
        RnaStructure s = currentStructure;
        if (s == null || !s.undoTheme()) return;
        lastThemeCoalesceKey = null;
        markDirty(true);
        canvas.repaint();
        inspector.refresh(false);
        updateHistoryState();
        setStatus(tr("Undid the last theme edit.", "已撤销上一次主题编辑。"));
    }

    public void redoTheme() {
        RnaStructure s = currentStructure;
        if (s == null || !s.redoTheme()) return;
        lastThemeCoalesceKey = null;
        markDirty(true);
        canvas.repaint();
        inspector.refresh(false);
        updateHistoryState();
        setStatus(tr("Redid the theme edit.", "已重做主题编辑。"));
    }

    // ================================================================== layout editing

    public void resetManualLayout() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        if (!s.layoutModel().isEmpty()) {
            s.recordLayoutUndo();
            s.setLayoutModel(new LayoutModel());
        }
        currentLayout = LayoutEngine.layout(s);
        canvas.setLayout(currentLayout);
        canvas.fitToView();
        lastThemeCoalesceKey = null;
        markDirty(true);
        inspector.refresh(false);
        updateHistoryState();
        setStatus(tr("Manual rotations cleared. The automatic layout has been re-applied and fitted.", "已清除手动旋转，重新应用自动布局并适配视图。"));
    }

    private void editLayout(java.util.function.Consumer<LayoutModel> mutator, String successMessage) {
        RnaStructure s = currentStructure;
        if (s == null) return;
        s.recordLayoutUndo();
        LayoutModel model = s.layoutModel().copy();
        mutator.accept(model);
        s.setLayoutModel(model);
        currentLayout = LayoutEngine.layout(s);
        canvas.setLayout(currentLayout);
        lastThemeCoalesceKey = null;
        markDirty(true);
        inspector.refresh(false);
        updateHistoryState();
        setStatus(successMessage);
    }

    private record RotationTarget(boolean helix, int id, double angle) {
    }

    private RotationTarget rotationTarget(RnaStructure s, Set<String> keys) {
        if (keys.isEmpty()) return null;
        StructureIndex index = s.index();
        Integer helixId = null;
        Integer junctionId = null;
        for (String key : keys) {
            if (key.indexOf(':') < 0) continue;
            String type = key.substring(0, key.indexOf(':'));
            int id;
            try {
                id = Integer.parseInt(key.substring(key.indexOf(':') + 1));
            } catch (NumberFormatException ex) {
                continue;
            }
            if ("BR".equals(type) || "H".equals(type)) {
                helixId = id;
                break;
            }
            if ("J".equals(type)) {
                junctionId = id;
                break;
            }
        }
        if (helixId == null && junctionId == null) {
            StructureIndex.SelectionData data = index.resolveSelection(keys);
            if (data.residues.isEmpty()) return null;
            int residue = data.residues.iterator().next();
            int h = index.helixOfResidue(residue);
            if (h >= 0) helixId = h;
            else junctionId = index.junctionOfResidue(residue);
        }
        if (helixId != null && helixId >= 0 && helixId < index.helices().size()) {
            return new RotationTarget(true, helixId, s.layoutModel().helixAngle(helixId));
        }
        if (junctionId != null && junctionId >= 0 && junctionId < index.junctions().size() && !index.junction(junctionId).childHelices.isEmpty()) {
            return new RotationTarget(false, junctionId, s.layoutModel().junctionAngle(junctionId));
        }
        return null;
    }

    public void rotateSelection(double delta) {
        RnaStructure s = currentStructure;
        if (s == null) return;
        RotationTarget target = rotationTarget(s, selection);
        if (target == null) {
            setStatus(tr("Select a helix, branch, junction or paired residue first.", "请先选择螺旋、分支、连接区或已配对残基。"));
            return;
        }
        if (target.helix) {
            editLayout(m -> m.addHelixAngle(target.id, delta), tr("Rotated helix branch H", "已旋转螺旋分支 H") + target.id + tr(" by ", " ") + signed(delta) + "°。");
        } else {
            editLayout(m -> m.addJunctionAngle(target.id, delta), tr("Rotated the branches of junction J", "已旋转连接区 J") + target.id + tr(" by ", " 的分支 ") + signed(delta) + "°。");
        }
    }

    public void resetSelectionRotation() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        RotationTarget target = rotationTarget(s, selection);
        if (target == null || Math.abs(target.angle) < 1e-6) return;
        if (target.helix)
            editLayout(m -> m.setHelixAngle(target.id, 0), tr("Reset helix branch H" + target.id + " to its automatic angle.", "螺旋分支 H" + target.id + " 已重置为自动角度。"));
        else
            editLayout(m -> m.setJunctionAngle(target.id, 0), tr("Reset junction J" + target.id + " to its automatic angle.", "连接区 J" + target.id + " 已重置为自动角度。"));
    }

    /**
     * Junction whose ring size the current selection addresses, or -1.
     */
    public int selectedRingJunctionId() {
        RnaStructure s = currentStructure;
        if (s == null || selection.isEmpty()) return -1;
        StructureIndex index = s.index();
        for (String key : selection) {
            if (key == null || key.indexOf(':') < 0) continue;
            String type = key.substring(0, key.indexOf(':'));
            int id;
            try {
                id = Integer.parseInt(key.substring(key.indexOf(':') + 1));
            } catch (NumberFormatException ex) {
                continue;
            }
            switch (type) {
                case "J" -> {
                    if (id >= 0 && id < index.junctions().size()) return id;
                }
                case "H", "BR" -> {
                    if (id >= 0 && id < index.helices().size()) return index.helix(id).parentJunctionId;
                }
                case "R", "P" -> {
                    if (id < 0 || id >= index.length()) continue;
                    int h = index.helixOfResidue(id);
                    if (h >= 0) return index.helix(h).parentJunctionId;
                    int j = index.junctionOfResidue(id);
                    if (j >= 0) return j;
                }
                default -> {
                }
            }
        }
        return -1;
    }

    /**
     * Live preview while the ring-size slider is dragged (undo is recorded once by the caller).
     */
    public void previewRingScale(double scale) {
        RnaStructure s = currentStructure;
        if (s == null) return;
        int junctionId = selectedRingJunctionId();
        if (junctionId < 0) return;
        LayoutModel model = s.layoutModel().copy();
        model.setJunctionScale(junctionId, scale);
        previewLayout(model);
    }

    public void resizeSelectionRing(double scale) {
        RnaStructure s = currentStructure;
        if (s == null) return;
        int junctionId = selectedRingJunctionId();
        if (junctionId < 0) {
            setStatus(tr("Select a junction, loop, helix or residue first to resize its ring.", "请先选择连接区、圆环、螺旋或残基，再调整圆环大小。"));
            return;
        }
        editLayout(m -> m.setJunctionScale(junctionId, scale), tr("Ring J" + junctionId + " size set to " + Math.round(scale * 100) + "%.", "圆环 J" + junctionId + " 大小已设为 " + Math.round(scale * 100) + "%。"));
    }

    public void resetSelectionRing() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        int junctionId = selectedRingJunctionId();
        if (junctionId < 0) return;
        if (Math.abs(s.layoutModel().junctionScale(junctionId) - 1.0) < 1e-9) return;
        editLayout(m -> m.setJunctionScale(junctionId, 1.0), tr("Reset junction J" + junctionId + " to its automatic ring size.", "连接区 J" + junctionId + " 已重置为自动圆环大小。"));
    }

    public void undoLayout() {
        RnaStructure s = currentStructure;
        if (s == null || !s.undoLayout()) return;
        currentLayout = LayoutEngine.layout(s);
        canvas.setLayout(currentLayout);
        lastThemeCoalesceKey = null;
        markDirty(true);
        inspector.refresh(false);
        updateHistoryState();
        setStatus(tr("Undid the last layout move.", "已撤销上一次布局操作。"));
    }

    public void redoLayout() {
        RnaStructure s = currentStructure;
        if (s == null || !s.redoLayout()) return;
        currentLayout = LayoutEngine.layout(s);
        canvas.setLayout(currentLayout);
        lastThemeCoalesceKey = null;
        markDirty(true);
        inspector.refresh(false);
        updateHistoryState();
        setStatus(tr("Redid the layout move.", "已重做布局操作。"));
    }

    private static String signed(double value) {
        return String.format(Locale.ROOT, "%+.1f", value);
    }

    // ================================================================== canvas tools / bracket panel

    private void setCanvasTool(CanvasPanel.Tool tool) {
        canvas.setTool(tool);
        updateToolButtonStyles();
        setStatus(tool == CanvasPanel.Tool.ROTATE ? tr("Move tool active. Left-drag to move the whole canvas; use the Layout tab for rotation and ring size.", "移动工具已启用。按住鼠标左键拖拽可移动整个画布；旋转和圆环大小请使用“布局”标签页。") : tr("Select tool active. Click a residue repeatedly to climb to its pair, helix, junction and branch, or drag to box-select multiple bases.", "选择工具已启用。重复点击残基可按 碱基对、螺旋、连接区、分支 逐级选择，也可拖拽框选多个碱基。"));
    }

    private void updateToolButtonStyles() {
        if (selectButton == null || moveButton == null) return;
        boolean select = canvas.getTool() == CanvasPanel.Tool.SELECT;
        selectButton.setFont(Ui.font(12, select ? Font.BOLD : Font.PLAIN));
        selectButton.setIcon(Icons.of("select", 15, select ? Ui.ACCENT : Ui.TEXT_SOFT));
        selectButton.putClientProperty(FlatClientProperties.STYLE, select ? "arc: 10; borderWidth: 1; borderColor: #B9E1DB; background: #E6F4F1; foreground: #0F5F58; hoverBackground: #D7EFEA; pressedBackground: #C7E7E1; margin: 6,10,6,10;" : "arc: 10; borderWidth: 1; borderColor: #E2E8F0; background: #FFFFFF; foreground: #475569; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; margin: 6,10,6,10;");
        moveButton.setFont(Ui.font(12, select ? Font.PLAIN : Font.BOLD));
        moveButton.setIcon(Icons.of("rotate", 15, select ? Ui.TEXT_SOFT : Ui.ACCENT));
        moveButton.putClientProperty(FlatClientProperties.STYLE, !select ? "arc: 10; borderWidth: 1; borderColor: #B9E1DB; background: #E6F4F1; foreground: #0F5F58; hoverBackground: #D7EFEA; pressedBackground: #C7E7E1; margin: 6,10,6,10;" : "arc: 10; borderWidth: 1; borderColor: #E2E8F0; background: #FFFFFF; foreground: #475569; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; margin: 6,10,6,10;");
        selectButton.repaint();
        moveButton.repaint();
    }

    private void updateBracketToggleStyle() {
        if (bracketToggleButton == null) return;
        bracketToggleButton.putClientProperty(FlatClientProperties.STYLE, bracketPanelVisible ? "arc: 10; borderWidth: 1; borderColor: #B9E1DB; background: #E6F4F1; foreground: #0F5F58; hoverBackground: #D7EFEA; pressedBackground: #C7E7E1; margin: 5,10,5,10;" : "arc: 10; borderWidth: 1; borderColor: #E2E8F0; background: #FFFFFF; foreground: #475569; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; margin: 5,10,5,10;");
        bracketToggleButton.setFont(Ui.font(12, bracketPanelVisible ? Font.BOLD : Font.PLAIN));
        bracketToggleButton.setIcon(Icons.of("edit", 15, bracketPanelVisible ? Ui.ACCENT : Ui.TEXT_SOFT));
        bracketToggleButton.repaint();
    }

    public void setBracketPanelVisible(boolean visible) {
        if (bracketPanelVisible == visible) return;
        if (!visible) {
            if (centerSplit.getHeight() > 0) {
                double loc = centerSplit.getDividerLocation();
                bracketDividerFraction = Math.clamp(loc / Math.max(1.0, centerSplit.getHeight()), 0.35, 0.9);
            }
            centerSplit.setBottomComponent(null);
            bracketPanelVisible = false;
            setStatus(tr("Bracket notation panel hidden. Use Ctrl+Shift+B or the View menu to show it.", "括号标记面板已隐藏。可按 Ctrl+Shift+B 或通过“视图”菜单重新显示。"));
        } else {
            centerSplit.setBottomComponent(bracketEditor);
            bracketPanelVisible = true;
            centerSplit.revalidate();
            SwingUtilities.invokeLater(() -> {
                int h = centerSplit.getHeight();
                if (h > 0)
                    centerSplit.setDividerLocation(Math.max(280, Math.min(h - 150, (int) Math.round(h * bracketDividerFraction))));
                bracketEditor.reload(true);
            });
            setStatus(tr("Bracket notation panel shown.", "括号标记面板已显示。"));
        }
        if (showBracketItem != null) showBracketItem.setSelected(visible);
        updateBracketToggleStyle();
        revalidate();
        repaint();
    }

    /**
     * Called by BracketEditorPanel after sequence/pairing were updated successfully.
     */
    public void bracketEdited() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        selection.clear();
        lastThemeCoalesceKey = null;
        currentLayout = LayoutEngine.layout(s);
        canvas.setSelection(selection);
        canvas.setStructure(s, currentLayout, true);
        markDirty(true);
        projectPanel.refresh();
        projectPanel.selectStructure(s);
        inspector.refresh(true);
        updateHistoryState();
        updateTitle();
    }

    public void selectFromAnalysis(String key) {
        setCanvasTool(CanvasPanel.Tool.SELECT);
        Set<String> keys = new LinkedHashSet<>();
        keys.add(key);
        setSelection(keys);
        setStatus(tr("Selected " + key + " from the analysis inventory. It is highlighted on the canvas; use the Style tab to edit it.", "已从分析列表选择 " + key + "，并在画布中高亮。可在“样式”标签页中编辑。"));
    }

    // ================================================================== history / toolbar state

    private void updateHistoryState() {
        RnaStructure s = currentStructure;
        boolean has = s != null;
        if (undoThemeItem != null) {
            undoThemeItem.setEnabled(has && s.canUndoTheme());
            redoThemeItem.setEnabled(has && s.canRedoTheme());
            undoLayoutItem.setEnabled(has && s.canUndoLayout());
            redoLayoutItem.setEnabled(has && s.canRedoLayout());
        }
        if (undoThemeButton != null) {
            undoThemeButton.setEnabled(has && s.canUndoTheme());
            redoThemeButton.setEnabled(has && s.canRedoTheme());
        }
    }

    private void updateToolbarState() {
        boolean has = currentStructure != null;
        for (java.awt.Component c : structureDependent) c.setEnabled(has);
    }

    // ================================================================== project actions

    public void actionNewStructure() {
        openNewStructureDialog();
    }

    private void openNewStructureDialog() {
        StructureCollection target = activeCollection;
        if (target == null) {
            target = project.collections().isEmpty() ? project.addCollection(tr("My workspace", "我的工作区")) : project.collections().getFirst();
            activeCollection = target;
        }
        String defaultName = Project.uniqueStructureName(target, tr("New RNA", "新建 RNA"));
        NewStructureDialog dialog = new NewStructureDialog(this, project, target, defaultName);
        dialog.setVisible(true);
        NewStructureDialog.Result result = dialog.result();
        if (result == null) return;
        StructureCollection collection = result.collection() == null ? target : result.collection();
        try {
            RnaStructure s = RnaStructure.create(Project.uniqueStructureName(collection, result.name()), result.sequence(), result.bracket());
            s.setSourceFormat(tr("Bracket notation", "点括号"));
            collection.add(s);
            activeCollection = collection;
            projectPanel.refresh();
            markDirty(true);
            openStructure(s, true);
            projectPanel.selectStructure(s);
            setStatus(tr("Created “" + s.name() + "” in “" + collection.name() + "”.", "已在 “" + collection.name() + "” 中创建 “" + s.name() + "”。"));
        } catch (IllegalArgumentException ex) {
            showError(tr("Could not create structure", "无法创建结构"), ex.getMessage());
        }
    }

    public void actionNewCollection() {
        String base = tr("New collection", "新建集合");
        Object input = JOptionPane.showInputDialog(this, tr("Collection name:", "集合名称："), tr("New collection", "新建集合"), JOptionPane.PLAIN_MESSAGE, null, null, base);
        if (input == null) return;
        String name = input.toString().trim();
        if (name.isEmpty()) return;
        if (project.collections().stream().anyMatch(c -> c.name().equalsIgnoreCase(name))) {
            showError(tr("Duplicate collection", "集合重名"), tr("A collection named “" + name + "” already exists.", "名为 “" + name + "” 的集合已存在。"));
            return;
        }
        activeCollection = project.addCollection(name);
        projectPanel.refresh();
        markDirty(true);
        setStatus(tr("Created collection “" + name + "” and made it the target for new and imported structures.", "已创建集合 “" + name + "”，并将其设为新建和导入结构的目标集合。"));
    }

    public void actionOpenSelected() {
        RnaStructure s = projectPanel.selectedStructure();
        if (s != null) openStructure(s, true);
    }

    public void actionRenameSelection() {
        Object selected = projectPanel.selectedObject();
        if (selected instanceof RnaStructure s) {
            Object input = JOptionPane.showInputDialog(this, tr("Structure name:", "结构名称："), s.name());
            if (input == null) return;
            String name = input.toString().trim();
            if (name.isEmpty()) return;
            StructureCollection c = project.collectionOf(s);
            if (c != null && c.structures().stream().anyMatch(o -> o != s && o.name().equalsIgnoreCase(name))) {
                showError(tr("Duplicate structure name", "结构重名"), tr("Another structure in this collection is already called “" + name + "”.", "该集合中已有另一个名为 “" + name + "” 的结构。"));
                return;
            }
            s.setName(name);
            markDirty(true);
            projectPanel.refresh();
            projectPanel.selectStructure(s);
            canvas.repaint();
            updateTitle();
            setStatus(tr("Renamed structure to “" + name + "”.", "结构已重命名为 “" + name + "”。"));
        } else if (selected instanceof StructureCollection c) {
            Object input = JOptionPane.showInputDialog(this, tr("Collection name:", "集合名称："), c.name());
            if (input == null) return;
            String name = input.toString().trim();
            if (name.isEmpty()) return;
            if (project.collections().stream().anyMatch(o -> o != c && o.name().equalsIgnoreCase(name))) {
                showError(tr("Duplicate collection name", "集合重名"), tr("Another collection is already called “" + name + "”.", "已有另一个名为 “" + name + "” 的集合。"));
                return;
            }
            c.setName(name);
            markDirty(true);
            projectPanel.refresh();
            setStatus(tr("Renamed collection to “" + name + "”.", "集合已重命名为 “" + name + "”。"));
        } else {
            Object input = JOptionPane.showInputDialog(this, tr("Project name:", "项目名称："), project.name());
            if (input == null) return;
            String name = input.toString().trim();
            if (name.isEmpty()) return;
            project.setName(name);
            markDirty(true);
            projectPanel.refresh();
            updateTitle();
            setStatus(tr("Renamed project to “" + name + "”.", "项目已重命名为 “" + name + "”。"));
        }
    }

    public void actionDuplicateSelection() {
        RnaStructure s = projectPanel.selectedStructure();
        if (s == null) s = currentStructure;
        if (s == null) return;
        StructureCollection c = project.collectionOf(s);
        if (c == null) return;
        RnaStructure copy = s.duplicate(Project.uniqueStructureName(c, s.name() + tr(" copy", " 副本")));
        c.add(copy);
        activeCollection = c;
        projectPanel.refresh();
        markDirty(true);
        openStructure(copy, true);
        projectPanel.selectStructure(copy);
        setStatus(tr("Duplicated “" + s.name() + "” as “" + copy.name() + "” (theme and layout included).", "已创建 “" + s.name() + "” 的副本 “" + copy.name() + "”（包含主题和布局）。"));
    }

    public void actionDeleteSelection() {
        Object selected = projectPanel.selectedObject();
        if (selected instanceof RnaStructure s) {
            StructureCollection c = project.collectionOf(s);
            if (c == null) return;
            int answer = JOptionPane.showConfirmDialog(this, tr("Delete structure “" + s.name() + "” from “" + c.name() + "”?\nThis cannot be undone.", "要从 “" + c.name() + "” 中删除结构 “" + s.name() + "” 吗？\n此操作无法撤销。"), tr("Delete structure", "删除结构"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) return;
            c.remove(s);
            markDirty(true);
            projectPanel.refresh();
            if (s == currentStructure) {
                RnaStructure next = !c.structures().isEmpty() ? c.structures().getFirst() : firstStructure(project);
                if (next != null) openStructure(next, true);
                else openFirstStructure(true);
            }
            updateTitle();
            setStatus(tr("Deleted structure “" + s.name() + "”.", "已删除结构 “" + s.name() + "”。"));
        } else if (selected instanceof StructureCollection c) {
            int count = c.structures().size();
            int answer = JOptionPane.showConfirmDialog(this, tr("Delete collection “" + c.name() + "”" + (count > 0 ? " and its " + count + " structures" : "") + "?\nThis cannot be undone.", "要删除集合 “" + c.name() + "”" + (count > 0 ? " 及其中的 " + count + " 个结构" : "") + " 吗？\n此操作无法撤销。"), tr("Delete collection", "删除集合"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) return;
            boolean removedCurrent = c.structures().contains(currentStructure);
            project.collections().remove(c);
            if (activeCollection == c)
                activeCollection = project.collections().isEmpty() ? null : project.collections().getFirst();
            markDirty(true);
            projectPanel.refresh();
            if (removedCurrent) openFirstStructure(true);
            else projectPanel.selectStructure(currentStructure);
            updateTitle();
            setStatus(tr("Deleted collection “" + c.name() + "”.", "已删除集合 “" + c.name() + "”。"));
        }
    }

    // ================================================================== import

    public void actionImportFiles() {
        StructureCollection target = activeCollection;
        if (target == null) {
            target = project.collections().isEmpty() ? project.addCollection(tr("Imported structures", "导入的结构")) : project.collections().getFirst();
            activeCollection = target;
        }
        JFileChooser chooser = newChooser();
        chooser.setDialogTitle(tr("Import RNA structures", "导入 RNA 结构"));
        chooser.setMultiSelectionEnabled(true);
        chooser.setFileFilter(new FileNameExtensionFilter(tr("RNA structures (", "RNA 结构 (") + String.join(", ", StructureParser.SUPPORTED_EXTENSIONS) + ")", StructureParser.SUPPORTED_EXTENSIONS.toArray(String[]::new)));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter(tr("All files", "所有文件"), "*.*"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File[] files = chooser.getSelectedFiles();
        if (files == null || files.length == 0) {
            if (chooser.getSelectedFile() != null) files = new File[]{chooser.getSelectedFile()};
            else return;
        }
        lastDirectory = chooser.getCurrentDirectory().toPath();
        List<Path> paths = new ArrayList<>();
        for (File f : files) paths.add(f.toPath());
        List<String> errors = new ArrayList<>();
        List<RnaStructure> imported = importIntoCollection(target, paths, errors);
        finishImport(imported, errors, tr("Imported " + imported.size() + " structure" + (imported.size() == 1 ? "" : "s") + " into “" + target.name() + "”.", "已导入 " + imported.size() + " 个结构到 “" + target.name() + "”。"));
    }

    public void actionImportFolder() {
        JFileChooser chooser = newChooser();
        chooser.setDialogTitle(tr("Import folder as collections", "按文件夹导入为集合"));
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File selected = chooser.getSelectedFile();
        if (selected == null) return;
        lastDirectory = chooser.getCurrentDirectory().toPath();
        Path rootDir = selected.toPath();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        List<String> errors = new ArrayList<>();
        List<RnaStructure> imported = new ArrayList<>();
        Map<StructureCollection, List<Path>> groups = new LinkedHashMap<>();
        try {
            List<Path> top = new ArrayList<>();
            try (Stream<Path> stream = Files.list(rootDir)) {
                stream.sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT))).forEach(top::add);
            }
            List<Path> rootFiles = new ArrayList<>();
            for (Path p : top) if (Files.isRegularFile(p) && StructureParser.isSupportedFile(p)) rootFiles.add(p);
            if (!rootFiles.isEmpty()) {
                String base = rootDir.getFileName() == null ? tr("Imported", "导入") : rootDir.getFileName().toString();
                groups.put(project.addCollection(Project.uniqueCollectionName(project, base)), rootFiles);
            }
            for (Path p : top) {
                if (!Files.isDirectory(p) || p.getFileName().toString().startsWith(".")) continue;
                List<Path> files = new ArrayList<>();
                try (Stream<Path> stream = Files.walk(p)) {
                    stream.filter(Files::isRegularFile).filter(StructureParser::isSupportedFile).sorted().forEach(files::add);
                }
                if (!files.isEmpty()) {
                    String base = p.getFileName().toString();
                    groups.put(project.addCollection(Project.uniqueCollectionName(project, base)), files);
                }
            }
            if (groups.isEmpty()) {
                setCursor(Cursor.getDefaultCursor());
                JOptionPane.showMessageDialog(this, tr("No supported structure files were found in that folder.\nSupported: " + String.join(", ", StructureParser.SUPPORTED_EXTENSIONS), "该文件夹中没有找到受支持的结构文件。\n支持的扩展名：" + String.join(", ", StructureParser.SUPPORTED_EXTENSIONS)), tr("Nothing to import", "没有可导入的内容"), JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            for (Map.Entry<StructureCollection, List<Path>> group : groups.entrySet()) {
                List<RnaStructure> added = importIntoCollection(group.getKey(), group.getValue(), errors);
                if (added.isEmpty()) {
                    project.collections().remove(group.getKey());
                    if (activeCollection == group.getKey()) activeCollection = null;
                } else {
                    imported.addAll(added);
                }
            }
            if (activeCollection == null && !project.collections().isEmpty())
                activeCollection = project.collections().getFirst();
        } catch (IOException ex) {
            errors.add(rootDir + ": " + ex.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
        finishImport(imported, errors, tr("Imported " + imported.size() + " structure" + (imported.size() == 1 ? "" : "s") + " from " + groups.size() + " folder group" + (groups.size() == 1 ? "" : "s") + ".", "已从 " + groups.size() + " 个文件夹分组导入 " + imported.size() + " 个结构。"));
    }

    private List<RnaStructure> importIntoCollection(StructureCollection collection, List<Path> files, List<String> errors) {
        List<RnaStructure> imported = new ArrayList<>();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            for (Path file : files) {
                try {
                    List<RnaStructure> parsed = StructureParser.parseFile(file);
                    for (RnaStructure s : parsed) {
                        s.setName(Project.uniqueStructureName(collection, s.name()));
                        collection.add(s);
                        imported.add(s);
                    }
                } catch (Exception ex) {
                    String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                    errors.add(file.getFileName() + ": " + message);
                }
            }
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
        return imported;
    }

    private void finishImport(List<RnaStructure> imported, List<String> errors, String summary) {
        if (!imported.isEmpty()) {
            activeCollection = project.collectionOf(imported.getFirst());
            projectPanel.refresh();
            markDirty(true);
            openStructure(imported.getFirst(), true);
            projectPanel.selectStructure(imported.getFirst());
            setStatus(summary + (errors.isEmpty() ? "" : tr(" " + errors.size() + " file(s) failed.", " " + errors.size() + " 个文件失败。")));
        } else {
            setStatus(tr("Import failed: no structures were added.", "导入失败：没有添加任何结构。"));
        }
        if (!errors.isEmpty()) {
            String title = imported.isEmpty() ? tr("Import failed", "导入失败") : tr("Some files could not be imported", "部分文件无法导入");
            showTextDialog(title, String.join("\n", errors), imported.isEmpty());
        }
    }

    // ================================================================== project file actions

    public void actionNewProject() {
        if (!confirmDiscardOrSave(tr("creating a new project", "创建新项目"))) return;
        Project fresh = new Project(tr("Untitled project", "未命名项目"));
        fresh.addCollection(tr("My workspace", "我的工作区"));
        project = fresh;
        projectFile = null;
        dirty = false;
        activeCollection = fresh.collections().getFirst();
        selection.clear();
        lastThemeCoalesceKey = null;
        projectPanel.refresh();
        openFirstStructure(true);
        projectPanel.refresh();
        updateTitle();
        setStatus(tr("Created a new empty project. Use New structure or Import to add RNA 2Ds.", "已创建新的空项目。可使用“新建结构”或“导入”添加 RNA 二维结构。"));
    }

    public void actionOpenProject() {
        if (!confirmDiscardOrSave(tr("opening another project", "打开其他项目"))) return;
        JFileChooser chooser = projectChooser(tr("Open Enchainer project", "打开 Enchainer 工程"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (file == null) return;
        lastDirectory = chooser.getCurrentDirectory().toPath();
        try {
            project = ProjectStore.load(file.toPath());
            projectFile = file.toPath();
            dirty = false;
            activeCollection = project.collections().isEmpty() ? null : project.collections().getFirst();
            projectPanel.refresh();
            openFirstStructure(true);
            projectPanel.refresh();
            updateTitle();
            setStatus(tr("Opened project “" + project.name() + "” from " + file.getName() + ".", "已从 " + file.getName() + " 打开项目 “" + project.name() + "”。"));
        } catch (IOException | RuntimeException ex) {
            showError(tr("Could not open project", "无法打开项目"), ex.getMessage());
        }
    }

    public boolean saveProject(boolean saveAs) {
        Path target = projectFile;
        if (saveAs || target == null) {
            JFileChooser chooser = projectChooser(tr("Save Enchainer project", "保存 Enchainer 工程"));
            chooser.setSelectedFile(new File((lastDirectory == null ? Path.of(System.getProperty("user.home")) : lastDirectory).resolve(sanitizeFileName(project.name()) + "." + ProjectStore.EXTENSION).toFile().getName()));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return false;
            File file = chooser.getSelectedFile();
            if (file == null) return false;
            target = withExtension(file.toPath(), ProjectStore.EXTENSION);
            if (!confirmOverwrite(target)) return false;
            lastDirectory = chooser.getCurrentDirectory().toPath();
        }
        try {
            ProjectStore.save(target, project);
            projectFile = target;
            dirty = false;
            updateTitle();
            setStatus(tr("Project saved to " + target + ".", "项目已保存到 " + target + "。"));
            return true;
        } catch (IOException | RuntimeException ex) {
            showError(tr("Could not save project", "无法保存项目"), ex.getMessage());
            return false;
        }
    }

    private JFileChooser projectChooser(String title) {
        JFileChooser chooser = newChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter(tr("Enchainer project (*.enchainer)", "Enchainer 工程 (*.enchainer)"), ProjectStore.EXTENSION));
        return chooser;
    }

    /**
     * Creates a file chooser whose built-in labels follow the application language.
     */
    private JFileChooser newChooser() {
        JFileChooser chooser = new JFileChooser(lastDirectory == null ? null : lastDirectory.toFile());
        chooser.setLocale(I18n.language().locale());
        chooser.updateUI();
        chooser.setFont(Ui.font(12, Font.PLAIN));
        return chooser;
    }

    private boolean confirmSaveIfDirty() {
        return confirmDiscardOrSave(tr("continuing", "继续"));
    }

    private boolean confirmDiscardOrSave(String action) {
        if (!dirty) return true;
        int answer = JOptionPane.showConfirmDialog(this, tr("Save changes to project “" + project.name() + "” before " + action + "?", "在" + action + "之前保存对项目 “" + project.name() + "” 的更改吗？"), tr("Unsaved changes", "未保存的更改"), JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer == JOptionPane.YES_OPTION) return saveProject(false);
        return answer == JOptionPane.NO_OPTION;
    }

    // ================================================================== export

    public void actionExportSvg() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        JFileChooser chooser = newChooser();
        chooser.setDialogTitle(tr("Export current drawing as SVG", "将当前图形导出为 SVG"));
        chooser.setFileFilter(new FileNameExtensionFilter(tr("Scalable Vector Graphics (*.svg)", "可缩放矢量图形 (*.svg)"), "svg"));
        chooser.setSelectedFile(new File(sanitizeFileName(s.name()) + ".svg"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (file == null) return;
        Path target = withExtension(file.toPath(), "svg");
        if (!confirmOverwrite(target)) return;
        lastDirectory = chooser.getCurrentDirectory().toPath();
        try {
            SvgExporter.write(target, s, currentLayout);
            setStatus(tr("Exported editable SVG to " + target + ".", "已导出可编辑 SVG 到 " + target + "。"));
        } catch (IOException | RuntimeException ex) {
            showError(tr("Could not export SVG", "无法导出 SVG"), ex.getMessage());
        }
    }

    public void actionExportScript() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        JFileChooser chooser = newChooser();
        chooser.setDialogTitle(tr("Export Enchainer script", "导出 Enchainer 脚本"));
        chooser.setFileFilter(new FileNameExtensionFilter(tr("Enchainer script (*.ench)", "Enchainer 脚本 (*.ench)"), "ench"));
        chooser.setSelectedFile(new File(sanitizeFileName(s.name()) + ".ench"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (file == null) return;
        Path target = withExtension(file.toPath(), "ench");
        if (!confirmOverwrite(target)) return;
        lastDirectory = chooser.getCurrentDirectory().toPath();
        try {
            Files.writeString(target, ScriptExporter.toScript(s));
            setStatus(tr("Exported Enchainer script to " + target + ".", "已导出 Enchainer 脚本到 " + target + "。"));
        } catch (IOException | RuntimeException ex) {
            showError(tr("Could not export script", "无法导出脚本"), ex.getMessage());
        }
    }

    // ================================================================== help & exit

    private void actionHelp() {
        HelpDialog.showHelp(this, 0);
    }

    private void actionHelpTab(int tab) {
        HelpDialog.showHelp(this, tab);
    }

    public void actionExit() {
        if (!confirmSaveIfDirty()) return;
        dispose();
        System.exit(0);
    }

    // ================================================================== helpers

    private boolean confirmOverwrite(Path target) {
        if (target == null || !Files.exists(target)) return true;
        int answer = JOptionPane.showConfirmDialog(this, tr("“" + target.getFileName() + "” already exists.\nReplace it?", "“" + target.getFileName() + "” 已存在。\n要替换吗？"), tr("Replace file", "替换文件"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        return answer == JOptionPane.YES_OPTION;
    }

    private Path withExtension(Path path, String extension) {
        String name = path.getFileName().toString();
        if (name.toLowerCase(Locale.ROOT).endsWith("." + extension.toLowerCase(Locale.ROOT))) return path;
        return path.resolveSibling(name + "." + extension);
    }

    private static String sanitizeFileName(String name) {
        String cleaned = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (cleaned.isEmpty()) cleaned = "rna-structure";
        return cleaned.length() > 80 ? cleaned.substring(0, 80).trim() : cleaned;
    }

    private void showError(String title, String message) {
        JOptionPane.showMessageDialog(this, message == null ? tr("Unknown error", "未知错误") : message, title, JOptionPane.ERROR_MESSAGE);
    }

    private void showTextDialog(String title, String text, boolean error) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setFont(Ui.mono(12));
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBackground(Ui.SURFACE);
        area.setForeground(Ui.TEXT);
        area.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(620, 230));
        scroll.setBorder(BorderFactory.createLineBorder(Ui.BORDER, 1, true));
        JOptionPane.showMessageDialog(this, scroll, title, error ? JOptionPane.ERROR_MESSAGE : JOptionPane.WARNING_MESSAGE);
    }
}
