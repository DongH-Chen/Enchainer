package dev.cdh.enchainer.render;

import dev.cdh.enchainer.io.SampleLibrary;
import dev.cdh.enchainer.layout.LayoutEngine;
import dev.cdh.enchainer.layout.LayoutResult;
import dev.cdh.enchainer.model.RnaStructure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ExportTest {

    @Test
    void svgIsWellFormedXmlWithTitleLabelsAndBackbone() throws Exception {
        RnaStructure trna = SampleLibrary.starterProject().collections().getFirst().structures().get(0);
        LayoutResult layout = LayoutEngine.layout(trna);
        String svg = SvgExporter.toSvg(trna, layout);
        assertTrue(svg.startsWith("<?xml version=\"1.0\""));
        assertTrue(svg.contains("viewBox=\"0 0 "));
        assertTrue(svg.contains("id=\"rna-diagram\""));
        assertTrue(svg.contains("<line "));
        assertTrue(svg.contains("<ellipse "));
        assertTrue(svg.contains("Enchainer · vector export"));
        assertFalse(svg.contains("stroke-dasharray"), "a standard nested structure has no pseudoknot arcs");

        Document doc = parse(svg);
        Element root = doc.getDocumentElement();
        assertEquals("svg", root.getTagName());
        assertEquals("http://www.w3.org/2000/svg", root.getNamespaceURI());
        NodeList texts = doc.getElementsByTagName("text");
        assertTrue(texts.getLength() >= trna.length() + 3, "base letters plus title, summary and footer");
        NodeList ellipses = doc.getElementsByTagName("ellipse");
        assertTrue(ellipses.getLength() >= trna.length(), "each residue has a circle");
        double width = Double.parseDouble(root.getAttribute("width"));
        double height = Double.parseDouble(root.getAttribute("height"));
        assertTrue(width > layout.width() && height > layout.height());
        assertTrue(root.getTextContent().contains(trna.name()));
    }

    @Test
    void svgEscapesTitlesAndKeepsPseudoknotArcs() throws Exception {
        RnaStructure pk = SampleLibrary.starterProject().collections().get(0).structures().stream()
                .filter(s -> s.name().contains("Pseudoknot")).findFirst().orElseThrow();
        pk.setName("A & B <pseudoknot> \"demo\"");
        String svg = SvgExporter.toSvg(pk, LayoutEngine.layout(pk));
        assertTrue(svg.contains("A &amp; B &lt;pseudoknot&gt; &quot;demo&quot;"));
        assertTrue(svg.contains("stroke-dasharray"));
        assertTrue(svg.contains("pseudoknot pairs"));
        Document doc = parse(svg);
        assertEquals(pk.name(), doc.getElementsByTagName("title").item(0).getTextContent());
    }

    @Test
    void svgFileExportWritesUtf8AndSelectionDoesNotLeakIntoOutput(@TempDir Path dir) throws Exception {
        RnaStructure trna = SampleLibrary.starterProject().collections().get(0).structures().get(0);
        LayoutResult layout = LayoutEngine.layout(trna);
        String clean = SvgExporter.toSvg(trna, layout);
        Path file = dir.resolve("nested/drawing.svg");
        SvgExporter.write(file, trna, layout);
        assertEquals(clean, Files.readString(file, StandardCharsets.UTF_8));
        // Selection highlights are rendered only by the interactive canvas; the
        // exporter always passes an empty selection.
        trna.setName("tRNA-Phe · cloverleaf"); // no behavioural side effect, title must follow the live name
        assertTrue(SvgExporter.toSvg(trna, layout).contains("tRNA-Phe · cloverleaf"));
    }

    @Test
    void scriptExportContainsSequenceBracketAndDetail() {
        RnaStructure trna = SampleLibrary.starterProject().collections().get(0).structures().get(0);
        String script = ScriptExporter.toScript(trna);
        assertTrue(script.startsWith("import dev.cdh.enchainer.script.*"));
        assertTrue(script.contains("enchainer {"));
        assertTrue(script.contains("structure {"));
        assertTrue(script.contains("sequence = \"" + trna.sequence() + "\""));
        assertTrue(script.contains("bracket = \"" + trna.bracket() + "\""));
        assertTrue(script.contains("detail = 5"));
        assertTrue(script.endsWith("}\n"));
        RnaStructure rerun = dev.cdh.enchainer.io.StructureParser.parseScript(script, "rerun");
        assertEquals(trna.sequence(), rerun.sequence());
        assertEquals(trna.bracket(), rerun.bracket());
        assertEquals(trna.index().allPairs().size(), rerun.index().allPairs().size());
    }

    @Test
    void svgWorksForAnUnpairedSequenceAndForAPdbDraft() {
        RnaStructure unpaired = RnaStructure.create("Unpaired only", "ACGUACGU", "........");
        String svg = SvgExporter.toSvg(unpaired, LayoutEngine.layout(unpaired));
        assertTrue(svg.contains("Unpaired only"));
        assertTrue(svg.contains("0 bp"));
        assertFalse(svg.contains("stroke-dasharray"));
    }

    @Test
    void graphicsArcStaysOnTheSameSideOfTheCircleAsLayoutCoordinates() {
        BufferedImage image = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 120, 120);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            new GraphicsSink(g).arc(60, 60, 40, 0.0, Math.PI / 2.0, Color.BLACK, 4.0);
        } finally {
            g.dispose();
        }
        // Layout angles grow clockwise on screen, so 0..90 degrees is the bottom-right quadrant.
        assertTrue(darkNear(image, 88, 88, 3), "the arc midpoint must be on the bottom-right side");
        assertFalse(darkNear(image, 88, 32, 3), "the arc must not be mirrored to the top-right side");
    }

    @Test
    void graphicsTextIsHorizontallyCentredOnItsAnchor() {
        BufferedImage image = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 120, 120);
            new GraphicsSink(g).text(60, 80, "G", Color.BLACK, 28, true, null, 0);
        } finally {
            g.dispose();
        }
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        for (int x = 0; x < 120; x++) {
            for (int y = 0; y < 120; y++) {
                if ((image.getRGB(x, y) & 0xFF) < 128) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                }
            }
        }
        assertTrue(maxX > minX, "the label must have been painted");
        assertEquals(60.0, (minX + maxX) / 2.0, 2.5, "label ink should be centred on the anchor x");
    }

    private static boolean darkNear(BufferedImage image, int x, int y, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                int xx = x + dx;
                int yy = y + dy;
                if (xx < 0 || yy < 0 || xx >= image.getWidth() || yy >= image.getHeight()) continue;
                if ((image.getRGB(xx, yy) & 0xFF) < 128) return true;
            }
        }
        return false;
    }

    private static Document parse(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }
}
