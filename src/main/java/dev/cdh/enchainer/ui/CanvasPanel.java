package dev.cdh.enchainer.ui;

import dev.cdh.enchainer.layout.LayoutResult;
import dev.cdh.enchainer.model.BasePair;
import dev.cdh.enchainer.model.Helix;
import dev.cdh.enchainer.model.Junction;
import dev.cdh.enchainer.model.LayoutModel;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureIndex;
import dev.cdh.enchainer.model.StructureStats;
import dev.cdh.enchainer.model.Theme;
import dev.cdh.enchainer.render.DiagramRenderer;
import dev.cdh.enchainer.render.GraphicsSink;
import module java.desktop;

import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static java.lang.Math.*;
import static dev.cdh.enchainer.ui.I18n.tr;

/**
 * Interactive RNA 2D canvas: wheel zoom, click selection (with parent
 * escalation), box selection of residues in Select mode, and panning in Move mode.
 */
public final class CanvasPanel extends JComponent {
    public enum Tool {SELECT, ROTATE}

    public interface Host {
        RnaStructure currentStructure();

        Set<String> selection();

        void setSelection(Set<String> keys);

        void setStatus(String text);

        void beginLayoutGesture();

        void previewLayout(LayoutModel model);

        void finishLayoutGesture();
    }

    public static final String MODE_AUTO = "Auto";
    public static final String MODE_RESIDUE = "Residue";
    public static final String MODE_PAIR = "Base pair";
    public static final String MODE_HELIX = "Helix";
    public static final String MODE_JUNCTION = "Junction";
    public static final String MODE_BRANCH = "Branch";
    public static final List<String> SELECTION_MODES = List.of(MODE_AUTO, MODE_RESIDUE, MODE_PAIR, MODE_HELIX, MODE_JUNCTION, MODE_BRANCH);

    /**
     * Localized label of a forced-selection mode.
     */
    public static String modeLabel(String mode) {
        return switch (mode == null ? MODE_AUTO : mode) {
            case MODE_RESIDUE -> tr("Residue", "残基");
            case MODE_PAIR -> tr("Base pair", "碱基对");
            case MODE_HELIX -> tr("Helix", "螺旋");
            case MODE_JUNCTION -> tr("Junction", "连接区");
            case MODE_BRANCH -> tr("Branch", "分支");
            default -> tr("Auto", "自动");
        };
    }

    /**
     * Maps a localized combo-box label back to its internal mode key.
     */
    public static String modeForKey(String label) {
        for (String mode : SELECTION_MODES) {
            if (modeLabel(mode).equals(label)) return mode;
        }
        return MODE_AUTO;
    }

    private final Host host;
    private RnaStructure structure;
    private LayoutResult layout;
    private Set<String> selection = new LinkedHashSet<>();
    private Tool tool = Tool.SELECT;
    private String selectionMode = MODE_AUTO;
    private int hoverResidue = -1;

    private double scale = 1.0;
    private double viewX = 0.0;
    private double viewY = 0.0;
    private boolean autoFit = true;
    private boolean pendingFit = true;

    private Point pressPoint;
    private Point lastPoint;
    private Rectangle marqueeRect;
    private boolean panning;
    private boolean panPending;
    private boolean marqueeActive;
    private boolean movedEnough;
    private int pendingResidue = -1;

    private int lastClickResidue = -1;
    private long lastClickTime = 0L;
    private int clickLevel = 0;

