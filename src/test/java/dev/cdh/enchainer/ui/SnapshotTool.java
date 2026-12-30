package dev.cdh.enchainer.ui;

import dev.cdh.enchainer.io.SampleLibrary;
import dev.cdh.enchainer.model.Project;

import javax.imageio.ImageIO;
import javax.swing.JTabbedPane;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Development utility that paints the Swing UI off-screen into PNG files for
 * visual regression checks. It is not a JUnit test and is not shipped in the
 * application jar.
 */
public final class SnapshotTool {
    private SnapshotTool() {
    }

    public static void main(String[] args) throws Exception {
        Ui.setupLookAndFeel();
        Path out = Path.of(args.length > 0 ? args[0] : "build/snapshots");
        Files.createDirectories(out);
        Project project = SampleLibrary.starterProject();
        EnchainerApp app = new EnchainerApp(project, null);
        app.setSize(1520, 980);
        app.addNotify();
        app.validate();
        app.initializeDividers();
        app.validate();
        CanvasPanel canvas = find(app.getContentPane(), CanvasPanel.class);
        if (canvas != null) canvas.fitToView();
        write(app, out.resolve("01-main.png"));

        // Bracket editor open.
        app.setBracketPanelVisible(true);
        app.validate();
        if (canvas != null) canvas.fitToView();
        write(app, out.resolve("02-bracket-editor.png"));

        // Selected helix + style tab.
        Set<String> selection = new LinkedHashSet<>();
        selection.add("H:0");
        app.setSelection(selection);
        app.validate();
        write(app, out.resolve("03-selected-helix-style.png"));

        JTabbedPane tabs = find(app.getContentPane(), JTabbedPane.class);
        if (tabs != null) {
            tabs.setSelectedIndex(1);
            app.validate();
            write(app, out.resolve("04-layout-tab.png"));
            tabs.setSelectedIndex(2);
            app.validate();
            write(app, out.resolve("05-analysis-tab.png"));
            tabs.setSelectedIndex(0);
        }

        // Branch selection and a preset change.
        app.setSelection(Set.of("BR:0"));
        app.applyPreset("Midnight");
        app.validate();
        write(app, out.resolve("06-midnight-preset.png"));

        // Bracket panel hidden.
        app.setSelection(Set.of());
        app.setBracketPanelVisible(false);
        app.validate();
        if (canvas != null) canvas.fitToView();
        write(app, out.resolve("07-bracket-hidden.png"));
        app.setBracketPanelVisible(true);
        app.validate();

        // One snapshot per starter structure for a quick layout sanity check.
        Path structures = out.resolve("structures");
        Files.createDirectories(structures);
        int index = 1;
        for (var collection : project.collections()) {
            for (var structure : collection.structures()) {
                app.onTreeStructureSelected(structure);
                app.validate();
                if (canvas != null) canvas.fitToView();
                write(app, structures.resolve(String.format("%02d-%s.png", index++,
                        structure.name().replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-|-$", ""))));
            }
        }

        System.out.println("Snapshots written to " + out.toAbsolutePath());
        System.exit(0);
    }

    private static void write(EnchainerApp app, Path file) throws Exception {
        Container content = app.getContentPane();
        int w = Math.max(1, content.getWidth());
        int h = Math.max(1, content.getHeight());
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            content.printAll(g);
        } finally {
            g.dispose();
        }
        ImageIO.write(image, "png", file.toFile());
        System.out.println(file + "  " + w + "x" + h);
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
