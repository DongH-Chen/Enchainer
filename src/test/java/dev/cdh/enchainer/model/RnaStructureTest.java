package dev.cdh.enchainer.model;

import dev.cdh.enchainer.layout.LayoutEngine;
import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.*;

class RnaStructureTest {

    @Test
    void createCanonicalisesBracketColoursAndConvertsDnaSequence() {
        RnaStructure s = RnaStructure.create("  My RNA  ", "ggggttttcccc", " ((((....)))) ");
        assertEquals("My RNA", s.name());
        assertEquals("GGGGUUUUCCCC", s.sequence());
        assertEquals("((((....))))", s.bracket());
        assertEquals(4, s.index().allPairs().size());
        assertEquals(1, s.index().helices().size());
        assertEquals(2, s.index().junctions().size());
        assertEquals("Apical loop", s.index().junction(1).type);
    }

    @Test
    void invalidCreateOrUpdateDoesNotCorruptTheExistingStructure() {
        RnaStructure s = RnaStructure.create("Valid", "GGGGAAAACCCC", "((((....))))");
        String sequence = s.sequence();
        String bracket = s.bracket();
        int pairs = s.index().allPairs().size();
        assertThrows(IllegalArgumentException.class, () -> s.update("GGGG", "((((....))))"));
        assertThrows(IllegalArgumentException.class, () -> s.update("GGGGAAAACCCC", "((((....)))"));
        assertThrows(IllegalArgumentException.class, () -> s.update("GGGG1AAACCCC", "((((....))))"));
        assertEquals(sequence, s.sequence());
        assertEquals(bracket, s.bracket());
        assertEquals(pairs, s.index().allPairs().size());
        assertThrows(IllegalArgumentException.class, () -> RnaStructure.create("x", "", ""));
        assertThrows(IllegalArgumentException.class, () -> RnaStructure.create("x", "ACGU", ""));
    }

    @Test
    void updateRebuildsIndexAndKeepsUserThemeAndLayout() {
        RnaStructure s = RnaStructure.create("Editable", "GGGGAAAACCCC", "((((....))))");
        s.recordThemeUndo();
        Theme theme = s.theme().copy();
        theme.setOverride("R:0", new StylePatch().withFill(Color.RED));
        s.setTheme(theme);
        LayoutModel model = s.layoutModel().copy();
        model.setHelixAngle(0, 20);
        s.setLayoutModel(model);

        s.update("GCGCAAAAGCGCAAAA", "((((....))))....");
        assertEquals(16, s.length());
        assertEquals("((((....))))....", s.bracket());
        assertEquals(4, s.index().allPairs().size());
        assertEquals(Color.RED, s.theme().resolveResidue(s.index(), 0).fill());
        assertEquals(20, s.layoutModel().helixAngle(0), 1e-9);
        assertTrue(s.theme().overrides().containsKey("R:0"));
        // The extra unpaired tail lives in the exterior junction and has a palette override.
        assertTrue(s.theme().overrides().containsKey("J:0"));

        s.update("GGGGAAAACCCCAAAAU", "..((..((...))..))");
        assertTrue(s.index().helices().size() >= 2);
        assertTrue(Double.isFinite(LayoutEngine.layout(s).x(0)));
    }

    @Test
    void fromPartnersSanitisesAsymmetricAndUnusedEntries() {
        int[] raw = {-1, 5, -1, -1, 2, 1, -1, 3};
        RnaStructure s = RnaStructure.fromPartners("Partners", "ACGUACGU", raw, "test", "memory");
        // 2<->5 is symmetric and accepted; 5->1 and 7->3 are asymmetric and ignored.
        assertEquals(1, s.index().allPairs().size());
        assertEquals(new BasePair(1, 5), s.index().allPairs().get(0));
        assertThrows(IllegalArgumentException.class, () -> RnaStructure.fromPartners("x", "ACGU", new int[]{1}, "t", "p"));
    }

    @Test
    void adjacentPairAndCrossingPairsAreHandledWithoutHanging() {
        RnaStructure adjacent = RnaStructure.create("Adjacent", "AC", "()");
        assertEquals(1, adjacent.index().helices().size());
        assertEquals(1, adjacent.index().helices().get(0).pairs.size());
        assertEquals(2, adjacent.index().junctions().size());
        assertTrue(Double.isFinite(LayoutEngine.layout(adjacent).x(1)));

        RnaStructure crossing = RnaStructure.create("Cross", "ACGU", "([)]");
        assertEquals(2, crossing.index().allPairs().size());
        assertEquals(1, crossing.index().normalPairs().size());
        assertEquals(1, crossing.index().pseudoknotPairs().size());
        assertEquals(1, crossing.index().helices().size());
        int pseudoLeft = crossing.index().pseudoknotPairs().get(0).left();
        assertNotNull(LayoutEngine.layout(crossing).pseudoknotCurve(pseudoLeft));
    }

    @Test
    void duplicateIsIndependentFromItsSource() {
        RnaStructure s = RnaStructure.create("Source", "GGGGAAAACCCC", "((((....))))");
        s.recordThemeUndo();
        Theme theme = s.theme().copy();
        theme.setOverride("R:0", new StylePatch().withFill(Color.RED));
        s.setTheme(theme);
        RnaStructure copy = s.duplicate("Copy");
        copy.recordThemeUndo();
        Theme copyTheme = copy.theme().copy();
        copyTheme.setOverride("R:0", new StylePatch().withFill(Color.BLUE));
        copy.setTheme(copyTheme);
        assertEquals(Color.RED, s.theme().resolveResidue(s.index(), 0).fill());
        assertEquals(Color.BLUE, copy.theme().resolveResidue(copy.index(), 0).fill());
        assertNotEquals(s.id(), copy.id());
    }
}
