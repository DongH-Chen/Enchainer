package dev.cdh.enchainer.model;

import java.util.Map;
import java.util.TreeMap;

/**
 * User adjustments on top of the automatic layout: extra rotation angles (in
 * degrees) for helix branches and whole junctions, plus per-junction ring size
 * factors (1.0 = automatic radius).
 */
public final class LayoutModel {
    public static final double MIN_JUNCTION_SCALE = 0.5;
    public static final double MAX_JUNCTION_SCALE = 2.5;

    private final TreeMap<Integer, Double> helixAngles = new TreeMap<>();
    private final TreeMap<Integer, Double> junctionAngles = new TreeMap<>();
    private final TreeMap<Integer, Double> junctionScales = new TreeMap<>();

    public LayoutModel copy() {
        LayoutModel c = new LayoutModel();
        c.helixAngles.putAll(this.helixAngles);
        c.junctionAngles.putAll(this.junctionAngles);
        c.junctionScales.putAll(this.junctionScales);
        return c;
    }

    public Map<Integer, Double> helixAngles() {
        return helixAngles;
    }

    public Map<Integer, Double> junctionAngles() {
        return junctionAngles;
    }

    public Map<Integer, Double> junctionScales() {
        return junctionScales;
    }

    public double helixAngle(int helixId) {
        return helixAngles.getOrDefault(helixId, 0.0);
    }

    public double junctionAngle(int junctionId) {
        return junctionAngles.getOrDefault(junctionId, 0.0);
    }

    public double junctionScale(int junctionId) {
        return junctionScales.getOrDefault(junctionId, 1.0);
    }

    public void setHelixAngle(int helixId, double degrees) {
        double d = normalize(degrees);
        if (Math.abs(d) < 1e-9) helixAngles.remove(helixId);
        else helixAngles.put(helixId, d);
    }

    public void addHelixAngle(int helixId, double delta) {
        setHelixAngle(helixId, helixAngle(helixId) + delta);
    }

    public void setJunctionAngle(int junctionId, double degrees) {
        double d = normalize(degrees);
        if (Math.abs(d) < 1e-9) junctionAngles.remove(junctionId);
        else junctionAngles.put(junctionId, d);
    }

    public void addJunctionAngle(int junctionId, double delta) {
        setJunctionAngle(junctionId, junctionAngle(junctionId) + delta);
    }

    public void setJunctionScale(int junctionId, double scale) {
        double s = Math.clamp(scale, MIN_JUNCTION_SCALE, MAX_JUNCTION_SCALE);
        if (Math.abs(s - 1.0) < 1e-9) junctionScales.remove(junctionId);
        else junctionScales.put(junctionId, s);
    }

    public boolean isEmpty() {
        return helixAngles.isEmpty() && junctionAngles.isEmpty() && junctionScales.isEmpty();
    }

    public void clear() {
        helixAngles.clear();
        junctionAngles.clear();
        junctionScales.clear();
    }

    public static double normalize(double degrees) {
        double d = degrees % 360.0;
        if (d > 180.0) d -= 360.0;
        if (d <= -180.0) d += 360.0;
        if (Math.abs(d) < 1e-9) return 0.0;
        return d;
    }
}
