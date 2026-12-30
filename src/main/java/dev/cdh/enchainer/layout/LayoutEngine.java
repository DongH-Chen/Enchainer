package dev.cdh.enchainer.layout;

import dev.cdh.enchainer.model.BasePair;
import dev.cdh.enchainer.model.Helix;
import dev.cdh.enchainer.model.Junction;
import dev.cdh.enchainer.model.LayoutModel;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureIndex;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic non-overlapping RNA 2D layout.
 *
 * <p>Every loop is laid out as a circle. Child helices and unpaired residues
 * are distributed around the circle in sequence order, weighted by the number
 * of leaves in each child subtree. A child receives a wedge of its parent's
 * angular sector, so sibling branches fan out without overlapping. Helices
 * extend radially and keep base pairs perpendicular to their axis.</p>
 */
public final class LayoutEngine {
    public static final double STEP = 20.5;
    public static final double HALF_RUNG = 13.0;
    private static final double MIN_LOOP_RADIUS = 21.0;
    private static final double OUTER_GAP = 1.25;
    private static final double INNER_GAP = 1.15;
    private static final double PARENT_GAP = 0.90;
    private static final double CHILD_WEDGE_FILL = 0.96;
    private static final double PORT_UNITS = 2.2;
    /**
     * Angular weight of a subtree. Sub-linear scaling keeps small loops from
     * being squeezed into tiny wedges around very large sibling branches, which
     * makes the overall drawing noticeably more compact.
     */
    private static final double SUBTREE_WEIGHT_EXPONENT = 0.65;
    /** Helix branches get extra angular room so their terminal loops stay round and readable. */
    private static final double BRANCH_ANGULAR_BOOST = 1.7;
    private static final double BOUNDS_MARGIN = 14.0;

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
                double rootRotation = -Math.PI / 2.0 + Math.toRadians(model.junctionAngle(0));
                placeJunction(index.junction(0), 0.0, 0.0, rootRotation, Math.PI * 2.0, true);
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
         * @param wedge    angular sector available to this subtree (2π at root)
         */
        private void placeJunction(Junction j, double cx, double cy, double inheritedRotation,
                                   double wedge, boolean root) {
            double rotation = inheritedRotation + Math.toRadians(model.junctionAngle(j.id));
            double arcSpan = root ? Math.PI * 2.0 : Math.min(Math.max(wedge, 0.12), Math.PI * 2.0 - PARENT_GAP);
            arcSpan = Math.max(0.12, arcSpan);
            double arcStart = rotation - arcSpan / 2.0;
            double totalUnits = totalUnits(j);
            double radius = radiusFor(j, root ? Math.PI * 2.0 : arcSpan, root);
            junctionGeoms.put(j.id, new LayoutResult.JunctionGeometry(j.id, cx, cy, radius, rotation, arcStart, arcSpan));
            include(cx - radius, cy - radius);
            include(cx + radius, cy + radius);

            List<Object> elements = loopElements(j);
            double unitAngle = arcSpan / Math.max(totalUnits, 1e-9);
            double cursor = arcStart;
            for (Object element : elements) {
                if (element instanceof Integer residue) {
                    double angle = cursor + 0.5 * unitAngle;
                    xs[residue] = cx + radius * Math.cos(angle);
                    ys[residue] = cy + radius * Math.sin(angle);
                    include(xs[residue], ys[residue]);
                    cursor += unitAngle;
                } else {
                    Helix h = (Helix) element;
                    double units = childUnits(h);
                    double slot = units * unitAngle;
                    double portAngle = cursor + 0.5 * slot + Math.toRadians(model.helixAngle(h.id));
                    double childWedge = slot * CHILD_WEDGE_FILL;
                    placeHelix(h, j, cx, cy, radius, portAngle, childWedge);
                    cursor += slot;
                }
            }
        }

