package dev.cdh.enchainer.layout;

import dev.cdh.enchainer.model.BasePair;
import dev.cdh.enchainer.model.Helix;
import dev.cdh.enchainer.model.Junction;
import dev.cdh.enchainer.model.LayoutModel;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureIndex;

import java.util.*;

import static java.lang.Math.*;

/**
 * Deterministic non-overlapping RNA 2D layout.
 *
 * <p>Every loop is laid out as a circle. Child helices and unpaired residues
 * are distributed around the circle in sequence order: residues occupy equal
 * angular slots and each child helix gets a slot wide enough for its first
 * base pair. A hairpin or internal loop uses the full circle minus the small
 * gap where the parent stem enters, so terminal loops stay compact and round
 * instead of being squeezed into a narrow wedge. Helices extend radially and
 * keep base pairs perpendicular to their axis.</p>
 *
 * <p>The radius of a loop is the smallest value for which all residues and
 * first base pairs around it (including the closing pair of the parent stem)
 * keep at least {@link #MIN_RESIDUE_SPACING} between them. Layout moves are
 * stored in {@link LayoutModel}: rotations of helices/junctions and ring size
 * factors for junctions.</p>
 */
public final class LayoutEngine {
    /** Distance between stacked base pairs along a helix and between neighbouring loop residues. */
    public static final double STEP = 13.0;
    /** Half width of a base pair rung. */
    public static final double HALF_RUNG = 8.5;
    /** Minimum spacing between two residue centres. */
    private static final double MIN_RESIDUE_SPACING = 12.5;
    private static final double MIN_LOOP_RADIUS = 15.0;
    private static final double OUTER_GAP = 0.85;
    private static final double INNER_GAP = 0.90;
    /** Angular slot of a child helix, measured in residue slots. */
    private static final double PORT_UNITS = 1.6;
    private static final double BOUNDS_MARGIN = 10.0;

    private LayoutEngine() {
    }

    public static LayoutResult layout(RnaStructure structure) {
        return layout(structure.index(), structure.layoutModel());
    }

    public static LayoutResult layout(RnaStructure structure, LayoutModel model) {
        return layout(structure.index(), model);
    }

    public static LayoutResult layout(StructureIndex index, LayoutModel model) {
        return new Builder(index, model == null ? new LayoutModel() : model).build();
    }

    private static final class Builder {
        private final StructureIndex index;
        private final LayoutModel model;
        private final int n;
        private final double[] xs;
        private final double[] ys;
        private final Map<Integer, LayoutResult.JunctionGeometry> junctionGeoms = new LinkedHashMap<>();
        private final Map<Integer, LayoutResult.HelixGeometry> helixGeoms = new LinkedHashMap<>();
        private final Map<Integer, double[]> pseudoCurves = new LinkedHashMap<>();
        private final Map<Integer, double[]> geometryCache = new LinkedHashMap<>();
        private double minX = Double.POSITIVE_INFINITY;
        private double minY = Double.POSITIVE_INFINITY;
        private double maxX = Double.NEGATIVE_INFINITY;
        private double maxY = Double.NEGATIVE_INFINITY;

        Builder(StructureIndex index, LayoutModel model) {
            this.index = index;
            this.model = model;
            this.n = index.length();
            this.xs = new double[n];
            this.ys = new double[n];
        }

        LayoutResult build() {
            if (!index.junctions().isEmpty()) {
                double rootRotation = -PI / 2.0 + toRadians(model.junctionAngle(0));
                placeJunction(index.junction(0), 0.0, 0.0, rootRotation, true);
            }
            buildPseudoknotCurves();

            for (LayoutResult.JunctionGeometry jg : junctionGeoms.values()) {
                include(jg.cx() - jg.radius(), jg.cy() - jg.radius());
                include(jg.cx() + jg.radius(), jg.cy() + jg.radius());
            }
            if (!Double.isFinite(minX)) {
                minX = -MIN_LOOP_RADIUS;
                minY = -MIN_LOOP_RADIUS;
                maxX = MIN_LOOP_RADIUS;
                maxY = MIN_LOOP_RADIUS;
            }
            return new LayoutResult(n, xs, ys, junctionGeoms, helixGeoms, pseudoCurves,
                    minX - BOUNDS_MARGIN, minY - BOUNDS_MARGIN,
                    maxX + BOUNDS_MARGIN, maxY + BOUNDS_MARGIN);
        }

