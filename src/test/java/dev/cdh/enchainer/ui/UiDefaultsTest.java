package dev.cdh.enchainer.ui;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import javax.swing.UIManager;
import java.awt.GraphicsEnvironment;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies that UIManager defaults are loaded from the external properties resource. */
class UiDefaultsTest {

    @Test
    void propertiesResourceDrivesUIManagerDefaultsAndLocalizedButtons() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Swing look-and-feel tests need a display-capable toolkit");
        I18n.Language original = I18n.language();
        Locale originalLocale = Locale.getDefault();
        try {
            I18n.setLanguage(I18n.Language.ENGLISH);
            Ui.setupLookAndFeel();

            assertEquals(Ui.BG, UIManager.getColor("Panel.background"));
            assertEquals(Ui.SURFACE, UIManager.getColor("Tree.background"));
            assertEquals(Ui.TEXT, UIManager.getColor("Label.foreground"));
            assertEquals(30, UIManager.get("Tree.rowHeight"));
            assertEquals(12, UIManager.get("Component.arc"));
            assertEquals(Boolean.FALSE, UIManager.get("Tree.paintLines"));
            assertEquals(Boolean.TRUE, UIManager.get("Tree.showsRootHandles"));
            assertEquals("plain", UIManager.getString("SplitPaneDivider.style"));
            assertNotNull(UIManager.getFont("defaultFont"));
            assertEquals(-1, UIManager.getFont("FileChooser.font").canDisplayUpTo("中文"));
            assertEquals(-1, UIManager.getFont("PopupMenu.font").canDisplayUpTo("中文"));
            assertEquals("OK", UIManager.getString("OptionPane.okButtonText"));
            assertEquals("Cancel", UIManager.getString("OptionPane.cancelButtonText"));
            assertEquals("Yes", UIManager.getString("OptionPane.yesButtonText"));
            assertEquals("No", UIManager.getString("OptionPane.noButtonText"));

            I18n.setLanguage(I18n.Language.CHINESE);
            Ui.applyLanguageDefaults();
            assertEquals("确定", UIManager.getString("OptionPane.okButtonText"));
            assertEquals("取消", UIManager.getString("OptionPane.cancelButtonText"));
            assertEquals("是", UIManager.getString("OptionPane.yesButtonText"));
            assertEquals("否", UIManager.getString("OptionPane.noButtonText"));
        } finally {
            I18n.setLanguage(original);
            Locale.setDefault(originalLocale);
            Ui.applyLanguageDefaults();
        }
    }

    @Test
    void propertiesResourceExistsAndHasNoLiteralFontObjects() throws Exception {
        Properties properties = new Properties();
        try (InputStream in = UiDefaultsTest.class.getResourceAsStream("/ui-defaults.properties")) {
            assertNotNull(in, "ui-defaults.properties must be packaged as a resource");
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        assertEquals("@defaultFont", properties.getProperty("defaultFont"));
        assertEquals("@defaultFont", properties.getProperty("FileChooser.font"));
        assertEquals("#0F766E", properties.getProperty("TabbedPane.underlineColor"));
        assertEquals("确定", properties.getProperty("OptionPane.okButtonText.zh"));
        assertTrue(properties.stringPropertyNames().size() > 60, "all UI defaults should live in the properties file");
    }
}
