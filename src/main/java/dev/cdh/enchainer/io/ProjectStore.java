package dev.cdh.enchainer.io;

import dev.cdh.enchainer.model.LayoutModel;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StylePatch;
import dev.cdh.enchainer.model.StructureCollection;
import dev.cdh.enchainer.model.Theme;
import dev.cdh.enchainer.model.ThemeFactory;

import java.awt.Color;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reads and writes native Enchainer project files (.enchainer, JSON). */
public final class ProjectStore {
    public static final String FORMAT = "enchainer-project";
    public static final int VERSION = 1;
    public static final String EXTENSION = "enchainer";

    private ProjectStore() {
    }

    public static void save(Path file, Project project) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        String json = Json.stringify(toMap(project), true) + "\n";
        Files.writeString(file, json, StandardCharsets.UTF_8);
    }

    public static Project load(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        try {
            return fromMap(Json.object(Json.parse(text)));
        } catch (RuntimeException ex) {
            throw new IOException("Invalid Enchainer project file: " + ex.getMessage(), ex);
        }
    }

    public static Map<String, Object> toMap(Project project) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("format", FORMAT);
        root.put("version", VERSION);
        root.put("name", project.name());
        List<Object> collections = new ArrayList<>();
        for (StructureCollection collection : project.collections()) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("name", collection.name());
            List<Object> structures = new ArrayList<>();
            for (RnaStructure s : collection.structures()) structures.add(structureToMap(s));
            c.put("structures", structures);
            collections.add(c);
        }
        root.put("collections", collections);
        return root;
    }

    private static Map<String, Object> structureToMap(RnaStructure s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", s.name());
        m.put("description", s.description());
        m.put("sequence", s.sequence());
        m.put("bracket", s.bracket());
        m.put("sourceFormat", s.sourceFormat());
        m.put("sourcePath", s.sourcePath());
        Map<String, Object> theme = new LinkedHashMap<>();
        Theme t = s.theme();
        theme.put("preset", t.presetName());
        theme.put("background", hex(t.background()));
        theme.put("numberEvery", t.numberEvery());
        theme.put("defaults", patchToMap(t.defaults()));
        Map<String, Object> overrides = new LinkedHashMap<>();
        for (Map.Entry<String, StylePatch> e : t.overrides().entrySet()) overrides.put(e.getKey(), patchToMap(e.getValue()));
        theme.put("overrides", overrides);
        m.put("theme", theme);
        Map<String, Object> layout = new LinkedHashMap<>();
        layout.put("helixAngles", toAngleMap(s.layoutModel().helixAngles()));
        layout.put("junctionAngles", toAngleMap(s.layoutModel().junctionAngles()));
        layout.put("junctionScales", toAngleMap(s.layoutModel().junctionScales()));
        m.put("layout", layout);
        return m;
    }

    private static Map<String, Object> toAngleMap(Map<Integer, Double> map) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<Integer, Double> e : map.entrySet()) result.put(String.valueOf(e.getKey()), e.getValue());
        return result;
    }

    private static Map<String, Object> patchToMap(StylePatch p) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (p.fill != null) m.put("fill", hex(p.fill));
        if (p.stroke != null) m.put("stroke", hex(p.stroke));
        if (p.backbone != null) m.put("backbone", hex(p.backbone));
        if (p.pair != null) m.put("pair", hex(p.pair));
        if (p.label != null) m.put("label", hex(p.label));
        if (p.lineWidth != null) m.put("lineWidth", p.lineWidth);
        if (p.pairWidth != null) m.put("pairWidth", p.pairWidth);
        if (p.residueRadius != null) m.put("residueRadius", p.residueRadius);
        if (p.fontSize != null) m.put("fontSize", p.fontSize);
        if (p.showLabel != null) m.put("showLabel", p.showLabel);
        if (p.showNumber != null) m.put("showNumber", p.showNumber);
        if (p.detail != null) m.put("detail", p.detail);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static Project fromMap(Map<String, Object> root) {
        String format = Json.string(root, "format", "");
        if (!FORMAT.equals(format)) throw new IllegalArgumentException("Unsupported project format '" + format + "'.");
        long version = Json.integer(root, "version", VERSION);
        if (version > VERSION) throw new IllegalArgumentException("Project version " + version + " is newer than supported version " + VERSION + ".");
        Project project = new Project(Json.string(root, "name", "Untitled project"));
        Object cols = root.get("collections");
        if (!(cols instanceof List<?>)) throw new IllegalArgumentException("Project has no collections array.");
        for (Object co : (List<Object>) cols) {
            Map<String, Object> cm = Json.object(co);
            StructureCollection collection = project.addCollection(Json.string(cm, "name", "Collection"));
            Object structs = cm.get("structures");
            if (!(structs instanceof List<?>)) continue;
            for (Object so : (List<Object>) structs) {
                Map<String, Object> sm = Json.object(so);
                String name = Json.string(sm, "name", "Untitled RNA");
                String sequence = Json.string(sm, "sequence", "");
                String bracket = Json.string(sm, "bracket", ".".repeat(sequence.replaceAll("\\s+", "").length()));
                RnaStructure s;
                try {
                    s = RnaStructure.create(name, sequence, bracket);
                } catch (RuntimeException ex) {
                    throw new IllegalArgumentException("Structure '" + name + "': " + ex.getMessage(), ex);
                }
                s.setDescription(Json.string(sm, "description", ""));
                s.setSourceFormat(Json.string(sm, "sourceFormat", "Project"));
                s.setSourcePath(Json.string(sm, "sourcePath", ""));
                Object to = sm.get("theme");
                if (to instanceof Map<?, ?>) {
                    Theme theme = readTheme(Json.object(to), s);
                    s.setTheme(theme);
                }
                Object lo = sm.get("layout");
                if (lo instanceof Map<?, ?>) {
                    LayoutModel model = new LayoutModel();
                    Map<String, Object> lm = Json.object(lo);
                    readAngles(lm.get("helixAngles"), model, true);
                    readAngles(lm.get("junctionAngles"), model, false);
                    readScales(lm.get("junctionScales"), model);
                    s.setLayoutModel(model);
                }
                collection.add(s);
            }
        }
        return project;
    }

    private static Theme readTheme(Map<String, Object> map, RnaStructure structure) {
        Theme theme = ThemeFactory.newTheme(Json.string(map, "preset", "Enchainer"));
        Color bg = parseColor(Json.string(map, "background", ""), null);
        if (bg != null) theme.setBackground(bg);
        theme.setNumberEvery((int) Json.integer(map, "numberEvery", 10));
        Object d = map.get("defaults");
        if (d instanceof Map<?, ?>) theme.setDefaults(readPatch(Json.object(d)));
        Object ov = map.get("overrides");
        if (ov instanceof Map<?, ?>) {
            for (Map.Entry<String, Object> e : Json.object(ov).entrySet()) {
                if (e.getValue() instanceof Map<?, ?>) {
                    theme.replaceOverride(e.getKey(), readPatch(Json.object(e.getValue())));
                }
            }
        }
        // Structures saved before a structural edit may lack palette styles for new regions.
        ThemeFactory.ensureRegionStyles(theme, structure.index());
        return theme;
    }

    private static StylePatch readPatch(Map<String, Object> map) {
        StylePatch p = new StylePatch();
        p.fill = parseColor(Json.string(map, "fill", ""), null);
        p.stroke = parseColor(Json.string(map, "stroke", ""), null);
        p.backbone = parseColor(Json.string(map, "backbone", ""), null);
        p.pair = parseColor(Json.string(map, "pair", ""), null);
        p.label = parseColor(Json.string(map, "label", ""), null);
        if (map.get("lineWidth") instanceof Number n) p.lineWidth = n.doubleValue();
        if (map.get("pairWidth") instanceof Number n) p.pairWidth = n.doubleValue();
        if (map.get("residueRadius") instanceof Number n) p.residueRadius = n.doubleValue();
        if (map.get("fontSize") instanceof Number n) p.fontSize = n.doubleValue();
        if (map.get("showLabel") instanceof Boolean b) p.showLabel = b;
        if (map.get("showNumber") instanceof Boolean b) p.showNumber = b;
        if (map.get("detail") instanceof Number n) p.detail = Math.clamp(n.intValue(), 1, 5);
        return p;
    }

    private static void readAngles(Object value, LayoutModel model, boolean helix) {
        if (!(value instanceof Map<?, ?>)) return;
        for (Map.Entry<String, Object> e : Json.object(value).entrySet()) {
            try {
                int id = Integer.parseInt(e.getKey());
                if (!(e.getValue() instanceof Number n)) continue;
                if (helix) model.setHelixAngle(id, n.doubleValue());
                else model.setJunctionAngle(id, n.doubleValue());
            } catch (NumberFormatException ignored) {
                // Ignore malformed optional adjustment entries.
            }
        }
    }

    private static void readScales(Object value, LayoutModel model) {
        if (!(value instanceof Map<?, ?>)) return;
        for (Map.Entry<String, Object> e : Json.object(value).entrySet()) {
            try {
                int id = Integer.parseInt(e.getKey());
                if (!(e.getValue() instanceof Number n)) continue;
                model.setJunctionScale(id, n.doubleValue());
            } catch (NumberFormatException ignored) {
                // Ignore malformed optional adjustment entries.
            }
        }
    }

    private static String hex(Color c) {
        return String.format(Locale.ROOT, "#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    public static Color parseColor(String value, Color fallback) {
        if (value == null || value.isBlank()) return fallback;
        String s = value.trim();
        try {
            if (s.startsWith("#")) {
                if (s.length() == 7) return new Color(Integer.parseInt(s.substring(1), 16));
                if (s.length() == 9) return new Color(Integer.parseInt(s.substring(1, 7), 16));
            }
            if (s.toLowerCase(Locale.ROOT).startsWith("0x")) return new Color(Integer.parseInt(s.substring(2), 16));
        } catch (NumberFormatException ignored) {
            // fall through to error
        }
        throw new IllegalArgumentException("Invalid colour value '" + value + "'.");
    }
}