        private void placeHelix(Helix h, Junction parent, double cx, double cy, double parentRadius,
                                double portAngle, double childWedge) {
            double ux = Math.cos(portAngle);
            double uy = Math.sin(portAngle);
            double tx = -uy;
            double ty = ux;
            int m = h.pairs.size();
            double[] midX = new double[m];
            double[] midY = new double[m];
            double firstRadius = parentRadius + OUTER_GAP * STEP;
            for (int k = 0; k < m; k++) {
                double r = firstRadius + k * STEP;
                double mx = cx + ux * r;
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
            double childRadius = radiusFor(child, childWedge, false);
            double childDistance = parentRadius + (OUTER_GAP + (m - 1) + INNER_GAP) * STEP + childRadius;
            double childCx = cx + ux * childDistance;
            double childCy = cy + uy * childDistance;
            placeJunction(child, childCx, childCy, portAngle, childWedge, false);
        }

        private double radiusFor(Junction j, double wedge, boolean root) {
            double arcSpan = root ? Math.PI * 2.0 : Math.min(Math.max(wedge, 0.12), Math.PI * 2.0 - PARENT_GAP);
            arcSpan = Math.max(0.12, arcSpan);
            double total = Math.max(1.0, totalUnits(j));
            double radius = MIN_LOOP_RADIUS;
            // Two or more direct residues must be spaced by at least one STEP
            // along the loop; a single residue does not constrain the radius.
            if (j.residues.size() >= 2) radius = Math.max(radius, STEP * total / arcSpan);
            // Adjacent child helices each carry a base pair whose two ends are
            // HALF_RUNG wide. Their facing ends must not touch on the circle
            // through the first pairs. Solving this angular inequality for the
            // effective radius yields a safe, geometry-derived minimum radius.
            if (j.childHelices.size() >= 2) {
                double minChild = Double.MAX_VALUE;
                for (Helix h : j.childHelices) minChild = Math.min(minChild, childUnits(h));
                double delta = Math.min(Math.PI, Math.max(0.02, minChild * arcSpan / total));
                double lo = OUTER_GAP * STEP + MIN_LOOP_RADIUS;
                double hi = Math.max(lo + 1.0, (2.0 * HALF_RUNG + 24.0) / delta + OUTER_GAP * STEP);
                // f(effectiveRadius) >= 0 means the facing pair ends have at
                // least the minimum angular separation at that radius.
                while (facingClearance(delta, hi) < 0) hi *= 1.6;
                for (int i = 0; i < 44; i++) {
                    double mid = (lo + hi) / 2.0;
                    if (facingClearance(delta, mid) >= 0) hi = mid;
                    else lo = mid;
                }
                radius = Math.max(radius, hi - OUTER_GAP * STEP);
            }
            return radius;
        }

        private double facingClearance(double portSeparation, double effectiveRadius) {
            double halfRungAngle = 2.0 * Math.atan(HALF_RUNG / effectiveRadius);
            double residueGap = 2.0 * Math.asin(Math.min(1.0, 14.0 / (2.0 * effectiveRadius)));
            return portSeparation - halfRungAngle - residueGap;
        }

        private double totalUnits(Junction j) {
            double total = j.residues.size();
            for (Helix h : j.childHelices) total += childUnits(h);
            return total;
        }

        private double childUnits(Helix h) {
            return Math.max(PORT_UNITS, BRANCH_ANGULAR_BOOST * angularWeight(Math.max(3, h.subtreeWeight)));
        }

        private double angularWeight(int subtreeWeight) {
            return Math.pow(Math.max(1, subtreeWeight), SUBTREE_WEIGHT_EXPONENT);
        }

        /** Direct loop residues and child helices in sequence order around the loop. */
        private List<Object> loopElements(Junction j) {
            List<Helix> children = new ArrayList<>(j.childHelices);
            children.sort((a, b) -> Integer.compare(a.outerLeft, b.outerLeft));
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
                double len = Math.hypot(ox, oy);
                if (len < 1e-6) {
                    double dx = x2 - x1;
                    double dy = y2 - y1;
                    double dl = Math.max(1e-6, Math.hypot(dx, dy));
                    ox = -dy / dl;
                    oy = dx / dl;
                } else {
                    ox /= len;
                    oy /= len;
                }
                double bow = Math.max(26.0, Math.hypot(x2 - x1, y2 - y1) * 0.32);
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
