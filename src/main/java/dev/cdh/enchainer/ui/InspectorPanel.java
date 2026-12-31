package dev.cdh.enchainer.ui;

import com.formdev.flatlaf.FlatClientProperties;
import dev.cdh.enchainer.model.BasePair;
import dev.cdh.enchainer.model.ElementStyle;
import dev.cdh.enchainer.model.Helix;
import dev.cdh.enchainer.model.Junction;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureIndex;
import dev.cdh.enchainer.model.StructureStats;
import dev.cdh.enchainer.model.StylePatch;
import dev.cdh.enchainer.model.ThemeFactory;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.cdh.enchainer.ui.I18n.tr;

import static java.lang.Math.clamp;

/**
 * Right-hand inspector with three tabs: per-object style editing, layout
 * controls / branch rotation, and a live structural analysis of the current 2D.
 */
public final class InspectorPanel extends JPanel {
    private final EnchainerApp app;
    private final JTabbedPane tabs = new JTabbedPane();

    // Style tab
    private final JLabel scopeKicker = Ui.label("EDITING", 9, Font.BOLD, Ui.ACCENT);
    private final JLabel scopeTitle = Ui.label(tr("Whole structure", "整个结构"), 14, Font.BOLD, Ui.TEXT);
    private final JLabel scopeDetail = Ui.label("", 11, Font.PLAIN, Ui.MUTED);
    private final JComboBox<String> presetCombo = new JComboBox<>(ThemeFactory.presetNames().toArray(String[]::new));
    private final JButton applyPresetButton = Ui.primaryButton(tr("Apply", "应用"), null, null);
    private final ColorButton fillBtn = new ColorButton(new Color(0x64748B));
    private final ColorButton strokeBtn = new ColorButton(new Color(0x334155));
    private final ColorButton backboneBtn = new ColorButton(new Color(0x94A3B8));
    private final ColorButton pairBtn = new ColorButton(new Color(0x94A3B8));
    private final ColorButton labelBtn = new ColorButton(Color.WHITE);
    private final JSlider lineSlider = slider(5, 60, 17);
    private final JSlider pairWidthSlider = slider(5, 50, 15);
    private final JSlider radiusSlider = slider(20, 100, 48);
    private final JSlider fontSlider = slider(80, 260, 102);
    private final JSlider detailSlider = slider(1, 5, 5);
    private final JLabel lineValue = valueLabel("1.7");
    private final JLabel pairWidthValue = valueLabel("1.5");
    private final JLabel radiusValue = valueLabel("4.8");
    private final JLabel fontValue = valueLabel("10.2");
    private final JLabel detailValue = valueLabel("5 · Full");
    private final JCheckBox lettersBox = new JCheckBox(tr("Residue letters", "残基字母"));
    private final JCheckBox numbersBox = new JCheckBox(tr("Residue numbers", "残基编号"));
    private final JButton resetStyleButton = Ui.secondaryButton(tr("Reset whole theme", "重置整个主题"), null, null);
    private final JButton copyThemeButton = Ui.secondaryButton(tr("Copy theme to collection", "复制主题到集合"), null, null);
    private final Map<JSlider, Integer> gestureIds = new HashMap<>();
    private final Map<JSlider, Boolean> gestureActive = new HashMap<>();

    // Layout tab
    private final JLabel rotationTargetLabel = Ui.label(tr("No rotatable selection", "没有可旋转的选择"), 13, Font.BOLD, Ui.TEXT);
    private final JLabel rotationValueLabel = Ui.label("", 11, Font.PLAIN, Ui.MUTED);
    private final JButton rotateMinus = Ui.secondaryButton("−15°", null, null);
    private final JButton rotatePlus = Ui.secondaryButton("+15°", null, null);
    private final JButton resetBranchButton = Ui.secondaryButton(tr("Reset", "重置"), null, null);
    private final JLabel ringTargetLabel = Ui.label(tr("No ring selected", "未选择圆环"), 13, Font.BOLD, Ui.TEXT);
    private final JLabel ringValueLabel = Ui.label("", 11, Font.PLAIN, Ui.MUTED);
    private final JSlider ringSlider = slider(50, 250, 100);
    private final JButton resetRingButton = Ui.secondaryButton(tr("Reset", "重置"), null, null);
    private boolean ringGestureActive;

    // Analysis tab
    private final JPanel statsGrid = new JPanel(new GridLayout(2, 2, 8, 8));
    private final JLabel pseudoSummary = Ui.label("", 11, Font.BOLD, Ui.MUTED);
    private final CompositionBar compositionBar = new CompositionBar();
    private final JLabel compositionLegend = new JLabel();
    private final JPanel pairBarsPanel = new JPanel();
    private final JPanel junctionListPanel = new JPanel();
    private final JPanel helixListPanel = new JPanel();
    private final JLabel sourceLabel = new JLabel();

    private boolean updating;
    private boolean analysisBuilt;
    private RnaStructure analysisStructure;
    private String analysisSignature = "";

    public InspectorPanel(EnchainerApp app) {
        this.app = app;
        setLayout(new BorderLayout(0, 8));
        setBackground(Ui.BG);
        setPreferredSize(new Dimension(348, 620));
        setMinimumSize(new Dimension(310, 320));
        setBorder(new EmptyBorder(12, 10, 10, 12));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.sectionLabel(tr("Inspector", "检查器")), BorderLayout.WEST);
        JLabel hint = Ui.label(tr("Every change is undoable", "所有修改都可以撤销"), 10, Font.PLAIN, Ui.FAINT);
        header.add(hint, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        tabs.setFont(Ui.font(12, Font.BOLD));
        tabs.setBorder(BorderFactory.createLineBorder(Ui.BORDER, 1, true));
        tabs.putClientProperty(FlatClientProperties.TABBED_PANE_TAB_HEIGHT, 40);
        tabs.addTab(tr("Style", "样式"), styleTab());
        tabs.addTab(tr("Layout", "布局"), layoutTab());
        tabs.addTab(tr("Analysis", "分析"), analysisTab());
        add(tabs, BorderLayout.CENTER);

        wireStyleEvents();
        wireLayoutEvents();
    }

    // ------------------------------------------------------------------ tab construction

