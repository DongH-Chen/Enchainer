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

        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"" + SvgSink.num(width) +
                "\" height=\"" + SvgSink.num(height) +
                "\" viewBox=\"0 0 " + SvgSink.num(width) + ' ' + SvgSink.num(height) + "\">\n" +
                "  <title>" + SvgSink.escape(structure.name()) + "</title>\n" +
                "  <desc>RNA secondary structure exported from Enchainer. " + SvgSink.escape(stats.summary()) + "</desc>\n" +
                "  <rect width=\"100%\" height=\"100%\" fill=\"" + bg + "\"/>\n" +
                "  <text x=\"" + SvgSink.num(pad) + "\" y=\"36\" font-family=\"" + font +
                "\" font-size=\"22\" font-weight=\"700\" fill=\"" + ink + "\">" +
                SvgSink.escape(structure.name()) + "</text>\n" +
                "  <text x=\"" + SvgSink.num(pad) + "\" y=\"55\" font-family=\"" + font +
                "\" font-size=\"11.5\" fill=\"" + muted + "\">" +
                SvgSink.escape(stats.summary()) + "</text>\n" +
                "  <line x1=\"" + SvgSink.num(pad) + "\" y1=\"" + SvgSink.num(header - 10) +
                "\" x2=\"" + SvgSink.num(width - pad) + "\" y2=\"" + SvgSink.num(header - 10) +
                "\" stroke=\"" + rule + "\" stroke-width=\"1\"/>\n" +
                "  <g id=\"rna-diagram\">\n" + sink.body() + "  </g>\n" +
                "  <text x=\"" + SvgSink.num(width - pad) + "\" y=\"" + SvgSink.num(height - 15) +
                "\" text-anchor=\"end\" font-family=\"" + font + "\" font-size=\"10\" fill=\"" +
                muted + "\">Enchainer · vector export</text>\n" +
                "</svg>\n";
    }

    public static void write(Path file, RnaStructure structure, LayoutResult layout) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.writeString(file, toSvg(structure, layout), StandardCharsets.UTF_8);
    }
}