        /**
         * @param inheritedRotation world angle of the junction's local "outward" axis
         * @param root              true for the exterior loop, which owns the full circle
         */
        private void placeJunction(Junction j, double cx, double cy, double inheritedRotation, boolean root) {
            double rotation = inheritedRotation + toRadians(model.junctionAngle(j.id));
            double[] geometry = geometry(j, root);
            double radius = geometry[0];
            double arcSpan = geometry[1];
            double arcStart = rotation - arcSpan / 2.0;
            double totalUnits = totalUnits(j);
            junctionGeoms.put(j.id, new LayoutResult.JunctionGeometry(j.id, cx, cy, radius, rotation, arcStart, arcSpan));
            include(cx - radius, cy - radius);
            include(cx + radius, cy + radius);

            List<Object> elements = loopElements(j);
            double unitAngle = arcSpan / max(totalUnits, 1e-9);
            double cursor = arcStart;
            for (Object element : elements) {
                if (element instanceof Integer residue) {
                    double angle = cursor + 0.5 * unitAngle;
                    xs[residue] = cx + radius * cos(angle);
                    ys[residue] = cy + radius * sin(angle);
                    include(xs[residue], ys[residue]);
                    cursor += unitAngle;
                } else {
                    Helix h = (Helix) element;
                    double slot = PORT_UNITS * unitAngle;
                    double portAngle = cursor + 0.5 * slot + toRadians(model.helixAngle(h.id));
                    placeHelix(h, cx, cy, radius, portAngle);
                    cursor += slot;
                }
            }
        }

        private void placeHelix(Helix h, double cx, double cy, double parentRadius, double portAngle) {
            double ty = cos(portAngle);
            double uy = sin(portAngle);
            double tx = -uy;
            int m = h.pairs.size();
            double[] midX = new double[m];
            double[] midY = new double[m];
            double firstRadius = parentRadius + OUTER_GAP * STEP;
            for (int k = 0; k < m; k++) {
                double r = firstRadius + k * STEP;
                double mx = cx + ty * r;
                double my = cy + uy * r;
                midX[k] = mx;
                midY[k] = my;
                BasePair p = h.pairs.get(k);
                xs[p.left()] = mx - tx * HALF_RUNG;
                ys[p.left()] = my - ty * HALF_RUNG;
                xs[p.right()] = mx + tx * HALF_RUNG;
                ys[p.right()] = my + ty * HALF_RUNG;
                include(xs[p.left()], ys[p.left()]);
                include(xs[p.right()], ys[p.right()]);
                include(mx, my);
            }
            helixGeoms.put(h.id, new LayoutResult.HelixGeometry(h.id, portAngle, midX, midY));

            Junction child = index.junction(h.childJunctionId);
            double childRadius = geometry(child, false)[0];
            double childDistance = parentRadius + (OUTER_GAP + (m - 1) + INNER_GAP) * STEP + childRadius;
            double childCx = cx + ty * childDistance;
            double childCy = cy + uy * childDistance;
            placeJunction(child, childCx, childCy, portAngle, false);
        }

        /** Final (scaled) radius and loop arc span for a junction. */
        private double[] geometry(Junction j, boolean root) {
            double[] cached = geometryCache.get(j.id);
            if (cached != null) return cached;
            double scale = model.junctionScale(j.id);
            double arcSpan = root ? PI * 2.0 : PI * 2.0 - 0.9;
            double auto = MIN_LOOP_RADIUS;
            // The angular span is derived from the automatic radius only, so a
            // user ring-size factor scales the radius linearly and predictably.
            for (int i = 0; i < 24; i++) {
                auto = autoRadius(j, arcSpan, root);
                if (root) {
                    break;
                }
                double next = max(0.8, PI * 2.0 - 2.0 * atan(HALF_RUNG / (auto + INNER_GAP * STEP)));
                if (abs(next - arcSpan) < 1e-7) {
                    arcSpan = next;
                    break;
                }
                arcSpan = next;
            }
            double[] result = new double[]{auto * scale, arcSpan};
            geometryCache.put(j.id, result);
            return result;
        }

