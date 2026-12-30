package dev.cdh.enchainer.model;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Theme = global defaults + sparse per-object overrides.
 *
 * <p>Override keys are {@code R:<residue>}, {@code P:<left pair residue>},
 * {@code H:<helix id>} and {@code J:<junction id>}. Resolution order is
 * region, then finer-grained object, e.g. junction, residue.</p>
 */
public final class Theme {

    private StylePatch defaults = new StylePatch();
    private final Map<String, StylePatch> overrides = new LinkedHashMap<>();
    private Color background = Color.WHITE;
    private String presetName = "Enchainer";
    private int numberEvery = 10;

    public Theme() {
    }

    private Theme(Theme other) {
        this.defaults = other.defaults.copy();
        for (Map.Entry<String, StylePatch> e : other.overrides.entrySet()) {
            this.overrides.put(e.getKey(), e.getValue().copy());
        }
        this.background = other.background;
        this.presetName = other.presetName;
        this.numberEvery = other.numberEvery;
    }

    public Theme copy() {
        return new Theme(this);
    }

    public StylePatch defaults() {
        return defaults;
    }

    public void setDefaults(StylePatch defaults) {
        this.defaults = defaults.copy();
    }

    public Map<String, StylePatch> overrides() {
        return overrides;
    }

    public Color background() {
        return background;
    }

    public void setBackground(Color background) {
        this.background = background;
    }

    public String presetName() {
        return presetName;
    }

    public void setPresetName(String presetName) {
        this.presetName = presetName;
    }

    public int numberEvery() {
        return numberEvery;
    }

    public void setNumberEvery(int numberEvery) {
        this.numberEvery = Math.max(1, numberEvery);
    }

    public ElementStyle baseStyle() {
        return defaults.resolve(ElementStyle.DEFAULT);
    }

    public ElementStyle resolve(String... keys) {
        ElementStyle style = baseStyle();
        for (String key : keys) {
            StylePatch patch = key == null ? null : overrides.get(key);
            if (patch != null) style = patch.resolve(style);
        }
        return style;
    }

    public ElementStyle resolveResidue(StructureIndex index, int residue) {
        List<String> keys = new ArrayList<>(2);
        int h = index.helixOfResidue(residue);
        if (h >= 0) {
            keys.add("H:" + h);
        } else {
            int j = index.junctionOfResidue(residue);
            if (j >= 0) keys.add("J:" + j);
        }
        keys.add("R:" + residue);
        return resolve(keys.toArray(String[]::new));
    }

    public ElementStyle resolvePair(StructureIndex index, int left) {
        int h = index.helixOfPairLeft(left);
        if (h >= 0) {
            return resolve("H:" + h, "P:" + left);
        }
        int j = index.junctionOfResidue(left);
        if (j >= 0) {
            return resolve("J:" + j, "P:" + left);
        }
        return resolve("P:" + left);
    }

    public void setOverride(String key, StylePatch patch) {
        if (patch == null || patch.isEmpty()) {
            overrides.remove(key);
            return;
        }
        StylePatch current = overrides.get(key);
        if (current == null) {
            overrides.put(key, patch.copy());
        } else {
            current.merge(patch);
        }
    }

    public void replaceOverride(String key, StylePatch patch) {
        if (patch == null || patch.isEmpty()) overrides.remove(key);
        else overrides.put(key, patch.copy());
    }

    public void removeOverride(String key) {
        overrides.remove(key);
    }

    /**
     * Applies a global edit: the property becomes the new default and is
     * removed from every override so the change is visible everywhere.
     */
    public void applyGlobal(StylePatch patch) {
        if (patch == null) return;
        if (patch.fill != null) {
            defaults.fill = patch.fill;
            for (StylePatch p : overrides.values()) p.clearFill();
            if (patch.label == null) {
                defaults.label = Theme.contrastText(patch.fill);
                for (StylePatch p : overrides.values()) p.clearLabel();
            }
        }
        if (patch.stroke != null) {
            defaults.stroke = patch.stroke;
            for (StylePatch p : overrides.values()) p.clearStroke();
        }
        if (patch.backbone != null) {
            defaults.backbone = patch.backbone;
            for (StylePatch p : overrides.values()) p.clearBackbone();
        }
        if (patch.pair != null) {
            defaults.pair = patch.pair;
            for (StylePatch p : overrides.values()) p.clearPair();
        }
        if (patch.label != null) {
            defaults.label = patch.label;
            for (StylePatch p : overrides.values()) p.clearLabel();
        }
        if (patch.lineWidth != null) {
            defaults.lineWidth = patch.lineWidth;
            for (StylePatch p : overrides.values()) p.clearLineWidth();
        }
        if (patch.pairWidth != null) {
            defaults.pairWidth = patch.pairWidth;
            for (StylePatch p : overrides.values()) p.clearPairWidth();
        }
        if (patch.residueRadius != null) {
            defaults.residueRadius = patch.residueRadius;
            for (StylePatch p : overrides.values()) p.clearResidueRadius();
        }
        if (patch.fontSize != null) {
            defaults.fontSize = patch.fontSize;
            for (StylePatch p : overrides.values()) p.clearFontSize();
        }
        if (patch.showLabel != null) {
            defaults.showLabel = patch.showLabel;
            for (StylePatch p : overrides.values()) p.clearShowLabel();
        }
        if (patch.showNumber != null) {
            defaults.showNumber = patch.showNumber;
            for (StylePatch p : overrides.values()) p.clearShowNumber();
        }
        if (patch.detail != null) {
            defaults.detail = patch.detail;
            for (StylePatch p : overrides.values()) p.clearDetail();
        }
        overrides.values().removeIf(StylePatch::isEmpty);
    }

    public void clearOverrides() {
        overrides.clear();
    }

    public static double luminance(Color c) {
        return (0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue()) / 255.0;
    }

    public static Color contrastText(Color fill) {
        return luminance(fill) > 0.54 ? new Color(0x0B1220) : Color.WHITE;
    }

    public static Color mix(Color a, Color b, double t) {
        t = Math.clamp(t, 0, 1);
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}
