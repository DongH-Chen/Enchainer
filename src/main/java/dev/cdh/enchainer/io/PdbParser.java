package dev.cdh.enchainer.io;

import dev.cdh.enchainer.model.BasePair;
import dev.cdh.enchainer.model.RnaStructure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Extracts RNA residues from the first PDB model and infers base pairs from
 * base geometry. This is intentionally dependency-free and geometry based:
 * candidate pairs need a glycosidic-bond distance in the canonical range,
 * at least two heavy-atom contacts, roughly coplanar bases and a mutual best
 * score. It is suitable for 2D drafts of RNA structures, not for replacing
 * dedicated annotation tools such as RNAView or DSSR.
 */
public final class PdbParser {

    private static final Map<String, Character> RESIDUE_MAP = new HashMap<>();

    static {
        String[][] groups = {
                {"A", "DA", "1MA", "2MA", "MIA", "6MA", "T6A", "A2M", "MA6", "A23"},
                {"C", "DC", "OMC", "5MC", "4OC", "5IC", "3MC", "M5C", "CCC"},
                {"G", "DG", "M2G", "2MG", "7MG", "OMG", "1MG", "QUO", "YYG", "YG", "G7M", "GDP", "GTP", "M7G"},
                {"U", "DT", "DU", "PSU", "5MU", "H2U", "4SU", "2MU", "5BU", "UR3", "U8U", "3MU", "RUS", "T", "5IU"},
                {"I", "DI", "INO"}
        };
        for (String[] group : groups) {
            for (String name : group) RESIDUE_MAP.put(name, group[0].charAt(0));
        }
    }

    private PdbParser() {
    }