    private JComponent styleTab() {
        JPanel content = verticalContent();
        GridBagConstraints gc = gbc(0);

        Ui.RoundedPanel scope = new Ui.RoundedPanel(Ui.ACCENT_SOFT, Ui.ACCENT_LINE, 13);
        scope.setLayout(new BoxLayout(scope, BoxLayout.Y_AXIS));
        scope.setBorder(new EmptyBorder(10, 11, 10, 11));
        scopeKicker.setAlignmentX(LEFT_ALIGNMENT);
        scopeTitle.setAlignmentX(LEFT_ALIGNMENT);
        scopeDetail.setAlignmentX(LEFT_ALIGNMENT);
        scope.add(scopeKicker);
        scope.add(Box.createVerticalStrut(2));
        scope.add(scopeTitle);
        scope.add(Box.createVerticalStrut(3));
        scope.add(scopeDetail);
        scopeDetail.setFont(Ui.font(11, Font.PLAIN));
        scopeDetail.setForeground(Ui.MUTED);
        content.add(scope, gc);
        gc.gridy++;

        JPanel preset = new JPanel();
        preset.setOpaque(false);
        preset.setLayout(new BoxLayout(preset, BoxLayout.Y_AXIS));
        preset.add(Ui.sectionLabel(tr("Theme preset (whole structure)", "主题预设（整个结构）")));
        JPanel presetRow = new JPanel(new BorderLayout(6, 0));
        presetRow.setOpaque(false);
        presetCombo.setFont(Ui.font(12, Font.PLAIN));
        presetCombo.putClientProperty(FlatClientProperties.STYLE, "arc: 11;");
        presetRow.add(presetCombo, BorderLayout.CENTER);
        applyPresetButton.setFont(Ui.font(11, Font.BOLD));
        presetRow.add(applyPresetButton, BorderLayout.EAST);
        presetRow.setAlignmentX(LEFT_ALIGNMENT);
        presetRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        preset.add(presetRow);
        preset.add(Box.createVerticalStrut(4));
        JLabel presetHint = smallHint(tr("Applies the palette, background and geometry defaults to the whole structure.",
                "将配色、背景和几何默认值应用到整个结构。"));
        preset.add(presetHint);
        content.add(preset, gc);
        gc.gridy++;

        JPanel colours = new JPanel();
        colours.setOpaque(false);
        colours.setLayout(new BoxLayout(colours, BoxLayout.Y_AXIS));
        colours.add(Ui.sectionLabel(tr("Colours", "颜色")));
        Ui.RoundedPanel colourCard = new Ui.RoundedPanel(Ui.SURFACE, Ui.BORDER, 13);
        colourCard.setLayout(new BoxLayout(colourCard, BoxLayout.Y_AXIS));
        colourCard.setBorder(new EmptyBorder(7, 9, 7, 9));
        colourCard.add(colourRow(tr("Fill", "填充"), fillBtn));
        colourCard.add(colourRow(tr("Outline", "描边"), strokeBtn));
        colourCard.add(colourRow(tr("Backbone", "骨架"), backboneBtn));
        colourCard.add(colourRow(tr("Base pair", "碱基对"), pairBtn));
        colourCard.add(colourRow(tr("Label", "标签"), labelBtn));
        colourCard.setAlignmentX(LEFT_ALIGNMENT);
        colours.add(colourCard);
        content.add(colours, gc);
        gc.gridy++;

        JPanel geometry = new JPanel();
        geometry.setOpaque(false);
        geometry.setLayout(new BoxLayout(geometry, BoxLayout.Y_AXIS));
        geometry.add(Ui.sectionLabel(tr("Geometry", "几何")));
        geometry.add(sliderBlock(tr("Line width", "线宽"), lineValue, lineSlider));
        geometry.add(Box.createVerticalStrut(4));
        geometry.add(sliderBlock(tr("Base-pair width", "碱基对线宽"), pairWidthValue, pairWidthSlider));
        geometry.add(Box.createVerticalStrut(4));
        geometry.add(sliderBlock(tr("Residue size", "残基大小"), radiusValue, radiusSlider));
        geometry.add(Box.createVerticalStrut(4));
        geometry.add(sliderBlock(tr("Label size", "标签字号"), fontValue, fontSlider));
        content.add(geometry, gc);
        gc.gridy++;

        JPanel detail = new JPanel();
        detail.setOpaque(false);
        detail.setLayout(new BoxLayout(detail, BoxLayout.Y_AXIS));
        detail.add(Ui.sectionLabel(tr("Detail", "细节")));
        JPanel checks = new JPanel(new GridLayout(1, 2, 4, 0));
        checks.setOpaque(false);
        checks.setAlignmentX(LEFT_ALIGNMENT);
        checks.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        configureCheck(lettersBox);
        configureCheck(numbersBox);
        checks.add(lettersBox);
        checks.add(numbersBox);
        detail.add(checks);
        detail.add(Box.createVerticalStrut(2));
        detail.add(sliderBlock(tr("Detail level", "细节级别"), detailValue, detailSlider));
        detail.add(smallHint(tr("1 minimal · 2 clean backbone · 3 letters · 4 letters + numbers · 5 full",
                "1 极简 · 2 干净骨架 · 3 字母 · 4 字母 + 编号 · 5 完整")));
        content.add(detail, gc);
        gc.gridy++;

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        actions.setOpaque(false);
        resetStyleButton.setFont(Ui.font(11, Font.BOLD));
        copyThemeButton.setFont(Ui.font(11, Font.PLAIN));
        actions.add(resetStyleButton);
        actions.add(copyThemeButton);
        actions.setAlignmentX(LEFT_ALIGNMENT);
        content.add(actions, gc);
        gc.gridy++;
        content.add(Box.createVerticalGlue(), gbc(gc.gridy));
        return scroll(content);
    }

