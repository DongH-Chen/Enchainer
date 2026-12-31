package dev.cdh.enchainer.model;

import dev.cdh.enchainer.io.SampleLibrary;
import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.*;

class ThemeAndHistoryTest {

    private static RnaStructure trna() {
        return SampleLibrary.starterProject().collections().get(0).structures().get(0);
    }

    @Test
    void everyHelixAndJunctionGetsAPaletteOverride() {
        RnaStructure s = trna();
        Theme theme = s.theme();
        assertEquals(s.index().helices().size() + s.index().junctions().size(), theme.overrides().size());
        for (Helix h : s.index().helices()) assertTrue(theme.overrides().containsKey("H:" + h.id));
        for (Junction j : s.index().junctions()) assertTrue(theme.overrides().containsKey("J:" + j.id));
        assertNotEquals(theme.resolve("H:0").fill(), theme.resolve("H:1").fill());
    }

    @Test
    void residueOverrideBeatsItsHelixRegion() {
        RnaStructure s = trna();
        Theme theme = s.theme();
        Color baseline = theme.resolveResidue(s.index(), 0).fill();
        theme.setOverride("R:0", new StylePatch().withFill(Color.RED));
        assertEquals(Color.RED, theme.resolveResidue(s.index(), 0).fill());
        assertEquals(baseline, theme.resolveResidue(s.index(), 1).fill());
    }

    @Test
    void globalEditPropagatesThroughRegionOverrides() {
        RnaStructure s = trna();
        Theme theme = s.theme().copy();
        theme.applyGlobal(new StylePatch().withFill(new Color(0x334155)));
        ElementStyle style = theme.resolveResidue(s.index(), 25);
        assertEquals(new Color(0x334155), style.fill());
        assertEquals(Theme.contrastText(new Color(0x334155)), style.label());
        for (StylePatch p : theme.overrides().values()) {
            assertNull(p.fill, "global fill must be removed from all overrides");
            assertNull(p.label, "auto-contrast label must be removed from all overrides");
        }
        theme.applyGlobal(new StylePatch().withLineWidth(3.4));
        assertEquals(3.4, theme.resolveResidue(s.index(), 25).lineWidth(), 1e-9);
        for (StylePatch p : theme.overrides().values()) assertNull(p.lineWidth);
        // Region colours remain for all other properties.
        assertNotNull(theme.overrides().get("H:0").backbone);
    }

    @Test
    void presetCanBeReappliedAndCopiesAreDeep() {
        RnaStructure s = trna();
        Theme theme = s.theme().copy();
        ThemeFactory.applyPreset(theme, s.index(), "Midnight");
        assertEquals("Midnight", theme.presetName());
        assertEquals(new Color(0x0B1220), theme.background());
        assertEquals(s.index().helices().size() + s.index().junctions().size(), theme.overrides().size());
        assertEquals(new Color(0x60A5FA), theme.resolve("J:0").fill());
        assertEquals(new Color(0xA78BFA), theme.resolve("H:0").fill());
        assertEquals(Color.WHITE, theme.resolve("H:0").label(), "preset residue labels default to white");

        Theme copy = theme.copy();
        copy.setOverride("H:0", new StylePatch().withFill(Color.RED));
        assertEquals(new Color(0xA78BFA), theme.resolve("H:0").fill(), "copy must not alias overrides");
        assertEquals(Color.RED, copy.resolve("H:0").fill());
        copy.setBackground(Color.BLACK);
        assertNotEquals(Color.BLACK, theme.background());
    }

    @Test
    void defaultAndPresetResidueLabelsAreAllWhite() {
        RnaStructure s = trna();
        for (String name : ThemeFactory.presetNames()) {
            Theme theme = ThemeFactory.newTheme(name);
            ThemeFactory.applyPreset(theme, s.index(), name);
            assertEquals(Color.WHITE, theme.baseStyle().label(), name + " base label");
            for (Helix h : s.index().helices()) {
                assertEquals(Color.WHITE, theme.resolve("H:" + h.id).label(), name + " helix H" + h.id);
            }
            for (Junction j : s.index().junctions()) {
                assertEquals(Color.WHITE, theme.resolve("J:" + j.id).label(), name + " junction J" + j.id);
            }
            for (int r = 0; r < s.length(); r++) {
                assertEquals(Color.WHITE, theme.resolveResidue(s.index(), r).label(), name + " residue " + r);
            }
        }
    }

