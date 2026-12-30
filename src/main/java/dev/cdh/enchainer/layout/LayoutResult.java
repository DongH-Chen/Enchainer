package dev.cdh.enchainer.layout;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Immutable geometric result consumed by both the canvas and SVG exporter. */
public final class LayoutResult {

    public record JunctionGeometry(int id, double cx, double cy, double radius, double rotation,
                                   double arcStart, double arcSpan) {
    }

    public record HelixGeometry(int id, double angle, double[] midX, double[] midY) {
    }

    private final int length;
    private final double[] x;
    private final double[] y;
    private final Map<Integer, JunctionGeometry> junctions;
    private final Map<Integer, HelixGeometry> helices;
    private final Map<Integer, double[]> pseudoknotCurves;
    private final double minX;
    private final double minY;
    private final double maxX;
    private final double maxY;

    public LayoutResult(int length, double[] x, double[] y,
                        Map<Integer, JunctionGeometry> junctions,
                        Map<Integer, HelixGeometry> helices,
                        Map<Integer, double[]> pseudoknotCurves,
                        double minX, double minY, double maxX, double maxY) {
        this.length = length;
        this.x = x;
        this.y = y;
        this.junctions = Collections.unmodifiableMap(new LinkedHashMap<>(junctions));
        this.helices = Collections.unmodifiableMap(new LinkedHashMap<>(helices));
        this.pseudoknotCurves = Collections.unmodifiableMap(new LinkedHashMap<>(pseudoknotCurves));
        this.minX = minX;
        this.minY = minY;
        this.maxX = maxX;
        this.maxY = maxY;
    }

    public int length() {
        return length;
    }

    public double x(int residue) {
        return x[residue];
    }

    public double y(int residue) {
        return y[residue];
    }

    public double[] xs() {
        return x;
    }

    public double[] ys() {
        return y;
    }

    public Map<Integer, JunctionGeometry> junctions() {
        return junctions;
    }

    public JunctionGeometry junction(int id) {
        return junctions.get(id);
    }

    public Map<Integer, HelixGeometry> helices() {
        return helices;
    }

    public HelixGeometry helix(int id) {
        return helices.get(id);
    }

    /** Quadratic Bezier control data: x1,y1, cx,cy, x2,y2. */
    public Map<Integer, double[]> pseudoknotCurves() {
        return pseudoknotCurves;
    }

    public double[] pseudoknotCurve(int pairLeft) {
        return pseudoknotCurves.get(pairLeft);
    }

    public double minX() {
        return minX;
    }

    public double minY() {
        return minY;
    }

    public double maxX() {
        return maxX;
    }

    public double maxY() {
        return maxY;
    }

    public double width() {
        return maxX - minX;
    }

    public double height() {
        return maxY - minY;
    }

    public double centerX() {
        return (minX + maxX) / 2.0;
    }

    public double centerY() {
        return (minY + maxY) / 2.0;
    }
}
