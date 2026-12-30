package dev.cdh.enchainer.render;

import module java.desktop;

/**
 * VectorSink backed by Java2D. Coordinates are consumed in the caller's transform.
 */
public final class GraphicsSink implements VectorSink {
    private final Graphics2D g;

    public GraphicsSink(Graphics2D g) {
        this.g = g;
    }

    private BasicStroke stroke(double width, float[] dash) {
        float w = (float) Math.max(0.1, width);
        if (dash == null || dash.length == 0) {
            return new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        }
        return new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, dash, 0f);
    }

    @Override
    public void line(double x1, double y1, double x2, double y2, Color color, double width, float[] dash) {
        g.setColor(color);
        g.setStroke(stroke(width, dash));
        g.draw(new java.awt.geom.Line2D.Double(x1, y1, x2, y2));
    }

    @Override
    public void polyline(double[] xs, double[] ys, Color color, double width, boolean close, float[] dash) {
        if (xs.length == 0) return;
        Path2D.Double path = new Path2D.Double();
        path.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) path.lineTo(xs[i], ys[i]);
        if (close) path.closePath();
        g.setColor(color);
        g.setStroke(stroke(width, dash));
        g.draw(path);
    }

    @Override
    public void arc(double cx, double cy, double radius, double startRad, double sweepRad, Color color, double width) {
        g.setColor(color);
        g.setStroke(stroke(width, null));
        // Layout angles grow clockwise on screen (y points down), while Arc2D
        // measures angles counter-clockwise with y pointing up. Negating the
        // start angle keeps every backbone arc on the same side of the loop
        // as the residues that were placed with cos/sin in layout space.
        g.draw(new Arc2D.Double(cx - radius, cy - radius, radius * 2, radius * 2,
                -Math.toDegrees(startRad), -Math.toDegrees(sweepRad), Arc2D.OPEN));
    }

    @Override
    public void oval(double cx, double cy, double rx, double ry, Color fill, Color stroke, double strokeWidth) {
        Shape shape = new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2);
        if (fill != null) {
            g.setColor(fill);
            g.fill(shape);
        }
        if (stroke != null) {
            g.setColor(stroke);
            g.setStroke(stroke(strokeWidth, null));
            g.draw(shape);
        }
    }

    @Override
    public void text(double x, double baselineY, String text, Color color, double fontSize, boolean bold,
                     Color halo, double haloWidth) {
        if (text == null || text.isEmpty()) return;
        Font font = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, 12).deriveFont((float) fontSize);
        g.setFont(font);
        FontRenderContext frc = g.getFontRenderContext();
        double width = font.getStringBounds(text, frc).getWidth();
        double left = x - width / 2.0;
        if (halo != null && haloWidth > 0) {
            GlyphVector gv = font.createGlyphVector(frc, text);
            Shape shape = gv.getOutline((float) left, (float) baselineY);
            g.setColor(halo);
            g.setStroke(stroke(haloWidth * 2.0, null));
            g.draw(shape);
            g.setColor(color);
            g.fill(shape);
        } else {
            g.setColor(color);
            g.drawString(text, (float) left, (float) baselineY);
        }
    }
}
