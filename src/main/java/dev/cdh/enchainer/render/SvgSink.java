package dev.cdh.enchainer.render;

import java.awt.Color;
import java.util.Locale;

import static java.lang.Math.*;
import static java.lang.Math.cos;

/** VectorSink that writes compact SVG elements. */
public final class SvgSink implements VectorSink {
    private final StringBuilder body = new StringBuilder(4096);
    private final double offsetX;
    private final double offsetY;

    public SvgSink(double offsetX, double offsetY) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    public String body() {
        return body.toString();
    }

    public static String hex(Color c) {
        return String.format(Locale.ROOT, "#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    public static String num(double v) {
        if (abs(v) < 0.0005) return "0";
        String s = String.format(Locale.ROOT, "%.2f", v);
        if (s.indexOf('.') >= 0) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }

    public static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private String X(double x) {
        return num(x + offsetX);
    }

    private String Y(double y) {
        return num(y + offsetY);
    }

    private static String dash(float[] dash) {
        if (dash == null || dash.length == 0) return "";
        StringBuilder b = new StringBuilder(" stroke-dasharray=\"");
        for (int i = 0; i < dash.length; i++) {
            if (i > 0) b.append(' ');
            b.append(num(dash[i]));
        }
        return b.append('"').toString();
    }

    @Override
    public void line(double x1, double y1, double x2, double y2, Color color, double width, float[] dash) {
        body.append("<line x1=\"").append(X(x1)).append("\" y1=\"").append(Y(y1))
                .append("\" x2=\"").append(X(x2)).append("\" y2=\"").append(Y(y2))
                .append("\" stroke=\"").append(hex(color)).append("\" stroke-width=\"").append(num(width))
                .append("\" stroke-linecap=\"round\"").append(dash(dash)).append("/>\n");
    }

    @Override
    public void polyline(double[] xs, double[] ys, Color color, double width, boolean close, float[] dash) {
        if (xs.length == 0) return;
        body.append(close ? "<polygon points=\"" : "<polyline points=\"");
        for (int i = 0; i < xs.length; i++) {
            if (i > 0) body.append(' ');
            body.append(X(xs[i])).append(',').append(Y(ys[i]));
        }
        body.append("\" fill=\"none\" stroke=\"").append(hex(color)).append("\" stroke-width=\"").append(num(width))
                .append("\" stroke-linecap=\"round\" stroke-linejoin=\"round\"").append(dash(dash)).append("/>\n");
    }

    @Override
    public void arc(double cx, double cy, double radius, double startRad, double sweepRad, Color color, double width) {
        if (sweepRad < 0) {
            startRad += sweepRad;
            sweepRad = -sweepRad;
        }
        if (sweepRad >= PI * 2 - 1e-5) {
            // SVG cannot express a full circle with a single arc; approximate by two half arcs.
            double mid = startRad + PI;
            arc(cx, cy, radius, startRad, PI, color, width);
            arc(cx, cy, radius, mid, PI, color, width);
            return;
        }
        double sx = cx + radius * cos(startRad);
        double sy = cy + radius * sin(startRad);
        double ex = cx + radius * cos(startRad + sweepRad);
        double ey = cy + radius * sin(startRad + sweepRad);
        int large = sweepRad > PI ? 1 : 0;
        body.append("<path d=\"M ").append(X(sx)).append(' ').append(Y(sy))
                .append(" A ").append(num(radius)).append(' ').append(num(radius))
                .append(" 0 ").append(large).append(" 1 ").append(X(ex)).append(' ').append(Y(ey))
                .append("\" fill=\"none\" stroke=\"").append(hex(color)).append("\" stroke-width=\"").append(num(width))
                .append("\" stroke-linecap=\"round\"/>\n");
    }

    @Override
    public void oval(double cx, double cy, double rx, double ry, Color fill, Color stroke, double strokeWidth) {
        body.append("<ellipse cx=\"").append(X(cx)).append("\" cy=\"").append(Y(cy))
                .append("\" rx=\"").append(num(rx)).append("\" ry=\"").append(num(ry))
                .append("\" fill=\"").append(fill == null ? "none" : hex(fill)).append('"');
        if (stroke != null) {
            body.append(" stroke=\"").append(hex(stroke)).append("\" stroke-width=\"").append(num(strokeWidth)).append('"');
        }
        body.append("/>\n");
    }

    @Override
    public void text(double x, double baselineY, String text, Color color, double fontSize, boolean bold,
                     Color halo, double haloWidth) {
        if (text == null || text.isEmpty()) return;
        body.append("<text x=\"").append(X(x)).append("\" y=\"").append(Y(baselineY))
                .append("\" text-anchor=\"middle\" font-family=\"'Segoe UI', 'Helvetica Neue', Arial, sans-serif\"")
                .append(" font-size=\"").append(num(fontSize)).append("\"")
                .append(bold ? " font-weight=\"700\"" : "")
                .append(" fill=\"").append(hex(color)).append('"');
        if (halo != null && haloWidth > 0) {
            body.append(" stroke=\"").append(hex(halo)).append("\" stroke-width=\"").append(num(haloWidth * 2))
                    .append("\" stroke-linejoin=\"round\" paint-order=\"stroke\"");
        }
        body.append('>').append(escape(text)).append("</text>\n");
    }
}