    private JComponent layoutTab() {
        JPanel content = verticalContent();
        GridBagConstraints gc = gbc(0);

        JPanel intro = new JPanel();
        intro.setOpaque(false);
        intro.setLayout(new BoxLayout(intro, BoxLayout.Y_AXIS));
        intro.add(Ui.sectionLabel(tr("Automatic layout", "自动布局")));
        intro.add(wrapHint(tr("Every junction is laid out as a circle and child helices fan out in non-overlapping wedges. "
                + "Use manual rotation to refine a branch without losing that arrangement.",
                "每个连接区按圆环布局，子螺旋彼此错开。可以用手动旋转微调分支，而不会破坏自动布局。")));
        intro.add(Box.createVerticalStrut(8));
        JButton resetLayout = Ui.primaryButton(tr("Reset manual layout", "重置手动布局"), Icons.of("reset", 15, Color.WHITE), _ -> app.resetManualLayout());
        resetLayout.setAlignmentX(LEFT_ALIGNMENT);
        intro.add(resetLayout);
        content.add(intro, gc);
        gc.gridy++;

        JPanel target = new JPanel();
        target.setOpaque(false);
        target.setLayout(new BoxLayout(target, BoxLayout.Y_AXIS));
        target.add(Ui.sectionLabel(tr("Rotate selection", "旋转所选对象")));
        Ui.RoundedPanel card = new Ui.RoundedPanel(Ui.SURFACE, Ui.BORDER, 13);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(11, 11, 11, 11));
        rotationTargetLabel.setAlignmentX(LEFT_ALIGNMENT);
        rotationValueLabel.setAlignmentX(LEFT_ALIGNMENT);
        card.add(rotationTargetLabel);
        card.add(Box.createVerticalStrut(3));
        card.add(rotationValueLabel);
        card.add(Box.createVerticalStrut(9));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.setOpaque(false);
        buttons.setAlignmentX(LEFT_ALIGNMENT);
        rotateMinus.setFont(Ui.font(11, Font.BOLD));
        rotatePlus.setFont(Ui.font(11, Font.BOLD));
        resetBranchButton.setFont(Ui.font(11, Font.PLAIN));
        buttons.add(rotateMinus);
        buttons.add(rotatePlus);
        buttons.add(resetBranchButton);
        card.add(buttons);
        card.add(Box.createVerticalStrut(7));
        card.add(wrapHint(tr("Drag a helix branch in Move mode to rotate it around its parent junction. "
                + "Drag inside a loop to rotate its child branches.",
                "在移动模式下拖拽螺旋分支，使其绕父连接区旋转；在环内拖拽可旋转其子分支。")));
        target.add(card);
        content.add(target, gc);
        gc.gridy++;

        JPanel ring = new JPanel();
        ring.setOpaque(false);
        ring.setLayout(new BoxLayout(ring, BoxLayout.Y_AXIS));
        ring.add(Ui.sectionLabel(tr("Ring size", "圆环大小")));
        Ui.RoundedPanel ringCard = new Ui.RoundedPanel(Ui.SURFACE, Ui.BORDER, 13);
        ringCard.setLayout(new BoxLayout(ringCard, BoxLayout.Y_AXIS));
        ringCard.setBorder(new EmptyBorder(11, 11, 11, 11));
        ringTargetLabel.setAlignmentX(LEFT_ALIGNMENT);
        ringValueLabel.setAlignmentX(LEFT_ALIGNMENT);
        ringCard.add(ringTargetLabel);
        ringCard.add(Box.createVerticalStrut(8));
        ringSlider.setAlignmentX(LEFT_ALIGNMENT);
        ringSlider.setToolTipText(tr("Scale the selected loop relative to its automatic radius", "按自动半径的比例缩放所选圆环"));
        ringCard.add(sliderBlock(tr("Radius", "半径"), ringValueLabel, ringSlider));
        JPanel ringButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        ringButtons.setOpaque(false);
        ringButtons.setAlignmentX(LEFT_ALIGNMENT);
        resetRingButton.setFont(Ui.font(11, Font.PLAIN));
        ringButtons.add(resetRingButton);
        ringCard.add(ringButtons);
        ringCard.add(Box.createVerticalStrut(6));
        ringCard.add(wrapHint(tr("Select a loop, junction, helix or residue. Drag the slider or Shift-drag a loop in Move mode. "
                + "100% is the automatic radius; the range is 50%–250%.",
                "请选择圆环、连接区、螺旋或残基。拖动滑杆，或在移动模式下 Shift-拖拽圆环。100% 为自动半径，范围 50%–250%。")));
        ring.add(ringCard);
        content.add(ring, gc);
        gc.gridy++;

