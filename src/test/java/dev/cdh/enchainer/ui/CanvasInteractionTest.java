package dev.cdh.enchainer.ui;

import dev.cdh.enchainer.io.SampleLibrary;
import dev.cdh.enchainer.model.RnaStructure;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.lang.reflect.Field;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Drives CanvasPanel with synthetic AWT mouse events; no visible window is used. */
class CanvasInteractionTest {
    private EnchainerApp app;
    private CanvasPanel canvas;

    private interface Action {
        void run() throws Exception;
    }

    private static void onEdt(Action action) throws Exception {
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
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Canvas mouse tests need a display-capable AWT toolkit");
        onEdt(() -> {
            Ui.setupLookAndFeel();
            app = new EnchainerApp(SampleLibrary.starterProject(), null);
            app.setSize(1440, 900);
            app.addNotify();
            app.validate();
            app.initializeDividers();
            app.validate();
            canvas = find(app.getContentPane(), CanvasPanel.class);
            assertNotNull(canvas);
            canvas.fitToView();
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

    private void click(int residue, int modifiers) {
        Point p = canvas.residueScreenPoint(residue);
        assertNotNull(p, "residue " + residue + " must have a screen position");
        dispatch(MouseEvent.MOUSE_PRESSED, p, modifiers, MouseEvent.BUTTON1, 0);
        dispatch(MouseEvent.MOUSE_RELEASED, p, modifiers, MouseEvent.BUTTON1, 0);
    }

    private void clickEmpty() {
        Point p = new Point(8, canvas.getHeight() - 8);
        dispatch(MouseEvent.MOUSE_PRESSED, p, 0, MouseEvent.BUTTON1, 0);
        dispatch(MouseEvent.MOUSE_RELEASED, p, 0, MouseEvent.BUTTON1, 0);
    }

    private void drag(Point from, Point to) {
        dispatch(MouseEvent.MOUSE_PRESSED, from, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1, 0);
        dispatch(MouseEvent.MOUSE_DRAGGED, new Point(from.x + (to.x - from.x) / 2, from.y + (to.y - from.y) / 2),
                InputEvent.BUTTON1_DOWN_MASK, MouseEvent.NOBUTTON, 0);
        dispatch(MouseEvent.MOUSE_DRAGGED, to, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.NOBUTTON, 0);
        dispatch(MouseEvent.MOUSE_RELEASED, to, 0, MouseEvent.BUTTON1, 0);
    }

    private void shiftDrag(Point from, Point to) {
        int down = InputEvent.BUTTON1_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK;
        dispatch(MouseEvent.MOUSE_PRESSED, from, down, MouseEvent.BUTTON1, 0);
        dispatch(MouseEvent.MOUSE_DRAGGED, new Point((from.x + to.x) / 2, (from.y + to.y) / 2), down, MouseEvent.NOBUTTON, 0);
        dispatch(MouseEvent.MOUSE_DRAGGED, to, down, MouseEvent.NOBUTTON, 0);
        dispatch(MouseEvent.MOUSE_RELEASED, to, InputEvent.SHIFT_DOWN_MASK, MouseEvent.BUTTON1, 0);
    }

    private void rightDrag(Point from, Point to) {
        int down = InputEvent.BUTTON3_DOWN_MASK;
        dispatch(MouseEvent.MOUSE_PRESSED, from, down, MouseEvent.BUTTON3, 0);
        dispatch(MouseEvent.MOUSE_DRAGGED, new Point(from.x + (to.x - from.x) / 2, from.y + (to.y - from.y) / 2),
                down, MouseEvent.NOBUTTON, 0);
        dispatch(MouseEvent.MOUSE_DRAGGED, to, down, MouseEvent.NOBUTTON, 0);
        dispatch(MouseEvent.MOUSE_RELEASED, to, 0, MouseEvent.BUTTON3, 0);
    }

    private void rightClick(Point p) {
        dispatch(MouseEvent.MOUSE_PRESSED, p, InputEvent.BUTTON3_DOWN_MASK, MouseEvent.BUTTON3, 0);
        dispatch(MouseEvent.MOUSE_RELEASED, p, 0, MouseEvent.BUTTON3, 0);
    }

    private void dispatch(int id, Point p, int modifiers, int button, int clickCount) {
        MouseEvent event = new MouseEvent(canvas, id, System.currentTimeMillis(), modifiers, p.x, p.y, clickCount, false, button);
        canvas.dispatchEvent(event);
    }

    private double field(String name) throws Exception {
        Field f = CanvasPanel.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.getDouble(canvas);
    }

    @Test
    void repeatedClicksClimbResiduePairHelixBranchAndWrap() {
        assertNotNull(app.currentStructure());
        click(0, 0);
        assertEquals(Set.of("R:0"), app.selection());
        click(0, 0);
        assertEquals(Set.of("P:0"), app.selection());
        click(0, 0);
        assertEquals(Set.of("H:0"), app.selection());
        click(0, 0);
        assertEquals(Set.of("BR:0"), app.selection());
        click(0, 0);
        assertEquals(Set.of("R:0"), app.selection(), "the fifth click wraps to the residue");
    }

    @Test
    void unpairedResidueClimbsJunctionThenParentBranch() {
        click(7, 0);
        assertEquals(Set.of("R:7"), app.selection());
        click(7, 0);
        assertEquals(Set.of("J:1"), app.selection());
        click(7, 0);
        assertEquals(Set.of("BR:0"), app.selection());
    }

    @Test
    void shiftClickAddsAndEmptyClickClears() {
        click(7, 0);
        click(7, 0);
        click(7, 0);
        assertEquals(Set.of("BR:0"), app.selection());
        click(0, InputEvent.SHIFT_DOWN_MASK);
        assertEquals(Set.of("BR:0", "R:0"), app.selection());
        clickEmpty();
        assertTrue(app.selection().isEmpty());
    }

    @Test
    void forcedSelectionModeOverridesAutomaticClimbing() {
        canvas.setSelectionMode(CanvasPanel.MODE_JUNCTION);
        click(0, 0);
        assertEquals(Set.of("J:1"), app.selection(), "a paired residue maps to the junction inside its helix");
        click(0, 0);
        assertEquals(Set.of("J:1"), app.selection(), "forced mode does not climb");
        canvas.setSelectionMode(CanvasPanel.MODE_HELIX);
        click(7, 0);
        assertEquals(Set.of("J:1"), app.selection(), "an unpaired residue has no helix and is ignored in Helix mode");
        canvas.setSelectionMode(CanvasPanel.MODE_BRANCH);
        click(7, 0);
        assertEquals(Set.of("BR:0"), app.selection());
    }

    @Test
    void aSimpleClickInMoveModeStillSelects() {
        RnaStructure s = app.currentStructure();
        canvas.setTool(CanvasPanel.Tool.ROTATE);
        click(0, 0);
        assertEquals(Set.of("R:0"), app.selection());
        assertTrue(s.layoutModel().isEmpty(), "a click without movement must not rotate anything");
    }

    @Test
    void mouseWheelChangesZoomAroundThePointer() throws Exception {
        double before = field("scale");
        Point p = canvas.residueScreenPoint(0);
        MouseWheelEvent wheel = new MouseWheelEvent(canvas, MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0,
                p.x, p.y, 0, 0, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, -2);
        canvas.dispatchEvent(wheel);
        double after = field("scale");
        assertTrue(after > before * 1.1, "wheel up should zoom in");
    }

    @Test
    void selectModeLeftDragBoxSelectsMultipleResiduesWithoutPanning() throws Exception {
        double beforeX = field("viewX");
        double beforeY = field("viewY");
        Point from = new Point(2, 100);
        Point to = new Point(canvas.getWidth() - 20, canvas.getHeight() - 30);

        drag(from, to);

        assertEquals(beforeX, field("viewX"), "box selection must not pan horizontally");
        assertEquals(beforeY, field("viewY"), "box selection must not pan vertically");
        Set<String> selection = app.selection();
        assertTrue(selection.size() > 1, "dragging in Select mode should select multiple residues");
        assertTrue(selection.stream().allMatch(key -> key.startsWith("R:")),
                "box selection should select base residues");
    }

    @Test
    void shiftDragInSelectModeAddsBoxSelectedResidues() {
        app.setSelection(Set.of("H:1"));
        Point from = new Point(2, 100);
        Point to = new Point(canvas.getWidth() - 20, canvas.getHeight() - 30);

        shiftDrag(from, to);

        Set<String> selection = app.selection();
        assertTrue(selection.contains("H:1"), "Shift-drag should keep the existing selection");
        assertTrue(selection.stream().filter(key -> key.startsWith("R:")).count() > 1,
                "Shift-drag should add multiple box-selected residues");
    }

    @Test
    void moveModeLeftDragPansTheWholeCanvasWithoutRotating() throws Exception {
        canvas.setTool(CanvasPanel.Tool.ROTATE);
        app.setSelection(Set.of("R:0"));
        RnaStructure s = app.currentStructure();
        double beforeX = field("viewX");
        double beforeY = field("viewY");
        Point start = canvas.residueScreenPoint(9);
        assertNotNull(start);

        drag(start, new Point(start.x + 55, start.y + 20));

        assertNotEquals(beforeX, field("viewX"), "dragging in Move mode should pan horizontally");
        assertNotEquals(beforeY, field("viewY"), "dragging in Move mode should pan vertically");
        assertEquals(Set.of("R:0"), app.selection(), "panning must keep the selection");
        assertTrue(s.layoutModel().isEmpty(), "Move mode dragging must not rotate a branch");
        assertFalse(s.canUndoLayout(), "panning must not create a layout undo step");
    }

    @Test
    void rightMouseButtonHasNoCanvasAction() throws Exception {
        canvas.setTool(CanvasPanel.Tool.ROTATE);
        double beforeX = field("viewX");
        double beforeY = field("viewY");
        RnaStructure s = app.currentStructure();
        Point start = canvas.residueScreenPoint(9);
        assertNotNull(start);

        rightDrag(start, new Point(start.x + 55, start.y + 20));

        assertEquals(beforeX, field("viewX"), "right-drag must not pan");
        assertEquals(beforeY, field("viewY"), "right-drag must not pan vertically");
        assertTrue(s.layoutModel().isEmpty(), "right-drag must not move the layout");

        canvas.setTool(CanvasPanel.Tool.SELECT);
        app.setSelection(Set.of());
        rightDrag(new Point(2, 100), new Point(canvas.getWidth() - 20, canvas.getHeight() - 30));
        assertTrue(app.selection().isEmpty(), "right-drag in Select mode must not box-select");
        assertEquals(beforeX, field("viewX"), "right-drag in Select mode must not pan");
        rightClick(canvas.residueScreenPoint(0));
        assertTrue(app.selection().isEmpty(), "right-click must not select a residue");
    }

    private static <T extends Component> T find(Component root, Class<T> type) {
        if (type.isInstance(root)) return type.cast(root);
        if (root instanceof Container c) {
            for (Component child : c.getComponents()) {
                T found = find(child, type);
                if (found != null) return found;
            }
        }
        return null;
    }
}
