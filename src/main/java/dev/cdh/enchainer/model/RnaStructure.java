package dev.cdh.enchainer.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One RNA 2D structure with its own theme, manual layout adjustments and
 * independent theme/layout undo histories.
 */
public final class RnaStructure {
    private final String id = UUID.randomUUID().toString();
    private String name;
    private String description = "";
    private String sourceFormat = "Bracket notation";
    private String sourcePath = "";
    private String sequence;
    private int[] partners;
    private List<BasePair> normalPairs;
    private List<BasePair> pseudoknotPairs;
    private String bracket;
    private StructureIndex index;
    private Theme theme;
    private LayoutModel layoutModel = new LayoutModel();
    private final StateHistory<Theme> themeHistory = new StateHistory<>();
    private final StateHistory<LayoutModel> layoutHistory = new StateHistory<>();

    private RnaStructure(String name, String sequence) {
        this.name = (name == null || name.isBlank()) ? "Untitled RNA" : name.trim();
        this.sequence = BracketNotation.normalizeSequence(sequence);
        if (this.sequence.isEmpty()) throw new IllegalArgumentException("The RNA sequence must contain at least one residue.");
    }

    public static RnaStructure create(String name, String sequence, String bracket) {
        RnaStructure s = new RnaStructure(name, sequence);
        BracketNotation.Parsed parsed = BracketNotation.parse(bracket);
        if (parsed.partners().length != s.sequence.length()) {
            throw new IllegalArgumentException("Sequence and bracket notation differ in length (" + s.sequence.length()
                    + " residues vs " + parsed.partners().length + " symbols).");
        }
        s.apply(parsed);
        s.theme = ThemeFactory.newTheme("Enchainer");
        ThemeFactory.ensureRegionStyles(s.theme, s.index);
        return s;
    }

    /** Creates a structure from a possibly crossing 0-based partner array. */
    public static RnaStructure fromPartners(String name, String sequence, int[] rawPartners, String sourceFormat, String sourcePath) {
        RnaStructure s = new RnaStructure(name, sequence);
        int n = s.sequence.length();
        if (rawPartners == null || rawPartners.length != n) {
            throw new IllegalArgumentException("Partner array length does not match sequence length (" + n + ").");
        }
        List<BasePair> pairs = new ArrayList<>();
        boolean[] used = new boolean[n];
        for (int i = 0; i < n; i++) {
            int j = rawPartners[i];
            if (j > i && j < n && rawPartners[j] == i && !used[i] && !used[j]) {
                pairs.add(new BasePair(i, j));
                used[i] = true;
                used[j] = true;
            }
        }
        pairs.sort(BasePair::compareTo);
        String bn = BracketNotation.fromPairs(pairs, n);
        BracketNotation.Parsed parsed = BracketNotation.parse(bn);
        s.apply(parsed);
        s.sourceFormat = sourceFormat == null ? "" : sourceFormat;
        s.sourcePath = sourcePath == null ? "" : sourcePath;
        s.theme = ThemeFactory.newTheme("Enchainer");
        ThemeFactory.ensureRegionStyles(s.theme, s.index);
        return s;
    }

    private void apply(BracketNotation.Parsed parsed) {
        this.partners = parsed.partners();
        this.normalPairs = parsed.normalPairs();
        this.pseudoknotPairs = parsed.pseudoknotPairs();
        this.bracket = BracketNotation.fromPairs(parsed.allPairs(), sequence.length());
        this.index = new StructureIndex(sequence.length(), normalPairs, pseudoknotPairs, partners);
    }

    /**
     * Updates sequence and pairing together. Theme and the custom layout are
     * preserved; new regions receive the palette's baseline style.
     */
    public void update(String newSequence, String newBracket) {
        String normalized = BracketNotation.normalizeSequence(newSequence);
        if (normalized.isEmpty()) throw new IllegalArgumentException("The RNA sequence must contain at least one residue.");
        BracketNotation.Parsed parsed = BracketNotation.parse(newBracket);
        if (parsed.partners().length != normalized.length()) {
            throw new IllegalArgumentException("Sequence and bracket notation differ in length (" + normalized.length()
                    + " residues vs " + parsed.partners().length + " symbols).");
        }
        this.sequence = normalized;
        apply(parsed);
        ThemeFactory.ensureRegionStyles(theme, index);
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        if (name != null && !name.isBlank()) this.name = name.trim();
    }

    public String description() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    public String sourceFormat() {
        return sourceFormat;
    }

    public void setSourceFormat(String sourceFormat) {
        this.sourceFormat = sourceFormat == null ? "" : sourceFormat;
    }

    public String sourcePath() {
        return sourcePath;
    }

    public void setSourcePath(String sourcePath) {
        this.sourcePath = sourcePath == null ? "" : sourcePath;
    }

    public String sequence() {
        return sequence;
    }

    public int length() {
        return sequence.length();
    }

    public String bracket() {
        return bracket;
    }

    public StructureIndex index() {
        return index;
    }

    public int partnerOf(int residue) {
        return index.partnerOf(residue);
    }

    public Theme theme() {
        return theme;
    }

    public void setTheme(Theme theme) {
        this.theme = Objects.requireNonNull(theme, "theme").copy();
    }

    public void recordThemeUndo() {
        themeHistory.record(theme.copy());
    }

    public boolean canUndoTheme() {
        return themeHistory.canUndo();
    }

    public boolean canRedoTheme() {
        return themeHistory.canRedo();
    }

    public boolean undoTheme() {
        if (!themeHistory.canUndo()) return false;
        theme = themeHistory.undo(theme.copy());
        return true;
    }

    public boolean redoTheme() {
        if (!themeHistory.canRedo()) return false;
        theme = themeHistory.redo(theme.copy());
        return true;
    }

    public LayoutModel layoutModel() {
        return layoutModel;
    }

    public void setLayoutModel(LayoutModel model) {
        layoutModel = Objects.requireNonNull(model, "model").copy();
    }

    public void recordLayoutUndo() {
        layoutHistory.record(layoutModel.copy());
    }

    public boolean canUndoLayout() {
        return layoutHistory.canUndo();
    }

    public boolean canRedoLayout() {
        return layoutHistory.canRedo();
    }

    public boolean undoLayout() {
        if (!layoutHistory.canUndo()) return false;
        layoutModel = layoutHistory.undo(layoutModel.copy());
        return true;
    }

    public boolean redoLayout() {
        if (!layoutHistory.canRedo()) return false;
        layoutModel = layoutHistory.redo(layoutModel.copy());
        return true;
    }

    public RnaStructure duplicate(String newName) {
        RnaStructure copy = RnaStructure.create(newName, sequence, bracket);
        copy.description = description;
        copy.sourceFormat = sourceFormat;
        copy.sourcePath = sourcePath;
        copy.theme = theme.copy();
        copy.layoutModel = layoutModel.copy();
        ThemeFactory.ensureRegionStyles(copy.theme, copy.index);
        return copy;
    }

    @Override
    public String toString() {
        return name;
    }
}
