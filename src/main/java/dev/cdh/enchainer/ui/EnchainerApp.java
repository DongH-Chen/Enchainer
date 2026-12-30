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

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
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
    private JButton showBracketButton;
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

        activeCollection = project.collections().isEmpty() ? null : project.collections().get(0);
        openFirstStructure(true);
        projectPanel.refresh();
        if (currentStructure != null) projectPanel.selectStructure(currentStructure);
        updateToolbarState();
        updateHistoryState();
        setStatus("Welcome to Enchainer. Open a starter or import RNA structures to begin.");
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
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(9, 14, 9, 14)));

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
        JLabel sub = Ui.label("RNA 2D WORKBENCH", 9, Font.BOLD, Ui.FAINT);
        name.setAlignmentX(LEFT_ALIGNMENT);
        sub.setAlignmentX(LEFT_ALIGNMENT);
        words.add(name);
        words.add(sub);
        words.setAlignmentY(CENTER_ALIGNMENT);
        brand.add(words);
        bar.add(brand, BorderLayout.WEST);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        tools.setOpaque(false);
        JButton newButton = Ui.secondaryButton("New structure", Icons.of("plus", 15, Ui.TEXT_SOFT), e -> actionNewStructure());
        newButton.setToolTipText("Create a new RNA 2D from sequence and bracket notation (Ctrl+N)");
        JButton importButton = Ui.secondaryButton("Import", Icons.of("import", 15, Ui.TEXT_SOFT), e -> actionImportFiles());
        importButton.setToolTipText("Import structure files (Ctrl+I)");
        resetLayoutButton = Ui.secondaryButton("Reset layout", Icons.of("layout", 15, Ui.TEXT_SOFT), e -> resetManualLayout());
        resetLayoutButton.setToolTipText("Clear manual rotations and re-apply the automatic layout (Ctrl+L)");
        exportButton = Ui.secondaryButton("Export SVG", Icons.of("export", 15, Ui.TEXT_SOFT), e -> actionExportSvg());
        exportButton.setToolTipText("Export the current drawing as editable SVG (Ctrl+E)");
        undoThemeButton = Ui.iconButton("undo", "Undo theme edit (Ctrl+Z)", e -> undoTheme());
        redoThemeButton = Ui.iconButton("redo", "Redo theme edit (Ctrl+Y)", e -> redoTheme());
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
        JButton help = Ui.iconButton("info", "Help & quick start (F1)", e -> actionHelp());
        right.add(help);
        bar.add(right, BorderLayout.EAST);

        structureDependent.add(resetLayoutButton);
        structureDependent.add(exportButton);
        return bar;
    }

    private JPanel buildCanvasToolbar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Ui.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(0, 6, 0, 6)));
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 5));
        tools.setOpaque(false);
        JButton zoomOut = Ui.iconButton("zoomOut", "Zoom out", e -> canvas.zoomOut());
        JButton zoomIn = Ui.iconButton("zoomIn", "Zoom in", e -> canvas.zoomIn());
        JButton fit = Ui.iconButton("fit", "Fit structure to canvas", e -> canvas.fitToView());
        JButton actual = Ui.secondaryButton("1:1", null, e -> canvas.actualSize());
        actual.setFont(Ui.font(11, Font.BOLD));
        actual.setToolTipText("Actual size (100%)");
        tools.add(zoomOut);
        tools.add(zoomIn);
        tools.add(fit);
        tools.add(actual);
        tools.add(verticalRule());

        selectButton = new JButton("Select", Icons.of("select", 15, Ui.ACCENT));
        selectButton.setFocusable(false);
        selectButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        selectButton.setFont(Ui.font(12, Font.BOLD));
        selectButton.addActionListener(e -> setCanvasTool(CanvasPanel.Tool.SELECT));
        selectButton.setToolTipText("Select objects, pan/zoom, and drag a zoom window on empty canvas");
        moveButton = new JButton("Move", Icons.of("rotate", 15, Ui.TEXT_SOFT));
        moveButton.setFocusable(false);
        moveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        moveButton.setFont(Ui.font(12, Font.PLAIN));
        moveButton.addActionListener(e -> setCanvasTool(CanvasPanel.Tool.ROTATE));
        moveButton.setToolTipText("Drag a helix branch or loop to rotate it; click still selects");
        tools.add(selectButton);
        tools.add(moveButton);
        tools.add(verticalRule());

        JLabel modeLabel = Ui.label("Click selects", 11, Font.PLAIN, Ui.MUTED);
        tools.add(modeLabel);
        selectionModeCombo = new JComboBox<>(CanvasPanel.SELECTION_MODES.toArray(String[]::new));
        selectionModeCombo.setFont(Ui.font(11, Font.PLAIN));
        selectionModeCombo.setPreferredSize(new Dimension(108, 28));
        selectionModeCombo.setToolTipText("Force the click target type, or use Auto to climb through parents");
        selectionModeCombo.putClientProperty(FlatClientProperties.STYLE, "arc: 10;");
        selectionModeCombo.addActionListener(e -> {
            Object v = selectionModeCombo.getSelectedItem();
            if (v != null) canvas.setSelectionMode(v.toString());
        });
        tools.add(selectionModeCombo);
        tools.add(verticalRule());
        exportScriptButton = Ui.iconButton("save", "Export Enchainer script", e -> actionExportScript());
        JButton reset = Ui.iconButton("reset", "Reset manual layout", e -> resetManualLayout());
        tools.add(exportScriptButton);
        tools.add(reset);
        bar.add(tools, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 5));
        right.setOpaque(false);
        bracketToggleButton = new JButton("Bracket editor", Icons.of("edit", 15, Ui.TEXT_SOFT));
        bracketToggleButton.setFocusable(false);
        bracketToggleButton.setFont(Ui.font(12, Font.PLAIN));
        bracketToggleButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bracketToggleButton.setToolTipText("Show or hide the sequence & dot-bracket editor (Ctrl+Shift+B)");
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
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));
        statusLabel = Ui.label("Ready", 11, Font.PLAIN, Ui.TEXT_SOFT);
        statusLabel.setToolTipText("Status and hover information");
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

        JMenu file = menu(bar, "File");
        addItem(file, "New Project", "control alt N", this::actionNewProject);
        addItem(file, "Open Project…", "control O", this::actionOpenProject);
        addItem(file, "Save Project", "control S", () -> saveProject(false));
        addItem(file, "Save Project As…", "control shift S", () -> saveProject(true));
        file.addSeparator();
        addItem(file, "New Structure…", "control N", this::actionNewStructure);
        addItem(file, "New Collection…", "control shift N", this::actionNewCollection);
        addItem(file, "Import Structure Files…", "control I", this::actionImportFiles);
        addItem(file, "Import Folder as Collections…", null, this::actionImportFolder);
        file.addSeparator();
        addItem(file, "Export SVG…", "control E", this::actionExportSvg);
        addItem(file, "Export Enchainer Script…", null, this::actionExportScript);
        file.addSeparator();
        addItem(file, "Exit", null, this::actionExit);

        JMenu edit = menu(bar, "Edit");
        undoThemeItem = addItem(edit, "Undo Theme Edit", "control Z", this::undoTheme);
        redoThemeItem = addItem(edit, "Redo Theme Edit", "control Y", this::redoTheme);
        edit.addSeparator();
        undoLayoutItem = addItem(edit, "Undo Layout Move", "control alt Z", this::undoLayout);
        redoLayoutItem = addItem(edit, "Redo Layout Move", "control alt Y", this::redoLayout);
        edit.addSeparator();
        addItem(edit, "Reset Theme to Preset", null, this::resetWholeTheme);
        addItem(edit, "Reset Manual Layout", "control L", this::resetManualLayout);

        JMenu structure = menu(bar, "Structure");
        addItem(structure, "New Structure…", null, this::actionNewStructure);
        addItem(structure, "Open Selected", null, this::actionOpenSelected);
        addItem(structure, "Rename…", null, this::actionRenameSelection);
        addItem(structure, "Duplicate", null, this::actionDuplicateSelection);
        structure.addSeparator();
        addItem(structure, "Copy Theme to Collection", null, this::applyThemeToCollection);
        addItem(structure, "Reset Manual Layout", null, this::resetManualLayout);
        structure.addSeparator();
        addItem(structure, "Export SVG…", null, this::actionExportSvg);
        addItem(structure, "Export Enchainer Script…", null, this::actionExportScript);
        structure.addSeparator();
        addItem(structure, "Delete", null, this::actionDeleteSelection);

        JMenu view = menu(bar, "View");
        addItem(view, "Zoom In", "control EQUALS", () -> canvas.zoomIn());
        addItem(view, "Zoom Out", "control MINUS", () -> canvas.zoomOut());
        addItem(view, "Fit to Window", "control 0", () -> canvas.fitToView());
        addItem(view, "Actual Size (100%)", "control 1", () -> canvas.actualSize());
        view.addSeparator();
        addItem(view, "Select Tool", null, () -> setCanvasTool(CanvasPanel.Tool.SELECT));
        addItem(view, "Move Tool", null, () -> setCanvasTool(CanvasPanel.Tool.ROTATE));
        view.addSeparator();
        showBracketItem = new JCheckBoxMenuItem("Show Bracket Notation Panel");
        showBracketItem.setAccelerator(KeyStroke.getKeyStroke("control shift B"));
        showBracketItem.setSelected(bracketPanelVisible);
        showBracketItem.addActionListener(e -> setBracketPanelVisible(showBracketItem.isSelected()));
        view.add(showBracketItem);

        JMenu help = menu(bar, "Help");
        addItem(help, "Quick Start", "F1", () -> actionHelpTab(0));
        addItem(help, "Mouse & Keyboard Shortcuts", null, () -> actionHelpTab(1));
        addItem(help, "File Formats & Scope", null, () -> actionHelpTab(2));
        help.addSeparator();
        addItem(help, "About Enchainer", null, () -> actionHelpTab(3));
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
        item.addActionListener(e -> action.run());
        menu.add(item);
        return item;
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
        String projectName = project == null ? "Untitled project" : project.name();
        String suffix = dirty ? "  •  modified" : "";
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
            setStatus("This project has no structures yet. Create one with Ctrl+N or import RNA structure files.");
        }
    }

    private RnaStructure firstStructure(Project p) {
        for (StructureCollection c : p.collections()) {
            if (!c.structures().isEmpty()) return c.structures().get(0);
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

    /** Called by the project tree when the user picks a structure. */
    public void onTreeStructureSelected(RnaStructure s) {
        activeCollection = project.collectionOf(s);
        if (s != currentStructure) openStructure(s, true);
        else updateToolbarState();
    }

    public void onTreeCollectionSelected(StructureCollection c) {
        activeCollection = c;
        setStatus("Active collection: " + c.name() + " · " + c.structures().size() + " structures. New and imported structures go here.");
    }

    public void onTreeProjectSelected() {
        if (currentStructure != null) activeCollection = project.collectionOf(currentStructure);
        else if (activeCollection == null && !project.collections().isEmpty()) activeCollection = project.collections().get(0);
        setStatus("Project: " + project.name() + " · " + project.collections().size() + " collections · " + project.structureCount() + " structures.");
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
        setStatus("Applied the " + theme.presetName() + " preset to “" + s.name() + "”. The selection is preserved; edits now target the selection.");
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
        setStatus(keys.isEmpty() ? "Theme reset to its preset for the whole structure."
                : "Selection style reset to the underlying region / preset colours.");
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
        setStatus("Theme reset to the " + theme.presetName() + " preset.");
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
            setStatus("This collection has no other structures to receive the theme.");
            return;
        }
        markDirty(true);
        inspector.refresh(false);
        updateHistoryState();
        setStatus("Copied the theme of “" + s.name() + "” to " + copied + " other structure" + (copied == 1 ? "" : "s") + " in “" + collection.name() + "”.");
    }

    public void undoTheme() {
        RnaStructure s = currentStructure;
        if (s == null || !s.undoTheme()) return;
        lastThemeCoalesceKey = null;
        markDirty(true);
        canvas.repaint();
        inspector.refresh(false);
        updateHistoryState();
        setStatus("Undid the last theme edit.");
    }

    public void redoTheme() {
        RnaStructure s = currentStructure;
        if (s == null || !s.redoTheme()) return;
        lastThemeCoalesceKey = null;
        markDirty(true);
        canvas.repaint();
        inspector.refresh(false);
        updateHistoryState();
        setStatus("Redid the theme edit.");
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
        setStatus("Manual rotations cleared. The automatic layout has been re-applied and fitted.");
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

    private static final class RotationTarget {
        final boolean helix;
        final int id;
        final double angle;

        RotationTarget(boolean helix, int id, double angle) {
            this.helix = helix;
            this.id = id;
            this.angle = angle;
        }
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
        if (junctionId != null && junctionId >= 0 && junctionId < index.junctions().size()
                && !index.junction(junctionId).childHelices.isEmpty()) {
            return new RotationTarget(false, junctionId, s.layoutModel().junctionAngle(junctionId));
        }
        return null;
    }

    public void rotateSelection(double delta) {
        RnaStructure s = currentStructure;
        if (s == null) return;
        RotationTarget target = rotationTarget(s, selection);
        if (target == null) {
            setStatus("Select a helix, branch, junction or paired residue first.");
            return;
        }
        if (target.helix) {
            editLayout(m -> m.addHelixAngle(target.id, delta), "Rotated helix branch H" + target.id + " by " + signed(delta) + "°.");
        } else {
            editLayout(m -> m.addJunctionAngle(target.id, delta), "Rotated the branches of junction J" + target.id + " by " + signed(delta) + "°.");
        }
    }

    public void resetSelectionRotation() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        RotationTarget target = rotationTarget(s, selection);
        if (target == null || Math.abs(target.angle) < 1e-6) return;
        if (target.helix) editLayout(m -> m.setHelixAngle(target.id, 0), "Reset helix branch H" + target.id + " to its automatic angle.");
        else editLayout(m -> m.setJunctionAngle(target.id, 0), "Reset junction J" + target.id + " to its automatic angle.");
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
        setStatus("Undid the last layout move.");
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
        setStatus("Redid the layout move.");
    }

    private static String signed(double value) {
        return String.format(Locale.ROOT, "%+.1f", value);
    }

    // ================================================================== canvas tools / bracket panel

    private void setCanvasTool(CanvasPanel.Tool tool) {
        canvas.setTool(tool);
        updateToolButtonStyles();
        setStatus(tool == CanvasPanel.Tool.ROTATE
                ? "Move tool active. Drag a helix branch around its parent junction, or drag inside a loop to rotate its branches."
                : "Select tool active. Click a residue repeatedly to climb to its pair, helix, junction and branch.");
    }

    private void updateToolButtonStyles() {
        if (selectButton == null || moveButton == null) return;
        boolean select = canvas.getTool() == CanvasPanel.Tool.SELECT;
        selectButton.setFont(Ui.font(12, select ? Font.BOLD : Font.PLAIN));
        selectButton.setIcon(Icons.of("select", 15, select ? Ui.ACCENT : Ui.TEXT_SOFT));
        selectButton.putClientProperty(FlatClientProperties.STYLE, select
                ? "arc: 10; borderWidth: 1; borderColor: #B9E1DB; background: #E6F4F1; foreground: #0F5F58; hoverBackground: #D7EFEA; pressedBackground: #C7E7E1; margin: 6,10,6,10;"
                : "arc: 10; borderWidth: 1; borderColor: #E2E8F0; background: #FFFFFF; foreground: #475569; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; margin: 6,10,6,10;");
        moveButton.setFont(Ui.font(12, select ? Font.PLAIN : Font.BOLD));
        moveButton.setIcon(Icons.of("rotate", 15, select ? Ui.TEXT_SOFT : Ui.ACCENT));
        moveButton.putClientProperty(FlatClientProperties.STYLE, !select
                ? "arc: 10; borderWidth: 1; borderColor: #B9E1DB; background: #E6F4F1; foreground: #0F5F58; hoverBackground: #D7EFEA; pressedBackground: #C7E7E1; margin: 6,10,6,10;"
                : "arc: 10; borderWidth: 1; borderColor: #E2E8F0; background: #FFFFFF; foreground: #475569; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; margin: 6,10,6,10;");
        selectButton.repaint();
        moveButton.repaint();
    }

    private void updateBracketToggleStyle() {
        if (bracketToggleButton == null) return;
        bracketToggleButton.putClientProperty(FlatClientProperties.STYLE, bracketPanelVisible
                ? "arc: 10; borderWidth: 1; borderColor: #B9E1DB; background: #E6F4F1; foreground: #0F5F58; hoverBackground: #D7EFEA; pressedBackground: #C7E7E1; margin: 5,10,5,10;"
                : "arc: 10; borderWidth: 1; borderColor: #E2E8F0; background: #FFFFFF; foreground: #475569; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; margin: 5,10,5,10;");
        bracketToggleButton.setFont(Ui.font(12, bracketPanelVisible ? Font.BOLD : Font.PLAIN));
        bracketToggleButton.setIcon(Icons.of("edit", 15, bracketPanelVisible ? Ui.ACCENT : Ui.TEXT_SOFT));
        bracketToggleButton.repaint();
    }

    public void setBracketPanelVisible(boolean visible) {
        if (bracketPanelVisible == visible) return;
        if (!visible) {
            if (centerSplit.getHeight() > 0) {
                double loc = centerSplit.getDividerLocation();
                bracketDividerFraction = Math.max(0.35, Math.min(0.9, loc / Math.max(1.0, centerSplit.getHeight())));
            }
            centerSplit.setBottomComponent(null);
            bracketPanelVisible = false;
            setStatus("Bracket notation panel hidden. Use Ctrl+Shift+B or the View menu to show it.");
        } else {
            centerSplit.setBottomComponent(bracketEditor);
            bracketPanelVisible = true;
            centerSplit.revalidate();
            SwingUtilities.invokeLater(() -> {
                int h = centerSplit.getHeight();
                if (h > 0) centerSplit.setDividerLocation(Math.max(280, Math.min(h - 150, (int) Math.round(h * bracketDividerFraction))));
                bracketEditor.reload(true);
            });
            setStatus("Bracket notation panel shown.");
        }
        if (showBracketItem != null) showBracketItem.setSelected(visible);
        updateBracketToggleStyle();
        revalidate();
        repaint();
    }

    /** Called by BracketEditorPanel after sequence/pairing were updated successfully. */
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
        setStatus("Selected " + key + " from the analysis inventory. It is highlighted on the canvas; use the Style tab to edit it.");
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
            target = project.collections().isEmpty() ? project.addCollection("My workspace") : project.collections().get(0);
            activeCollection = target;
        }
        String defaultName = Project.uniqueStructureName(target, "New RNA");
        NewStructureDialog dialog = new NewStructureDialog(this, project, target, defaultName);
        dialog.setVisible(true);
        NewStructureDialog.Result result = dialog.result();
        if (result == null) return;
        StructureCollection collection = result.collection() == null ? target : result.collection();
        try {
            RnaStructure s = RnaStructure.create(Project.uniqueStructureName(collection, result.name()), result.sequence(), result.bracket());
            s.setSourceFormat("Bracket notation");
            collection.add(s);
            activeCollection = collection;
            projectPanel.refresh();
            markDirty(true);
            openStructure(s, true);
            projectPanel.selectStructure(s);
            setStatus("Created “" + s.name() + "” in “" + collection.name() + "”.");
        } catch (IllegalArgumentException ex) {
            showError("Could not create structure", ex.getMessage());
        }
    }

    public void actionNewCollection() {
        String base = "New collection";
        Object input = JOptionPane.showInputDialog(this, "Collection name:", "New collection", JOptionPane.PLAIN_MESSAGE, null, null, base);
        if (input == null) return;
        String name = input.toString().trim();
        if (name.isEmpty()) return;
        if (project.collections().stream().anyMatch(c -> c.name().equalsIgnoreCase(name))) {
            showError("Duplicate collection", "A collection named “" + name + "” already exists.");
            return;
        }
        StructureCollection c = project.addCollection(name);
        activeCollection = c;
        projectPanel.refresh();
        markDirty(true);
        setStatus("Created collection “" + name + "” and made it the target for new and imported structures.");
    }

    public void actionOpenSelected() {
        RnaStructure s = projectPanel.selectedStructure();
        if (s != null) openStructure(s, true);
    }

    public void actionRenameSelection() {
        Object selected = projectPanel.selectedObject();
        if (selected instanceof RnaStructure s) {
            Object input = JOptionPane.showInputDialog(this, "Structure name:", s.name());
            if (input == null) return;
            String name = input.toString().trim();
            if (name.isEmpty()) return;
            StructureCollection c = project.collectionOf(s);
            if (c != null && c.structures().stream().anyMatch(o -> o != s && o.name().equalsIgnoreCase(name))) {
                showError("Duplicate structure name", "Another structure in this collection is already called “" + name + "”.");
                return;
            }
            s.setName(name);
            markDirty(true);
            projectPanel.refresh();
            projectPanel.selectStructure(s);
            canvas.repaint();
            updateTitle();
            setStatus("Renamed structure to “" + name + "”.");
        } else if (selected instanceof StructureCollection c) {
            Object input = JOptionPane.showInputDialog(this, "Collection name:", c.name());
            if (input == null) return;
            String name = input.toString().trim();
            if (name.isEmpty()) return;
            if (project.collections().stream().anyMatch(o -> o != c && o.name().equalsIgnoreCase(name))) {
                showError("Duplicate collection name", "Another collection is already called “" + name + "”.");
                return;
            }
            c.setName(name);
            markDirty(true);
            projectPanel.refresh();
            setStatus("Renamed collection to “" + name + "”.");
        } else {
            Object input = JOptionPane.showInputDialog(this, "Project name:", project.name());
            if (input == null) return;
            String name = input.toString().trim();
            if (name.isEmpty()) return;
            project.setName(name);
            markDirty(true);
            projectPanel.refresh();
            updateTitle();
            setStatus("Renamed project to “" + name + "”.");
        }
    }

    public void actionDuplicateSelection() {
        RnaStructure s = projectPanel.selectedStructure();
        if (s == null) s = currentStructure;
        if (s == null) return;
        StructureCollection c = project.collectionOf(s);
        if (c == null) return;
        RnaStructure copy = s.duplicate(Project.uniqueStructureName(c, s.name() + " copy"));
        c.add(copy);
        activeCollection = c;
        projectPanel.refresh();
        markDirty(true);
        openStructure(copy, true);
        projectPanel.selectStructure(copy);
        setStatus("Duplicated “" + s.name() + "” as “" + copy.name() + "” (theme and layout included).");
    }

    public void actionDeleteSelection() {
        Object selected = projectPanel.selectedObject();
        if (selected instanceof RnaStructure s) {
            StructureCollection c = project.collectionOf(s);
            if (c == null) return;
            int answer = JOptionPane.showConfirmDialog(this, "Delete structure “" + s.name() + "” from “" + c.name() + "”?\nThis cannot be undone.",
                    "Delete structure", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) return;
            c.remove(s);
            markDirty(true);
            projectPanel.refresh();
            if (s == currentStructure) {
                RnaStructure next = !c.structures().isEmpty() ? c.structures().get(0) : firstStructure(project);
                if (next != null) openStructure(next, true);
                else openFirstStructure(true);
            }
            updateTitle();
            setStatus("Deleted structure “" + s.name() + "”.");
        } else if (selected instanceof StructureCollection c) {
            int count = c.structures().size();
            int answer = JOptionPane.showConfirmDialog(this, "Delete collection “" + c.name() + "”" + (count > 0 ? " and its " + count + " structures" : "") + "?\nThis cannot be undone.",
                    "Delete collection", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.YES_OPTION) return;
            boolean removedCurrent = c.structures().contains(currentStructure);
            project.collections().remove(c);
            if (activeCollection == c) activeCollection = project.collections().isEmpty() ? null : project.collections().get(0);
            markDirty(true);
            projectPanel.refresh();
            if (removedCurrent) openFirstStructure(true);
            else projectPanel.selectStructure(currentStructure);
            updateTitle();
            setStatus("Deleted collection “" + c.name() + "”.");
        }
    }

    // ================================================================== import

    public void actionImportFiles() {
        StructureCollection target = activeCollection;
        if (target == null) {
            target = project.collections().isEmpty() ? project.addCollection("Imported structures") : project.collections().get(0);
            activeCollection = target;
        }
        JFileChooser chooser = new JFileChooser(lastDirectory == null ? null : lastDirectory.toFile());
        chooser.setDialogTitle("Import RNA structures");
        chooser.setMultiSelectionEnabled(true);
        chooser.setFileFilter(new FileNameExtensionFilter("RNA structures (" + String.join(", ", StructureParser.SUPPORTED_EXTENSIONS) + ")",
                StructureParser.SUPPORTED_EXTENSIONS.toArray(String[]::new)));
        chooser.addChoosableFileFilter(new FileNameExtensionFilter("All files", "*.*"));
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
        finishImport(imported, errors, "Imported " + imported.size() + " structure" + (imported.size() == 1 ? "" : "s") + " into “" + target.name() + "”.");
    }

    public void actionImportFolder() {
        JFileChooser chooser = new JFileChooser(lastDirectory == null ? null : lastDirectory.toFile());
        chooser.setDialogTitle("Import folder as collections");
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
                String base = rootDir.getFileName() == null ? "Imported" : rootDir.getFileName().toString();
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
                JOptionPane.showMessageDialog(this, "No supported structure files were found in that folder.\nSupported: " + String.join(", ", StructureParser.SUPPORTED_EXTENSIONS),
                        "Nothing to import", JOptionPane.INFORMATION_MESSAGE);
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
            if (activeCollection == null && !project.collections().isEmpty()) activeCollection = project.collections().get(0);
        } catch (IOException ex) {
            errors.add(rootDir + ": " + ex.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
        finishImport(imported, errors, "Imported " + imported.size() + " structure" + (imported.size() == 1 ? "" : "s") + " from "
                + groups.size() + " folder group" + (groups.size() == 1 ? "" : "s") + ".");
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
            activeCollection = project.collectionOf(imported.get(0));
            projectPanel.refresh();
            markDirty(true);
            openStructure(imported.get(0), true);
            projectPanel.selectStructure(imported.get(0));
            setStatus(summary + (errors.isEmpty() ? "" : " " + errors.size() + " file(s) failed."));
        } else {
            setStatus("Import failed: no structures were added.");
        }
        if (!errors.isEmpty()) {
            String title = imported.isEmpty() ? "Import failed" : "Some files could not be imported";
            showTextDialog(title, String.join("\n", errors), imported.isEmpty());
        }
    }

    // ================================================================== project file actions

    public void actionNewProject() {
        if (!confirmDiscardOrSave("creating a new project")) return;
        Project fresh = new Project("Untitled project");
        fresh.addCollection("My workspace");
        project = fresh;
        projectFile = null;
        dirty = false;
        activeCollection = fresh.collections().get(0);
        selection.clear();
        lastThemeCoalesceKey = null;
        projectPanel.refresh();
        openFirstStructure(true);
        projectPanel.refresh();
        updateTitle();
        setStatus("Created a new empty project. Use New structure or Import to add RNA 2Ds.");
    }

    public void actionOpenProject() {
        if (!confirmDiscardOrSave("opening another project")) return;
        JFileChooser chooser = projectChooser("Open Enchainer project");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (file == null) return;
        lastDirectory = chooser.getCurrentDirectory().toPath();
        try {
            Project loaded = ProjectStore.load(file.toPath());
            project = loaded;
            projectFile = file.toPath();
            dirty = false;
            activeCollection = project.collections().isEmpty() ? null : project.collections().get(0);
            projectPanel.refresh();
            openFirstStructure(true);
            projectPanel.refresh();
            updateTitle();
            setStatus("Opened project “" + project.name() + "” from " + file.getName() + ".");
        } catch (IOException | RuntimeException ex) {
            showError("Could not open project", ex.getMessage());
        }
    }

    public boolean saveProject(boolean saveAs) {
        Path target = projectFile;
        if (saveAs || target == null) {
            JFileChooser chooser = projectChooser("Save Enchainer project");
            chooser.setSelectedFile(new File((lastDirectory == null ? Path.of(System.getProperty("user.home")) : lastDirectory)
                    .resolve(sanitizeFileName(project.name()) + "." + ProjectStore.EXTENSION).toFile().getName()));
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
            setStatus("Project saved to " + target + ".");
            return true;
        } catch (IOException | RuntimeException ex) {
            showError("Could not save project", ex.getMessage());
            return false;
        }
    }

    private JFileChooser projectChooser(String title) {
        JFileChooser chooser = new JFileChooser(lastDirectory == null ? null : lastDirectory.toFile());
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("Enchainer project (*.enchainer)", ProjectStore.EXTENSION));
        return chooser;
    }

    private boolean confirmSaveIfDirty() {
        return confirmDiscardOrSave("continuing");
    }

    private boolean confirmDiscardOrSave(String action) {
        if (!dirty) return true;
        int answer = JOptionPane.showConfirmDialog(this,
                "Save changes to project “" + project.name() + "” before " + action + "?",
                "Unsaved changes", JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer == JOptionPane.YES_OPTION) return saveProject(false);
        return answer == JOptionPane.NO_OPTION;
    }

    // ================================================================== export

    public void actionExportSvg() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        JFileChooser chooser = new JFileChooser(lastDirectory == null ? null : lastDirectory.toFile());
        chooser.setDialogTitle("Export current drawing as SVG");
        chooser.setFileFilter(new FileNameExtensionFilter("Scalable Vector Graphics (*.svg)", "svg"));
        chooser.setSelectedFile(new File(sanitizeFileName(s.name()) + ".svg"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (file == null) return;
        Path target = withExtension(file.toPath(), "svg");
        if (!confirmOverwrite(target)) return;
        lastDirectory = chooser.getCurrentDirectory().toPath();
        try {
            SvgExporter.write(target, s, currentLayout);
            setStatus("Exported editable SVG to " + target + ".");
        } catch (IOException | RuntimeException ex) {
            showError("Could not export SVG", ex.getMessage());
        }
    }

    public void actionExportScript() {
        RnaStructure s = currentStructure;
        if (s == null) return;
        JFileChooser chooser = new JFileChooser(lastDirectory == null ? null : lastDirectory.toFile());
        chooser.setDialogTitle("Export Enchainer script");
        chooser.setFileFilter(new FileNameExtensionFilter("Enchainer script (*.ench)", "ench"));
        chooser.setSelectedFile(new File(sanitizeFileName(s.name()) + ".ench"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (file == null) return;
        Path target = withExtension(file.toPath(), "ench");
        if (!confirmOverwrite(target)) return;
        lastDirectory = chooser.getCurrentDirectory().toPath();
        try {
            Files.writeString(target, ScriptExporter.toScript(s));
            setStatus("Exported Enchainer script to " + target + ".");
        } catch (IOException | RuntimeException ex) {
            showError("Could not export script", ex.getMessage());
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
        int answer = JOptionPane.showConfirmDialog(this, "“" + target.getFileName() + "” already exists.\nReplace it?",
                "Replace file", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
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
        JOptionPane.showMessageDialog(this, message == null ? "Unknown error" : message, title, JOptionPane.ERROR_MESSAGE);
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
