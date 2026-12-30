package dev.cdh.enchainer.model;

/**
 * A base pair between two 0-based residue positions. {@code left} is always
 * smaller than {@code right}.
 */
public record BasePair(int left, int right) implements Comparable<BasePair> {

    public BasePair {
        if (left < 0 || right <= left) {
            throw new IllegalArgumentException("Invalid base pair: " + left + " - " + right);
        }
    }

    public boolean crosses(BasePair other) {
        return (left < other.left && other.left < right && right < other.right)
                || (other.left < left && left < other.right && other.right < right);
    }

    public boolean encloses(BasePair other) {
        return left < other.left && other.right < right;
    }

    public boolean isStackedWith(BasePair inner) {
        return inner.left == left + 1 && inner.right == right - 1;
    }

    public boolean touches(int residue) {
        return left == residue || right == residue;
    }

    @Override
    public int compareTo(BasePair other) {
        int c = Integer.compare(left, other.left);
        return c != 0 ? c : Integer.compare(other.right, right);
    }

    /** Leontis-Westhof style canonical class derived from the two base letters. */
    public static String pairClass(char a, char b) {
        char x = Character.toUpperCase(a);
        char y = Character.toUpperCase(b);
        if ((x == 'G' && y == 'C') || (x == 'C' && y == 'G')) return "G-C";
        if ((x == 'A' && y == 'U') || (x == 'U' && y == 'A') || (x == 'A' && y == 'T') || (x == 'T' && y == 'A')) return "A-U";
        if ((x == 'G' && y == 'U') || (x == 'U' && y == 'G') || (x == 'G' && y == 'T') || (x == 'T' && y == 'G')) return "G-U";
        return "Other";
    }
}
