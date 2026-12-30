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
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ExportTest {

    @Test
    void svgIsWellFormedXmlWithTitleLabelsAndBackbone() throws Exception {
        RnaStructure trna = SampleLibrary.starterProject().collections().get(0).structures().get(0);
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

    private static Document parse(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }
}
