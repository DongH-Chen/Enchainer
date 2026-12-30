package dev.cdh.enchainer.model;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Built-in theme presets and region palette assignment. */
public final class ThemeFactory {

    public record Preset(String name, Color background, List<Color> palette, StylePatch defaults, String description) {
    }

    private static final Map<String, Preset> PRESETS = new LinkedHashMap<>();

    static {
        add(new Preset("Enchainer", Color.WHITE,
                colors("#3B82F6", "#8B5CF6", "#EC4899", "#F59E0B", "#10B981",
                        "#EF4444", "#06B6D4", "#F97316", "#6366F1", "#84CC16"),
                lightDefaults(), "Vivid Enchainer palette on white"));
        add(new Preset("Botanical", new Color(0xFAF7F0),
                colors("#4F8A5B", "#C58B3A", "#B65A5A", "#547AA5", "#7B6D8D",
                        "#6A994E", "#CC7A29", "#3F7C85", "#A65D57", "#8C6A3F"),
                whiteLabelDefaults(), "Warm paper with muted botanical inks"));
        add(new Preset("Midnight", new Color(0x0B1220),
                colors("#60A5FA", "#A78BFA", "#F472B6", "#FBBF24", "#34D399",
                        "#FB7185", "#22D3EE", "#FB923C", "#818CF8", "#A3E635"),
                darkDefaults(), "Pastel structure diagram on deep navy"));
        add(new Preset("Blueprint", new Color(0x0F2A43),
                colors("#7DD3FC", "#C4B5FD", "#F9A8D4", "#FDE68A", "#86EFAC",
                        "#FCA5A5", "#67E8F9", "#FDBA74", "#A5B4FC", "#BEF264"),
                darkDefaults(), "Cyanotype blue with luminous regions"));
        add(new Preset("Slate & Ink", new Color(0xFFFFFF),
                colors("#334155", "#475569", "#64748B", "#0F766E", "#0369A1",
                        "#6D28D9", "#9F1239", "#B45309", "#4D7C0F", "#334155"),
                lightDefaults(), "Editorial muted tones for publication figures"));
    }

    private ThemeFactory() {
    }

    private static void add(Preset preset) {
        PRESETS.put(preset.name(), preset);
    }

    private static List<Color> colors(String... hex) {
        List<Color> list = new ArrayList<>();
        for (String h : hex) list.add(Color.decode(h));
        return List.copyOf(list);
    }

    private static StylePatch baseGeometry(StylePatch p) {
        return p.withLineWidth(1.7).withPairWidth(1.5).withResidueRadius(4.8)
                .withFontSize(10.2).withShowLabel(true).withShowNumber(true).withDetail(5);
    }

    private static StylePatch lightDefaults() {
        return baseGeometry(new StylePatch()
                .withFill(new Color(0x64748B)).withStroke(new Color(0x334155))
                .withBackbone(new Color(0x94A3B8)).withPair(new Color(0x94A3B8)).withLabel(Color.WHITE));
    }

    private static StylePatch whiteLabelDefaults() {
        return baseGeometry(new StylePatch()
                .withFill(new Color(0x64748B)).withStroke(new Color(0x334155))
                .withBackbone(new Color(0x8A8171)).withPair(new Color(0x8A8171)).withLabel(Color.WHITE));
    }

    private static StylePatch darkDefaults() {
        return baseGeometry(new StylePatch()
                .withFill(new Color(0x94A3B8)).withStroke(new Color(0xE2E8F0))
                .withBackbone(new Color(0x94A3B8)).withPair(new Color(0x94A3B8)).withLabel(new Color(0x0B1220)));
    }

    public static List<String> presetNames() {
        return List.copyOf(PRESETS.keySet());
    }

    public static Preset preset(String name) {
        Preset p = PRESETS.get(name);
        return p != null ? p : PRESETS.get("Enchainer");
    }

    public static List<Color> allSwatches() {
        List<Color> result = new ArrayList<>(List.of(
                new Color(0x0F172A), new Color(0x334155), new Color(0x64748B), new Color(0x94A3B8),
                new Color(0xE2E8F0), new Color(0xFFFFFF), new Color(0xEF4444), new Color(0xF97316),
                new Color(0xF59E0B), new Color(0xEAB308), new Color(0x84CC16), new Color(0x22C55E),
                new Color(0x10B981), new Color(0x14B8A6), new Color(0x06B6D4), new Color(0x0EA5E9),
                new Color(0x3B82F6), new Color(0x6366F1), new Color(0x8B5CF6), new Color(0xA855F7),
                new Color(0xD946EF), new Color(0xEC4899), new Color(0xF43F5E), new Color(0x78350F)));
        for (Preset p : PRESETS.values()) {
            for (Color c : p.palette()) if (!result.contains(c)) result.add(c);
        }
        return Collections.unmodifiableList(result);
    }

    public static Theme newTheme(String presetName) {
        Theme theme = new Theme();
        reset(theme, presetName);
        return theme;
    }

    private static void reset(Theme theme, String presetName) {
        Preset preset = preset(presetName);
        theme.setPresetName(preset.name());
        theme.setBackground(preset.background());
        theme.setDefaults(preset.defaults().copy());
        theme.setNumberEvery(10);
        theme.clearOverrides();
    }

    /** Replaces all styling with the preset, then colours every region. */
    public static void applyPreset(Theme theme, StructureIndex index, String presetName) {
        reset(theme, presetName);
        if (index != null) ensureRegionStyles(theme, index);
    }

    /** Assigns palette colours to regions that do not have any override yet. */
    public static void ensureRegionStyles(Theme theme, StructureIndex index) {
        if (index == null) return;
        for (Junction j : index.junctions()) {
            String key = "J:" + j.id;
            if (!theme.overrides().containsKey(key)) theme.setOverride(key, regionPatch(theme, key));
        }
        for (Helix h : index.helices()) {
            String key = "H:" + h.id;
            if (!theme.overrides().containsKey(key)) theme.setOverride(key, regionPatch(theme, key));
        }
    }

    /** Restores a helix/junction override to the preset palette baseline. */
    public static void restoreRegionStyle(Theme theme, StructureIndex index, String key) {
        if (key == null || index == null) return;
        if (key.startsWith("H:") || key.startsWith("J:")) {
            theme.replaceOverride(key, regionPatch(theme, key));
        } else {
            theme.removeOverride(key);
        }
    }

    public static StylePatch regionPatch(Theme theme, String key) {
        Preset preset = preset(theme.presetName());
        List<Color> palette = preset.palette();
        int id = parseId(key);
        int slot = key.startsWith("H:") ? (2 * id + 1) : (2 * id);
        Color c = palette.get(Math.floorMod(slot, palette.size()));
        boolean dark = Theme.luminance(theme.background()) < 0.5;
        Color stroke = dark ? Theme.mix(c, Color.WHITE, 0.28) : Theme.mix(c, Color.BLACK, 0.26);
        Color backbone = dark ? Theme.mix(c, Color.WHITE, 0.26) : Theme.mix(c, Color.BLACK, 0.08);
        Color pair = dark ? Theme.mix(c, Color.WHITE, 0.48) : Theme.mix(c, Color.BLACK, 0.18);
        return new StylePatch()
                .withFill(c).withStroke(stroke).withBackbone(backbone).withPair(pair)
                .withLabel(Theme.contrastText(c));
    }

    private static int parseId(String key) {
        try {
            return Integer.parseInt(key.substring(key.indexOf(':') + 1));
        } catch (RuntimeException ex) {
            return 0;
        }
    }
}
