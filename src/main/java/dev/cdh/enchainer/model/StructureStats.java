package dev.cdh.enchainer.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** Summary statistics for the analysis panel, status line and SVG header. */
public final class StructureStats {
    public final int length;
    public final int pairCount;
    public final int helixCount;
    public final int junctionCount;
    public final int pseudoknotCount;
    public final Map<String, Integer> pairClasses;
    public final Map<Character, Integer> composition;
    public final Map<String, Integer> junctionTypes;

    private StructureStats(int length, int pairCount, int helixCount, int junctionCount, int pseudoknotCount,
                           Map<String, Integer> pairClasses, Map<Character, Integer> composition,
                           Map<String, Integer> junctionTypes) {
        this.length = length;
        this.pairCount = pairCount;
        this.helixCount = helixCount;
        this.junctionCount = junctionCount;
        this.pseudoknotCount = pseudoknotCount;
        this.pairClasses = pairClasses;
        this.composition = composition;
        this.junctionTypes = junctionTypes;
    }

    public static StructureStats of(RnaStructure structure) {
        StructureIndex index = structure.index();
        String seq = structure.sequence();
        Map<String, Integer> pairClasses = new LinkedHashMap<>();
        pairClasses.put("G-C", 0);
        pairClasses.put("A-U", 0);
        pairClasses.put("G-U", 0);
        pairClasses.put("Other", 0);
        for (BasePair p : index.allPairs()) {
            String type = BasePair.pairClass(seq.charAt(p.left()), seq.charAt(p.right()));
            pairClasses.merge(type, 1, Integer::sum);
        }
        Map<Character, Integer> composition = new LinkedHashMap<>();
        composition.put('A', 0);
        composition.put('C', 0);
        composition.put('G', 0);
        composition.put('U', 0);
        composition.put('X', 0);
        for (int i = 0; i < seq.length(); i++) {
            char c = seq.charAt(i);
            composition.merge(composition.containsKey(c) ? c : 'X', 1, Integer::sum);
        }
        Map<String, Integer> junctionTypes = new LinkedHashMap<>();
        for (Junction j : index.junctions()) junctionTypes.merge(j.type, 1, Integer::sum);
        return new StructureStats(seq.length(), index.allPairs().size(), index.helices().size(),
                index.junctions().size(), index.pseudoknotPairs().size(),
                pairClasses, composition, junctionTypes);
    }

    /** Compact one-line summary used in the canvas header. */
    public String summary() {
        return length + " nt  ·  " + pairCount + " bp  ·  " + helixCount + " helices  ·  "
                + junctionCount + " junctions" + (pseudoknotCount > 0 ? "  ·  " + pseudoknotCount + " pseudoknot pairs" : "");
    }
}
