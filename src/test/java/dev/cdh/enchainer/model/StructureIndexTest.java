package dev.cdh.enchainer.model;

import dev.cdh.enchainer.io.SampleLibrary;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StructureIndexTest {
    private static Project project;
    private static List<RnaStructure> starters;

    @BeforeAll
    static void loadSamples() {
        project = SampleLibrary.starterProject();
        starters = project.collections().get(0).structures();
    }

    private static RnaStructure byName(String fragment) {
        return starters.stream().filter(s -> s.name().contains(fragment)).findFirst().orElseThrow();
    }

    @Test
    void trnaHasExpectedCloverleafTopology() {
        RnaStructure trna = byName("cloverleaf");
        StructureIndex index = trna.index();
        assertEquals(76, trna.length());
        assertEquals(21, index.allPairs().size());
        assertEquals(4, index.helices().size());
        assertEquals(5, index.junctions().size());
        Helix acceptor = index.helix(0);
        assertEquals(7, acceptor.pairs.size());
        assertEquals(0, acceptor.outerLeft);
        assertEquals(71, acceptor.outerRight);
        assertEquals(0, acceptor.parentJunctionId);
        assertEquals(1, acceptor.childJunctionId);
        Junction multiloop = index.junction(1);
        assertEquals("4-way junction", multiloop.type);
        assertEquals(3, multiloop.childHelices.size());
        assertEquals(8, multiloop.residues.size());
        assertTrue(multiloop.residues.containsAll(List.of(7, 8, 25, 43, 44, 45, 46, 47)));
        assertEquals(4, index.junction(0).residues.size());
        assertEquals(List.of(72, 73, 74, 75), index.junction(0).residues);
        assertEquals("Apical loop", index.junction(2).type);
        assertEquals(8, index.junction(2).residues.size());
    }

    @Test
    void everyStarterResidueBelongsToExactlyOneRegion() {
        for (RnaStructure s : starters) {
            StructureIndex index = s.index();
            boolean[] covered = new boolean[s.length()];
            int regionResidues = 0;
            for (BasePair p : index.normalPairs()) {
                assertFalse(covered[p.left()], s.name());
                assertFalse(covered[p.right()], s.name());
                covered[p.left()] = true;
                covered[p.right()] = true;
            }
            for (Junction j : index.junctions()) {
                for (int r : j.residues) {
                    assertFalse(covered[r], s.name() + " residue " + r + " in more than one region");
                    covered[r] = true;
                    regionResidues++;
                }
            }
            for (int i = 0; i < covered.length; i++) assertTrue(covered[i], s.name() + " residue " + i + " uncovered");
            assertEquals(s.length() - 2 * index.normalPairs().size(), regionResidues, s.name());
            assertEquals(0, index.junctionOfResidue(0) >= 0 && index.helixOfResidue(0) >= 0 ? 1 : 0, s.name());
        }
    }

    @Test
    void parentJunctionOfEachHelixActuallyEnclosesIt() {
        for (RnaStructure s : starters) {
            StructureIndex index = s.index();
            for (Helix h : index.helices()) {
                Junction parent = index.junction(h.parentJunctionId);
                if (parent.isExterior()) {
                    for (Helix other : index.helices()) {
                        if (other == h) continue;
                        assertFalse(other.outerLeft < h.outerLeft && h.outerRight < other.outerRight,
                                s.name() + ": top-level helix H" + h.id + " is enclosed by H" + other.id);
                    }
                } else {
                    assertTrue(parent.closingLeft < h.outerLeft && h.outerRight < parent.closingRight,
                            s.name() + ": H" + h.id + " is not inside J" + parent.id);
                }
                assertTrue(parent.childHelices.contains(h), s.name() + ": H" + h.id + " missing from its parent's children");
            }
        }
    }

    @Test
    void fourWayJunctionHasThreeHairpinsAroundAnInternalJunction() {
        RnaStructure four = byName("Four-way");
        StructureIndex index = four.index();
        assertEquals(62, four.length());
        assertEquals(18, index.allPairs().size());
        assertEquals(4, index.helices().size());
        assertEquals(5, index.junctions().size());
        assertTrue(index.junction(0).residues.isEmpty());
        assertEquals(1, index.junction(0).childHelices.size());
        assertEquals(0, index.junction(0).childHelices.get(0).id);
        assertEquals(3, index.junction(1).childHelices.size());
        assertEquals("4-way junction", index.junction(1).type);
        assertEquals(11, index.junction(1).residues.size());
        for (int id = 2; id <= 4; id++) assertEquals("Apical loop", index.junction(id).type);
    }

    @Test
    void branchedStarterContainsANestedJunction() {
        RnaStructure branched = byName("Branched RNA");
        StructureIndex index = branched.index();
        assertEquals(64, branched.length());
        assertEquals(5, index.helices().size());
        assertEquals(6, index.junctions().size());
        assertEquals("3-way junction", index.junction(1).type);
        assertEquals(2, index.junction(1).childHelices.size());
        Helix nested = index.helices().get(2);
        assertEquals(1, nested.parentJunctionId);
        assertEquals(3, nested.childJunctionId);
        assertEquals(2, index.junction(3).childHelices.size());
    }

    @Test
    void pseudoknotStarterKeepsARealTreeAndPutsCrossingStemsInTheOverlay() {
        RnaStructure pk = byName("Pseudoknot");
        StructureIndex index = pk.index();
        assertEquals(16, index.allPairs().size());
        assertEquals(11, index.normalPairs().size());
        assertEquals(5, index.pseudoknotPairs().size());
        assertEquals(2, index.helices().size());
        for (BasePair a : index.normalPairs()) {
            for (BasePair b : index.normalPairs()) assertFalse(a.crosses(b));
        }
        // Every crossing pair is outside the tree, but remains discoverable by partner lookup.
        for (BasePair p : index.pseudoknotPairs()) {
            for (BasePair q : index.normalPairs()) assertTrue(!p.equals(q));
            assertEquals(p.right(), index.partnerOf(p.left()));
        }
    }

    @Test
    void pdbDraftHasAValidTree() {
        RnaStructure pdb = byName("1EHZ");
        StructureIndex index = pdb.index();
        assertEquals(76, pdb.length());
        assertTrue(pdb.sequence().startsWith("GCGGAUUUAGCUCAGUUGGGAGAGCGCCAGACUGAAG"));
        assertTrue(index.allPairs().size() >= 20 && index.allPairs().size() <= 23);
        assertEquals(4, index.helices().size());
        assertEquals("4-way junction", index.junction(1).type);
        assertEquals(0, index.pseudoknotPairs().size(), "PDB draft uses a non-crossing secondary-structure tree");
    }

    @Test
    void branchAndStyleKeysExpandTheSelectedSubtree() {
        StructureIndex index = byName("cloverleaf").index();
        assertEquals(List.of(0, 1, 2, 3), index.branchHelixIds(0));
        assertEquals(List.of(1, 2, 3, 4), index.branchJunctionIds(0));
        assertEquals(72, index.branchResidues(0).size());
        assertEquals(List.of("H:0", "H:1", "H:2", "H:3", "J:1", "J:2", "J:3", "J:4"),
                index.styleKeysForSelectionKey("BR:0"));
        assertEquals(List.of("R:0", "R:71", "P:0"), index.styleKeysForSelectionKey("P:0"));
        assertEquals(List.of("R:7"), index.styleKeysForSelectionKey("R:7"));
        assertEquals(List.of("H:0"), index.styleKeysForSelectionKey("H:0"));
        assertEquals(List.of("J:1"), index.styleKeysForSelectionKey("J:1"));
    }

    @Test
    void resolvesSelectionsIntoHighlightedResiduesPairsAndRegions() {
        StructureIndex index = byName("cloverleaf").index();
        StructureIndex.SelectionData branch = index.resolveSelection(Set.of("BR:0"));
        assertEquals(72, branch.residues.size());
        assertEquals(21, branch.pairs.size());
        assertEquals(Set.of(0, 1, 2, 3), branch.helices);
        assertEquals(Set.of(1, 2, 3, 4), branch.junctions);
        StructureIndex.SelectionData pair = index.resolveSelection(Set.of("P:0"));
        assertEquals(Set.of(0, 71), new HashSet<>(pair.residues));
        assertEquals(Set.of(0), pair.pairs);
        StructureIndex.SelectionData junction = index.resolveSelection(Set.of("J:1"));
        assertEquals(10, junction.residues.size()); // eight loop residues plus closing pair
        assertTrue(junction.residues.containsAll(List.of(6, 65, 7, 8, 25, 47)));
    }
}