    public static RnaStructure parse(String text, String fallbackName) {
        List<Residue> residues = readResidues(text);
        if (residues.isEmpty()) throw new IllegalArgumentException("No RNA residues were found in the PDB file.");
        int n = residues.size();
        List<Candidate> candidates = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Residue a = residues.get(i);
            if (a.glycosidic == null || a.baseAtoms.size() < 3 || a.normal == null) continue;
            for (int j = i + 3; j < n; j++) {
                Residue b = residues.get(j);
                if (!a.chain.equals(b.chain)) continue;
                if (b.glycosidic == null || b.baseAtoms.size() < 3 || b.normal == null) continue;
                double glyco = distance(a.glycosidic, b.glycosidic);
                if (glyco < 7.8 || glyco > 12.2) continue;
                double centroid = distance(a.baseCenter, b.baseCenter);
                if (centroid < 4.2 || centroid > 11.5) continue;
                double normalDot = Math.abs(dot(a.normal, b.normal));
                if (normalDot < 0.68) continue;
                int contacts = 0;
                double bestContact = Double.MAX_VALUE;
                for (Atom aa : a.baseAtoms) {
                    for (Atom bb : b.baseAtoms) {
                        double d = distance(aa, bb);
                        if (d <= 3.55) {
                            contacts++;
                            if (d < bestContact) bestContact = d;
                        }
                    }
                }
                if (contacts < 2 || bestContact > 3.25) continue;
                double score = contacts * 3.0 - Math.abs(glyco - 10.5) - Math.abs(centroid - 8.8) * 0.6
                        + normalDot;
                candidates.add(new Candidate(i, j, score, contacts, glyco));
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score).reversed()
                .thenComparingInt(Candidate::contacts).reversed()
                .thenComparingInt(Candidate::left));
        List<BasePair> pairs = selectNonCrossing(candidates, n);
        pairs = removeIsolatedNonCanonical(pairs, residues);
        pairs.sort(BasePair::compareTo);
        StringBuilder sequence = new StringBuilder(n);
        for (Residue r : residues) sequence.append(r.base);
        int[] partners = new int[n];
        java.util.Arrays.fill(partners, -1);
        for (BasePair p : pairs) {
            partners[p.left()] = p.right();
            partners[p.right()] = p.left();
        }
        String name = fallbackName == null || fallbackName.isBlank() ? "PDB RNA" : fallbackName;
        RnaStructure s = RnaStructure.fromPartners(name, sequence.toString(), partners,
                "PDB (geometry-inferred base pairs)", "");
        s.setDescription("RNA residues extracted from the first PDB model; " + pairs.size()
                + " base pairs inferred from base geometry.");
        return s;
    }

    private static List<Residue> readResidues(String text) {
        LinkedHashMap<String, Residue> byKey = new LinkedHashMap<>();
        boolean sawAtom = false;
        for (String line : text.split("\\R")) {
            if (line.startsWith("ENDMDL") && sawAtom) break;
            if (!(line.startsWith("ATOM  ") || line.startsWith("HETATM"))) continue;
            if (line.length() < 54) continue;
            sawAtom = true;
            String atomName;
            String resName;
            String chain;
            String resSeq;
            char altLoc;
            char iCode;
            double x;
            double y;
            double z;
            try {
                atomName = line.substring(12, 16).trim();
                altLoc = line.charAt(16);
                resName = line.substring(17, 20).trim().toUpperCase(Locale.ROOT);
                chain = String.valueOf(line.charAt(21));
                resSeq = line.substring(22, 26).trim();
                iCode = line.charAt(26);
                x = Double.parseDouble(line.substring(30, 38).trim());
                y = Double.parseDouble(line.substring(38, 46).trim());
                z = Double.parseDouble(line.substring(46, 54).trim());
            } catch (RuntimeException ex) {
                continue;
            }
            Character mapped = RESIDUE_MAP.get(resName);
            if (mapped == null) continue;
            if (altLoc != ' ' && altLoc != 'A' && altLoc != '1') continue;
            String element = line.length() >= 78 ? line.substring(76, 78).trim() : "";
            if ("H".equalsIgnoreCase(element) || "D".equalsIgnoreCase(element)) continue;
            if (atomName.isEmpty()) continue;
            String key = chain + "|" + resSeq + "|" + iCode + "|" + resName;
            Residue residue = byKey.get(key);
            if (residue == null) {
                residue = new Residue(mapped, chain);
                byKey.put(key, residue);
            }
            residue.atom(atomName, x, y, z);
            residue.finish();
        }
        return new ArrayList<>(byKey.values());
    }

    /**
     * Maximum-weight non-crossing subset of candidate pairs. This is the
     * classical Nussinov-style interval DP, sparse in the candidate pairs.
     * It suppresses tertiary 3D contacts that would otherwise destroy the
     * secondary-structure tree. Very large structures fall back to a greedy
     * score-ordered selection to keep memory and time bounded.
     */
    private static List<BasePair> selectNonCrossing(List<Candidate> candidates, int n) {
        if (candidates.isEmpty()) return List.of();
        if (n > 2200) {
            boolean[] used = new boolean[n];
            List<BasePair> chosen = new ArrayList<>();
            for (Candidate c : candidates) {
                if (used[c.left] || used[c.right]) continue;
                boolean crossing = false;
                for (BasePair q : chosen) {
                    BasePair p = new BasePair(c.left, c.right);
                    if (p.crosses(q)) {
                        crossing = true;
                        break;
                    }
                }
                if (crossing) continue;
                used[c.left] = true;
                used[c.right] = true;
                chosen.add(new BasePair(c.left, c.right));
            }
            chosen.sort(BasePair::compareTo);
            return chosen;
        }
        @SuppressWarnings("unchecked")
        List<Candidate>[] byLeft = new List[n];
        for (int i = 0; i < n; i++) byLeft[i] = new ArrayList<>();
        for (Candidate c : candidates) byLeft[c.left].add(c);
        double[][] dp = new double[n + 1][n + 1];
        int[][] choice = new int[n][n];
        for (int i = n - 1; i >= 0; i--) {
            for (int j = i; j < n; j++) {
                double best = dp[i + 1][j];
                int bestRight = -1;
                for (Candidate c : byLeft[i]) {
                    int k = c.right;
                    if (k > j) continue;
                    double left = k - 1 >= i + 1 ? dp[i + 1][k - 1] : 0.0;
                    double right = k + 1 <= j ? dp[k + 1][j] : 0.0;
                    double value = left + right + c.score;
                    if (value > best + 1e-9) {
                        best = value;
                        bestRight = k;
                    }
                }
                dp[i][j] = best;
                if (bestRight >= 0) choice[i][j] = bestRight + 1; // +1 so that zero means "no pair"
            }
        }
        List<BasePair> pairs = new ArrayList<>();
        traceback(0, n - 1, choice, pairs);
        pairs.sort(BasePair::compareTo);
        return pairs;
    }

    /**
     * A lone, non-canonical pair (for example a single G-A tertiary contact)
     * is rarely part of a secondary-structure helix. Removing these isolated
     * pairs keeps PDB drafts clean; stacked pairs and canonical single pairs
     * are preserved.
     */
    private static List<BasePair> removeIsolatedNonCanonical(List<BasePair> pairs, List<Residue> residues) {
        List<BasePair> result = new ArrayList<>();
        for (BasePair p : pairs) {
            boolean stacked = false;
            for (BasePair q : pairs) {
                if (q == p) continue;
                if ((q.left() == p.left() - 1 && q.right() == p.right() + 1)
                        || (q.left() == p.left() + 1 && q.right() == p.right() - 1)) {
                    stacked = true;
                    break;
                }
            }
            boolean canonical = !"Other".equals(BasePair.pairClass(residues.get(p.left()).base, residues.get(p.right()).base));
            if (stacked || canonical) result.add(p);
        }
        result.sort(BasePair::compareTo);
        return result;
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

    private static final class Residue {
        final char base;
        final String chain;
        final Map<String, Atom> atoms = new HashMap<>();
        final List<Atom> baseAtoms = new ArrayList<>();
        Atom glycosidic;
        Atom baseCenter = new Atom(0, 0, 0, "");
        double[] normal;

        Residue(char base, String chain) {
            this.base = base;
            this.chain = chain;
        }

        void atom(String name, double x, double y, double z) {
            atoms.putIfAbsent(name, new Atom(x, y, z, name));
        }

        void finish() {
            baseAtoms.clear();
            double sx = 0, sy = 0, sz = 0;
            for (Atom atom : atoms.values()) {
                if (isBaseAtom(atom.name)) {
                    baseAtoms.add(atom);
                    sx += atom.x;
                    sy += atom.y;
                    sz += atom.z;
                }
            }
            if (!baseAtoms.isEmpty()) {
                baseCenter = new Atom(sx / baseAtoms.size(), sy / baseAtoms.size(), sz / baseAtoms.size(), "center");
            } else {
                for (Atom atom : atoms.values()) {
                    sx += atom.x;
                    sy += atom.y;
                    sz += atom.z;
                }
                baseCenter = new Atom(sx / Math.max(1, atoms.size()), sy / Math.max(1, atoms.size()), sz / Math.max(1, atoms.size()), "center");
            }
            glycosidic = atoms.get("N9");
            if (glycosidic == null) glycosidic = atoms.get("N1");
            if (glycosidic == null && !baseAtoms.isEmpty()) glycosidic = baseAtoms.get(0);
            normal = planeNormal(baseAtoms, baseCenter);
        }

        private static boolean isBaseAtom(String name) {
            if (name == null || name.isEmpty()) return false;
            if (name.indexOf('\'') >= 0 || name.indexOf('*') >= 0) return false;
            return !name.equals("P") && !name.equals("OP1") && !name.equals("OP2") && !name.equals("OP3")
                    && !name.equals("O1P") && !name.equals("O2P") && !name.equals("O3P");
        }

        private static double[] planeNormal(List<Atom> atoms, Atom center) {
            if (atoms.size() < 3) return null;
            double[] best = null;
            double bestLen = 0;
            for (int i = 0; i < atoms.size(); i++) {
                Atom a = atoms.get(i);
                for (int j = i + 1; j < atoms.size(); j++) {
                    Atom b = atoms.get(j);
                    double ax = a.x - center.x, ay = a.y - center.y, az = a.z - center.z;
                    double bx = b.x - center.x, by = b.y - center.y, bz = b.z - center.z;
                    double cx = ay * bz - az * by;
                    double cy = az * bx - ax * bz;
                    double cz = ax * by - ay * bx;
                    double len = Math.sqrt(cx * cx + cy * cy + cz * cz);
                    if (len > bestLen) {
                        bestLen = len;
                        best = new double[]{cx / len, cy / len, cz / len};
                    }
                }
            }
            return bestLen > 1e-6 ? best : null;
        }
    }

    private record Atom(double x, double y, double z, String name) {
    }

    private record Candidate(int left, int right, double score, int contacts, double glycoDistance) {
    }

    private static double distance(Atom a, Atom b) {
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
