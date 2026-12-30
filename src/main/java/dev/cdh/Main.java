package dev.cdh;

import dev.cdh.enchainer.io.ProjectStore;
import dev.cdh.enchainer.io.SampleLibrary;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.ui.Icons;
import dev.cdh.enchainer.ui.EnchainerApp;
import dev.cdh.enchainer.ui.Ui;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;

/** Application entry point. */
public final class Main {
    private Main() {
    }

    static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Ui.setupLookAndFeel();
            Project project = null;
            Path projectFile = null;
            String notice = null;
            if (args.length > 0) {
                Path candidate = Path.of(args[0]).toAbsolutePath();
                if (Files.isRegularFile(candidate)) {
                    try {
                        project = ProjectStore.load(candidate);
                        projectFile = candidate;
                    } catch (Exception ex) {
                        notice = "Could not open " + candidate.getFileName() + ": " + ex.getMessage()
                                + "\nThe bundled starter project was loaded instead.";
                    }
                } else {
                    notice = "File not found: " + candidate + "\nThe bundled starter project was loaded instead.";
                }
            }
            if (project == null) {
                try {
                    project = SampleLibrary.starterProject();
                } catch (Exception ex) {
                    notice = "Bundled samples could not be loaded: " + ex.getMessage();
                    project = new Project("Untitled project");
                    project.addCollection("My workspace");
                }
            }
            EnchainerApp app = new EnchainerApp(project, projectFile);
            app.setIconImage(appIcon());
            app.setVisible(true);
            if (notice != null) {
                app.setStatus(notice.replace('\n', ' '));
                JOptionPane.showMessageDialog(app, notice, "Enchainer", JOptionPane.WARNING_MESSAGE);
            }
        });
    }

    private static BufferedImage appIcon() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Icons.logo(64).paintIcon(null, g, 0, 0);
        } finally {
            g.dispose();
        }
        return image;
    }
}