        JPanel tips = new JPanel();
        tips.setOpaque(false);
        tips.setLayout(new BoxLayout(tips, BoxLayout.Y_AXIS));
        tips.add(Ui.sectionLabel(tr("Canvas controls", "画布操作")));
        tips.add(tip(tr("Move tool", "移动工具"), tr("Switch from Select to Move, then drag a branch to rotate it, drag inside a loop to rotate it, "
                + "or Shift-drag a loop to resize its ring.",
                "切换到移动工具后，拖拽分支可旋转，在环内拖拽可旋转整个圆环，Shift-拖拽圆环可调整大小。")));
        tips.add(tip(tr("Zoom window", "框选缩放"), tr("In Select mode, Shift-drag on empty canvas to zoom into that rectangle.",
                "在选择模式下，Shift-拖拽空白处可缩放到该矩形区域。")));
        tips.add(tip(tr("Pan & zoom", "平移与缩放"), tr("Left-drag pans the canvas. The mouse wheel zooms around the pointer; Shift-drag on empty canvas zooms to a rectangle.",
                "左键拖拽可平移画布；滚轮围绕指针缩放；Shift-拖拽空白处可框选缩放。")));
        tips.add(tip(tr("History", "历史"), tr("Ctrl+Alt+Z undoes layout moves; Ctrl+Alt+Y redoes them. Theme history uses Ctrl+Z / Ctrl+Y.",
                "Ctrl+Alt+Z/Y 撤销/重做布局；主题历史使用 Ctrl+Z/Y。")));
        content.add(tips, gc);
        gc.gridy++;
        content.add(Box.createVerticalGlue(), gbc(gc.gridy));
        return scroll(content);
    }

    private JComponent analysisTab() {
        JPanel content = verticalContent();
        GridBagConstraints gc = gbc(0);

        statsGrid.setOpaque(false);
        content.add(statsGrid, gc);
        gc.gridy++;

        JPanel pseudoRow = new JPanel(new BorderLayout());
        pseudoRow.setOpaque(false);
        pseudoSummary.setBorder(new EmptyBorder(1, 2, 1, 2));
        pseudoRow.add(pseudoSummary, BorderLayout.WEST);
        content.add(pseudoRow, gc);
        gc.gridy++;

        JPanel composition = new JPanel();
        composition.setOpaque(false);
        composition.setLayout(new BoxLayout(composition, BoxLayout.Y_AXIS));
        composition.add(Ui.sectionLabel(tr("Base composition", "碱基组成")));
        compositionBar.setAlignmentX(LEFT_ALIGNMENT);
        compositionBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 16));
        composition.add(compositionBar);
        composition.add(Box.createVerticalStrut(5));
        compositionLegend.setFont(Ui.font(11, Font.PLAIN));
        compositionLegend.setAlignmentX(LEFT_ALIGNMENT);
        composition.add(compositionLegend);
        content.add(composition, gc);
        gc.gridy++;

        JPanel pairCard = new JPanel();
        pairCard.setOpaque(false);
        pairCard.setLayout(new BoxLayout(pairCard, BoxLayout.Y_AXIS));
        pairCard.add(Ui.sectionLabel(tr("Base-pair classes", "碱基对类型")));
        pairBarsPanel.setOpaque(false);
        pairBarsPanel.setLayout(new BoxLayout(pairBarsPanel, BoxLayout.Y_AXIS));
        pairBarsPanel.setAlignmentX(LEFT_ALIGNMENT);
        pairCard.add(pairBarsPanel);
        content.add(pairCard, gc);
        gc.gridy++;

        JPanel junctions = new JPanel();
        junctions.setOpaque(false);
        junctions.setLayout(new BoxLayout(junctions, BoxLayout.Y_AXIS));
        junctions.add(Ui.sectionLabel(tr("Junction inventory", "连接区列表")));
        junctions.add(smallHint(tr("Click a region to highlight it on the canvas.", "单击区域可在画布中高亮显示。")));
        junctions.add(Box.createVerticalStrut(4));
        junctionListPanel.setOpaque(false);
        junctionListPanel.setLayout(new BoxLayout(junctionListPanel, BoxLayout.Y_AXIS));
        junctionListPanel.setAlignmentX(LEFT_ALIGNMENT);
        junctions.add(junctionListPanel);
        content.add(junctions, gc);
        gc.gridy++;

        JPanel helices = new JPanel();
        helices.setOpaque(false);
        helices.setLayout(new BoxLayout(helices, BoxLayout.Y_AXIS));
        helices.add(Ui.sectionLabel(tr("Helix inventory", "螺旋列表")));
        helices.add(Box.createVerticalStrut(4));
        helixListPanel.setOpaque(false);
        helixListPanel.setLayout(new BoxLayout(helixListPanel, BoxLayout.Y_AXIS));
        helixListPanel.setAlignmentX(LEFT_ALIGNMENT);
        helices.add(helixListPanel);
        content.add(helices, gc);
        gc.gridy++;

        Ui.RoundedPanel source = new Ui.RoundedPanel(Ui.SURFACE_ALT, Ui.BORDER, 12);
        source.setLayout(new BorderLayout());
        source.setBorder(new EmptyBorder(9, 10, 9, 10));
        sourceLabel.setFont(Ui.font(11, Font.PLAIN));
        sourceLabel.setForeground(Ui.MUTED);
        source.add(sourceLabel, BorderLayout.CENTER);
        content.add(source, gc);
        gc.gridy++;
        content.add(Box.createVerticalGlue(), gbc(gc.gridy));
        return scroll(content);
    }

    // ------------------------------------------------------------------ event wiring

    private void wireStyleEvents() {
        presetCombo.addActionListener(_ -> {
            if (updating) return;
            Object selected = presetCombo.getSelectedItem();
            if (selected != null) app.applyPreset(selected.toString());
        });
        applyPresetButton.addActionListener(_ -> {
            Object selected = presetCombo.getSelectedItem();
            if (selected != null) app.applyPreset(selected.toString());
        });
        fillBtn.setOnColorChosen(c -> {
            app.applyStylePatch(new StylePatch().withFill(c), null, true);
            refresh(false);
        });
        strokeBtn.setOnColorChosen(c -> {
            app.applyStylePatch(new StylePatch().withStroke(c), null, false);
            refresh(false);
        });
        backboneBtn.setOnColorChosen(c -> {
            app.applyStylePatch(new StylePatch().withBackbone(c), null, false);
            refresh(false);
        });
        pairBtn.setOnColorChosen(c -> {
            app.applyStylePatch(new StylePatch().withPair(c), null, false);
            refresh(false);
        });
        labelBtn.setOnColorChosen(c -> {
            app.applyStylePatch(new StylePatch().withLabel(c), null, false);
            refresh(false);
        });

        lettersBox.addActionListener(_ -> {
            if (updating) return;
            app.applyStylePatch(new StylePatch().withShowLabel(lettersBox.isSelected()), null, false);
            refresh(false);
        });
        numbersBox.addActionListener(_ -> {
            if (updating) return;
            app.applyStylePatch(new StylePatch().withShowNumber(numbersBox.isSelected()), null, false);
            refresh(false);
        });
        resetStyleButton.addActionListener(_ -> app.resetStyleScope());
        copyThemeButton.addActionListener(_ -> app.applyThemeToCollection());

        registerSlider(lineSlider, "line", false, (slider, patch) -> patch.withLineWidth(slider.getValue() / 10.0), lineValue);
        registerSlider(pairWidthSlider, "pairWidth", false, (slider, patch) -> patch.withPairWidth(slider.getValue() / 10.0), pairWidthValue);
        registerSlider(radiusSlider, "radius", false, (slider, patch) -> patch.withResidueRadius(slider.getValue() / 10.0), radiusValue);
        registerSlider(fontSlider, "font", false, (slider, patch) -> patch.withFontSize(slider.getValue() / 10.0), fontValue);
        registerSlider(detailSlider, "detail", true, (slider, patch) -> patch.withDetail(slider.getValue()), detailValue);
    }

    private void wireLayoutEvents() {
        rotateMinus.addActionListener(_ -> app.rotateSelection(-15));
        rotatePlus.addActionListener(_ -> app.rotateSelection(15));
        resetBranchButton.addActionListener(_ -> app.resetSelectionRotation());
        resetRingButton.addActionListener(_ -> app.resetSelectionRing());
        ringSlider.addChangeListener(_ -> {
            if (updating) return;
            int value = ringSlider.getValue();
            ringValueLabel.setText(value + "%");
            double scale = value / 100.0;
            if (ringSlider.getValueIsAdjusting()) {
                if (!ringGestureActive) {
                    ringGestureActive = true;
                    app.beginLayoutGesture();
                }
                app.previewRingScale(scale);
            } else if (ringGestureActive) {
                ringGestureActive = false;
                app.previewRingScale(scale);
                app.finishLayoutGesture();
            } else {
                app.resizeSelectionRing(scale);
            }
        });
    }

    private interface PatchFactory {
        StylePatch create(JSlider slider, StylePatch patch);
    }

    private void registerSlider(JSlider slider, String kind, boolean detail, PatchFactory factory, JLabel valueLabel) {
        gestureIds.put(slider, 0);
        gestureActive.put(slider, false);
        slider.addChangeListener(_ -> {
            if (updating) return;
            boolean adjusting = slider.getValueIsAdjusting();
            boolean active = gestureActive.getOrDefault(slider, false);
            int id = gestureIds.getOrDefault(slider, 0);
            String coalesceKey;
            if (adjusting) {
                if (!active) {
                    id++;
                    gestureIds.put(slider, id);
                    gestureActive.put(slider, true);
                }
                coalesceKey = kind + ":" + id;
            } else if (active) {
                coalesceKey = kind + ":" + id;
                gestureActive.put(slider, false);
            } else {
                id++;
                gestureIds.put(slider, id);
                coalesceKey = kind + ":" + id;
            }
            valueLabel.setText(detail ? detailText(slider.getValue()) : valueTitle(slider));
            StylePatch patch = factory.create(slider, new StylePatch());
            app.applyStylePatch(patch, coalesceKey, false);
        });
    }

    private String valueTitle(JSlider slider) {
        double v = slider.getValue() / 10.0;
        return String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    private static String detailText(int detail) {
        return switch (detail) {
            case 1 -> tr("1 · Minimal", "1 · 极简");
            case 2 -> tr("2 · Clean", "2 · 干净");
            case 3 -> tr("3 · Letters", "3 · 字母");
            case 4 -> tr("4 · Numbers", "4 · 编号");
            default -> tr("5 · Full", "5 · 完整");
        };
    }

    // ------------------------------------------------------------------ refresh

    /**
     * Re-reads the current structure and selection. Analysis widgets are
     * rebuilt only when needed, preserving their scroll position otherwise.
     */
    public void refresh(boolean rebuildAnalysis) {
        RnaStructure s = app.currentStructure();
        updating = true;
        try {
            if (s == null) {
                setControlsEnabled(false);
                return;
            }
            setControlsEnabled(true);
            String signature = s.sequence() + "|" + s.bracket();
            if (rebuildAnalysis || !analysisBuilt || s != analysisStructure || !signature.equals(analysisSignature)) {
                rebuildAnalysis(s, signature);
            }
            Set<String> selection = app.selection();
            List<String> keys = s.index().styleKeysForSelection(selection);
            boolean global = keys.isEmpty();
            ElementStyle style = global ? s.theme().baseStyle() : styleForFirstKey(s, keys.getFirst());

            scopeKicker.setText(global ? tr("EDITING · WHOLE STRUCTURE", "编辑 · 整个结构") : tr("EDITING · SELECTION", "编辑 · 当前选择"));
            scopeTitle.setText(global ? tr("Whole structure", "整个结构") : scopeTitle(s, selection));
            scopeDetail.setText(global
                    ? tr("Updates every region in this structure.", "更新该结构中的每一个区域。")
                    : tr("Applies to " + keys.size() + " style target" + (keys.size() == 1 ? "" : "s") + " only.",
                    "仅作用于 " + keys.size() + " 个样式目标。"));
            resetStyleButton.setText(global ? tr("Reset whole theme", "重置整个主题") : tr("Reset selection style", "重置所选样式"));

            presetCombo.setSelectedItem(s.theme().presetName());
            fillBtn.setColorValue(style.fill());
            strokeBtn.setColorValue(style.stroke());
            backboneBtn.setColorValue(style.backbone());
            pairBtn.setColorValue(style.pair());
            labelBtn.setColorValue(style.label());
            lineSlider.setValue((int) Math.round(style.lineWidth() * 10.0));
            pairWidthSlider.setValue((int) Math.round(style.pairWidth() * 10.0));
            radiusSlider.setValue((int) Math.round(style.residueRadius() * 10.0));
            fontSlider.setValue((int) Math.round(style.fontSize() * 10.0));
            detailSlider.setValue(clamp(style.detail(), 1, 5));
            lineValue.setText(valueTitle(lineSlider));
            pairWidthValue.setText(valueTitle(pairWidthSlider));
            radiusValue.setText(valueTitle(radiusSlider));
            fontValue.setText(valueTitle(fontSlider));
            detailValue.setText(detailText(detailSlider.getValue()));
            lettersBox.setSelected(style.showLabel());
            numbersBox.setSelected(style.showNumber());
            updateLayoutControls(s, selection);
            updateRingControls(s);
        } finally {
            updating = false;
        }
    }

    private void setControlsEnabled(boolean enabled) {
        for (JComponent c : new JComponent[]{presetCombo, applyPresetButton, fillBtn, strokeBtn, backboneBtn, pairBtn,
                labelBtn, lineSlider, pairWidthSlider, radiusSlider, fontSlider, detailSlider, lettersBox, numbersBox,
                resetStyleButton, copyThemeButton}) {
            c.setEnabled(enabled);
        }
        rotateMinus.setEnabled(false);
        rotatePlus.setEnabled(false);
        resetBranchButton.setEnabled(false);
        ringSlider.setEnabled(false);
        resetRingButton.setEnabled(false);
    }

    private ElementStyle styleForFirstKey(RnaStructure s, String key) {
        try {
            int id = Integer.parseInt(key.substring(key.indexOf(':') + 1));
            return switch (key.substring(0, key.indexOf(':'))) {
                case "R" -> s.theme().resolveResidue(s.index(), id);
                case "P" -> s.theme().resolvePair(s.index(), id);
                case "H" -> s.theme().resolve("H:" + id);
                case "J" -> s.theme().resolve("J:" + id);
                default -> s.theme().resolve(key);
            };
        } catch (RuntimeException ex) {
            return s.theme().baseStyle();
        }
    }

    private String scopeTitle(RnaStructure s, Set<String> selection) {
        String first = selection.iterator().next();
        try {
            int id = Integer.parseInt(first.substring(first.indexOf(':') + 1));
            String text = switch (first.substring(0, first.indexOf(':'))) {
                case "R" -> tr("Residue ", "残基 ") + (id + 1);
                case "P" -> tr("Base pair ", "碱基对 ") + (id + 1) + "–" + (s.partnerOf(id) + 1);
                case "H" -> tr("Helix H", "螺旋 H") + id;
                case "J" -> tr("Junction J", "连接区 J") + id;
                case "BR" -> tr("Branch from helix H", "来自螺旋 H") + id + tr(" branch", " 的分支");
                default -> first;
            };
            return text + (selection.size() > 1 ? "  +" + (selection.size() - 1) : "");
        } catch (RuntimeException ex) {
            return first;
        }
    }

    private record RotationTarget(boolean helix, int id, double angle, String label) {
    }

    private RotationTarget rotationTarget(RnaStructure s, Set<String> selection) {
        if (selection == null || selection.isEmpty()) return null;
        StructureIndex index = s.index();
        Integer helixId = null;
        Integer junctionId = null;
        for (String key : selection) {
            String type = key.substring(0, key.indexOf(':'));
            int id = Integer.parseInt(key.substring(key.indexOf(':') + 1));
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
            StructureIndex.SelectionData data = index.resolveSelection(selection);
            if (data.residues.isEmpty()) return null;
            int residue = data.residues.iterator().next();
            int h = index.helixOfResidue(residue);
            if (h >= 0) helixId = h;
            else junctionId = index.junctionOfResidue(residue);
        }
        if (helixId != null && helixId >= 0 && helixId < index.helices().size()) {
            return new RotationTarget(true, helixId, s.layoutModel().helixAngle(helixId), tr("Helix branch H", "螺旋分支 H") + helixId);
        }
        if (junctionId != null && junctionId >= 0 && junctionId < index.junctions().size()) {
            Junction j = index.junction(junctionId);
            if (j.childHelices.isEmpty()) return null;
            return new RotationTarget(false, junctionId, s.layoutModel().junctionAngle(junctionId),
                    tr("Junction J", "连接区 J") + junctionId + tr(" branches", " 的分支"));
        }
        return null;
    }

    private void updateLayoutControls(RnaStructure s, Set<String> selection) {
        RotationTarget target = rotationTarget(s, selection);
        if (target == null) {
            rotationTargetLabel.setText(tr("No rotatable selection", "没有可旋转的选择"));
            rotationValueLabel.setText(tr("Select a helix, branch, junction or paired residue.", "请选择螺旋、分支、连接区或已配对残基。"));
            rotateMinus.setEnabled(false);
            rotatePlus.setEnabled(false);
            resetBranchButton.setEnabled(false);
            return;
        }
        rotationTargetLabel.setText(target.label);
            rotationValueLabel.setText(I18n.isChinese()
                    ? "<html>手动角度：" + signed(target.angle) + "°<br>旋转中心："
                    + (target.helix ? "父连接区中心" : "连接区中心") + "</html>"
                    : "<html>Manual offset: " + signed(target.angle) + "°<br>Pivot: "
                    + (target.helix ? "parent junction centre" : "junction centre") + "</html>");
        rotateMinus.setText("−15°");
        rotatePlus.setText("+15°");
        rotateMinus.setEnabled(true);
        rotatePlus.setEnabled(true);
        resetBranchButton.setEnabled(Math.abs(target.angle) > 1e-6);
    }

    private void updateRingControls(RnaStructure s) {
        int junctionId = app.selectedRingJunctionId();
        if (junctionId < 0) {
            ringTargetLabel.setText(tr("No ring selected", "未选择圆环"));
            ringValueLabel.setText(tr("Select a loop, junction, helix or residue.", "请选择圆环、连接区、螺旋或残基。"));
            ringSlider.setEnabled(false);
            resetRingButton.setEnabled(false);
            return;
        }
        double scale = s.layoutModel().junctionScale(junctionId);
        ringTargetLabel.setText(tr("Junction J", "连接区 J") + junctionId + tr(" ring", " 的圆环"));
        ringValueLabel.setText(Math.round(scale * 100) + "%");
        ringSlider.setValue((int) Math.round(scale * 100));
        ringSlider.setEnabled(true);
        resetRingButton.setEnabled(Math.abs(scale - 1.0) > 1e-9);
    }

    private static String signed(double value) {
        return String.format(java.util.Locale.ROOT, "%+.1f", value);
    }

    // ------------------------------------------------------------------ analysis rebuild

    private void rebuildAnalysis(RnaStructure s, String signature) {
        analysisBuilt = true;
        analysisStructure = s;
        analysisSignature = signature;
        StructureStats stats = StructureStats.of(s);

        statsGrid.removeAll();
        statsGrid.add(statTile(String.valueOf(stats.length), tr("Residues", "残基")));
        statsGrid.add(statTile(String.valueOf(stats.pairCount), tr("Base pairs", "碱基对")));
        statsGrid.add(statTile(String.valueOf(stats.helixCount), tr("Helices", "螺旋")));
        statsGrid.add(statTile(String.valueOf(stats.junctionCount), tr("Junctions", "连接区")));
        pseudoSummary.setText(stats.pseudoknotCount > 0
                ? tr(stats.pseudoknotCount + " pseudoknot pair" + (stats.pseudoknotCount == 1 ? "" : "s") + " drawn as dashed arcs",
                stats.pseudoknotCount + " 个假结配对，以虚线弧显示")
                : tr("No crossing pairs · standard nested secondary structure", "没有交叉配对 · 标准嵌套二级结构"));
        pseudoSummary.setForeground(stats.pseudoknotCount > 0 ? Ui.WARN : Ui.MUTED);

        compositionBar.setData(stats.composition, stats.length);
        compositionLegend.setText(compositionLegend(stats));

        pairBarsPanel.removeAll();
        int totalPairs = Math.max(1, stats.pairCount);
        for (Map.Entry<String, Integer> e : stats.pairClasses.entrySet()) {
            pairBarsPanel.add(pairBarRow("Other".equals(e.getKey()) ? tr("Other", "其他") : e.getKey(), e.getValue(), totalPairs));
            pairBarsPanel.add(Box.createVerticalStrut(4));
        }
        pairBarsPanel.revalidate();

        junctionListPanel.removeAll();
        for (Junction j : s.index().junctions()) {
            junctionListPanel.add(inventoryButton("J:" + j.id, junctionHtml(j)));
            junctionListPanel.add(Box.createVerticalStrut(4));
        }
        junctionListPanel.revalidate();

        helixListPanel.removeAll();
        if (s.index().helices().isEmpty()) {
            JLabel none = Ui.label(tr("No base-paired helices in this structure.", "该结构中没有配对螺旋。"), 11, Font.PLAIN, Ui.MUTED);
            none.setAlignmentX(LEFT_ALIGNMENT);
            helixListPanel.add(none);
        } else {
            for (Helix h : s.index().helices()) {
                helixListPanel.add(inventoryButton("H:" + h.id, helixHtml(s, h)));
                helixListPanel.add(Box.createVerticalStrut(4));
            }
        }
        helixListPanel.revalidate();

        String path = s.sourcePath() == null ? "" : s.sourcePath();
        if (path.length() > 46) path = "…" + path.substring(path.length() - 45);
        sourceLabel.setText("<html><b>" + tr("Source", "来源") + "</b> · " + Ui.html(s.sourceFormat())
                + (path.isBlank() ? "" : "<br>" + Ui.html(path)) + "</html>");
        sourceLabel.setToolTipText(s.sourcePath());
        revalidate();
        repaint();
    }

    private String junctionHtml(Junction j) {
        String branchText = I18n.isChinese()
                ? j.childHelices.size() + " 个子螺旋"
                : j.childHelices.isEmpty() ? "0 child helices"
                : j.childHelices.size() + " child helix" + (j.childHelices.size() == 1 ? "" : "es");
        return "<html><b>J" + j.id + " · " + Ui.html(junctionTypeLabel(j.type)) + "</b><br><font color='#64748B'>"
                + j.residues.size() + tr(" unpaired nt · ", " 个未配对核苷酸 · ") + branchText + "</font></html>";
    }

    private static String junctionTypeLabel(String type) {
        return I18n.junctionType(type);
    }

    private String helixHtml(RnaStructure s, Helix h) {
        Map<String, Integer> classes = new java.util.LinkedHashMap<>();
        for (BasePair p : h.pairs) {
            String type = BasePair.pairClass(s.sequence().charAt(p.left()), s.sequence().charAt(p.right()));
            classes.merge(type, 1, Integer::sum);
        }
        StringBuilder c = new StringBuilder();
        for (Map.Entry<String, Integer> e : classes.entrySet()) {
            if (!c.isEmpty()) c.append(" · ");
            c.append(e.getKey()).append('×').append(e.getValue());
        }
        return "<html><b>H" + h.id + " · " + h.pairs.size() + tr(" bp", " 个碱基对") + "</b><br><font color='#64748B'>" + tr("residues ", "残基 ")
                + (h.outerLeft + 1) + "–" + (h.innerLeft + 1) + " / " + (h.innerRight + 1) + "–" + (h.outerRight + 1)
                + " · " + c + "</font></html>";
    }

    private JButton inventoryButton(String key, String html) {
        JButton b = new JButton(html);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setFont(Ui.font(11, Font.PLAIN));
        b.setFocusable(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty(FlatClientProperties.STYLE,
                "arc: 11; borderWidth: 1; borderColor: #E2E8F0; background: #FFFFFF; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; margin: 7,9,7,9;");
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
        b.setPreferredSize(new Dimension(250, 58));
        b.addActionListener(_ -> app.selectFromAnalysis(key));
        return b;
    }

    private JPanel statTile(String value, String label) {
        Ui.RoundedPanel tile = new Ui.RoundedPanel(Ui.SURFACE_ALT, Ui.BORDER, 12);
        tile.setLayout(new BoxLayout(tile, BoxLayout.Y_AXIS));
        tile.setBorder(new EmptyBorder(8, 10, 8, 10));
        JLabel v = Ui.label(value, 21, Font.BOLD, Ui.ACCENT);
        JLabel l = Ui.label(label.toUpperCase(), 9, Font.BOLD, Ui.MUTED);
        v.setAlignmentX(LEFT_ALIGNMENT);
        l.setAlignmentX(LEFT_ALIGNMENT);
        tile.add(v);
        tile.add(l);
        return tile;
    }

    private JPanel pairBarRow(String label, int count, int total) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        JLabel name = Ui.label(label, 11, Font.BOLD, Ui.TEXT_SOFT);
        name.setPreferredSize(new Dimension(48, 18));
        row.add(name, BorderLayout.WEST);
        MiniBar bar = new MiniBar(count / (double) total, switch (label) {
            case "G-C" -> new Color(0x3B82F6);
            case "A-U" -> new Color(0xF59E0B);
            case "G-U" -> new Color(0x10B981);
            default -> new Color(0x94A3B8);
        });
        JPanel barWrap = new JPanel(new BorderLayout());
        barWrap.setOpaque(false);
        barWrap.setBorder(new EmptyBorder(5, 0, 5, 0));
        barWrap.add(bar, BorderLayout.CENTER);
        row.add(barWrap, BorderLayout.CENTER);
        JLabel value = Ui.label(count + "  (" + Math.round(100.0 * count / total) + "%)", 10, Font.PLAIN, Ui.MUTED);
        value.setPreferredSize(new Dimension(82, 18));
        value.setHorizontalAlignment(SwingConstants.RIGHT);
        row.add(value, BorderLayout.EAST);
        return row;
    }

    private String compositionLegend(StructureStats stats) {
        Color[] colors = {new Color(0x3B82F6), new Color(0xF59E0B), new Color(0x10B981), new Color(0xEF4444), new Color(0x94A3B8)};
        char[] keys = {'A', 'C', 'G', 'U', 'X'};
        StringBuilder b = new StringBuilder("<html>");
        for (int i = 0; i < keys.length; i++) {
            int count = stats.composition.getOrDefault(keys[i], 0);
            if (count == 0) continue;
            if (b.length() > 6) b.append("&nbsp;&nbsp;");
            b.append("<font color='").append(ColorButton.hex(colors[i])).append("'>●</font> ")
                    .append(keys[i] == 'X' ? tr("Other", "其他") : String.valueOf(keys[i])).append(' ').append(count);
        }
        return b.append("</html>").toString();
    }

    // ------------------------------------------------------------------ small factories

    private JPanel verticalContent() {
        JPanel content = new ScrollableContent();
        content.setBackground(Ui.SURFACE);
        content.setBorder(new EmptyBorder(12, 12, 14, 12));
        return content;
    }

    private GridBagConstraints gbc(int y) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = y;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.NORTHWEST;
        gc.insets = new Insets(0, 0, 12, 0);
        return gc;
    }

    private JScrollPane scroll(JComponent content) {
        JScrollPane scroll = new JScrollPane(content, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Ui.SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        return scroll;
    }

    private JPanel colourRow(String label, ColorButton button) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        row.setAlignmentX(LEFT_ALIGNMENT);
        JLabel l = Ui.label(label, 12, Font.PLAIN, Ui.TEXT_SOFT);
        row.add(l, BorderLayout.WEST);
        row.add(button, BorderLayout.EAST);
        return row;
    }

    private JPanel sliderBlock(String label, JLabel value, JSlider slider) {
        JPanel block = new JPanel(new BorderLayout(6, 0));
        block.setOpaque(false);
        block.setAlignmentX(LEFT_ALIGNMENT);
        JLabel name = Ui.label(label, 12, Font.PLAIN, Ui.TEXT_SOFT);
        block.add(name, BorderLayout.WEST);
        block.add(value, BorderLayout.EAST);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(block, BorderLayout.NORTH);
        wrap.add(slider, BorderLayout.CENTER);
        wrap.setAlignmentX(LEFT_ALIGNMENT);
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        return wrap;
    }

    private JLabel valueLabel(String text) {
        JLabel l = Ui.label(text, 11, Font.BOLD, Ui.ACCENT);
        l.setHorizontalAlignment(SwingConstants.RIGHT);
        l.setPreferredSize(new Dimension(76, 18));
        return l;
    }

    private static JSlider slider(int min, int max, int value) {
        JSlider slider = new JSlider(min, max, value);
        slider.setOpaque(false);
        slider.setFocusable(false);
        slider.setPaintTicks(false);
        slider.setPaintLabels(false);
        slider.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return slider;
    }

    private static void configureCheck(JCheckBox box) {
        box.setOpaque(false);
        box.setFocusPainted(false);
        box.setFont(Ui.font(11, Font.PLAIN));
        box.setForeground(Ui.TEXT_SOFT);
    }

    private static JLabel smallHint(String text) {
        JLabel l = new JLabel("<html><table width='244' cellpadding='0' cellspacing='0'><tr><td>" + Ui.html(text) + "</td></tr></table></html>");
        l.setFont(Ui.font(10, Font.PLAIN));
        l.setForeground(Ui.MUTED);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private static JLabel wrapHint(String text) {
        JLabel l = new JLabel("<html><table width='246' cellpadding='0' cellspacing='0'><tr><td>" + Ui.html(text) + "</td></tr></table></html>");
        l.setFont(Ui.font(11, Font.PLAIN));
        l.setForeground(Ui.MUTED);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private JPanel tip(String title, String text) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setBorder(new EmptyBorder(0, 0, 8, 0));
        JLabel head = Ui.label(title, 11, Font.BOLD, Ui.TEXT_SOFT);
        head.setAlignmentX(LEFT_ALIGNMENT);
        JLabel body = new JLabel("<html><table width='250' cellpadding='0' cellspacing='0'><tr><td>" + Ui.html(text) + "</td></tr></table></html>");
        body.setFont(Ui.font(10, Font.PLAIN));
        body.setForeground(Ui.MUTED);
        body.setAlignmentX(LEFT_ALIGNMENT);
        p.add(head);
        p.add(body);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
        return p;
    }

    /** GridBag content that wraps to the viewport width instead of widening the scroll pane. */
    private static final class ScrollableContent extends JPanel implements Scrollable {
        ScrollableContent() {
            super(new GridBagLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visibleRect, int orientation, int direction) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visibleRect, int orientation, int direction) {
            return Math.max(40, visibleRect.height - 40);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    // ------------------------------------------------------------------ mini charts

    private static final class CompositionBar extends JComponent {
        private Map<Character, Integer> counts = Map.of();
        private int total;

        CompositionBar() {
            setOpaque(false);
            setPreferredSize(new Dimension(200, 14));
        }

        void setData(Map<Character, Integer> counts, int total) {
            this.counts = counts;
            this.total = total;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = Math.max(1, getWidth());
                int h = Math.max(8, getHeight());
                RoundRectangle2D.Double shape = new RoundRectangle2D.Double(0, (h - 10) / 2.0, w, 10, 10, 10);
                g2.setColor(new Color(0xE2E8F0));
                g2.fill(shape);
                if (total <= 0) return;
                g2.setClip(shape);
                Color[] colors = {new Color(0x3B82F6), new Color(0xF59E0B), new Color(0x10B981), new Color(0xEF4444), new Color(0x94A3B8)};
                char[] keys = {'A', 'C', 'G', 'U', 'X'};
                double x = 0;
                for (int i = 0; i < keys.length; i++) {
                    int c = counts.getOrDefault(keys[i], 0);
                    if (c <= 0) continue;
                    double sw = w * c / (double) total;
                    g2.setColor(colors[i]);
                    g2.fill(new java.awt.geom.Rectangle2D.Double(x, 0, sw + 0.5, h));
                    x += sw;
                }
            } finally {
                g2.dispose();
            }
        }
    }

    private static final class MiniBar extends JComponent {
        private final double fraction;
        private final Color color;

        MiniBar(double fraction, Color color) {
            this.fraction = clamp(fraction, 0, 1);
            this.color = color;
            setOpaque(false);
            setPreferredSize(new Dimension(80, 8));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = Math.max(1, getWidth());
                int h = 7;
                int y = (getHeight() - h) / 2;
                g2.setColor(new Color(0xE2E8F0));
                g2.fill(new RoundRectangle2D.Double(0, y, w, h, h, h));
                g2.setColor(color);
                g2.fill(new RoundRectangle2D.Double(0, y, Math.max(h, w * fraction), h, h, h));
            } finally {
                g2.dispose();
            }
        }
    }
}
