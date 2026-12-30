package dev.cdh.enchainer.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Structural decomposition of an RNA 2D into helices and junctions. Only
 * non-crossing pairs take part in the tree; crossing pairs are kept as
 * pseudoknot links and drawn as dashed arcs.
 */
public final class StructureIndex {

    private final int length;
    private final int[] allPartners;
    private final int[] normalPartners;
    private final List<BasePair> normalPairs;
    private final List<BasePair> pseudoknotPairs;
    private final List<BasePair> allPairs;
    private final List<Helix> helices;
    private final List<Junction> junctions;
    private final int[] helixOfResidue;
    private final int[] junctionOfResidue;

    public StructureIndex(int length, List<BasePair> normalPairs, List<BasePair> pseudoknotPairs, int[] allPartners) {
        this.length = length;
        this.normalPairs = List.copyOf(normalPairs);
        this.pseudoknotPairs = List.copyOf(pseudoknotPairs);
        List<BasePair> all = new ArrayList<>(normalPairs);
        all.addAll(pseudoknotPairs);
        all.sort(BasePair::compareTo);
        this.allPairs = List.copyOf(all);
        this.allPartners = Arrays.copyOf(allPartners, length);
        this.normalPartners = new int[length];
        Arrays.fill(normalPartners, -1);
        for (BasePair p : normalPairs) {
            normalPartners[p.left()] = p.right();
            normalPartners[p.right()] = p.left();
        }

        // 1. Maximal helices.
        List<Helix> hs = new ArrayList<>();
        List<BasePair> sorted = new ArrayList<>(normalPairs);
        sorted.sort(BasePair::compareTo);
        for (BasePair p : sorted) {
            if (p.left() > 0 && normalPartners[p.left() - 1] == p.right() + 1) continue; // stacked onto outer pair
            List<BasePair> run = new ArrayList<>();
            int l = p.left();
            int r = p.right();
            while (l < r && normalPartners[l] == r) {
                run.add(new BasePair(l, r));
                l++;
                r--;
            }
            hs.add(new Helix(hs.size(), run));
        }
        this.helices = List.copyOf(hs);

        // 2. Junctions: exterior + one junction at the inner end of each helix.
        List<Junction> js = new ArrayList<>();
        js.add(new Junction(0, -1, -1));
        for (Helix h : helices) js.add(new Junction(js.size(), h.innerLeft, h.innerRight));
        this.junctions = List.copyOf(js);
        int[] junctionByClosingLeft = new int[Math.max(1, length)];
        Arrays.fill(junctionByClosingLeft, -1);
        for (Junction j : junctions) {
            if (!j.isExterior()) junctionByClosingLeft[j.closingLeft] = j.id;
        }

        // 3. Link helices to their parent and child junctions.
        for (Helix h : helices) {
            int pj = 0;
            // The parent junction is closed by the innermost pair that encloses
            // this helix. The preceding residue is not necessarily its closing
            // partner: a sibling helix may sit between the two.
            for (int k = h.outerLeft - 1; k >= 0; k--) {
                int enclosingRight = normalPartners[k];
                if (enclosingRight > h.outerRight) {
                    int candidate = junctionByClosingLeft[k];
                    if (candidate >= 0) pj = candidate;
                    break;
                }
            }
            h.parentJunctionId = pj;
            h.childJunctionId = junctionByClosingLeft[h.innerLeft];
            junctions.get(pj).childHelices.add(h);
            if (h.childJunctionId >= 0) junctions.get(h.childJunctionId).parentHelixId = h.id;
        }

        // 4. Direct loop residues for every junction.
        for (Junction j : junctions) {
            int from = j.isExterior() ? 0 : j.closingLeft + 1;
            int to = j.isExterior() ? length - 1 : j.closingRight - 1;
            List<Helix> children = new ArrayList<>(j.childHelices);
            children.sort((a, b) -> Integer.compare(a.outerLeft, b.outerLeft));
            int ci = 0;
            for (int pos = from; pos <= to; pos++) {
                while (ci < children.size() && pos > children.get(ci).outerRight) ci++;
                if (ci < children.size()) {
                    Helix c = children.get(ci);
                    if (pos >= c.outerLeft && pos <= c.outerRight) continue;
                }
                j.residues.add(pos);
            }
        }

        // 5. Residue -> region lookup.
        this.helixOfResidue = new int[length];
        this.junctionOfResidue = new int[length];
        Arrays.fill(helixOfResidue, -1);
        Arrays.fill(junctionOfResidue, -1);
        for (Helix h : helices) {
            for (BasePair p : h.pairs) {
                helixOfResidue[p.left()] = h.id;
                helixOfResidue[p.right()] = h.id;
            }
        }
        for (Junction j : junctions) {
            for (int r : j.residues) {
                if (junctionOfResidue[r] < 0) junctionOfResidue[r] = j.id;
            }
        }
        // Defensive fallback: no residue should be unaccounted for.
        for (int r = 0; r < length; r++) {
            if (helixOfResidue[r] < 0 && junctionOfResidue[r] < 0) junctions.get(0).residues.add(r);
        }
        junctions.getFirst().residues.sort(Integer::compareTo);

        // 6. Leaf counts, children always have larger helix IDs than their parent.
        for (int id = helices.size() - 1; id >= 0; id--) {
            Helix h = helices.get(id);
            Junction child = junctions.get(h.childJunctionId);
            int sum = 0;
            for (Helix c : child.childHelices) sum += c.leaves;
            h.leaves = child.childHelices.isEmpty() ? 1 : sum;
        }
        for (Junction j : junctions) {
            int sum = 0;
            for (Helix h : j.childHelices) sum += h.leaves;
            j.leaves = j.childHelices.isEmpty() ? 1 : sum;
        }

        // 6b. Layout subtree weights, based on unpaired loop residues rather
        // than leaf count, so a huge interior loop receives the angular space
        // it needs at its parent junction.
//        int[] junctionWeight = new int[junctions.size()];
        for (int id = helices.size() - 1; id >= 0; id--) {
            Helix h = helices.get(id);
            Junction child = junctions.get(h.childJunctionId);
            int sum = child.residues.size();
            for (Helix c : child.childHelices) sum += c.subtreeWeight;
//            junctionWeight[child.id] = sum;
            h.subtreeWeight = Math.max(3, sum);
        }
        for (Junction j : junctions) {
            int sum = j.residues.size();
            for (Helix h : j.childHelices) sum += h.subtreeWeight;
            j.subtreeWeight = sum;
        }

        // 7. Junction classification.
        for (Junction j : junctions) {
            int k = j.childHelices.size();
            if (j.isExterior()) {
                j.type = "Exterior loop";
            } else if (k == 0) {
                j.type = "Apical loop";
            } else if (k == 1) {
                Helix child = j.childHelices.getFirst();
                boolean before = j.residues.stream().allMatch(r -> r < child.outerLeft);
                boolean after = j.residues.stream().allMatch(r -> r > child.outerRight);
                if (j.residues.isEmpty()) j.type = "Stack";
                else if (before || after) j.type = "Bulge";
                else j.type = "Internal loop";
            } else if (k == 2) {
                j.type = "3-way junction";
            } else if (k == 3) {
                j.type = "4-way junction";
            } else {
                j.type = (k + 2) + "-way junction";
            }
        }
    }

