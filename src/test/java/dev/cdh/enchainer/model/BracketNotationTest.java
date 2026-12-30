package dev.cdh.enchainer.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BracketNotationTest {

    @Test
    void parsesNestedParentheses() {
        BracketNotation.Parsed parsed = BracketNotation.parse("((..))");
        assertArrayEquals(new int[]{5, 4, -1, -1, 1, 0}, parsed.partners());
        assertEquals(List.of(new BasePair(0, 5), new BasePair(1, 4)), parsed.normalPairs());
        assertTrue(parsed.pseudoknotPairs().isEmpty());
    }

    @Test
    void ignoresWhitespaceAndSupportsGaps() {
        BracketNotation.Parsed parsed = BracketNotation.parse(" ( ( . .\n ) ) __ ");
        assertEquals(8, parsed.partners().length);
        assertEquals(2, parsed.allPairs().size());
        assertArrayEquals(new int[]{5, 4, -1, -1, 1, 0, -1, -1}, parsed.partners());
        assertArrayEquals(new int[]{-1, -1, -1, -1, -1, -1}, BracketNotation.parse("..__--").partners());
    }

    @Test
    void splitsCrossingPairsIntoNonCrossingTreeAndOverlay() {
        BracketNotation.Parsed parsed = BracketNotation.parse("([)]");
        assertEquals(2, parsed.allPairs().size());
        assertEquals(1, parsed.normalPairs().size());
        assertEquals(1, parsed.pseudoknotPairs().size());
        // The partner array always carries all pairs, including the crossing one.
        assertEquals(2, parsed.partners()[0]);
        assertEquals(3, parsed.partners()[1]);
    }

    @Test
    void keepsOneCompleteStemOfABipartitePseudoknotInTheTree() {
        BracketNotation.Parsed parsed = BracketNotation.parse("....((((....[[[[....))))....]]]]....");
        assertEquals(8, parsed.allPairs().size());
        assertEquals(4, parsed.normalPairs().size());
        assertEquals(4, parsed.pseudoknotPairs().size());
        for (BasePair p : parsed.normalPairs()) {
            for (BasePair q : parsed.normalPairs()) assertFalse(p.crosses(q));
        }
    }

    @Test
    void supportsLetterBracketPairs() {
        BracketNotation.Parsed parsed = BracketNotation.parse("AAA....aaa");
        assertEquals(3, parsed.normalPairs().size());
        assertEquals(new BasePair(0, 9), parsed.normalPairs().get(0));
        assertEquals(new BasePair(2, 7), parsed.normalPairs().get(2));
    }

    @Test
    void partnerArrayRoundTripsForCrossingAndNestedPairs() {
        String[] examples = {"((..((...))..))", "([)]", "....((((....[[[[....))))....]]]]....",
                "AAA....aaa", "...."};
        for (String notation : examples) {
            BracketNotation.Parsed first = BracketNotation.parse(notation);
            String rebuilt = BracketNotation.fromPartners(first.partners());
            BracketNotation.Parsed second = BracketNotation.parse(rebuilt);
            assertEquals(first.allPairs().size(), second.allPairs().size(), notation);
            assertEquals(new java.util.HashSet<>(first.allPairs()), new java.util.HashSet<>(second.allPairs()), notation);
            assertArrayEquals(first.partners(), second.partners(), notation);
        }
    }

    @Test
    void nestedPairsShareOneBracketColour() {
        String rebuilt = BracketNotation.fromPartners(BracketNotation.parse("((..))").partners());
        assertEquals("((..))", rebuilt);
    }

    @Test
    void rejectsMalformedNotation() {
        assertThrows(IllegalArgumentException.class, () -> BracketNotation.parse("((..)"));
        assertThrows(IllegalArgumentException.class, () -> BracketNotation.parse("(..))"));
        assertThrows(IllegalArgumentException.class, () -> BracketNotation.parse("(x)"));
        assertThrows(IllegalArgumentException.class, () -> BracketNotation.fromPartners(new int[]{-1, 2, -1}));
        assertThrows(IllegalArgumentException.class, () -> BracketNotation.fromPairs(
                List.of(new BasePair(0, 3), new BasePair(0, 4)), 5));
    }

    @Test
    void sequenceNormalisationConvertsDnaAndRejectsNonLetters() {
        assertEquals("ACGU", BracketNotation.normalizeSequence(" a c g t\n"));
        assertThrows(IllegalArgumentException.class, () -> BracketNotation.normalizeSequence("ACG1"));
    }
}
