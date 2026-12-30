package dev.cdh.enchainer.layout;

import dev.cdh.enchainer.io.SampleLibrary;
import dev.cdh.enchainer.model.BasePair;
import dev.cdh.enchainer.model.LayoutModel;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.RnaStructure;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LayoutEngineTest {

    @Test
    void coordinatesOfAllStartersAreFiniteAndSeparated() {
        Project project = SampleLibrary.starterProject();
        for (RnaStructure s : project.collections().getFirst().structures()) {
            LayoutResult layout = LayoutEngine.layout(s);
            double minDistance = Double.POSITIVE_INFINITY;
            String closest = "";
            for (int i = 0; i < s.length(); i++) {
                assertTrue(Double.isFinite(layout.x(i)) && Double.isFinite(layout.y(i)), s.name());
                assertTrue(layout.x(i) >= layout.minX() && layout.x(i) <= layout.maxX(), s.name());
                assertTrue(layout.y(i) >= layout.minY() && layout.y(i) <= layout.maxY(), s.name());
                for (int j = i + 1; j < s.length(); j++) {
                    double d = Math.hypot(layout.x(i) - layout.x(j), layout.y(i) - layout.y(j));
                    if (d < minDistance) {
                        minDistance = d;
                        closest = (i + 1) + "/" + (j + 1);
                    }
                }
            }
            assertTrue(minDistance >= 12.0, s.name() + " has overlapping residues at " + closest + " (distance " + minDistance + ")");
            assertTrue(layout.width() > 0 && layout.height() > 0, s.name());
        }
    }

    @Test
    void everyNestedPairIsDrawnAtTheConfiguredRungWidth() {
        Project project = SampleLibrary.starterProject();
        for (RnaStructure s : project.collections().getFirst().structures()) {
            LayoutResult layout = LayoutEngine.layout(s);
            for (BasePair p : s.index().normalPairs()) {
                double d = Math.hypot(layout.x(p.left()) - layout.x(p.right()), layout.y(p.left()) - layout.y(p.right()));
                assertEquals(2.0 * LayoutEngine.HALF_RUNG, d, 1e-6, s.name() + " pair " + p);
            }
        }
    }

    @Test
    void layoutIsDeterministicForTheSameStructureAndModel() {
        RnaStructure s = SampleLibrary.starterProject().collections().getFirst().structures().get(1);
        LayoutResult a = LayoutEngine.layout(s);
        LayoutResult b = LayoutEngine.layout(s, s.layoutModel().copy());
        assertEquals(a.width(), b.width(), 1e-9);
        assertEquals(a.height(), b.height(), 1e-9);
        for (int i = 0; i < s.length(); i++) {
            assertEquals(a.x(i), b.x(i), 1e-9);
            assertEquals(a.y(i), b.y(i), 1e-9);
        }
        assertEquals(a.junctions().keySet(), b.junctions().keySet());
        assertEquals(a.helices().keySet(), b.helices().keySet());
    }

    @Test
    void manualHelixRotationChangesTheDiagram() {
        RnaStructure s = SampleLibrary.starterProject().collections().getFirst().structures().getFirst();
        LayoutResult before = LayoutEngine.layout(s);
        var model = s.layoutModel().copy();
        model.setHelixAngle(1, 40);
        LayoutResult after = LayoutEngine.layout(s, model);
        double moved = Math.hypot(after.x(9) - before.x(9), after.y(9) - before.y(9));
        assertTrue(moved > 20, "rotating the D-arm branch should move its residues");
        // Rotating one branch must not move the acceptor stem.
        assertEquals(before.x(0), after.x(0), 1e-9);
        assertEquals(before.y(0), after.y(0), 1e-9);
        // The junction radius itself depends on residue counts, not on manual angles.
        assertEquals(before.junction(1).radius(), after.junction(1).radius(), 1e-9);
    }

    @Test
    void unpairedSequencesAreLaidOutOnARingWithoutCollisions() {
        RnaStructure s = RnaStructure.create("Unpaired", "ACGUACGUACGUACGUACGU", ".".repeat(20));
        LayoutResult layout = LayoutEngine.layout(s);
        assertEquals(1, s.index().junctions().size());
        assertEquals(20, s.index().junction(0).residues.size());
        for (int i = 0; i < 20; i++) {
            for (int j = i + 1; j < 20; j++) {
                double d = Math.hypot(layout.x(i) - layout.x(j), layout.y(i) - layout.y(j));
                assertTrue(d >= 12.0, "unpaired residues " + i + "/" + j + " too close: " + d);
            }
            double radius = Math.hypot(layout.x(i), layout.y(i));
            assertEquals(layout.junction(0).radius(), radius, 1e-6);
        }
    }

    @Test
    void singleResidueAndShortHairpinsStillProduceUsableGeometry() {
        RnaStructure one = RnaStructure.create("One", "A", ".");
        LayoutResult l1 = LayoutEngine.layout(one);
        assertTrue(Double.isFinite(l1.x(0)) && Double.isFinite(l1.y(0)));
        assertTrue(l1.width() > 0 && l1.height() > 0);

        RnaStructure hairpin = RnaStructure.create("Hairpin", "GGGGAAAACCCC", "((((....))))");
        LayoutResult l2 = LayoutEngine.layout(hairpin);
        assertEquals(1, hairpin.index().helices().size());
        assertEquals(2, hairpin.index().junctions().size());
        assertTrue(l2.height() > 2 * LayoutEngine.STEP);
    }

    @Test
    void angleNormalisationWrapsIntoMinus180To180() {
        assertEquals(0, dev.cdh.enchainer.model.LayoutModel.normalize(360), 1e-9);
        assertEquals(-90, dev.cdh.enchainer.model.LayoutModel.normalize(270), 1e-9);
        assertEquals(90, dev.cdh.enchainer.model.LayoutModel.normalize(-270), 1e-9);
        assertEquals(180, dev.cdh.enchainer.model.LayoutModel.normalize(180), 1e-9);
    }

    @Test
    void ringSizeFactorScalesTheSelectedJunctionAndMovesItsSubtree() {
        RnaStructure s = SampleLibrary.starterProject().collections().getFirst().structures().getFirst();
        LayoutResult before = LayoutEngine.layout(s);
        LayoutModel model = s.layoutModel().copy();
        model.setJunctionScale(1, 1.5);
        LayoutResult after = LayoutEngine.layout(s, model);
        assertEquals(before.junction(1).radius() * 1.5, after.junction(1).radius(), 1e-6);
        assertEquals(before.junction(2).radius(), after.junction(2).radius(), 1e-9);
        double beforeChildDistance = Math.hypot(before.junction(2).cx() - before.junction(1).cx(),
                before.junction(2).cy() - before.junction(1).cy());
        double afterChildDistance = Math.hypot(after.junction(2).cx() - after.junction(1).cx(),
                after.junction(2).cy() - after.junction(1).cy());
        assertTrue(afterChildDistance > beforeChildDistance + 5.0,
                "growing a ring pushes its attached child helices outward");
        // The scale is clamped to the documented range.
        model.setJunctionScale(1, 99.0);
        assertEquals(LayoutModel.MAX_JUNCTION_SCALE, model.junctionScale(1), 1e-9);
        model.setJunctionScale(1, 0.01);
        assertEquals(LayoutModel.MIN_JUNCTION_SCALE, model.junctionScale(1), 1e-9);
        model.setJunctionScale(1, 1.0);
        assertTrue(model.isEmpty(), "a unit scale is stored as the automatic default");
    }

    @Test
    void defaultLayoutIsCompactForPaperLikeFigures() {
        RnaStructure s = SampleLibrary.starterProject().collections().getFirst().structures().getFirst();
        LayoutResult layout = LayoutEngine.layout(s);
        assertTrue(layout.width() < 360, "tRNA cloverleaf width should be compact, was " + layout.width());
        assertTrue(layout.height() < 360, "tRNA cloverleaf height should be compact, was " + layout.height());
    }

    @Test
    void positiveManualRotationTurnsABranchClockwiseOnScreen() {
        RnaStructure s = SampleLibrary.starterProject().collections().get(0).structures().get(0);
        LayoutResult before = LayoutEngine.layout(s);
        LayoutModel model = s.layoutModel().copy();
        model.setHelixAngle(1, 90.0);
        LayoutResult after = LayoutEngine.layout(s, model);
        var pivot = before.junction(1);
        double a0 = Math.atan2(before.y(9) - pivot.cy(), before.x(9) - pivot.cx());
        double a1 = Math.atan2(after.y(9) - pivot.cy(), after.x(9) - pivot.cx());
        double delta = Math.toDegrees(a1 - a0);
        while (delta <= -180.0) delta += 360.0;
        while (delta > 180.0) delta -= 360.0;
        assertEquals(90.0, delta, 0.01,
                "positive layout angles grow clockwise on screen (y points down), matching pointer dragging");
    }
}