    public int length() {
        return length;
    }

    public List<Helix> helices() {
        return helices;
    }

    public List<Junction> junctions() {
        return junctions;
    }

    public List<BasePair> allPairs() {
        return allPairs;
    }

    public List<BasePair> normalPairs() {
        return normalPairs;
    }

    public List<BasePair> pseudoknotPairs() {
        return pseudoknotPairs;
    }

    public int[] allPartners() {
        return allPartners;
    }

    public int[] normalPartners() {
        return normalPartners;
    }

    public int partnerOf(int residue) {
        return residue >= 0 && residue < length ? allPartners[residue] : -1;
    }

    public int normalPartnerOf(int residue) {
        return residue >= 0 && residue < length ? normalPartners[residue] : -1;
    }

    public Helix helix(int id) {
        return helices.get(id);
    }

    public Junction junction(int id) {
        return junctions.get(id);
    }

    public int helixOfResidue(int residue) {
        return residue >= 0 && residue < length ? helixOfResidue[residue] : -1;
    }

    public int junctionOfResidue(int residue) {
        return residue >= 0 && residue < length ? junctionOfResidue[residue] : -1;
    }

    public int helixOfPairLeft(int left) {
        if (left < 0 || left >= length) return -1;
        int partner = allPartners[left];
        if (partner > left && normalPartners[left] == partner) return helixOfResidue[left];
        return -1;
    }

    /** Helix IDs in the subtree rooted at a helix. */
    public List<Integer> branchHelixIds(int helixId) {
        List<Integer> result = new ArrayList<>();
        collectHelices(helixId, result);
        return result;
    }

    private void collectHelices(int helixId, List<Integer> out) {
        out.add(helixId);
        Junction child = junctions.get(helices.get(helixId).childJunctionId);
        for (Helix h : child.childHelices) collectHelices(h.id, out);
    }

