package dev.cdh.enchainer.model;

import java.util.List;

/** A maximal run of stacked, non-crossing base pairs. IDs are zero-based. */
public final class Helix {
    public final int id;
    public final List<BasePair> pairs;
    public final int outerLeft;
    public final int outerRight;
    public final int innerLeft;
    public final int innerRight;

    public int parentJunctionId = 0;
    public int childJunctionId = 0;
    public int leaves = 1;
    /** Layout weight: number of unpaired loop residues in this helix's subtree (at least 3). */
    public int subtreeWeight = 3;

    public Helix(int id, List<BasePair> pairs) {
        this.id = id;
        this.pairs = List.copyOf(pairs);
        BasePair outer = pairs.getFirst();
        BasePair inner = pairs.getLast();
        this.outerLeft = outer.left();
        this.outerRight = outer.right();
        this.innerLeft = inner.left();
        this.innerRight = inner.right();
    }

    public int pairCount() {
        return pairs.size();
    }

    public int length() {
        return pairs.size();
    }

    public String label() {
        return "Helix H" + id;
    }

    public boolean containsResidue(int residue) {
        return pairs.stream().anyMatch(p -> p.touches(residue));
    }
}
