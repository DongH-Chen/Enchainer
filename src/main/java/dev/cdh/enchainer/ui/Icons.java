package dev.cdh.enchainer.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Hand-drawn vector icons so the UI needs no icon library or image assets. */
public final class Icons {
    private Icons() {
    }

    public static Icon of(String name, int size, Color color) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                    g2.translate(x, y);
                    g2.scale(size / 24.0, size / 24.0);
                    g2.setColor(color);
                    g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    draw(g2, name);
                } finally {
                    g2.dispose();
                }
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    public static Icon logo(int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.translate(x, y);
                    g2.scale(size / 36.0, size / 36.0);
                    g2.setPaint(new GradientPaint(0, 0, new Color(0x0F766E), 36, 36, new Color(0x14B8A6)));
                    g2.fill(new RoundRectangle2D.Double(1, 1, 34, 34, 11, 11));
                    g2.setColor(new Color(255, 255, 255, 235));
                    g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    Path2D.Double spine = new Path2D.Double();
                    spine.moveTo(8, 25);
                    spine.curveTo(13, 24, 12, 12, 18, 13);
                    spine.curveTo(25, 14, 23, 23, 28, 11);
                    g2.draw(spine);
                    g2.fill(new Ellipse2D.Double(6.3, 23.3, 3.6, 3.6));
                    g2.fill(new Ellipse2D.Double(16.2, 11.2, 3.6, 3.6));
                    g2.fill(new Ellipse2D.Double(26.2, 9.2, 3.6, 3.6));
                    g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
                    g2.drawString("E", 12.5f, 29.8f);
                } finally {
                    g2.dispose();
                }
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    private static void draw(Graphics2D g, String name) {
        switch (name) {
            case "plus" -> {
                g.drawLine(12, 5, 12, 19);
                g.drawLine(5, 12, 19, 12);
            }
            case "minus" -> g.drawLine(5, 12, 19, 12);
            case "close" -> {
                g.drawLine(6, 6, 18, 18);
                g.drawLine(18, 6, 6, 18);
            }
            case "folder" -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(3, 7);
                p.lineTo(9, 7);
                p.lineTo(11, 9.5);
                p.lineTo(21, 9.5);
                p.lineTo(21, 19);
                p.lineTo(3, 19);
                p.closePath();
                g.draw(p);
            }
            case "open" -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(3, 9);
                p.lineTo(3, 19);
                p.lineTo(20, 19);
                p.lineTo(22, 11);
                p.lineTo(8, 11);
                p.lineTo(6.5, 15);
                g.draw(p);
                g.drawLine(3, 9, 5, 9);
                g.drawLine(5, 9, 7, 5);
                g.drawLine(7, 5, 17, 5);
                g.drawLine(17, 5, 19, 11);
            }
            case "save" -> {
                g.draw(new RoundRectangle2D.Double(4, 4, 16, 16, 3, 3));
                g.draw(new RoundRectangle2D.Double(8, 4, 8, 6, 1.5, 1.5));
                g.draw(new RoundRectangle2D.Double(8, 13, 8, 7, 1.5, 1.5));
            }
            case "new" -> {
                g.draw(new RoundRectangle2D.Double(6, 3, 12, 18, 2.5, 2.5));
                g.drawLine(9, 8, 15, 8);
                g.drawLine(9, 12, 15, 12);
                g.drawLine(9, 16, 13, 16);
            }
            case "import" -> {
                g.drawLine(12, 4, 12, 15);
                g.drawLine(8, 11, 12, 15);
                g.drawLine(16, 11, 12, 15);
                Path2D.Double p = new Path2D.Double();
                p.moveTo(4, 15);
                p.lineTo(4, 20);
                p.lineTo(20, 20);
                p.lineTo(20, 15);
                g.draw(p);
            }
            case "export" -> {
                g.drawLine(12, 15, 12, 4);
                g.drawLine(8, 8, 12, 4);
                g.drawLine(16, 8, 12, 4);
                Path2D.Double p = new Path2D.Double();
                p.moveTo(4, 15);
                p.lineTo(4, 20);
                p.lineTo(20, 20);
                p.lineTo(20, 15);
                g.draw(p);
            }
            case "layout" -> {
                g.drawLine(12, 10, 6, 16);
                g.drawLine(12, 10, 18, 16);
                g.drawLine(6, 16, 6, 19);
                g.draw(new Ellipse2D.Double(9.5, 5, 5, 5));
                g.draw(new Ellipse2D.Double(3, 15, 6, 6));
                g.draw(new Ellipse2D.Double(15, 15, 6, 6));
            }
            case "undo" -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(7, 8);
                p.lineTo(3.5, 11.5);
                p.lineTo(7, 15);
                g.draw(p);
                g.drawArc(4, 5, 16, 13, 40, 160);
            }
            case "redo" -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(17, 8);
                p.lineTo(20.5, 11.5);
                p.lineTo(17, 15);
                g.draw(p);
                g.drawArc(4, 5, 16, 13, -20, -160);
            }
            case "zoomIn", "zoomOut" -> {
                g.draw(new Ellipse2D.Double(4, 4, 12, 12));
                g.drawLine(15, 15, 21, 21);
                g.draw(new Line2D.Double(7.5, 10, 12.5, 10));
                if ("zoomIn".equals(name)) g.draw(new Line2D.Double(10, 7.5, 10, 12.5));
            }
            case "fit" -> {
                g.drawLine(4, 9, 4, 4);
                g.drawLine(4, 4, 9, 4);
                g.drawLine(15, 4, 20, 4);
                g.drawLine(20, 4, 20, 9);
                g.drawLine(20, 15, 20, 20);
                g.drawLine(20, 20, 15, 20);
                g.drawLine(9, 20, 4, 20);
                g.drawLine(4, 20, 4, 15);
            }
            case "select" -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(6, 3);
                p.lineTo(6, 18);
                p.lineTo(10, 14);
                p.lineTo(13.5, 21);
                p.lineTo(16.2, 19.7);
                p.lineTo(12.8, 13);
                p.lineTo(18, 13);
                p.closePath();
                g.draw(p);
            }
            case "rotate" -> {
                g.drawArc(4, 5, 16, 15, 30, 290);
                Path2D.Double p = new Path2D.Double();
                p.moveTo(17, 4);
                p.lineTo(20.5, 7);
                p.lineTo(16, 9);
                g.draw(p);
                g.fill(new Ellipse2D.Double(10.2, 10.2, 3.6, 3.6));
            }
            case "reset" -> {
                g.drawArc(4, 5, 16, 15, 25, 300);
                g.drawLine(17, 4, 20, 7);
                g.drawLine(17, 10, 20, 7);
                g.draw(new Ellipse2D.Double(10.5, 10.5, 3, 3));
            }
            case "trash" -> {
                g.drawLine(4, 7, 20, 7);
                g.drawLine(9, 4, 15, 4);
                Path2D.Double p = new Path2D.Double();
                p.moveTo(6, 7);
                p.lineTo(7, 21);
                p.lineTo(17, 21);
                p.lineTo(18, 7);
                g.draw(p);
                g.drawLine(10, 11, 10, 17);
                g.drawLine(14, 11, 14, 17);
            }
            case "search" -> {
                g.draw(new Ellipse2D.Double(4, 4, 12, 12));
                g.drawLine(15, 15, 21, 21);
            }
            case "copy" -> {
                g.draw(new RoundRectangle2D.Double(8, 8, 12, 13, 2, 2));
                Path2D.Double p = new Path2D.Double();
                p.moveTo(5, 16);
                p.lineTo(5, 4);
                p.lineTo(15, 4);
                g.draw(p);
            }
            case "check" -> {
                g.draw(new Line2D.Double(4.5, 12.5, 9.5, 17.5));
                g.draw(new Line2D.Double(9.5, 17.5, 20, 6.5));
            }
            case "edit" -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(4, 20);
                p.lineTo(5, 15);
                p.lineTo(16, 4);
                p.lineTo(20, 8);
                p.lineTo(9, 19);
                p.closePath();
                g.draw(p);
                g.drawLine(14, 6, 18, 10);
            }
            case "info" -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                g.fill(new Ellipse2D.Double(11, 7, 2.2, 2.2));
                g.drawLine(12, 11, 12, 17);
            }
            case "chevron" -> {
                g.drawLine(8, 6, 15, 12);
                g.drawLine(15, 12, 8, 18);
            }
            case "dot" -> g.fill(new Ellipse2D.Double(8, 8, 8, 8));
            case "rna" -> {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(5, 17);
                p.curveTo(8, 17, 8, 7, 12, 7);
                p.curveTo(16, 7, 16, 17, 19, 17);
                g.draw(p);
                g.fill(new Ellipse2D.Double(3.5, 15.5, 3, 3));
                g.fill(new Ellipse2D.Double(10.5, 5.5, 3, 3));
                g.fill(new Ellipse2D.Double(17.5, 15.5, 3, 3));
            }
            default -> g.draw(new Ellipse2D.Double(5, 5, 14, 14));
        }
    }
}
