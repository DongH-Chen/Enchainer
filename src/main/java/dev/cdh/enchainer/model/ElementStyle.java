package dev.cdh.enchainer.model;

import java.awt.Color;

/** Fully resolved style for one drawable element. */
public record ElementStyle(
        Color fill,
        Color stroke,
        Color backbone,
        Color pair,
        Color label,
        double lineWidth,
        double pairWidth,
        double residueRadius,
        double fontSize,
        boolean showLabel,
        boolean showNumber,
        int detail) {

    public static final ElementStyle DEFAULT = new ElementStyle(
            new Color(0x64748B), new Color(0x334155), new Color(0x94A3B8), new Color(0x94A3B8),
            Color.WHITE, 1.7, 1.5, 4.8, 10.2, true, true, 5);

    public ElementStyle withDetail(int value) {
        return new ElementStyle(fill, stroke, backbone, pair, label, lineWidth, pairWidth,
                residueRadius, fontSize, showLabel, showNumber, value);
    }
}
