package dev.cdh.enchainer.render;

import dev.cdh.enchainer.layout.LayoutResult;
import dev.cdh.enchainer.model.BasePair;
import dev.cdh.enchainer.model.ElementStyle;
import dev.cdh.enchainer.model.Helix;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureIndex;
import dev.cdh.enchainer.model.Theme;

import java.awt.Color;
import java.util.Set;

/**
 * Draws a complete 2D diagram through a VectorSink. The Swing canvas and the
 * SVG exporter share this code, so exports match what is shown on screen
 * (minus hover state and selection decoration).
 */
public final class DiagramRenderer {

    private DiagramRenderer() {
    }

    public static void render(RnaStructure structure, LayoutResult layout, Set<String> selection,
                              VectorSink sink, boolean showSelection) {
        StructureIndex index = structure.index();
        Theme theme = structure.theme();
        Color background = theme.background();
        Color accent = Theme.luminance(background) > 0.5 ? new Color(0x0284C7) : new Color(0xFBBF24);
        boolean anySelection = showSelection && selection != null && !selection.isEmpty();
        StructureIndex.SelectionData selected = anySelection
                ? index.resolveSelection(selection) : new StructureIndex.SelectionData();

        // Region highlight behind the backbone.
        if (anySelection) {
            for (int jid : selected.junctions) {
                LayoutResult.JunctionGeometry jg = layout.junction(jid);
                if (jg != null) sink.oval(jg.cx(), jg.cy(), jg.radius() + 1.5, jg.radius() + 1.5, null, accent, 2.6);
            }
        }

        drawBackbone(index, layout, theme, sink);
        drawPairs(index, layout, theme, sink, selected, anySelection, accent);
        drawPseudoknots(index, layout, theme, sink, selected, anySelection, accent);

        if (anySelection) {
            for (int r : selected.residues) {
                ElementStyle style = theme.resolveResidue(index, r);
                double ring = style.residueRadius() + 3.1;
                sink.oval(layout.x(r), layout.y(r), ring, ring, null, accent, 2.4);
            }
        }

        drawResidues(structure, layout, theme, sink);
    }

    private static void drawBackbone(StructureIndex index, LayoutResult layout, Theme theme, VectorSink sink) {
        int n = index.length();
        for (int i = 0; i + 1 < n; i++) {
            ElementStyle style = theme.resolveResidue(index, i);
            Color color = style.backbone();
            double width = style.lineWidth();
            int j1 = index.junctionOfResidue(i);
            int j2 = index.junctionOfResidue(i + 1);
            if (j1 >= 0 && j1 == j2) {
                LayoutResult.JunctionGeometry jg = layout.junction(j1);
                double a1 = Math.atan2(layout.y(i) - jg.cy(), layout.x(i) - jg.cx());
                double a2 = Math.atan2(layout.y(i + 1) - jg.cy(), layout.x(i + 1) - jg.cx());
                double sweep = a2 - a1;
                while (sweep < 0) sweep += Math.PI * 2.0;
                while (sweep > Math.PI * 2.0) sweep -= Math.PI * 2.0;
                if (sweep < 1e-6 || sweep >= Math.PI * 2.0 - 1e-6) {
                    sink.line(layout.x(i), layout.y(i), layout.x(i + 1), layout.y(i + 1), color, width, null);
                } else {
                    sink.arc(jg.cx(), jg.cy(), jg.radius(), a1, sweep, color, width);
                }
            } else {
                sink.line(layout.x(i), layout.y(i), layout.x(i + 1), layout.y(i + 1), color, width, null);
            }
        }
    }

    private static void drawPairs(StructureIndex index, LayoutResult layout, Theme theme, VectorSink sink,
                                  StructureIndex.SelectionData selected, boolean anySelection, Color accent) {
        for (BasePair p : index.normalPairs()) {
            ElementStyle style = theme.resolvePair(index, p.left());
            double x1 = layout.x(p.left());
            double y1 = layout.y(p.left());
            double x2 = layout.x(p.right());
            double y2 = layout.y(p.right());
            boolean highlighted = anySelection && selected.pairs.contains(p.left());
            if (highlighted) {
                sink.line(x1, y1, x2, y2, accent, style.pairWidth() + 4.2, null);
            }
            if (style.detail() > 1) {
                double factor = style.detail() == 2 ? 0.7 : 1.0;
                sink.line(x1, y1, x2, y2, style.pair(), style.pairWidth() * factor, null);
            }
        }
    }