    /** Junctions below a helix, including its directly attached inner junction. */
    public List<Integer> branchJunctionIds(int helixId) {
        List<Integer> result = new ArrayList<>();
        for (int hid : branchHelixIds(helixId)) {
            int jid = helices.get(hid).childJunctionId;
            if (!result.contains(jid)) result.add(jid);
        }
        return result;
    }

    public Set<Integer> branchResidues(int helixId) {
        Set<Integer> result = new LinkedHashSet<>();
        for (int hid : branchHelixIds(helixId)) {
            for (BasePair p : helices.get(hid).pairs) {
                result.add(p.left());
                result.add(p.right());
            }
        }
        for (int jid : branchJunctionIds(helixId)) result.addAll(junctions.get(jid).residues);
        return result;
    }

    /**
     * Theme keys affected by editing a selection object. A base-pair scope
     * also styles its two residues; a branch expands to all its regions.
     */
    public List<String> styleKeysForSelectionKey(String key) {
        List<String> result = new ArrayList<>();
        if (key == null || key.length() < 3) return result;
        String type = key.substring(0, key.indexOf(':'));
        int id = parse(key);
        if (id < 0) return result;
        switch (type) {
            case "R" -> {
                if (id < length) {
                    result.add("R:" + id);
                    int partner = allPartners[id];
                    if (partner >= 0) result.add("P:" + Math.min(id, partner));
                }
            }
            case "P" -> {
                int partner = partnerOf(id);
                if (partner >= 0) {
                    result.add("R:" + id);
                    result.add("R:" + partner);
                    result.add("P:" + id);
                } else {
                    result.add("R:" + id);
                }
            }
            case "H" -> {
                if (id < helices.size()) result.add("H:" + id);
            }
            case "J" -> {
                if (id < junctions.size()) result.add("J:" + id);
            }
            case "BR" -> {
                if (id < helices.size()) {
                    for (int hid : branchHelixIds(id)) result.add("H:" + hid);
                    for (int jid : branchJunctionIds(id)) result.add("J:" + jid);
                }
            }
            default -> {
            }
        }
        return result;
    }

    public List<String> styleKeysForSelection(Set<String> selection) {
        Set<String> keys = new LinkedHashSet<>();
        for (String s : selection) keys.addAll(styleKeysForSelectionKey(s));
        return new ArrayList<>(keys);
    }

    public SelectionData resolveSelection(Set<String> selection) {
        SelectionData data = new SelectionData();
        for (String key : selection) {
            if (key == null || key.indexOf(':') < 0) continue;
            String type = key.substring(0, key.indexOf(':'));
            int id = parse(key);
            if (id < 0) continue;
            switch (type) {
                case "R" -> {
                    if (id < length) data.residues.add(id);
                }
                case "P" -> {
                    if (id < length && partnerOf(id) >= 0) {
                        int p = partnerOf(id);
                        data.residues.add(id);
                        data.residues.add(p);
                        data.pairs.add(Math.min(id, p));
                    }
                }
                case "H" -> {
                    if (id < helices.size()) {
                        data.helices.add(id);
                        for (BasePair p : helices.get(id).pairs) {
                            data.pairs.add(p.left());
                            data.residues.add(p.left());
                            data.residues.add(p.right());
                        }
                    }
                }
                case "J" -> {
                    if (id < junctions.size()) {
                        Junction j = junctions.get(id);
                        data.junctions.add(id);
                        data.residues.addAll(j.residues);
                        if (!j.isExterior()) {
                            data.residues.add(j.closingLeft);
                            data.residues.add(j.closingRight);
                            data.pairs.add(j.closingLeft);
                        }
                    }
                }
                case "BR" -> {
                    if (id < helices.size()) {
                        for (int hid : branchHelixIds(id)) {
                            data.helices.add(hid);
                            for (BasePair p : helices.get(hid).pairs) {
                                data.pairs.add(p.left());
                                data.residues.add(p.left());
                                data.residues.add(p.right());
                            }
                        }
                        for (int jid : branchJunctionIds(id)) {
                            data.junctions.add(jid);
                            data.residues.addAll(junctions.get(jid).residues);
                        }
                    }
                }
                default -> {
                }
            }
        }
        return data;
    }

    private static int parse(String key) {
        try {
            return Integer.parseInt(key.substring(key.indexOf(':') + 1));
        } catch (RuntimeException ex) {
            return -1;
        }
    }

    public static final class SelectionData {
        public final Set<Integer> residues = new LinkedHashSet<>();
        public final Set<Integer> pairs = new LinkedHashSet<>();
        public final Set<Integer> helices = new LinkedHashSet<>();
        public final Set<Integer> junctions = new LinkedHashSet<>();

        public boolean isEmpty() {
            return residues.isEmpty();
        }
    }
}
