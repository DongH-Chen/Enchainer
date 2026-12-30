package dev.cdh.enchainer.ui;

import dev.cdh.enchainer.io.SampleLibrary;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureCollection;
import dev.cdh.enchainer.model.StylePatch;
import dev.cdh.enchainer.model.Theme;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.UIManager;
import java.awt.Color;
import java.awt.GraphicsEnvironment;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Off-screen controller tests for the Swing glue. They need a non-headless
 * AWT toolkit but never show a window.
 */
class UiControllerTest {
    private EnchainerApp app;
    private Project project;

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static void onEdt(ThrowingRunnable action) throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                failure.set(t);
            }
        });
        Throwable t = failure.get();
        if (t instanceof Exception e) throw e;
        if (t instanceof Error e) throw e;
    }

    @BeforeEach
    void setUp() throws Exception {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing controller tests need a display-capable AWT toolkit");
        onEdt(() -> {
            Ui.setupLookAndFeel();
            project = SampleLibrary.starterProject();
            app = new EnchainerApp(project, null);
            app.setSize(1440, 900);
            app.addNotify();
            app.validate();
            app.initializeDividers();
            app.validate();
        });
    }

    @AfterEach
    void tearDown() throws Exception {
        if (app != null) {
            onEdt(() -> {
                app.dispose();
                app = null;
            });
        }
    }

    @Test
    void selectionScopedStyleEditIsUndoableAndRedoable() throws Exception {
        onEdt(() -> {
            RnaStructure s = app.currentStructure();
            assertNotNull(s);
            app.setSelection(Set.of("H:0"));
            app.applyStylePatch(new StylePatch().withFill(Color.RED), null, true);
            assertEquals(Color.RED, s.theme().resolve("H:0").fill());
            assertEquals(Theme.contrastText(Color.RED), s.theme().resolve("H:0").label());
            assertNotEquals(Color.RED, s.theme().resolve("H:1").fill(), "only the selected helix is edited");
            assertFalse(app.selection().isEmpty(), "selection survives theme edits");

            app.undoTheme();
            assertNotEquals(Color.RED, s.theme().resolve("H:0").fill());
            app.redoTheme();
            assertEquals(Color.RED, s.theme().resolve("H:0").fill());
        });
    }

    @Test
    void globalGeometryEditUpdatesEveryRegionAndCanBeUndone() throws Exception {
        onEdt(() -> {
            RnaStructure s = app.currentStructure();
            app.setSelection(Set.of());
            app.applyStylePatch(new StylePatch().withLineWidth(2.6), null, false);
            for (var h : s.index().helices()) assertEquals(2.6, s.theme().resolve("H:" + h.id).lineWidth(), 1e-9);
            for (var j : s.index().junctions()) assertEquals(2.6, s.theme().resolve("J:" + j.id).lineWidth(), 1e-9);
            for (var patch : s.theme().overrides().values()) assertNull(patch.lineWidth);
            app.undoTheme();
            assertEquals(1.7, s.theme().baseStyle().lineWidth(), 1e-9);
        });
    }

    @Test
    void pairScopeStylesBothResiduesAndThePairLine() throws Exception {
        onEdt(() -> {
            RnaStructure s = app.currentStructure();
            app.setSelection(Set.of("P:0"));
            app.applyStylePatch(new StylePatch().withPair(new Color(0x123456)).withFill(Color.YELLOW), null, true);
            assertTrue(s.theme().overrides().containsKey("P:0"));
            assertTrue(s.theme().overrides().containsKey("R:0"));
            assertTrue(s.theme().overrides().containsKey("R:71"));
            assertEquals(new Color(0x123456), s.theme().resolvePair(s.index(), 0).pair());
            assertEquals(Color.YELLOW, s.theme().resolveResidue(s.index(), 0).fill());
            assertEquals(Color.YELLOW, s.theme().resolveResidue(s.index(), 71).fill());
            assertEquals(Theme.contrastText(Color.YELLOW), s.theme().resolveResidue(s.index(), 0).label());
            app.resetStyleScope();
            assertFalse(s.theme().overrides().containsKey("R:0"));
            assertFalse(s.theme().overrides().containsKey("P:0"));
            assertNotEquals(Color.YELLOW, s.theme().resolveResidue(s.index(), 0).fill());
        });
    }

    @Test
    void manualRotationSupportsUndoRedoResetAndLayoutUndoDoesNotTouchTheme() throws Exception {
        onEdt(() -> {
            RnaStructure s = app.currentStructure();
            app.setSelection(Set.of("H:1"));
            app.rotateSelection(30);
            assertEquals(30, s.layoutModel().helixAngle(1), 1e-9);
            assertTrue(s.canUndoLayout());
            assertFalse(s.canUndoTheme());
            app.undoLayout();
            assertEquals(0, s.layoutModel().helixAngle(1), 1e-9);
            app.redoLayout();
            assertEquals(30, s.layoutModel().helixAngle(1), 1e-9);
            app.resetSelectionRotation();
            assertEquals(0, s.layoutModel().helixAngle(1), 1e-9);

            app.setSelection(Set.of("J:1"));
            app.rotateSelection(15);
            assertEquals(15, s.layoutModel().junctionAngle(1), 1e-9);
            app.resetManualLayout();
            assertTrue(s.layoutModel().isEmpty());
            assertFalse(s.canRedoLayout(), "reset records a new edit and clears redo");

            app.rotateSelection(10);
            assertEquals(10, s.layoutModel().junctionAngle(1), 1e-9);
            app.applyPreset("Midnight");
            assertTrue(s.canUndoTheme());
            assertEquals(new Color(0x0B1220), s.theme().background());
            assertEquals(10, s.layoutModel().junctionAngle(1), 1e-9, "theme edits must not clear layout");
        });
    }

    @Test
    void presetCanBeResetForSelectionAndCopiedToCollection() throws Exception {
        onEdt(() -> {
            RnaStructure s = app.currentStructure();
            StructureCollection collection = project.collectionOf(s);
            RnaStructure other = Objects.requireNonNull(collection).structures().get(1);
            app.applyPreset("Botanical");
            assertEquals("Botanical", s.theme().presetName());
            assertEquals(new Color(0xFAF7F0), s.theme().background());

            app.setSelection(Set.of("H:0"));
            Color baseline = s.theme().resolve("H:0").fill();
            app.applyStylePatch(new StylePatch().withFill(Color.BLACK), null, true);
            assertEquals(Color.BLACK, s.theme().resolve("H:0").fill());
            app.resetStyleScope();
            assertEquals(baseline, s.theme().resolve("H:0").fill());

            app.applyThemeToCollection();
            assertEquals("Botanical", other.theme().presetName());
            assertEquals(new Color(0xFAF7F0), other.theme().background());
            assertTrue(other.canUndoTheme());
            other.undoTheme();
            assertEquals("Enchainer", other.theme().presetName());
        });
    }

    @Test
    void analysisClickSelectsARegionAndToolbarStateSurvivesStructureSwitches() throws Exception {
        onEdt(() -> {
            app.selectFromAnalysis("J:1");
            assertEquals(Set.of("J:1"), app.selection());
            assertNotNull(app.currentStructure());
            RnaStructure other = project.collections().getFirst().structures().get(3);
            app.onTreeStructureSelected(other);
            assertSame(other, app.currentStructure());
            assertTrue(app.selection().isEmpty(), "opening a structure clears selection");
            app.selectFromAnalysis("H:0");
            assertEquals(Set.of("H:0"), app.selection());
        });
    }

    @Test
    void bracketEditGlueRebuildsLayoutAndClearsStaleSelection() throws Exception {
        onEdt(() -> {
            RnaStructure s = app.currentStructure();
            app.selectFromAnalysis("H:0");
            assertEquals(Set.of("H:0"), app.selection());
            s.update("GCGCAAAAGCGCAAAA", "((((....))))....");
            app.bracketEdited();
            assertEquals(16, s.length());
            assertEquals(0, app.selection().size());
            assertNotNull(app.currentStructure());
            assertSame(s, app.currentStructure());
            // The theme's palette baseline was extended to the new exterior junction.
            assertTrue(s.theme().overrides().containsKey("J:0"));
        });
    }

    @Test
    void panelVisibilityToggleDoesNotDisturbTheDiagramOrSelection() throws Exception {
        onEdt(() -> {
            RnaStructure s = app.currentStructure();
            app.selectFromAnalysis("R:0");
            app.setBracketPanelVisible(false);
            assertSame(s, app.currentStructure());
            assertEquals(Set.of("R:0"), app.selection());
            app.setBracketPanelVisible(true);
            assertSame(s, app.currentStructure());
            assertEquals(Set.of("R:0"), app.selection());
        });
    }

    @Test
    void languageMenuSwitchesBetweenEnglishAndChineseWithoutLosingState() throws Exception {
        I18n.Language original = I18n.language();
        try {
            onEdt(() -> {
                RnaStructure s = app.currentStructure();
                app.selectFromAnalysis("R:0");
                app.setLanguage(I18n.Language.ENGLISH);
                assertNotNull(app.getJMenuBar());
                assertTrue(hasMenu(app.getJMenuBar(), "Language"));
                assertSame(s, app.currentStructure());
                assertEquals(Set.of("R:0"), app.selection());
                assertTrue(hasButton(app, "Move"));
                assertTrue(hasButton(app, "Select"));

                app.setLanguage(I18n.Language.CHINESE);
                assertTrue(hasMenu(app.getJMenuBar(), "语言"));
                assertSame(s, app.currentStructure());
                assertEquals(Set.of("R:0"), app.selection());
                assertTrue(hasButton(app, "移动"));
                assertTrue(hasButton(app, "选择"));
                assertNotNull(app.getJMenuBar());
                assertTrue(UIManager.getFont("FileChooser.font").canDisplayUpTo("中文") == -1,
                        "file chooser font must contain CJK glyphs");
                assertTrue(UIManager.getFont("PopupMenu.font").canDisplayUpTo("中文") == -1,
                        "popup menu font must contain CJK glyphs");
            });
        } finally {
            I18n.setLanguage(original);
        }
    }

    private static boolean hasMenu(JMenuBar bar, String text) {
        if (bar == null) return false;
        for (int i = 0; i < bar.getMenuCount(); i++) {
            JMenu menu = bar.getMenu(i);
            if (menu != null && text.equals(menu.getText())) return true;
        }
        return false;
    }

    private static boolean hasButton(java.awt.Container root, String text) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof javax.swing.JButton b && text.equals(b.getText())) return true;
            if (c instanceof java.awt.Container child && hasButton(child, text)) return true;
        }
        return false;
    }
}
