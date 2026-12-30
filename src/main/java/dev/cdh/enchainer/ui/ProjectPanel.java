package dev.cdh.enchainer.ui;

import com.formdev.flatlaf.FlatClientProperties;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureCollection;
import module java.desktop;

import javax.swing.event.DocumentEvent;
import java.awt.event.MouseEvent;
import java.util.Locale;

import static dev.cdh.enchainer.ui.I18n.tr;

/**
 * Project explorer: project, collections and structures with search and context actions.
 */
public final class ProjectPanel extends JPanel {
    private final EnchainerApp app;
    private final JLabel projectName = Ui.label("", 17, Font.BOLD, Ui.TEXT);
    private final JTextField searchField = new JTextField();
    private final DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode();
    private final DefaultTreeModel model = new DefaultTreeModel(rootNode);
    private final JTree tree = new JTree(model);
    private final JLabel countLabel = Ui.label("", 11, Font.PLAIN, Ui.MUTED);
    private final JScrollPane treeScroll;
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
        titleBlock.add(Ui.sectionLabel(tr("Project", "项目")));
        projectName.setAlignmentX(LEFT_ALIGNMENT);
        titleBlock.add(projectName);
        header.add(titleBlock);
        header.add(Box.createVerticalStrut(10));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(LEFT_ALIGNMENT);
        JButton newStructure = Ui.softButton(tr("New structure", "新建结构"), Icons.of("plus", 14, Ui.ACCENT), _ -> app.actionNewStructure());
        newStructure.setMargin(new java.awt.Insets(5, 9, 5, 9));
        newStructure.setToolTipText(tr("Create an RNA 2D from sequence and bracket notation", "从序列和点括号创建 RNA 二级结构"));
        JButton newCollection = Ui.iconButton("plus", tr("New collection", "新建集合"), _ -> app.actionNewCollection());
        JButton importFiles = Ui.iconButton("import", tr("Import structure files", "导入结构文件"), _ -> app.actionImportFiles());
        JButton importFolder = Ui.iconButton("folder", tr("Import a folder as collections", "按文件夹导入为集合"), _ -> app.actionImportFolder());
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
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, tr("Search name or sequence", "搜索名称或序列"));
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, Icons.of("search", 14, Ui.FAINT));
        searchField.putClientProperty(FlatClientProperties.STYLE, "arc: 12; margin: 5,8,5,8;");
        searchField.setToolTipText(tr("Filter the project tree by structure name or sequence", "按结构名称或序列筛选项目树"));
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
        tree.addTreeSelectionListener(_ -> {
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
        treeScroll = new JScrollPane(tree);
        treeScroll.setBorder(BorderFactory.createEmptyBorder());
        treeScroll.setOpaque(false);
        treeScroll.getViewport().setOpaque(false);
        treeScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        treeScroll.getVerticalScrollBar().setUnitIncrement(18);
        treeCard.add(treeScroll, BorderLayout.CENTER);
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
                boolean match = query.isEmpty() || collectionNameMatch || structure.name().toLowerCase(Locale.ROOT).contains(query) || structure.sequence().toLowerCase(Locale.ROOT).contains(query);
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
            countLabel.setText(I18n.isChinese() ? project.collections().size() + " 个集合  ·  " + project.structureCount() + " 个结构" : project.collections().size() + " collections  ·  " + project.structureCount() + " structures");
        } else {
            countLabel.setText(I18n.isChinese() ? "匹配 " + matches + " 项： “" + searchField.getText().trim() + "”" : matches + (matches == 1 ? " match" : " matches") + " for “" + searchField.getText().trim() + "”");
        }
    }

    /**
     * Selects a structure if it is currently visible in the (possibly filtered) tree.
     */
    public void selectStructure(RnaStructure structure) {
        TreePath path = pathTo(structure);
        if (path == null) return;
        boolean old = rebuilding;
        rebuilding = true;
        tree.setSelectionPath(path);
        tree.scrollPathToVisible(path);
        if (treeScroll != null) {
            // Keep the left edge (root icon and project name) visible even when
            // a long localized name makes the row slightly wider than the viewport.
            Point viewPosition = treeScroll.getViewport().getViewPosition();
            treeScroll.getViewport().setViewPosition(new Point(0, viewPosition.y));
        }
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
            addItem(menu, tr("Open", "打开"), app::actionOpenSelected);
            addItem(menu, tr("Rename…", "重命名…"), app::actionRenameSelection);
            addItem(menu, tr("Duplicate", "创建副本"), app::actionDuplicateSelection);
            addItem(menu, tr("Export SVG…", "导出 SVG…"), app::actionExportSvg);
            addItem(menu, tr("Export Enchainer script…", "导出 Enchainer 脚本…"), app::actionExportScript);
            menu.addSeparator();
            addItem(menu, tr("Delete structure", "删除结构"), app::actionDeleteSelection);
        } else if (value instanceof StructureCollection) {
            addItem(menu, tr("New structure…", "新建结构…"), app::actionNewStructure);
            addItem(menu, tr("Import files…", "导入文件…"), app::actionImportFiles);
            addItem(menu, tr("Import folder…", "导入文件夹…"), app::actionImportFolder);
            addItem(menu, tr("Rename collection…", "重命名集合…"), app::actionRenameSelection);
            menu.addSeparator();
            addItem(menu, tr("Delete collection", "删除集合"), app::actionDeleteSelection);
        } else {
            addItem(menu, tr("New structure…", "新建结构…"), app::actionNewStructure);
            addItem(menu, tr("New collection…", "新建集合…"), app::actionNewCollection);
            addItem(menu, tr("Import files…", "导入文件…"), app::actionImportFiles);
            addItem(menu, tr("Import folder…", "导入文件夹…"), app::actionImportFolder);
            menu.addSeparator();
            addItem(menu, tr("Rename project…", "重命名项目…"), app::actionRenameSelection);
        }
        menu.show(tree, e.getX(), e.getY());
    }

    private void addItem(JPopupMenu menu, String text, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        item.setFont(Ui.font(12, Font.PLAIN));
        item.addActionListener(_ -> action.run());
        menu.add(item);
    }

    private static final class ProjectTreeRenderer extends DefaultTreeCellRenderer {
        private final Icon projectIcon = Icons.logo(21);
        private final Icon collectionIcon = Icons.of("folder", 17, Ui.ACCENT);
        private final Icon structureIcon = Icons.of("rna", 16, new Color(0x0F766E));

        ProjectTreeRenderer() {
            setLeafIcon(null);
            setOpenIcon(null);
            setClosedIcon(null);
            setBorder(new EmptyBorder(0, 4, 0, 4));
        }

        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected, boolean expanded, boolean leaf, int row, boolean hasFocus) {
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
                setToolTipText(I18n.isChinese() ? collection.name() + " — " + collection.structures().size() + " 个结构" : collection.name() + " — " + collection.structures().size() + " structures");
            } else if (user instanceof RnaStructure structure) {
                setIcon(structureIcon);
                setFont(Ui.font(12, Font.PLAIN));
                setText(structure.name());
                setToolTipText("<html><b>" + Ui.html(structure.name()) + "</b><br>" + structure.length() + " nt · " + structure.index().allPairs().size() + " bp · " + structure.sourceFormat() + "</html>");
            }
            return label;
        }
    }
}
