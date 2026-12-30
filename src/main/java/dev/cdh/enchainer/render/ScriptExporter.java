package dev.cdh.enchainer.render;

import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureStats;

/** Writes a compact Enchainer script for the current base-pair layout. */
public final class ScriptExporter {
    private ScriptExporter() {
    }

    public static String toScript(RnaStructure structure) {
        StructureStats stats = StructureStats.of(structure);
        return "import dev.cdh.enchainer.script.*\n\n" +
                "// Exported by Enchainer. Structure: " + safeComment(structure.name()) + '\n' +
                "// " + stats.summary() + '\n' +
                "enchainer {\n" +
                "    structure {\n" +
                "        sequence = \"" + structure.sequence() + "\"\n" +
                "        bracket = \"" + structure.bracket() + "\"\n" +
                "    }\n" +
                "    theme {\n" +
                "        detail = " + (structure.theme().defaults().detail == null ? 5 : structure.theme().defaults().detail) + "\n" +
                "    }\n" +
                "}\n";
    }

    private static String safeComment(String text) {
        return text == null ? "" : text.replace('\n', ' ').replace('\r', ' ');
    }
}
