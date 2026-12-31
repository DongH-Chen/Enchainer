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
 * Interactive RNA 2D canvas: wheel zoom, rubber-band zoom window, panning,
 * click selection (with parent escalation), and drag rotation of branches.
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
    private Rectangle zoomRect;
    private boolean panning;
    private boolean panPending;
    private boolean zoomRectActive;
    private boolean movedEnough;
    private int pendingResidue = -1;

    private boolean rotatePending;
    private boolean rotating;
    private boolean gestureBegan;
    private int rotateKind;
    private int rotateTargetId;
    private double rotatePivotX;
    private double rotatePivotY;
    private double rotateBaseValue;
    private double rotateLastAngle;
    private double rotateAccum;

    private boolean resizePending;
    private boolean resizing;
    private int resizeJunctionId;
    private double resizePivotX;
    private double resizePivotY;
    private double resizeStartDistance;
    private double resizeStartScale;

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
        rotatePending = false;
        rotating = false;
        resizePending = false;
        resizing = false;
        updateCursor();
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
            if (hoverResidue >= 0 && !rotating) paintHover(g2);
            paintZoomRect(g2);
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
            String hint = tool == Tool.ROTATE ? tr("Drag a branch to rotate · Drag inside a loop to rotate · Shift-drag a loop to resize its ring", "拖拽分支旋转 · 在环内拖拽旋转圆环 · Shift-拖拽圆环调整大小") : tr("Wheel: zoom   ·   Drag: pan canvas   ·   Shift-drag empty: zoom window   ·   Shift-click: multi-select", "滚轮：缩放   ·   拖拽：平移画布   ·   Shift-拖拽空白处：框选缩放   ·   Shift-单击：多选");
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

    private void paintZoomRect(Graphics2D g) {
        if (!zoomRectActive || zoomRect == null || zoomRect.width < 4 || zoomRect.height < 4) return;
        Color accent = new Color(0x0EA5E9);
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 24));
        g.fill(zoomRect);
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 210));
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{6f, 4f}, 0f));
        g.draw(zoomRect);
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
            return tr("Move tool: drag a helix branch around its parent junction, drag inside a loop to rotate it, or Shift-drag a loop to resize its ring.", "移动工具：拖拽螺旋分支绕父连接区旋转，在环内拖拽可旋转圆环，Shift-拖拽圆环可调整大小。");
        return tr("Click a residue to select it; click it again to climb to its pair, helix, junction and branch. Shift-click adds to the selection.", "单击残基进行选择；再次点击可逐级选择碱基对、螺旋、连接区和分支。Shift-单击可加入多选。");
    }

    public String describeSelectionSummary() {
        if (structure == null || selection.isEmpty()) return tr("No selection", "未选择对象");
        return describeKey(selection.iterator().next()) + (selection.size() > 1 ? " (+" + (selection.size() - 1) + " more)" : "");
    }

    // ------------------------------------------------------------------ mouse handling

    private void clearDragState() {
        pressPoint = null;
        lastPoint = null;
        zoomRect = null;
        panning = false;
        panPending = false;
        zoomRectActive = false;
        movedEnough = false;
        pendingResidue = -1;
        rotatePending = false;
        rotating = false;
        resizePending = false;
        resizing = false;
        gestureBegan = false;
        updateCursor();
    }

    private void prepareRotation(int residue, Point screenPoint) {
        StructureIndex index = structure.index();
        Point2D.Double world = screenToWorld(screenPoint);
        int h = index.helixOfResidue(residue);
        if (h >= 0) {
            LayoutResult.JunctionGeometry parent = layout.junction(index.helix(h).parentJunctionId);
            rotateKind = 0;
            rotateTargetId = h;
            rotatePivotX = parent.cx();
            rotatePivotY = parent.cy();
            rotateBaseValue = structure.layoutModel().helixAngle(h);
        } else {
            int j = index.junctionOfResidue(residue);
            if (j < 0) return;
            LayoutResult.JunctionGeometry jg = layout.junction(j);
            rotateKind = 1;
            rotateTargetId = j;
            rotatePivotX = jg.cx();
            rotatePivotY = jg.cy();
            rotateBaseValue = structure.layoutModel().junctionAngle(j);
        }
        rotateLastAngle = atan2(world.y - rotatePivotY, world.x - rotatePivotX);
        rotateAccum = 0.0;
        rotatePending = true;
        rotating = false;
        resizePending = false;
        resizing = false;
        gestureBegan = false;
    }

    private void prepareJunctionRotation(int junctionId, Point screenPoint) {
        StructureIndex index = structure.index();
        if (junctionId < 0 || junctionId >= index.junctions().size()) return;
        LayoutResult.JunctionGeometry jg = layout.junction(junctionId);
        if (jg == null) return;
        Point2D.Double world = screenToWorld(screenPoint);
        rotateKind = 1;
        rotateTargetId = junctionId;
        rotatePivotX = jg.cx();
        rotatePivotY = jg.cy();
        rotateBaseValue = structure.layoutModel().junctionAngle(junctionId);
        rotateLastAngle = atan2(world.y - rotatePivotY, world.x - rotatePivotX);
        rotateAccum = 0.0;
        rotatePending = true;
        rotating = false;
        resizePending = false;
        resizing = false;
        gestureBegan = false;
    }

    private void prepareResize(int junctionId, Point screenPoint) {
        StructureIndex index = structure.index();
        if (junctionId < 0 || junctionId >= index.junctions().size()) return;
        LayoutResult.JunctionGeometry jg = layout.junction(junctionId);
        if (jg == null) return;
        Point2D.Double world = screenToWorld(screenPoint);
        resizeJunctionId = junctionId;
        resizePivotX = jg.cx();
        resizePivotY = jg.cy();
        resizeStartDistance = Math.max(1e-3, hypot(world.x - jg.cx(), world.y - jg.cy()));
        resizeStartScale = structure.layoutModel().junctionScale(junctionId);
        resizePending = true;
        resizing = false;
        rotatePending = false;
        rotating = false;
        gestureBegan = false;
    }

    /**
     * Junction addressed by a drag: residue → its helix's parent junction, otherwise the smallest loop containing the point.
     */
    private int junctionAt(Point screenPoint, int hitResidue) {
        StructureIndex index = structure.index();
        if (hitResidue >= 0) {
            int h = index.helixOfResidue(hitResidue);
            if (h >= 0) return index.helix(h).parentJunctionId;
            return index.junctionOfResidue(hitResidue);
        }
        Point2D.Double world = screenToWorld(screenPoint);
        int best = -1;
        double bestRadius = Double.MAX_VALUE;
        double tolerance = 7.0 / Math.max(0.04, scale);
        for (LayoutResult.JunctionGeometry jg : layout.junctions().values()) {
            double d = hypot(world.x - jg.cx(), world.y - jg.cy());
            if (d <= jg.radius() + tolerance && jg.radius() < bestRadius) {
                best = jg.id();
                bestRadius = jg.radius();
            }
        }
        return best;
    }

    private void updateResize(Point screenPoint) {
        Point2D.Double world = screenToWorld(screenPoint);
        double distance = hypot(world.x - resizePivotX, world.y - resizePivotY);
        double factor = distance / resizeStartDistance;
        double scaleValue = Math.clamp(resizeStartScale * factor, LayoutModel.MIN_JUNCTION_SCALE, LayoutModel.MAX_JUNCTION_SCALE);
        LayoutModel model = structure.layoutModel().copy();
        model.setJunctionScale(resizeJunctionId, scaleValue);
        host.previewLayout(model);
    }

    private void updateRotation(Point screenPoint) {
        Point2D.Double world = screenToWorld(screenPoint);
        double angle = atan2(world.y - rotatePivotY, world.x - rotatePivotX);
        double delta = angle - rotateLastAngle;
        while (delta > PI) delta -= PI * 2.0;
        while (delta < -PI) delta += PI * 2.0;
        rotateAccum += toDegrees(delta);
        rotateLastAngle = angle;
        LayoutModel model = structure.layoutModel().copy();
        if (rotateKind == 0) model.setHelixAngle(rotateTargetId, rotateBaseValue + rotateAccum);
        else model.setJunctionAngle(rotateTargetId, rotateBaseValue + rotateAccum);
        host.previewLayout(model);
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

    private final class MouseHandler extends MouseAdapter {
        @Override
        public void mousePressed(MouseEvent e) {
            if (structure == null || e.getButton() == MouseEvent.BUTTON3) return;
            requestFocusInWindow();
            pressPoint = e.getPoint();
            lastPoint = pressPoint;
            zoomRect = null;
            movedEnough = false;
            pendingResidue = -1;
            rotatePending = false;
            rotating = false;
            resizePending = false;
            resizing = false;
            gestureBegan = false;
            zoomRectActive = false;
            panning = false;
            panPending = false;
            if (e.getButton() == MouseEvent.BUTTON2 || e.isAltDown()) {
                panning = true;
                updateCursor();
                return;
            }
            if (e.getButton() != MouseEvent.BUTTON1) return;
            int hit = hitTest(e.getPoint());
            if (tool == Tool.ROTATE) {
                int junction = junctionAt(e.getPoint(), hit);
                if (e.isShiftDown() && junction >= 0) {
                    prepareResize(junction, e.getPoint());
                } else if (hit >= 0) {
                    prepareRotation(hit, e.getPoint());
                } else if (junction >= 0) {
                    prepareJunctionRotation(junction, e.getPoint());
                } else if (e.isShiftDown()) {
                    zoomRectActive = true;
                } else {
                    panPending = true;
                }
            } else if (hit >= 0) {
                pendingResidue = hit;
                panPending = true;
            } else if (e.isShiftDown()) {
                zoomRectActive = true;
            } else {
                panPending = true;
            }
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
            if (resizePending || resizing) {
                if (!movedEnough) return;
                if (!gestureBegan) {
                    gestureBegan = true;
                    resizing = true;
                    resizePending = false;
                    autoFit = false;
                    host.beginLayoutGesture();
                }
                updateResize(e.getPoint());
                lastPoint = e.getPoint();
                return;
            }
            if (rotatePending || rotating) {
                if (!movedEnough) return;
                if (!gestureBegan) {
                    gestureBegan = true;
                    rotating = true;
                    rotatePending = false;
                    autoFit = false;
                    host.beginLayoutGesture();
                }
                updateRotation(e.getPoint());
                lastPoint = e.getPoint();
                return;
            }
            if (zoomRectActive && movedEnough) {
                int x = min(pressPoint.x, e.getX());
                int y = min(pressPoint.y, e.getY());
                int w = abs(e.getX() - pressPoint.x);
                int h = abs(e.getY() - pressPoint.y);
                zoomRect = new Rectangle(x, y, w, h);
                lastPoint = e.getPoint();
                repaint();
            }
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            if (structure == null || pressPoint == null || e.getButton() == MouseEvent.BUTTON3) return;
            if (panning) {
                panning = false;
                panPending = false;
                pressPoint = null;
                updateCursor();
                repaint();
                return;
            }
            if (panPending) {
                panPending = false;
                if (!e.isShiftDown() && pendingResidue < 0) {
                    pressPoint = null;
                    updateCursor();
                    host.setSelection(new LinkedHashSet<>());
                    repaint();
                    return;
                }
            }
            if (rotating) {
                rotating = false;
                rotatePending = false;
                gestureBegan = false;
                pressPoint = null;
                updateCursor();
                host.finishLayoutGesture();
                host.setStatus(tr("Branch rotated. Use Undo Layout (Ctrl+Alt+Z) to revert.", "分支已旋转。可按 Ctrl+Alt+Z 撤销布局操作。"));
                repaint();
                return;
            }
            if (resizing) {
                resizing = false;
                resizePending = false;
                gestureBegan = false;
                pressPoint = null;
                updateCursor();
                host.finishLayoutGesture();
                host.setStatus(tr("Ring J" + resizeJunctionId + " resized. Use Undo Layout (Ctrl+Alt+Z) to revert.", "圆环 J" + resizeJunctionId + " 已调整大小。可按 Ctrl+Alt+Z 撤销布局操作。"));
                repaint();
                return;
            }
            if (resizePending) {
                resizePending = false;
                pressPoint = null;
                updateCursor();
                repaint();
                return;
            }
            if (rotatePending) {
                rotatePending = false;
                int residue = hitTest(e.getPoint());
                pressPoint = null;
                updateCursor();
                if (residue >= 0) handleResidueClick(residue, e.isShiftDown());
                repaint();
                return;
            }
            if (zoomRectActive) {
                Rectangle rect = zoomRect;
                zoomRectActive = false;
                pressPoint = null;
                if (movedEnough && rect != null && rect.width > 8 && rect.height > 8) {
                    zoomToRect(rect);
                    zoomRect = null;
                    repaint();
                    return;
                }
                zoomRect = null;
                if (!e.isShiftDown()) host.setSelection(new LinkedHashSet<>());
                else host.setStatus(defaultHint());
                pressPoint = null;
                repaint();
                return;
            }
            boolean clicked = !movedEnough && pendingResidue >= 0;
            int residue = pendingResidue;
            pressPoint = null;
            pendingResidue = -1;
            if (clicked) handleResidueClick(residue, e.isShiftDown());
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

    private void zoomToRect(Rectangle rect) {
        Point2D.Double a = screenToWorld(new Point(rect.x, rect.y));
        Point2D.Double b = screenToWorld(new Point(rect.x + rect.width, rect.y + rect.height));
        double minX = min(a.x, b.x), minY = min(a.y, b.y), maxX = max(a.x, b.x), maxY = max(a.y, b.y);
        double availW = max(80.0, getWidth() - 56.0);
        double availH = max(80.0, getHeight() - 104.0);
        scale = clamp(min(availW / (maxX - minX), availH / (maxY - minY)), 0.04, 16.0);
        viewX = (minX + maxX) / 2.0 - getWidth() / (2.0 * scale);
        viewY = (minY + maxY) / 2.0 - (72.0 + availH / 2.0) / scale;
        autoFit = false;
        host.setStatus(tr("Zoomed into selection region.", "已缩放到所选区域。"));
    }
}
