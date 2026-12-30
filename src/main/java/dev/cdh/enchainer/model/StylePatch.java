package dev.cdh.enchainer.model;

import java.awt.Color;
import java.util.Objects;

/**
 * A sparse collection of style properties. {@code null} means "not set".
 */
public final class StylePatch {

    public Color fill;
    public Color stroke;
    public Color backbone;
    public Color pair;
    public Color label;
    public Double lineWidth;
    public Double pairWidth;
    public Double residueRadius;
    public Double fontSize;
    public Boolean showLabel;
    public Boolean showNumber;
    public Integer detail;

    public StylePatch() {
    }

    public StylePatch(StylePatch other) {
        Objects.requireNonNull(other, "other");
        this.fill = other.fill;
        this.stroke = other.stroke;
        this.backbone = other.backbone;
        this.pair = other.pair;
        this.label = other.label;
        this.lineWidth = other.lineWidth;
        this.pairWidth = other.pairWidth;
        this.residueRadius = other.residueRadius;
        this.fontSize = other.fontSize;
        this.showLabel = other.showLabel;
        this.showNumber = other.showNumber;
        this.detail = other.detail;
    }

    public StylePatch copy() {
        return new StylePatch(this);
    }

    public StylePatch withFill(Color value) {
        fill = value;
        return this;
    }

    public StylePatch withStroke(Color value) {
        stroke = value;
        return this;
    }

    public StylePatch withBackbone(Color value) {
        backbone = value;
        return this;
    }

    public StylePatch withPair(Color value) {
        pair = value;
        return this;
    }

    public StylePatch withLabel(Color value) {
        label = value;
        return this;
    }

    public StylePatch withLineWidth(double value) {
        lineWidth = value;
        return this;
    }

    public StylePatch withPairWidth(double value) {
        pairWidth = value;
        return this;
    }

    public StylePatch withResidueRadius(double value) {
        residueRadius = value;
        return this;
    }

    public StylePatch withFontSize(double value) {
        fontSize = value;
        return this;
    }

    public StylePatch withShowLabel(boolean value) {
        showLabel = value;
        return this;
    }

    public StylePatch withShowNumber(boolean value) {
        showNumber = value;
        return this;
    }

    public StylePatch withDetail(int value) {
        detail = value;
        return this;
    }

    /**
     * Applies every non-null property of {@code other} onto this patch.
     */
    public void merge(StylePatch other) {
        if (other == null) return;
        if (other.fill != null) fill = other.fill;
        if (other.stroke != null) stroke = other.stroke;
        if (other.backbone != null) backbone = other.backbone;
        if (other.pair != null) pair = other.pair;
        if (other.label != null) label = other.label;
        if (other.lineWidth != null) lineWidth = other.lineWidth;
        if (other.pairWidth != null) pairWidth = other.pairWidth;
        if (other.residueRadius != null) residueRadius = other.residueRadius;
        if (other.fontSize != null) fontSize = other.fontSize;
        if (other.showLabel != null) showLabel = other.showLabel;
        if (other.showNumber != null) showNumber = other.showNumber;
        if (other.detail != null) detail = other.detail;
    }

    public ElementStyle resolve(ElementStyle base) {
        ElementStyle b = base == null ? ElementStyle.DEFAULT : base;
        return new ElementStyle(
                fill != null ? fill : b.fill(),
                stroke != null ? stroke : b.stroke(),
                backbone != null ? backbone : b.backbone(),
                pair != null ? pair : b.pair(),
                label != null ? label : b.label(),
                lineWidth != null ? lineWidth : b.lineWidth(),
                pairWidth != null ? pairWidth : b.pairWidth(),
                residueRadius != null ? residueRadius : b.residueRadius(),
                fontSize != null ? fontSize : b.fontSize(),
                showLabel != null ? showLabel : b.showLabel(),
                showNumber != null ? showNumber : b.showNumber(),
                detail != null ? detail : b.detail());
    }

    public void clearFill() {
        fill = null;
    }

    public void clearStroke() {
        stroke = null;
    }

    public void clearBackbone() {
        backbone = null;
    }

    public void clearPair() {
        pair = null;
    }

    public void clearLabel() {
        label = null;
    }

    public void clearLineWidth() {
        lineWidth = null;
    }

    public void clearPairWidth() {
        pairWidth = null;
    }

    public void clearResidueRadius() {
        residueRadius = null;
    }

    public void clearFontSize() {
        fontSize = null;
    }

    public void clearShowLabel() {
        showLabel = null;
    }

    public void clearShowNumber() {
        showNumber = null;
    }

    public void clearDetail() {
        detail = null;
    }

    public boolean isEmpty() {
        return fill == null && stroke == null && backbone == null && pair == null && label == null
                && lineWidth == null && pairWidth == null && residueRadius == null && fontSize == null
                && showLabel == null && showNumber == null && detail == null;
    }
}
