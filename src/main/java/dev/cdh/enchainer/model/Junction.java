package dev.cdh.enchainer.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A loop/junction. J0 is the exterior junction; all other junctions are
 * closed by the innermost pair of a helix.
 */
public final class Junction {
    public final int id;
    public final int closingLeft;
    public final int closingRight;
    public final List<Integer> residues = new ArrayList<>();
    public final List<Helix> childHelices = new ArrayList<>();
    public int parentHelixId = -1;
    public int leaves = 1;
    /** Layout weight: direct unpaired residues plus those of all child helices. */
    public int subtreeWeight = 0;
    public String type = "";

    public Junction(int id, int closingLeft, int closingRight) {
        this.id = id;
        this.closingLeft = closingLeft;
        this.closingRight = closingRight;
    }

    public boolean isExterior() {
        return closingLeft < 0;
    }

    public String key() {
        return "J:" + id;
    }

    public String label() {
        return "J" + id;
    }
}
