package dev.cdh.enchainer.render;

import java.awt.Color;

/** Minimal vector target implemented by the Swing canvas and the SVG writer. */
public interface VectorSink {
    void line(double x1, double y1, double x2, double y2, Color color, double width, float[] dash);

    void polyline(double[] xs, double[] ys, Color color, double width, boolean close, float[] dash);

    /** Draws a circular arc. Angles are radians, positive sweep is clockwise in y-down coordinates. */
    void arc(double cx, double cy, double radius, double startRad, double sweepRad, Color color, double width);

    void oval(double cx, double cy, double rx, double ry, Color fill, Color stroke, double strokeWidth);

    void text(double x, double baselineY, String text, Color color, double fontSize, boolean bold,
              Color halo, double haloWidth);
}
