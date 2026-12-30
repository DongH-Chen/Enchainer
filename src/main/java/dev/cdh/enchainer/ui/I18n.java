package dev.cdh.enchainer.ui;

import dev.cdh.enchainer.model.StructureStats;

import java.util.Locale;

/**
 * Tiny runtime translation helper. Each call site passes the English and
 * Chinese text side by side, which keeps both languages next to the widget
 * that uses them and makes missing translations obvious during review.
 */
public final class I18n {
    public enum Language {
        ENGLISH("English", Locale.ENGLISH),
        CHINESE("中文", Locale.SIMPLIFIED_CHINESE);

        private final String label;
        private final Locale locale;

        Language(String label, Locale locale) {
            this.label = label;
            this.locale = locale;
        }

        public String label() {
            return label;
        }

        public Locale locale() {
            return locale;
        }
    }

    private static Language language = defaultLanguage();

    private I18n() {
    }

    private static Language defaultLanguage() {
        String code = Locale.getDefault().getLanguage();
        return "zh".equalsIgnoreCase(code) ? Language.CHINESE : Language.ENGLISH;
    }

    public static Language language() {
        return language;
    }

    public static void setLanguage(Language next) {
        if (next != null) language = next;
    }

    public static boolean isChinese() {
        return language == Language.CHINESE;
    }

    /** Returns the Chinese text in Chinese mode, otherwise the English text. */
    public static String tr(String english, String chinese) {
        return language == Language.CHINESE ? chinese : english;
    }

    /** Localized compact statistics line used by the canvas header and status messages. */
    public static String statsSummary(StructureStats stats) {
        if (language == Language.ENGLISH) return stats.summary();
        return stats.length + " nt  ·  " + stats.pairCount + " bp  ·  " + stats.helixCount + " 个螺旋  ·  "
                + stats.junctionCount + " 个连接区"
                + (stats.pseudoknotCount > 0 ? "  ·  " + stats.pseudoknotCount + " 个假结配对" : "");
    }

    /** Localized display name of a structural junction type. */
    public static String junctionType(String type) {
        if (type == null) return "";
        return switch (type) {
            case "Exterior loop" -> tr("Exterior loop", "外部环");
            case "Apical loop" -> tr("Apical loop", "顶端发夹环");
            case "Bulge" -> tr("Bulge", "凸环");
            case "Internal loop" -> tr("Internal loop", "内环");
            case "3-way junction" -> tr("3-way junction", "三路连接区");
            case "4-way junction" -> tr("4-way junction", "四路连接区");
            default -> {
                String suffix = "-way junction";
                if (type.endsWith(suffix)) yield tr(type, type.substring(0, type.length() - suffix.length()) + "路连接区");
                yield type;
            }
        };
    }
}