    @Test
    void restoringARegionBringsBackThePresetBaseline() {
        RnaStructure s = trna();
        Theme theme = s.theme().copy();
        Color baseline = theme.resolve("H:0").fill();
        theme.setOverride("H:0", new StylePatch().withFill(Color.BLACK).withLineWidth(4.0));
        assertEquals(Color.BLACK, theme.resolve("H:0").fill());
        ThemeFactory.restoreRegionStyle(theme, s.index(), "H:0");
        assertEquals(baseline, theme.resolve("H:0").fill());
        assertNull(theme.overrides().get("H:0").lineWidth);
        theme.setOverride("R:0", new StylePatch().withFill(Color.RED));
        ThemeFactory.restoreRegionStyle(theme, s.index(), "R:0");
        assertFalse(theme.overrides().containsKey("R:0"));
    }

    @Test
    void unknownPresetFallsBackToTheDefaultAndUnknownKeysAreHarmless() {
        RnaStructure s = trna();
        Theme theme = s.theme().copy();
        ThemeFactory.applyPreset(theme, s.index(), "Does not exist");
        assertEquals("Enchainer", theme.presetName());
        assertEquals(theme.baseStyle().fill(), theme.resolve("not-a-key").fill());
    }

    @Test
    void themeHistoryUndoRedoIsIndependentOfLayoutHistory() {
        RnaStructure s = trna();
        Color colorBefore = s.theme().resolveResidue(s.index(), 0).fill();

        s.recordThemeUndo();
        Theme changed = s.theme().copy();
        changed.setOverride("R:0", new StylePatch().withFill(Color.RED));
        s.setTheme(changed);
        assertEquals(Color.RED, s.theme().resolveResidue(s.index(), 0).fill());
        assertTrue(s.canUndoTheme());

        s.recordLayoutUndo();
        LayoutModel moved = s.layoutModel().copy();
        moved.setHelixAngle(0, 30);
        s.setLayoutModel(moved);
        assertEquals(30, s.layoutModel().helixAngle(0), 1e-9);

        assertTrue(s.undoTheme());
        assertEquals(colorBefore, s.theme().resolveResidue(s.index(), 0).fill());
        assertEquals(30, s.layoutModel().helixAngle(0), 1e-9, "theme undo must not touch layout");
        assertTrue(s.redoTheme());
        assertEquals(Color.RED, s.theme().resolveResidue(s.index(), 0).fill());
        assertEquals(30, s.layoutModel().helixAngle(0), 1e-9);

        assertTrue(s.undoLayout());
        assertEquals(0, s.layoutModel().helixAngle(0), 1e-9);
        assertEquals(Color.RED, s.theme().resolveResidue(s.index(), 0).fill(), "layout undo must not touch theme");
        assertTrue(s.redoLayout());
        assertEquals(30, s.layoutModel().helixAngle(0), 1e-9);
    }

    @Test
    void newEditClearsRedoBranchOnlyOfItsOwnHistory() {
        RnaStructure s = trna();
        s.recordThemeUndo();
        Theme t1 = s.theme().copy();
        t1.setOverride("R:0", new StylePatch().withFill(Color.RED));
        s.setTheme(t1);
        assertTrue(s.undoTheme());
        assertTrue(s.canRedoTheme());

        s.recordLayoutUndo();
        LayoutModel m = s.layoutModel().copy();
        m.setHelixAngle(0, 10);
        s.setLayoutModel(m);
        assertTrue(s.canRedoTheme(), "layout edit must not clear theme redo");

        s.recordThemeUndo();
        Theme t2 = s.theme().copy();
        t2.setOverride("R:0", new StylePatch().withFill(Color.GREEN));
        s.setTheme(t2);
        assertFalse(s.canRedoTheme(), "new theme edit clears theme redo");
        assertTrue(s.canUndoLayout());
    }

    @Test
    void duplicateCarriesThemeAndLayoutButStartsWithFreshHistories() {
        RnaStructure s = trna();
        s.recordThemeUndo();
        Theme t = s.theme().copy();
        t.setOverride("R:0", new StylePatch().withFill(Color.RED));
        s.setTheme(t);
        s.recordLayoutUndo();
        LayoutModel m = s.layoutModel().copy();
        m.setHelixAngle(0, 25);
        s.setLayoutModel(m);
        RnaStructure copy = s.duplicate("Copy");
        assertEquals("Copy", copy.name());
        assertEquals(Color.RED, copy.theme().resolveResidue(copy.index(), 0).fill());
        assertEquals(25, copy.layoutModel().helixAngle(0), 1e-9);
        assertFalse(copy.canUndoTheme());
        assertFalse(copy.canUndoLayout());
        assertEquals(s.bracket(), copy.bracket());
    }
}
