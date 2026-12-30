package dev.cdh.enchainer.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * Extended dot-bracket notation. In addition to (), [], {} and &lt;&gt; the
 * notation supports the standard Vienna-style A-a ... Z-z bracket pairs, so
 * crossing (pseudoknot) pairs can be represented losslessly.
 */
public final class BracketNotation {

    private static final String OPEN = "([{<ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String CLOSE = ")]}>abcdefghijklmnopqrstuvwxyz";
    private static final String UNPAIRED = "._-,:~";

    private BracketNotation() {
    }

    public record Parsed(
            int[] partners,
            List<BasePair> allPairs,
            List<BasePair> normalPairs,
            List<BasePair> pseudoknotPairs) {
    }

    /** Parses bracket notation, ignoring all whitespace. */
    public static Parsed parse(String notation) {
        if (notation == null) throw new IllegalArgumentException("Bracket notation is missing.");
        StringBuilder compact = new StringBuilder(notation.length());
        for (int i = 0; i < notation.length(); i++) {
            char c = notation.charAt(i);
            if (!Character.isWhitespace(c)) compact.append(c);
        }
        String text = compact.toString();
        int n = text.length();
        int[] partners = new int[n];
        Arrays.fill(partners, -1);
        List<Deque<Integer>> stacks = new ArrayList<>();
        for (int i = 0; i < OPEN.length(); i++) stacks.add(new ArrayDeque<>());
        List<BasePair> pairs = new ArrayList<>();

        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            int oi = OPEN.indexOf(c);
            int ci = CLOSE.indexOf(c);
            if (oi >= 0) {
                stacks.get(oi).push(i);
            } else if (ci >= 0) {
                Deque<Integer> stack = stacks.get(ci);
                if (stack.isEmpty()) {
                    throw new IllegalArgumentException("Unmatched closing bracket '" + c + "' at position " + (i + 1) + ".");
                }
                int j = stack.pop();
                partners[j] = i;
                partners[i] = j;
                pairs.add(new BasePair(j, i));
            } else if (UNPAIRED.indexOf(c) < 0) {
                throw new IllegalArgumentException("Unexpected character '" + c + "' in bracket notation at position " + (i + 1) + ".");
            }
        }
        for (int i = 0; i < stacks.size(); i++) {
            if (!stacks.get(i).isEmpty()) {
                int pos = stacks.get(i).peek();
                throw new IllegalArgumentException("Unmatched opening bracket '" + OPEN.charAt(i) + "' at position " + (pos + 1) + ".");
            }
        }
        pairs.sort(Comparator.naturalOrder());
        List<List<BasePair>> partition = partitionNonCrossing(pairs, n);
        return new Parsed(partners, List.copyOf(pairs), List.copyOf(partition.get(0)), List.copyOf(partition.get(1)));
    }

    /** Analyses an arbitrary pair list without going through a string. */
    public static Parsed analyze(List<BasePair> pairs, int length) {
        List<BasePair> sorted = new ArrayList<>(pairs);
        sorted.sort(Comparator.naturalOrder());
        int[] partners = new int[length];
        Arrays.fill(partners, -1);
        for (BasePair p : sorted) {
            if (p.right() >= length) throw new IllegalArgumentException("Base pair outside sequence: " + p);
            if (partners[p.left()] != -1 || partners[p.right()] != -1) {
                throw new IllegalArgumentException("A residue occurs in more than one base pair: " + p);
            }
            partners[p.left()] = p.right();
            partners[p.right()] = p.left();
        }
        List<List<BasePair>> partition = partitionNonCrossing(sorted, length);
        return new Parsed(partners, List.copyOf(sorted), List.copyOf(partition.get(0)), List.copyOf(partition.get(1)));
    }

    /**
     * Splits pairs into a maximum-cardinality non-crossing set (the secondary
     * structure tree) and the remaining crossing pairs (pseudoknot overlays).
     * A pair that crosses another is therefore not automatically excluded from
     * the tree: for a bipartite crossing such as ((((...[[[[...))))...]]]],
     * one complete stem stays in the tree and the other becomes the overlay.
     */
    private static List<List<BasePair>> partitionNonCrossing(List<BasePair> pairs, int n) {
        List<BasePair> normal = new ArrayList<>();
        if (pairs.isEmpty()) return List.of(normal, List.of());
        if (n > 1800) {
            // Very large inputs: greedy by span, which is linear-ish and keeps
            // all pairs of pseudoknot-free structures.
            List<BasePair> bySpan = new ArrayList<>(pairs);
            bySpan.sort(Comparator.comparingInt((BasePair p) -> p.right() - p.left()).thenComparing(BasePair::compareTo));
            boolean[] used = new boolean[n];
            for (BasePair p : bySpan) {
                if (used[p.left()] || used[p.right()]) continue;
                boolean crossing = false;
                for (BasePair q : normal) {
                    if (p.crosses(q)) {
                        crossing = true;
                        break;
                    }
                }
                if (crossing) continue;
                used[p.left()] = true;
                used[p.right()] = true;
                normal.add(p);
            }
            normal.sort(BasePair::compareTo);
            List<BasePair> pseudo = new ArrayList<>(pairs);
            pseudo.removeAll(normal);
            return List.of(normal, pseudo);
        }
        @SuppressWarnings("unchecked")
        List<BasePair>[] byLeft = new List[n];
        for (int i = 0; i < n; i++) byLeft[i] = new ArrayList<>();
        for (BasePair p : pairs) byLeft[p.left()].add(p);
        int[][] dp = new int[n + 1][n + 1];
        int[][] choice = new int[n][n];
        for (int i = n - 1; i >= 0; i--) {
            for (int j = i; j < n; j++) {
                int best = dp[i + 1][j];
                int bestRight = -1;
                for (BasePair p : byLeft[i]) {
                    int k = p.right();
                    if (k > j) continue;
                    int left = k - 1 >= i + 1 ? dp[i + 1][k - 1] : 0;
                    int right = k + 1 <= j ? dp[k + 1][j] : 0;
                    int value = left + right + 1;
                    if (value > best) {
                        best = value;
                        bestRight = k;
                    }
                }
                dp[i][j] = best;
                if (bestRight >= 0) choice[i][j] = bestRight + 1;
            }
        }
        traceback(0, n - 1, choice, normal);
        normal.sort(BasePair::compareTo);
        java.util.HashSet<BasePair> normalSet = new java.util.HashSet<>(normal);
        List<BasePair> pseudo = new ArrayList<>();
        for (BasePair p : pairs) if (!normalSet.contains(p)) pseudo.add(p);
        return List.of(normal, pseudo);
    }

    private static void traceback(int i, int j, int[][] choice, List<BasePair> out) {
        while (i < j) {
            int k = choice[i][j];
            if (k == 0) {
                i++;
                continue;
            }
            k--;
            out.add(new BasePair(i, k));
            traceback(i + 1, k - 1, choice, out);
            i = k + 1;
        }
    }

    /** Builds a (possibly multi-colour) bracket string from the partner array. */
    public static String fromPartners(int[] partners) {
        int n = partners.length;
        List<BasePair> pairs = new ArrayList<>();
        boolean[] seen = new boolean[n];
        for (int i = 0; i < n; i++) {
            int j = partners[i];
            if (j > i) {
                if (j >= n) throw new IllegalArgumentException("Partner index out of range: " + j);
                if (partners[j] != i) throw new IllegalArgumentException("Asymmetric base pairing at " + (i + 1) + " and " + (j + 1) + ".");
                pairs.add(new BasePair(i, j));
                seen[i] = true;
                seen[j] = true;
            } else if (j >= 0 && !seen[i]) {
                throw new IllegalArgumentException("Asymmetric base pairing at position " + (i + 1) + ".");
            }
        }
        return fromPairs(pairs, n);
    }

    /** Builds a bracket string from a pair list, using extra bracket styles for crossings. */
    public static String fromPairs(List<BasePair> input, int length) {
        List<BasePair> pairs = new ArrayList<>(input);
        pairs.sort(Comparator.naturalOrder());
        boolean[] paired = new boolean[length];
        for (BasePair p : pairs) {
            if (p.right() >= length) throw new IllegalArgumentException("Base pair outside sequence: " + p);
            if (paired[p.left()] || paired[p.right()]) throw new IllegalArgumentException("A residue occurs in more than one base pair: " + p);
            paired[p.left()] = true;
            paired[p.right()] = true;
        }
        List<List<BasePair>> colors = new ArrayList<>();
        List<Integer> pairColor = new ArrayList<>(pairs.size());
        for (BasePair p : pairs) {
            int c = 0;
            for (; c < colors.size(); c++) {
                boolean crossing = false;
                for (BasePair q : colors.get(c)) {
                    if (p.crosses(q)) {
                        crossing = true;
                        break;
                    }
                }
                if (!crossing) break;
            }
            if (c == colors.size()) {
                if (c >= OPEN.length()) throw new IllegalArgumentException("Too many crossing bracket levels.");
                colors.add(new ArrayList<>());
            }
            colors.get(c).add(p);
            pairColor.add(c);
        }
        char[] chars = new char[length];
        Arrays.fill(chars, '.');
        for (int k = 0; k < pairs.size(); k++) {
            BasePair p = pairs.get(k);
            int c = pairColor.get(k);
            chars[p.left()] = OPEN.charAt(c);
            chars[p.right()] = CLOSE.charAt(c);
        }
        return new String(chars);
    }

    public static String compact(String notation) {
        if (notation == null) return "";
        return notation.replaceAll("\\s+", "");
    }

    public static String normalizeSequence(String sequence) {
        if (sequence == null) throw new IllegalArgumentException("Sequence is missing.");
        String raw = sequence.toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        StringBuilder b = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == 'T') c = 'U';
            if (c < 'A' || c > 'Z') {
                throw new IllegalArgumentException("Sequence contains an invalid character '" + raw.charAt(i) + "' at position " + (i + 1) + ".");
            }
            b.append(c);
        }
        return b.toString();
    }
}