        /**
         * Smallest automatic radius at which every residue and first base pair
         * around the loop (plus the closing pair of the, possibly virtual,
         * parent stem) is at least {@link #MIN_RESIDUE_SPACING} apart.
         */
        private double autoRadius(Junction j, double arcSpan, boolean root) {
            if (clear(j, arcSpan, root, MIN_LOOP_RADIUS)) return MIN_LOOP_RADIUS;
            double lo = MIN_LOOP_RADIUS;
            double hi = max(60.0, MIN_LOOP_RADIUS * 4.0);
            while (!clear(j, arcSpan, root, hi) && hi < 20000.0) hi *= 1.6;
            for (int i = 0; i < 50; i++) {
                double mid = (lo + hi) / 2.0;
                if (clear(j, arcSpan, root, mid)) hi = mid;
                else lo = mid;
            }
            return hi;
        }

        /**
         * Collects the residue centres and the first base-pair endpoints that
         * lie around this loop at the given radius and verifies their spacing.
         */
        private boolean clear(Junction j, double arcSpan, boolean root, double radius) {
            double total = max(1.0, totalUnits(j));
            double unitAngle = arcSpan / total;
            List<double[]> points = new ArrayList<>();
            List<Object> elements = loopElements(j);
            double cursor = -arcSpan / 2.0;
            for (Object element : elements) {
                if (element instanceof Integer) {
                    double angle = cursor + 0.5 * unitAngle;
                    points.add(new double[]{radius * cos(angle), radius * sin(angle)});
                    cursor += unitAngle;
                } else {
                    double portAngle = cursor + 0.5 * PORT_UNITS * unitAngle;
                    double ty = cos(portAngle);
                    double py = sin(portAngle);
                    double d = radius + OUTER_GAP * STEP;
                    double tx = -py;
                    points.add(new double[]{d * ty - tx * HALF_RUNG, d * py - ty * HALF_RUNG});
                    points.add(new double[]{d * ty + tx * HALF_RUNG, d * py + ty * HALF_RUNG});
                    cursor += PORT_UNITS * unitAngle;
                }
            }
            if (!root) {
                // The parent stem enters from the local backward direction (angle PI).
                double d = radius + INNER_GAP * STEP;
                points.add(new double[]{-d, -HALF_RUNG});
                points.add(new double[]{-d, HALF_RUNG});
            }
            for (int a = 0; a < points.size(); a++) {
                double[] p = points.get(a);
                for (int b = a + 1; b < points.size(); b++) {
                    double[] q = points.get(b);
                    if (hypot(p[0] - q[0], p[1] - q[1]) < MIN_RESIDUE_SPACING) return false;
                }
            }
            return true;
        }

        private double totalUnits(Junction j) {
            return j.residues.size() + j.childHelices.size() * PORT_UNITS;
        }

        /** Direct loop residues and child helices in sequence order around the loop. */
        private List<Object> loopElements(Junction j) {
            List<Helix> children = new ArrayList<>(j.childHelices);
            children.sort(Comparator.comparingInt(a -> a.outerLeft));
            List<Object> elements = new ArrayList<>();
            int ri = 0;
            for (Helix child : children) {
                while (ri < j.residues.size() && j.residues.get(ri) < child.outerLeft) {
                    elements.add(j.residues.get(ri++));
                }
                elements.add(child);
            }
            while (ri < j.residues.size()) elements.add(j.residues.get(ri++));
            return elements;
        }

        private void buildPseudoknotCurves() {
            double centerX = (minX + maxX) / 2.0;
            double centerY = (minY + maxY) / 2.0;
            for (BasePair p : index.pseudoknotPairs()) {
                double x1 = xs[p.left()];
                double y1 = ys[p.left()];
                double x2 = xs[p.right()];
                double y2 = ys[p.right()];
                double mx = (x1 + x2) / 2.0;
                double my = (y1 + y2) / 2.0;
                double ox = mx - centerX;
                double oy = my - centerY;
                double len = hypot(ox, oy);
                if (len < 1e-6) {
                    double dx = x2 - x1;
                    double dy = y2 - y1;
                    double dl = max(1e-6, hypot(dx, dy));
                    ox = -dy / dl;
                    oy = dx / dl;
                } else {
                    ox /= len;
                    oy /= len;
                }
                double bow = max(26.0, hypot(x2 - x1, y2 - y1) * 0.32);
                double cx = mx + ox * bow;
                double cy = my + oy * bow;
                pseudoCurves.put(p.left(), new double[]{x1, y1, cx, cy, x2, y2});
                include(cx, cy);
            }
        }

        private void include(double x, double y) {
            if (x < minX) minX = x;
            if (y < minY) minY = y;
            if (x > maxX) maxX = x;
            if (y > maxY) maxY = y;
        }
    }
}
