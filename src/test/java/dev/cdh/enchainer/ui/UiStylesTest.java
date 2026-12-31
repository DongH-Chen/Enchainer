package dev.cdh.enchainer.ui;

import com.formdev.flatlaf.FlatClientProperties;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies that FlatLaf client-property styles are loaded from the external properties resource. */
class UiStylesTest {

    @Test
    void buttonFactoriesUseStylesFromExternalProperties() throws Exception {
        Properties styles = loadStyles();

        assertStyle(styles, "button.primary.style", Ui.primaryButton("Primary", null, null));
        assertStyle(styles, "button.secondary.style", Ui.secondaryButton("Secondary", null, null));
        assertStyle(styles, "button.soft.style", Ui.softButton("Soft", null, null));
        assertStyle(styles, "button.icon.style", Ui.iconButton("plus", "Add", null));
    }

    @Test
    void applyStyleUsesANamedResourceStyleForAnyComponent() throws Exception {
        Properties styles = loadStyles();
        JComponent component = new JLabel("Component");

        JComponent returned = Ui.applyStyle(component, "button.secondary.style");

        assertSame(component, returned);
        assertStyle(styles, "button.secondary.style", component);
    }

    @Test
    void missingStyleFailsWithTheStyleKeyAndResourceName() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> Ui.applyStyle(new JLabel("Component"), "button.missing.style"));

        assertTrue(error.getMessage().contains("button.missing.style"));
        assertTrue(error.getMessage().contains("/ui-styles.properties"));
    }

    private static Properties loadStyles() throws Exception {
        Properties styles = new Properties();
        try (InputStream in = UiStylesTest.class.getResourceAsStream("/ui-styles.properties")) {
            assertTrue(in != null, "ui-styles.properties must be packaged as a resource");
            styles.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        assertEquals(4, styles.size(), "every shared button style should live in ui-styles.properties");
        return styles;
    }

    private static void assertStyle(Properties styles, String key, JComponent component) {
        String expected = styles.getProperty(key);
        assertTrue(expected != null && !expected.isBlank(), "missing test fixture for " + key);
        assertEquals(expected.trim(), component.getClientProperty(FlatClientProperties.STYLE));
    }
}
