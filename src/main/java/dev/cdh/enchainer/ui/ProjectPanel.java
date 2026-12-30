package dev.cdh.enchainer.ui;

import com.formdev.flatlaf.FlatClientProperties;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureCollection;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.ToolTipManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;

/** Project explorer: project, collections and structures with search and context actions. */
public final class ProjectPanel extends JPanel {
    private final EnchainerApp app;
    private final JLabel projectName = Ui.label("", 17, Font.BOLD, Ui.TEXT);
    private final JTextField searchField = new JTextField();
    private final DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode();
    private final DefaultTreeModel model = new DefaultTreeModel(rootNode);
    private final JTree tree = new JTree(model);
    private final JLabel countLabel = Ui.label("", 11, Font.PLAIN, Ui.MUTED);
    private boolean rebuilding;
    private Object selectedObject;

    public ProjectPanel(EnchainerApp app) {
        this.app = app;
        setLayout(new BorderLayout(0, 10));
        setBackground(Ui.BG);
        setBorder(new EmptyBorder(14, 12, 10, 10));
        setPreferredSize(new Dimension(268, 600));
        setMinimumSize(new Dimension(230, 300));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));
        titleBlock.add(Ui.sectionLabel("Project"));
        projectName.setAlignmentX(LEFT_ALIGNMENT);
        titleBlock.add(projectName);
        header.add(titleBlock);
        header.add(Box.createVerticalStrut(10));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(LEFT_ALIGNMENT);
        JButton newStructure = Ui.softButton("New structure", Icons.of("plus", 14, Ui.ACCENT), e -> app.actionNewStructure());
        newStructure.setMargin(new java.awt.Insets(5, 9, 5, 9));
        newStructure.setToolTipText("Create an RNA 2D from sequence and bracket notation");
        JButton newCollection = Ui.iconButton("plus", "New collection", e -> app.actionNewCollection());
        JButton importFiles = Ui.iconButton("import", "Import structure files", e -> app.actionImportFiles());
        JButton importFolder = Ui.iconButton("folder", "Import a folder as collections", e -> app.actionImportFolder());
        actions.add(newStructure);
        actions.add(newCollection);
        actions.add(importFiles);
        actions.add(importFolder);
        header.add(actions);
        header.add(Box.createVerticalStrut(10));

        JPanel searchWrap = new JPanel(new BorderLayout());
        searchWrap.setOpaque(false);
        searchWrap.setAlignmentX(LEFT_ALIGNMENT);
        searchField.setFont(Ui.font(12, Font.PLAIN));
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Search name or sequence");
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, Icons.of("search", 14, Ui.FAINT));
        searchField.putClientProperty(FlatClientProperties.STYLE, "arc: 12; margin: 5,8,5,8;");
        searchField.setToolTipText("Filter the project tree by structure name or sequence");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refresh();
            }
        });
        searchWrap.add(searchField, BorderLayout.CENTER);
        header.add(searchWrap);
        add(header, BorderLayout.NORTH);

        tree.setRootVisible(true);
        tree.setShowsRootHandles(true);
        tree.setRowHeight(30);
        tree.setToggleClickCount(2);
        tree.setBorder(new EmptyBorder(4, 0, 4, 0));
        tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        tree.setCellRenderer(new ProjectTreeRenderer());
        tree.setBackground(Ui.SURFACE);
        tree.setOpaque(false);
        ToolTipManager.sharedInstance().registerComponent(tree);
        tree.setToolTipText("");
        tree.addTreeSelectionListener(e -> {
            if (rebuilding) return;
            TreePath path = tree.getSelectionPath();
            if (path == null) {
                selectedObject = null;
                return;
            }
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
            selectedObject = node.getUserObject();
            if (selectedObject instanceof RnaStructure s) app.onTreeStructureSelected(s);
            else if (selectedObject instanceof StructureCollection c) app.onTreeCollectionSelected(c);
            else app.onTreeProjectSelected();
        });
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                maybePopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybePopup(e);
            }
        });

        Ui.RoundedPanel treeCard = new Ui.RoundedPanel(Ui.SURFACE, Ui.BORDER, 14);
        treeCard.setLayout(new BorderLayout());
        treeCard.setBorder(new EmptyBorder(4, 4, 4, 4));
        JScrollPane scroll = new JScrollPane(tree);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        treeCard.add(scroll, BorderLayout.CENTER);
        add(treeCard, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        countLabel.setBorder(new EmptyBorder(0, 2, 0, 2));
        footer.add(countLabel, BorderLayout.WEST);
        add(footer, BorderLayout.SOUTH);
    }

    public void refresh() {
        Project project = app.project();
        rebuilding = true;
        projectName.setText(project.name());
        projectName.setToolTipText(project.name());
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        rootNode.setUserObject(project);
        rootNode.removeAllChildren();
        int matches = 0;
        for (StructureCollection collection : project.collections()) {
            boolean collectionNameMatch = !query.isEmpty() && collection.name().toLowerCase(Locale.ROOT).contains(query);
            DefaultMutableTreeNode collectionNode = new DefaultMutableTreeNode(collection);
            for (RnaStructure structure : collection.structures()) {
                boolean match = query.isEmpty() || collectionNameMatch
                        || structure.name().toLowerCase(Locale.ROOT).contains(query)
                        || structure.sequence().toLowerCase(Locale.ROOT).contains(query);
                if (match) {
                    collectionNode.add(new DefaultMutableTreeNode(structure));
                    matches++;
                }
            }
            if (query.isEmpty() || collectionNode.getChildCount() > 0) rootNode.add(collectionNode);
        }
        model.setRoot(rootNode);
        for (int i = 0; i < tree.getRowCount(); i++) tree.expandRow(i);
        rebuilding = false;
        RnaStructure current = app.currentStructure();
        selectedObject = current;
        if (current != null) selectStructure(current);
        else tree.clearSelection();
        if (query.isEmpty()) {
            countLabel.setText(project.collections().size() + " collections  ·  " + project.structureCount() + " structures");
        } else {
            countLabel.setText(matches + (matches == 1 ? " match" : " matches") + " for “" + searchField.getText().trim() + "”");
        }
    }

    /** Selects a structure if it is currently visible in the (possibly filtered) tree. */
    public void selectStructure(RnaStructure structure) {
        TreePath path = pathTo(structure);
        if (path == null) return;
        boolean old = rebuilding;
        rebuilding = true;
        tree.setSelectionPath(path);
        tree.scrollPathToVisible(path);
        rebuilding = old;
        selectedObject = structure;
    }

    private TreePath pathTo(Object target) {
        for (int i = 0; i < tree.getRowCount(); i++) {
            TreePath path = tree.getPathForRow(i);
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
            if (node.getUserObject() == target) return path;
        }
        return null;
    }

    public Object selectedObject() {
        return selectedObject;
    }

    public StructureCollection selectedCollection() {
        if (selectedObject instanceof StructureCollection c) return c;
        if (selectedObject instanceof RnaStructure s) return app.project().collectionOf(s);
        return null;
    }

    public RnaStructure selectedStructure() {
        return selectedObject instanceof RnaStructure s ? s : null;
    }

    private void maybePopup(MouseEvent e) {
        if (!e.isPopupTrigger()) return;
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        if (path == null) path = new TreePath(rootNode.getPath());
        tree.setSelectionPath(path);
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
        Object value = node.getUserObject();
        JPopupMenu menu = new JPopupMenu();
        if (value instanceof RnaStructure) {
            addItem(menu, "Open", app::actionOpenSelected);
            addItem(menu, "Rename…", app::actionRenameSelection);
            addItem(menu, "Duplicate", app::actionDuplicateSelection);
            addItem(menu, "Export SVG…", app::actionExportSvg);
            addItem(menu, "Export Enchainer script…", app::actionExportScript);
            menu.addSeparator();
            addItem(menu, "Delete structure", app::actionDeleteSelection);
        } else if (value instanceof StructureCollection) {
            addItem(menu, "New structure…", app::actionNewStructure);
            addItem(menu, "Import files…", app::actionImportFiles);
            addItem(menu, "Import folder…", app::actionImportFolder);
            addItem(menu, "Rename collection…", app::actionRenameSelection);
            menu.addSeparator();
            addItem(menu, "Delete collection", app::actionDeleteSelection);
        } else {
            addItem(menu, "New structure…", app::actionNewStructure);
            addItem(menu, "New collection…", app::actionNewCollection);
            addItem(menu, "Import files…", app::actionImportFiles);
            addItem(menu, "Import folder…", app::actionImportFolder);
            menu.addSeparator();
            addItem(menu, "Rename project…", app::actionRenameSelection);
        }
        menu.show(tree, e.getX(), e.getY());
    }

    private void addItem(JPopupMenu menu, String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.addActionListener(e -> action.run());
        menu.add(item);
    }

    private static final class ProjectTreeRenderer extends DefaultTreeCellRenderer {
        private final Icon projectIcon = Icons.logo(21);
        private final Icon collectionIcon = Icons.of("folder", 17, Ui.ACCENT);
        private final Icon structureIcon = Icons.of("rna", 16, new Color(0x0F766E));
        private final Color muted = Ui.MUTED;

        ProjectTreeRenderer() {
            setLeafIcon(null);
            setOpenIcon(null);
            setClosedIcon(null);
            setBorder(new EmptyBorder(0, 4, 0, 4));
        }

        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded,
                                                      boolean leaf, int row, boolean hasFocus) {
            JLabel label = (JLabel) super.getTreeCellRendererComponent(tree, value, selected, expanded, leaf, row, hasFocus);
            label.setBorder(new EmptyBorder(0, 4, 0, 4));
            label.setIconTextGap(8);
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) value;
            Object user = node.getUserObject();
            if (user instanceof Project project) {
                setIcon(projectIcon);
                setFont(Ui.font(13, Font.BOLD));
                setText(project.name());
                setToolTipText(null);
            } else if (user instanceof StructureCollection collection) {
                setIcon(collectionIcon);
                setFont(Ui.font(13, Font.PLAIN));
                setText("<html>" + Ui.html(collection.name()) + " <font color='#94A3B8'>· " + collection.structures().size() + "</font></html>");
                setToolTipText(collection.name() + " — " + collection.structures().size() + " structures");
            } else if (user instanceof RnaStructure structure) {
                setIcon(structureIcon);
                setFont(Ui.font(12, Font.PLAIN));
                setText(structure.name());
                setToolTipText("<html><b>" + Ui.html(structure.name()) + "</b><br>" + structure.length() + " nt · "
                        + structure.index().allPairs().size() + " bp · " + structure.sourceFormat() + "</html>");
            }
            return label;
        }
    }
}