    public CanvasPanel(Host host) {
        this.host = host;
        setOpaque(true);
        setBackground(Color.WHITE);
        setFocusable(true);
        setMinimumSize(new Dimension(420, 320));
        setPreferredSize(new Dimension(820, 600));
        setToolTipText(null);
        MouseHandler mouse = new MouseHandler();
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (autoFit) fitToView();
                else repaint();
            }
        });
    }

    // ------------------------------------------------------------------ state & view

    public void setStructure(RnaStructure structure, LayoutResult layout, boolean fit) {
        this.structure = structure;
        this.layout = layout;
        this.hoverResidue = -1;
        this.lastClickResidue = -1;
        this.clickLevel = 0;
        clearDragState();
        if (fit) {
            autoFit = true;
            if (getWidth() > 0 && getHeight() > 0) fitToView();
            else pendingFit = true;
        }
        repaint();
    }

    public void setLayout(LayoutResult layout) {
        this.layout = layout;
        repaint();
    }

    public void setSelection(Set<String> selection) {
        this.selection = selection == null ? new LinkedHashSet<>() : new LinkedHashSet<>(selection);
        repaint();
    }

    public Tool getTool() {
        return tool;
    }

    public void setTool(Tool tool) {
        this.tool = tool == null ? Tool.SELECT : tool;
        clearDragState();
        repaint();
    }

    public void setSelectionMode(String selectionMode) {
        this.selectionMode = selectionMode == null ? MODE_AUTO : selectionMode;
        this.lastClickResidue = -1;
        this.clickLevel = 0;
    }

    public String getSelectionMode() {
        return selectionMode;
    }

    public void zoomIn() {
        zoomAt(new Point(getWidth() / 2, getHeight() / 2), 1.25);
    }

    public void zoomOut() {
        zoomAt(new Point(getWidth() / 2, getHeight() / 2), 0.8);
    }

    public void actualSize() {
        double centerX = viewX + getWidth() / (2.0 * scale);
        double centerY = viewY + getHeight() / (2.0 * scale);
        scale = 1.0;
        viewX = centerX - getWidth() / 2.0;
        viewY = centerY - getHeight() / 2.0;
        autoFit = false;
        repaint();
    }

    public void fitToView() {
        if (structure == null || layout == null || getWidth() <= 0 || getHeight() <= 0) {
            pendingFit = true;
            return;
        }
        fitWorld(layout.minX(), layout.minY(), layout.maxX(), layout.maxY());
        autoFit = true;
        pendingFit = false;
    }

    private void fitWorld(double minX, double minY, double maxX, double maxY) {
        double availW = max(80.0, getWidth() - 56.0);
        double availH = max(80.0, getHeight() - 104.0);
        double worldW = max(1.0, maxX - minX);
        double worldH = max(1.0, maxY - minY);
        scale = clamp(min(availW / worldW, availH / worldH), 0.04, 12.0);
        double centerWorldX = (minX + maxX) / 2.0;
        double centerWorldY = (minY + maxY) / 2.0;
        viewX = centerWorldX - (getWidth() / 2.0) / scale;
        viewY = centerWorldY - ((72.0 + availH / 2.0)) / scale;
        autoFit = true;
        pendingFit = false;
    }

    private void zoomAt(Point p, double factor) {
        if (structure == null) return;
        Point2D.Double before = screenToWorld(p);
        scale = clamp(scale * factor, 0.04, 16.0);
        viewX = before.x - p.x / scale;
        viewY = before.y - p.y / scale;
        autoFit = false;
        repaint();
    }

    private Point2D.Double screenToWorld(Point p) {
        return new Point2D.Double(viewX + p.x / scale, viewY + p.y / scale);
    }

    private double screenX(double worldX) {
        return (worldX - viewX) * scale;
    }

    private double screenY(double worldY) {
        return (worldY - viewY) * scale;
    }

    /**
     * Package-private test hook: the current screen position of a residue centre.
     */
    Point residueScreenPoint(int residue) {
        if (structure == null || layout == null || residue < 0 || residue >= structure.length()) return null;
        return new Point((int) round(screenX(layout.x(residue))), (int) round(screenY(layout.y(residue))));
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            if (structure == null || layout == null) {
                paintEmpty(g2);
                return;
            }
            if (pendingFit && getWidth() > 0 && getHeight() > 0) fitToView();
            Color background = structure.theme().background();
            g2.setColor(background);
            g2.fillRect(0, 0, getWidth(), getHeight());

            Graphics2D view = (Graphics2D) g2.create();
            try {
                view.translate(-viewX * scale, -viewY * scale);
                view.scale(scale, scale);
                DiagramRenderer.render(structure, layout, selection, new GraphicsSink(view), true);
            } finally {
                view.dispose();
            }

            paintHeaderAndHints(g2);
            if (hoverResidue >= 0) paintHover(g2);
            paintMarquee(g2);
        } finally {
            g2.dispose();
        }
    }

    private void paintEmpty(Graphics2D g) {
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Ui.MUTED);
        g.setFont(Ui.font(16, Font.BOLD));
        String text = tr("Select or create an RNA structure to begin", "请选择一个或新建一个 RNA 结构开始");
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, getHeight() / 2);
    }

    private void paintHeaderAndHints(Graphics2D g) {
        Theme theme = structure.theme();
        Color background = theme.background();
        boolean light = Theme.luminance(background) > 0.5;
        Color ink = light ? Ui.TEXT : new Color(0xF8FAFC);
        Color muted = Theme.mix(ink, background, 0.38);
        Color accent = light ? Ui.ACCENT : new Color(0x5EEAD4);
        String title = structure.name();
        String subtitle = I18n.statsSummary(StructureStats.of(structure));
        Font titleFont = Ui.font(19, Font.BOLD);
        Font subFont = Ui.font(11, Font.PLAIN);
        FontMetrics tfm = g.getFontMetrics(titleFont);
        FontMetrics sfm = g.getFontMetrics(subFont);
        int maxText = max(tfm.stringWidth(title), sfm.stringWidth(subtitle));
        int panelW = min(max(260, maxText + 48), max(200, getWidth() - 32));
        int x = 18, y = 14, h = 55;
        g.setColor(new Color(background.getRed(), background.getGreen(), background.getBlue(), 238));
        g.fill(new RoundRectangle2D.Double(x, y, panelW, h, 15, 15));
        g.setColor(Theme.mix(background, light ? Color.BLACK : Color.WHITE, 0.10));
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x + 0.5, y + 0.5, panelW - 1, h - 1, 15, 15));
        g.setColor(accent);
        g.fill(new RoundRectangle2D.Double(x + 12, y + 15, 3.2, 25, 3.2, 3.2));
        g.setFont(titleFont);
        g.setColor(ink);
        g.drawString(clip(title, tfm, panelW - 40), x + 24, y + 27);
        g.setFont(subFont);
        g.setColor(muted);
        g.drawString(clip(subtitle, sfm, panelW - 40), x + 24, y + 44);

        if (getWidth() > 760) {
            String hint = tool == Tool.ROTATE
                    ? tr("Drag: move canvas   ·   Click: select   ·   Wheel: zoom", "拖拽：移动画布   ·   单击：选择   ·   滚轮：缩放")
                    : tr("Click: select   ·   Drag: box-select bases   ·   Shift-click/drag: add   ·   Wheel: zoom", "单击：选择   ·   拖拽：框选碱基   ·   Shift-单击/拖拽：加选   ·   滚轮：缩放");
            Font hintFont = Ui.font(10, Font.PLAIN);
            g.setFont(hintFont);
            FontMetrics hfm = g.getFontMetrics();
            int hx = getWidth() - hfm.stringWidth(hint) - 20;
            int hy = getHeight() - 12;
            g.setColor(muted);
            g.drawString(hint, hx, hy);
        }
        if (!selection.isEmpty()) {
            String badge = I18n.isChinese() ? "已选择 " + selection.size() + " 个对象" : selection.size() == 1 ? "1 object selected" : selection.size() + " objects selected";
            Font badgeFont = Ui.font(10, Font.BOLD);
            g.setFont(badgeFont);
            FontMetrics bfm = g.getFontMetrics();
            int bw = bfm.stringWidth(badge) + 20;
            int bx = 20, by = getHeight() - 30;
            g.setColor(new Color(background.getRed(), background.getGreen(), background.getBlue(), 232));
            g.fill(new RoundRectangle2D.Double(bx, by, bw, 21, 11, 11));
            g.setColor(accent);
            g.setStroke(new BasicStroke(1.2f));
            g.draw(new RoundRectangle2D.Double(bx + 0.5, by + 0.5, bw - 1, 20, 11, 11));
            g.setColor(ink);
            g.drawString(badge, bx + 10, by + 14);
        }
    }

    private static String clip(String text, FontMetrics fm, int maxWidth) {
        if (fm.stringWidth(text) <= maxWidth) return text;
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end) + ellipsis) > maxWidth) end--;
        return text.substring(0, max(0, end)) + ellipsis;
    }

    private void paintHover(Graphics2D g) {
        if (structure == null || layout == null || hoverResidue < 0) return;
        double sx = screenX(layout.x(hoverResidue));
        double sy = screenY(layout.y(hoverResidue));
        if (sx < -20 || sy < -20 || sx > getWidth() + 20 || sy > getHeight() + 20) return;
        Color background = structure.theme().background();
        Color accent = Theme.luminance(background) > 0.5 ? new Color(0x0EA5E9) : new Color(0xFBBF24);
        double radius = max(7.0, structure.theme().resolveResidue(structure.index(), hoverResidue).residueRadius() * scale + 3.5);
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 55));
        g.fill(new Ellipse2D.Double(sx - radius, sy - radius, radius * 2, radius * 2));
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 210));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new Ellipse2D.Double(sx - radius, sy - radius, radius * 2, radius * 2));
    }

    private void paintMarquee(Graphics2D g) {
        if (!marqueeActive || marqueeRect == null || marqueeRect.width < 4 || marqueeRect.height < 4) return;
        Color accent = new Color(0x0EA5E9);
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 24));
        g.fill(marqueeRect);
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 210));
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{6f, 4f}, 0f));
        g.draw(marqueeRect);
    }

    // ------------------------------------------------------------------ hit testing & selection

    private int hitTest(Point screenPoint) {
        if (structure == null || layout == null) return -1;
        StructureIndex index = structure.index();
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < index.length(); i++) {
            double dx = screenPoint.x - screenX(layout.x(i));
            double dy = screenPoint.y - screenY(layout.y(i));
            double d = hypot(dx, dy);
            double radius = max(8.0, structure.theme().resolveResidue(index, i).residueRadius() * scale + 3.0);
            if (d <= radius && d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    private List<String> selectionChain(int residue) {
        StructureIndex index = structure.index();
        List<String> chain = new ArrayList<>();
        chain.add("R:" + residue);
        int partner = index.partnerOf(residue);
        if (partner >= 0) chain.add("P:" + min(residue, partner));
        int h = index.helixOfResidue(residue);
        if (h >= 0) {
            chain.add("H:" + h);
            chain.add("BR:" + h);
        } else {
            int j = index.junctionOfResidue(residue);
            if (j >= 0) {
                chain.add("J:" + j);
                int parentHelix = index.junction(j).parentHelixId;
                if (parentHelix >= 0) chain.add("BR:" + parentHelix);
            }
        }
        return chain;
    }

    private String keyForMode(int residue) {
        StructureIndex index = structure.index();
        int h = index.helixOfResidue(residue);
        int partner = index.partnerOf(residue);
        int directJunction = index.junctionOfResidue(residue);
        return switch (selectionMode) {
            case MODE_RESIDUE -> "R:" + residue;
            case MODE_PAIR -> partner >= 0 ? "P:" + min(residue, partner) : "R:" + residue;
            case MODE_HELIX -> h >= 0 ? "H:" + h : null;
            case MODE_JUNCTION ->
                    directJunction >= 0 ? "J:" + directJunction : (h >= 0 ? "J:" + index.helix(h).childJunctionId : null);
            case MODE_BRANCH ->
                    h >= 0 ? "BR:" + h : (directJunction >= 0 && index.junction(directJunction).parentHelixId >= 0 ? "BR:" + index.junction(directJunction).parentHelixId : null);
            default -> null;
        };
    }

    private void handleResidueClick(int residue, boolean shift) {
        List<String> chain = selectionChain(residue);
        String key;
        if (MODE_AUTO.equals(selectionMode)) {
            long now = System.currentTimeMillis();
            if (!shift && lastClickResidue == residue && now - lastClickTime <= 1600L) {
                clickLevel = (clickLevel + 1) % chain.size();
            } else {
                clickLevel = 0;
            }
            lastClickResidue = residue;
            lastClickTime = now;
            key = chain.get(clickLevel);
        } else {
            key = keyForMode(residue);
            lastClickResidue = -1;
            clickLevel = 0;
            if (key == null) {
                host.setStatus(tr("That residue does not belong to the requested selection type.", "该残基不属于所要求的对象类型。"));
                return;
            }
        }
        if (shift) {
            Set<String> next = new LinkedHashSet<>(selection);
            if (!next.add(key)) next.remove(key);
            host.setSelection(next);
            lastClickResidue = -1;
            clickLevel = 0;
        } else {
            Set<String> next = new LinkedHashSet<>();
            next.add(key);
            host.setSelection(next);
        }
        host.setStatus(tr("Selected ", "已选择 ") + describeKey(key) + "。" + (MODE_AUTO.equals(selectionMode) ? tr("Click the same residue again to climb to its parent.", "再次点击同一残基可逐级选择其父对象。") : ""));
    }

    private String describeKey(String key) {
        StructureIndex index = structure.index();
        try {
            int id = Integer.parseInt(key.substring(key.indexOf(':') + 1));
            return switch (key.substring(0, key.indexOf(':'))) {
                case "R" -> tr("residue ", "残基 ") + (id + 1) + " (" + structure.sequence().charAt(id) + ")";
                case "P" -> {
                    int partner = index.partnerOf(id);
                    int left = min(id, partner);
                    int right = max(id, partner);
                    yield tr("base pair ", "碱基对 ") + (left + 1) + "–" + (right + 1) + " (" + structure.sequence().charAt(left) + "–" + structure.sequence().charAt(right) + ")";
                }
                case "H" -> {
                    Helix h = index.helix(id);
                    yield tr("helix H", "螺旋 H") + id + " · " + h.pairCount() + " bp · " + tr("residues ", "残基 ") + (h.outerLeft + 1) + "–" + (h.innerLeft + 1) + tr(" paired with ", " 与 ") + (h.innerRight + 1) + "–" + (h.outerRight + 1);
                }
                case "J" -> {
                    Junction j = index.junction(id);
                    yield tr("junction J", "连接区 J") + id + " · " + j.type + " · " + j.residues.size() + tr(" unpaired nt · ", " 个未配对核苷酸 · ") + j.childHelices.size() + tr(" child helices", " 个子螺旋");
                }
                case "BR" ->
                        tr("branch from helix H", "来自螺旋 H") + id + " 的分支 · " + index.branchHelixIds(id).size() + tr(" helices · ", " 个螺旋 · ") + index.branchResidues(id).size() + tr(" residues", " 个残基");
                default -> key;
            };
        } catch (RuntimeException ex) {
            return key;
        }
    }

    private void updateHoverStatus() {
        if (hoverResidue < 0 || structure == null) {
            host.setStatus(defaultHint());
            return;
        }
        StructureIndex index = structure.index();
        int r = hoverResidue;
        StringBuilder b = new StringBuilder();
        b.append(tr("Residue ", "残基 ")).append(r + 1).append(" · ").append(structure.sequence().charAt(r));
        int partner = index.partnerOf(r);
        int h = index.helixOfResidue(r);
        if (partner >= 0) {
            int left = min(r, partner);
            int right = max(r, partner);
            b.append(" · ").append(BasePair.pairClass(structure.sequence().charAt(left), structure.sequence().charAt(right))).append(tr(" pair with residue ", " 配对残基 ")).append(partner + 1);
            b.append(h >= 0 ? tr(" · helix H", " · 螺旋 H") + h : tr(" · pseudoknot / crossing link", " · 假结 / 交叉连接"));
        } else {
            int j = index.junctionOfResidue(r);
            if (j >= 0)
                b.append(tr(" · unpaired · ", " · 未配对 · ")).append(I18n.junctionType(index.junction(j).type)).append(" J").append(j);
        }
        host.setStatus(b.toString());
    }

    private String defaultHint() {
        if (tool == Tool.ROTATE)
            return tr("Move tool: drag to move the canvas, click a residue to select it, and use the wheel to zoom. Use the Layout tab for rotation and ring size.",
                    "移动工具：拖拽移动画布，单击残基进行选择，滚轮缩放。旋转和圆环大小请使用“布局”标签页。");
        return tr("Click a residue to select it; drag to box-select multiple bases. Shift-click or Shift-drag adds to the selection.",
                "单击残基进行选择；拖拽可框选多个碱基；Shift-单击或 Shift-拖拽可加选。");
    }

    public String describeSelectionSummary() {
        if (structure == null || selection.isEmpty()) return tr("No selection", "未选择对象");
        return describeKey(selection.iterator().next()) + (selection.size() > 1 ? " (+" + (selection.size() - 1) + " more)" : "");
    }

    // ------------------------------------------------------------------ mouse handling

    private void clearDragState() {
        pressPoint = null;
        lastPoint = null;
        marqueeRect = null;
        panning = false;
        panPending = false;
        marqueeActive = false;
        movedEnough = false;
        pendingResidue = -1;
        updateCursor();
    }

    private void updateCursor() {
        if (panning) {
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        } else if (tool == Tool.ROTATE) {
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        } else if (hoverResidue >= 0) {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        } else {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void panTo(Point point) {
        int dx = point.x - lastPoint.x;
        int dy = point.y - lastPoint.y;
        viewX -= dx / scale;
        viewY -= dy / scale;
        autoFit = false;
        lastPoint = point;
        repaint();
    }

    private void selectResiduesInMarquee(Rectangle rect, boolean additive) {
        LinkedHashSet<String> keys = additive ? new LinkedHashSet<>(selection) : new LinkedHashSet<>();
        int added = 0;
        for (int r = 0; r < structure.length(); r++) {
            Point point = residueScreenPoint(r);
            if (point != null && rect.contains(point) && keys.add("R:" + r)) added++;
        }
        host.setSelection(keys);
        if (added == 0) {
            host.setStatus(additive
                    ? tr("No new residues in the selection box.", "框选区域内没有新的残基。")
                    : tr("No residues in the selection box.", "框选区域内没有残基。"));
        } else {
            host.setStatus(tr("Selected " + added + (added == 1 ? " residue." : " residues."),
                    "已选择 " + added + " 个残基。"));
        }
    }

    private final class MouseHandler extends MouseAdapter {
        @Override
        public void mousePressed(MouseEvent e) {
            if (structure == null) return;
            int button = e.getButton();
            if (button != MouseEvent.BUTTON1 && button != MouseEvent.BUTTON2) return;
            requestFocusInWindow();
            pressPoint = e.getPoint();
            lastPoint = pressPoint;
            marqueeRect = null;
            movedEnough = false;
            pendingResidue = -1;
            marqueeActive = false;
            panning = false;
            panPending = false;
            if (button == MouseEvent.BUTTON2) {
                panning = true;
                updateCursor();
                return;
            }
            pendingResidue = hitTest(e.getPoint());
            if (tool == Tool.ROTATE) panPending = true;
            else marqueeActive = true;
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            if (structure == null || pressPoint == null) return;
            if (panning) {
                panTo(e.getPoint());
                return;
            }
            if (!movedEnough && pressPoint.distance(e.getPoint()) > 3.0) movedEnough = true;
            if (panPending) {
                if (!movedEnough) return;
                panPending = false;
                panning = true;
                updateCursor();
                panTo(e.getPoint());
                return;
            }
            if (marqueeActive && movedEnough) {
                int x = min(pressPoint.x, e.getX());
                int y = min(pressPoint.y, e.getY());
                int w = abs(e.getX() - pressPoint.x);
                int h = abs(e.getY() - pressPoint.y);
                marqueeRect = new Rectangle(x, y, w, h);
                repaint();
            }
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            if (structure == null || pressPoint == null) return;
            int button = e.getButton();
            if (button != MouseEvent.BUTTON1 && button != MouseEvent.BUTTON2) return;
            if (panning) {
                panning = false;
                panPending = false;
                pressPoint = null;
                updateCursor();
                repaint();
                return;
            }
            if (marqueeActive) {
                Rectangle rect = marqueeRect;
                boolean dragged = movedEnough && rect != null && rect.width >= 3 && rect.height >= 3;
                marqueeActive = false;
                marqueeRect = null;
                pressPoint = null;
                if (dragged) {
                    pendingResidue = -1;
                    selectResiduesInMarquee(rect, e.isShiftDown());
                } else {
                    int residue = pendingResidue;
                    pendingResidue = -1;
                    if (residue >= 0) {
                        handleResidueClick(residue, e.isShiftDown());
                    } else if (!e.isShiftDown()) {
                        host.setSelection(new LinkedHashSet<>());
                    } else {
                        host.setStatus(defaultHint());
                    }
                }
                repaint();
                return;
            }
            if (panPending) {
                panPending = false;
                int residue = pendingResidue;
                pendingResidue = -1;
                pressPoint = null;
                updateCursor();
                if (residue >= 0) handleResidueClick(residue, e.isShiftDown());
                else if (!e.isShiftDown()) host.setSelection(new LinkedHashSet<>());
                else host.setStatus(defaultHint());
                repaint();
                return;
            }
            pressPoint = null;
            pendingResidue = -1;
            updateCursor();
            repaint();
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            if (structure == null || pressPoint != null) return;
            int hit = hitTest(e.getPoint());
            if (hit != hoverResidue) {
                hoverResidue = hit;
                updateCursor();
                repaint();
                updateHoverStatus();
            }
        }

        @Override
        public void mouseExited(MouseEvent e) {
            if (hoverResidue >= 0) {
                hoverResidue = -1;
                updateCursor();
                repaint();
                host.setStatus(defaultHint());
            }
        }

        @Override
        public void mouseWheelMoved(MouseWheelEvent e) {
            if (structure == null) return;
            double factor = pow(1.12, -e.getPreciseWheelRotation());
            zoomAt(e.getPoint(), factor);
        }
    }
}
