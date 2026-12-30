package dev.cdh.enchainer.render;

import dev.cdh.enchainer.layout.LayoutResult;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureStats;
import dev.cdh.enchainer.model.Theme;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/** Exports the diagram as a standalone, editable SVG file. */
public final class SvgExporter {
    private SvgExporter() {
    }

    public static String toSvg(RnaStructure structure, LayoutResult layout) {
        Theme theme = structure.theme();
        StructureStats stats = StructureStats.of(structure);
        double pad = 28.0;
        double header = 74.0;
        double footer = 34.0;
        double width = layout.width() + pad * 2.0;
        double height = layout.height() + pad * 2.0 + header + footer;
        double offsetX = pad - layout.minX();
        double offsetY = header + pad - layout.minY();
        SvgSink sink = new SvgSink(offsetX, offsetY);
        DiagramRenderer.render(structure, layout, Set.of(), sink, false);

        String bg = SvgSink.hex(theme.background());
        boolean light = Theme.luminance(theme.background()) > 0.5;
        String ink = light ? "#0F172A" : "#F8FAFC";
        String muted = light ? "#64748B" : "#94A3B8";
        String rule = SvgSink.hex(Theme.mix(theme.background(), light ? java.awt.Color.BLACK : java.awt.Color.WHITE, 0.12));
        String font = "'Segoe UI', 'Helvetica Neue', Arial, sans-serif";

        StringBuilder sb = new StringBuilder(sink.body().length() + 2048);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(SvgSink.num(width))
                .append("\" height=\"").append(SvgSink.num(height))
                .append("\" viewBox=\"0 0 ").append(SvgSink.num(width)).append(' ').append(SvgSink.num(height)).append("\">\n");
        sb.append("  <title>").append(SvgSink.escape(structure.name())).append("</title>\n");
        sb.append("  <desc>RNA secondary structure exported from Enchainer. ").append(SvgSink.escape(stats.summary())).append("</desc>\n");
        sb.append("  <rect width=\"100%\" height=\"100%\" fill=\"").append(bg).append("\"/>\n");
        sb.append("  <text x=\"").append(SvgSink.num(pad)).append("\" y=\"36\" font-family=\"").append(font)
                .append("\" font-size=\"22\" font-weight=\"700\" fill=\"").append(ink).append("\">")
                .append(SvgSink.escape(structure.name())).append("</text>\n");
        sb.append("  <text x=\"").append(SvgSink.num(pad)).append("\" y=\"55\" font-family=\"").append(font)
                .append("\" font-size=\"11.5\" fill=\"").append(muted).append("\">")
                .append(SvgSink.escape(stats.summary())).append("</text>\n");
        sb.append("  <line x1=\"").append(SvgSink.num(pad)).append("\" y1=\"").append(SvgSink.num(header - 10))
                .append("\" x2=\"").append(SvgSink.num(width - pad)).append("\" y2=\"").append(SvgSink.num(header - 10))
                .append("\" stroke=\"").append(rule).append("\" stroke-width=\"1\"/>\n");
        sb.append("  <g id=\"rna-diagram\">\n").append(sink.body()).append("  </g>\n");
        sb.append("  <text x=\"").append(SvgSink.num(width - pad)).append("\" y=\"").append(SvgSink.num(height - 15))
                .append("\" text-anchor=\"end\" font-family=\"").append(font).append("\" font-size=\"10\" fill=\"")
                .append(muted).append("\">Enchainer · vector export</text>\n");
        sb.append("</svg>\n");
        return sb.toString();
    }

    public static void write(Path file, RnaStructure structure, LayoutResult layout) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.writeString(file, toSvg(structure, layout), StandardCharsets.UTF_8);
    }
}