    private static void drawPseudoknots(StructureIndex index, LayoutResult layout, Theme theme, VectorSink sink,
                                        StructureIndex.SelectionData selected, boolean anySelection, Color accent) {
        float[] dash = {5.5f, 4.0f};
        int samples = 20;
        for (BasePair p : index.pseudoknotPairs()) {
            double[] c = layout.pseudoknotCurve(p.left());
            if (c == null) continue;
            ElementStyle style = theme.resolvePair(index, p.left());
            double[] xs = new double[samples + 1];
            double[] ys = new double[samples + 1];
            for (int i = 0; i <= samples; i++) {
                double t = i / (double) samples;
                double u = 1 - t;
                xs[i] = u * u * c[0] + 2 * u * t * c[2] + t * t * c[4];
                ys[i] = u * u * c[1] + 2 * u * t * c[3] + t * t * c[5];
            }
            boolean highlighted = anySelection && selected.pairs.contains(p.left());
            if (highlighted) sink.polyline(xs, ys, accent, style.pairWidth() + 4.0, false, null);
            sink.polyline(xs, ys, style.pair(), Math.max(1.1, style.pairWidth() * 1.1), false, dash);
        }
    }

    private static void drawResidues(RnaStructure structure, LayoutResult layout, Theme theme, VectorSink sink) {
        StructureIndex index = structure.index();
        String sequence = structure.sequence();
        int n = index.length();
        for (int r = 0; r < n; r++) {
            ElementStyle style = theme.resolveResidue(index, r);
            double centerX = layout.x(r);
            double centerY = layout.y(r);
            double radius = style.residueRadius();
            if (style.detail() <= 1) {
                sink.oval(centerX, centerY, radius * 0.62, radius * 0.62, style.fill(), null, 0);
            } else {
                sink.oval(centerX, centerY, radius, radius, style.fill(), style.stroke(), Math.max(0.85, style.lineWidth() * 0.7));
            }
            if (style.detail() >= 3 && style.showLabel()) {
                double fs = style.fontSize();
                sink.text(centerX, centerY + fs * 0.35, String.valueOf(sequence.charAt(r)),
                        style.label(), fs, style.detail() >= 5, null, 0);
            }
            if (style.detail() >= 4 && style.showNumber() && shouldNumber(r, n, theme)) {
                double fs = Math.max(7.5, style.fontSize() - 1.6);
                double[] offset = numberOffset(index, layout, r, radius + 10.0);
                double nx = centerX + offset[0];
                double ny = centerY + offset[1];
                sink.text(nx, ny + fs * 0.35, String.valueOf(r + 1), style.stroke(), fs, false,
                        theme.background(), 1.6);
            }
        }
    }

    private static boolean shouldNumber(int residue, int n, Theme theme) {
        return residue == 0 || residue == n - 1 || (residue + 1) % theme.numberEvery() == 0;
    }

    private static double[] numberOffset(StructureIndex index, LayoutResult layout, int residue, double distance) {
        int h = index.helixOfResidue(residue);
        if (h >= 0) {
            Helix helix = index.helix(h);
            LayoutResult.HelixGeometry hg = layout.helix(h);
            for (int k = 0; k < helix.pairs.size(); k++) {
                BasePair p = helix.pairs.get(k);
                if (p.touches(residue)) {
                    double dx = layout.x(residue) - hg.midX()[k];
                    double dy = layout.y(residue) - hg.midY()[k];
                    double len = Math.hypot(dx, dy);
                    if (len > 1e-6) return new double[]{dx / len * distance, dy / len * distance};
                }
            }
        } else {
            int j = index.junctionOfResidue(residue);
            if (j >= 0) {
                LayoutResult.JunctionGeometry jg = layout.junction(j);
                if (jg != null) {
                    double dx = layout.x(residue) - jg.cx();
                    double dy = layout.y(residue) - jg.cy();
                    double len = Math.hypot(dx, dy);
                    if (len > 1e-6) return new double[]{dx / len * distance, dy / len * distance};
                }
            }
        }
        return new double[]{0, -distance};
    }
}
