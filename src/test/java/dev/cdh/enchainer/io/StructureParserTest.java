package dev.cdh.enchainer.io;

import dev.cdh.enchainer.model.RnaStructure;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StructureParserTest {

    @Test
    void viennaReaderHandlesMultipleRecordsAndComments() {
        String text = """
                # a comment
                >first RNA
                GGGAAACCC
                (((...)))
                >second
                ACGUACGU
                ........
                """;
        List<RnaStructure> list = StructureParser.parseVienna(text, "fallback");
        assertEquals(2, list.size());
        assertEquals("first RNA", list.get(0).name());
        assertEquals("GGGAAACCC", list.get(0).sequence());
        assertEquals("(((...)))", list.get(0).bracket());
        assertEquals(3, list.get(0).index().allPairs().size());
        assertEquals("second", list.get(1).name());
        assertEquals(0, list.get(1).index().allPairs().size());
        assertEquals("Vienna / dot-bracket", list.get(0).sourceFormat());
    }

    @Test
    void viennaReaderNormalisesDnaLettersAndSupportsSequenceOnlyInput() {
        RnaStructure s = StructureParser.parseVienna(">dna\nACGTACGTA\n(((...)))\n", "x").get(0);
        assertEquals("ACGUACGUA", s.sequence());
        RnaStructure unpaired = StructureParser.parseVienna(">unpaired\nACGUACGU\n", "x").get(0);
        assertEquals("........", unpaired.bracket());
        assertEquals(0, unpaired.index().allPairs().size());
        RnaStructure bracketOnly = StructureParser.parseVienna("((...))\n", "x").get(0);
        assertEquals(7, bracketOnly.length());
        assertEquals("NNNNNNN", bracketOnly.sequence());
    }

    @Test
    void viennaReaderReportsLengthAndBracketErrors() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> StructureParser.parseVienna(">bad\nGGGGAAAA\n(((...)))\n", "x"));
        assertTrue(e.getMessage().contains("differ in length"));
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parseVienna(">bad\nGGGGAAAA\n(((...)\n", "x"));
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parseVienna("", "x"));
    }

    @Test
    void bpseqReaderMapsOneBasedNumbersAndPartners() {
        String text = """
                # a small hairpin
                1 G 6
                2 G 0
                3 A 0
                4 A 0
                5 C 0
                6 C 1
                """;
        RnaStructure s = StructureParser.parseBpseq(text, "bpseq-test");
        assertEquals("GGAACC", s.sequence());
        assertEquals("(....)", s.bracket());
        assertEquals(1, s.index().allPairs().size());
        assertTrue(s.index().allPairs().contains(new dev.cdh.enchainer.model.BasePair(0, 5)));
        assertEquals("BPSEQ", s.sourceFormat());
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parseBpseq("1 A 9\n", "x"));
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parseBpseq("no rows here", "x"));
    }

    @Test
    void ctReaderSkipsHeaderAndMapsPartnerColumns() {
        String text = """
                4 Energy of a tiny hairpin
                1 G 0 2 4 1
                2 C 1 3 3 2
                3 G 2 4 2 3
                4 C 3 0 1 4
                """;
        RnaStructure s = StructureParser.parseCt(text, "ct-test");
        assertEquals("GCGC", s.sequence());
        assertEquals("(())", s.bracket());
        assertEquals(2, s.index().allPairs().size());
        assertEquals("CT", s.sourceFormat());
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parseCt("4 header\n1 A 0 0 99 1\n", "x"));
    }

    @Test
    void stockholmReaderExtractsConsensusStructureAndStripsGaps() {
        String text = """
                # STOCKHOLM 1.0
                #=GF ID TEST
                #=GF DE A test alignment
                seq1 GCGAAACGC
                seq2 GCG---CGC
                #=GC RF GCGAAACGC
                #=GC SS_cons (((...)))
                //
                """;
        List<RnaStructure> list = StructureParser.parseStockholm(text, "fallback");
        assertEquals(1, list.size());
        RnaStructure s = list.get(0);
        assertEquals("TEST", s.name());
        assertEquals("A test alignment", s.description());
        assertEquals("GCGAAACGC", s.sequence());
        assertEquals("(((...)))", s.bracket());
        assertEquals(3, s.index().allPairs().size());
        assertEquals("Stockholm", s.sourceFormat());
    }

    @Test
    void stockholmReaderFallsBackToFirstSequenceWhenRfIsAbsent() {
        String text = """
                # STOCKHOLM 1.0
                #=GF ID GAPPY
                seq1 GCG---CGC
                #=GC SS_cons (((...)))
                //
                """;
        RnaStructure s = StructureParser.parseStockholm(text, "fallback").get(0);
        assertEquals("GCGCGC", s.sequence());
        assertEquals("((()))", s.bracket());
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parseStockholm(
                "# STOCKHOLM 1.0\nseq1 ACGU\n//\n", "x"));
    }

    @Test
    void fastaReaderCreatesUnpairedStructuresForEachRecord() {
        List<RnaStructure> list = StructureParser.parseFasta(">one\nACGT\n>two\nGG\nAA\n", "fallback");
        assertEquals(2, list.size());
        assertEquals("one", list.get(0).name());
        assertEquals("ACGU", list.get(0).sequence());
        assertEquals("....", list.get(0).bracket());
        assertEquals("GGAA", list.get(1).sequence());
        assertEquals(0, list.get(0).index().allPairs().size());
        assertTrue(list.get(0).sourceFormat().contains("sequence only"));
    }

    @Test
    void scriptReaderExtractsSequenceAndBracketFromEnchainerScript() {
        String text = """
                import dev.cdh.enchainer.script.*

                enchainer {
                    name = "Enchainer demo"
                    structure {
                        sequence = "GCGAAACGC"
                        bracket = "(((...)))"
                    }
                }
                """;
        RnaStructure s = StructureParser.parseScript(text, "script");
        assertEquals("Enchainer demo", s.name());
        assertEquals("GCGAAACGC", s.sequence());
        assertEquals("(((...)))", s.bracket());
        assertEquals(3, s.index().allPairs().size());
        assertEquals("Enchainer script", s.sourceFormat());
        RnaStructure noSeq = StructureParser.parseScript("enchainer { structure { bracket = \"((...))\" } }", "nos");
        assertEquals("NNNNNNN", noSeq.sequence());
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parseScript("enchainer { }", "x"));
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parseScript("enchainer { structure { } }", "x"));
    }

    @Test
    void pdbReaderInfersACloverleafDraftFor1ehz() throws Exception {
        String text;
        try (var in = StructureParserTest.class.getResourceAsStream("/samples/1ehz.pdb")) {
            assertNotNull(in, "bundled PDB sample must exist");
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        RnaStructure s = StructureParser.parse(text, "1ehz.pdb", "1ehz").get(0);
        assertEquals(76, s.length());
        assertEquals("GCGGAUUUAGCUCAGUUGGGAGAGCGCCAGACUGAAGAUCUGGAGGUCCUGUGUUCGAUCCACAGAAUUCGCACCA", s.sequence());
        assertTrue(s.index().allPairs().size() >= 20 && s.index().allPairs().size() <= 23);
        assertTrue(s.index().pseudoknotPairs().isEmpty(), "PDB draft is a non-crossing secondary structure");
        assertEquals(4, s.index().helices().size());
        assertEquals("4-way junction", s.index().junction(1).type);
        assertTrue(s.description().contains("geometry"));
        assertTrue(s.sourceFormat().contains("PDB"));
        assertThrows(IllegalArgumentException.class, () -> PdbParser.parse("ATOM      1  CA  ALA A   1       0.000   0.000   0.000  1.00 20.00           C\nEND\n", "protein"));
    }

    @Test
    void formatSniffingAndSupportedExtensionsWork() {
        RnaStructure snappy = StructureParser.parse("STOCKHOLM 1.0\n#=GF ID X\nseq ACGU\n#=GC SS_cons ....\n//\n", "alignment.txt", "alignment").get(0);
        assertEquals("X", snappy.name());
        assertEquals(4, snappy.length());
        RnaStructure unknownVienna = StructureParser.parse(">named\nACGUACGUA\n(((...)))\n", "mystery.data", "mystery").get(0);
        assertEquals("named", unknownVienna.name());
        assertTrue(StructureParser.isSupportedFile(Path.of("test.PDB")));
        assertTrue(StructureParser.isSupportedFile(Path.of("test.stockholm")));
        assertTrue(StructureParser.isSupportedFile(Path.of("test.ENCH")));
        assertFalse(StructureParser.isSupportedFile(Path.of("test.docx")));
        assertThrows(IllegalArgumentException.class, () -> StructureParser.parse("", "empty.xyz", "empty"));
    }
}
