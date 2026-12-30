package dev.cdh.enchainer.io;

import dev.cdh.enchainer.model.LayoutModel;
import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureCollection;
import dev.cdh.enchainer.model.StylePatch;
import dev.cdh.enchainer.model.Theme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProjectStoreTest {

    @Test
    void jsonRoundTripsNestedValuesEscapesAndUnicode() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("text", "quote \" slash \\ newline\n tab\t unicode \u4e2d\u6587");
        value.put("list", List.of(1L, 2.5, true, false));
        value.put("empty", List.of());
        String encoded = Json.stringify(value, true);
        Map<String, Object> decoded = Json.object(Json.parse(encoded));
        assertEquals(value.get("text"), decoded.get("text"));
        assertEquals(-1L, Json.integer(decoded, "listSize", -1));
        List<Object> list = Json.array(decoded.get("list"));
        assertEquals(1L, list.get(0));
        assertEquals(2.5, (Double) list.get(1), 1e-12);
        assertEquals(Boolean.TRUE, list.get(2));
        assertTrue(Json.array(decoded.get("empty")).isEmpty());
        assertEquals("fallback", Json.string(decoded, "missing", "fallback"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\": }"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("[1,2"));
        assertThrows(IllegalArgumentException.class, () -> Json.parse("{\"a\": 1} trailing"));
        assertEquals("中文", Json.parse("\"\\u4e2d\\u6587\""));
    }

    @Test
    void projectSavesAndLoadsCollectionsThemesLayoutsAndCrossingPairs(@TempDir Path dir) throws Exception {
        Project project = SampleLibrary.starterProject();
        project.setName("Round-trip project");
        StructureCollection starters = project.collections().get(0);
        RnaStructure trna = starters.structures().get(0);
        trna.recordThemeUndo();
        Theme theme = trna.theme().copy();
        theme.setOverride("R:0", new StylePatch().withFill(Color.RED).withLineWidth(2.9));
        theme.applyGlobal(new StylePatch().withDetail(4));
        theme.setNumberEvery(5);
        trna.setTheme(theme);
        LayoutModel model = trna.layoutModel().copy();
        model.setHelixAngle(1, 37.5);
        model.setJunctionAngle(1, -12.25);
        model.setJunctionScale(2, 1.375);
        trna.setLayoutModel(model);

        StructureCollection extra = project.addCollection("Extra \"quoted\" collection");
        RnaStructure crossing = RnaStructure.create("Crossing", "GGGGAAAACCCCUUUU", "((((....))))....");
        extra.add(crossing);
        RnaStructure pseudo = RnaStructure.create("Pseudo", "ABCDEFGHIJKLMNOP", "([)]............");
        extra.add(pseudo);

        Path file = dir.resolve("roundtrip.enchainer");
        ProjectStore.save(file, project);
        String text = Files.readString(file);
        assertTrue(text.contains("\"format\": \"enchainer-project\""));
        assertTrue(text.contains("Crossing"));

        Project loaded = ProjectStore.load(file);
        assertEquals("Round-trip project", loaded.name());
        assertEquals(project.collections().size(), loaded.collections().size());
        assertEquals(project.structureCount(), loaded.structureCount());
        StructureCollection loadedStarters = loaded.collections().get(0);
        assertEquals("Starter collection", loadedStarters.name());
        RnaStructure loadedTrna = loadedStarters.structures().get(0);
        assertEquals(trna.name(), loadedTrna.name());
        assertEquals(trna.sequence(), loadedTrna.sequence());
        assertEquals(trna.bracket(), loadedTrna.bracket());
        assertEquals(trna.description(), loadedTrna.description());
        assertEquals(trna.sourceFormat(), loadedTrna.sourceFormat());
        assertEquals(trna.sourcePath(), loadedTrna.sourcePath());
        assertEquals(trna.index().helices().size(), loadedTrna.index().helices().size());
        assertEquals(trna.index().junctions().size(), loadedTrna.index().junctions().size());
        assertEquals(Color.RED, loadedTrna.theme().resolveResidue(loadedTrna.index(), 0).fill());
        assertEquals(2.9, loadedTrna.theme().resolveResidue(loadedTrna.index(), 0).lineWidth(), 1e-9);
        assertEquals(4, loadedTrna.theme().resolveResidue(loadedTrna.index(), 0).detail());
        assertEquals(5, loadedTrna.theme().numberEvery());
        assertEquals("Enchainer", loadedTrna.theme().presetName());
        assertEquals(37.5, loadedTrna.layoutModel().helixAngle(1), 1e-9);
        assertEquals(-12.25, loadedTrna.layoutModel().junctionAngle(1), 1e-9);
        assertEquals(1.375, loadedTrna.layoutModel().junctionScale(2), 1e-9);
        assertEquals(0, loadedTrna.layoutModel().helixAngle(0), 1e-9);

        StructureCollection loadedExtra = loaded.collections().get(2);
        assertEquals("Extra \"quoted\" collection", loadedExtra.name());
        assertEquals(2, loadedExtra.structures().size());
        assertEquals("((((....))))....", loadedExtra.structures().get(0).bracket());
        RnaStructure loadedPseudo = loadedExtra.structures().get(1);
        assertEquals(1, loadedPseudo.index().pseudoknotPairs().size());
        assertEquals(1, loadedPseudo.index().normalPairs().size());
        assertEquals(2, loadedPseudo.index().allPairs().size());
    }

    @Test
    void malformedOrForeignFilesAreRejected(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("broken.enchainer");
        Files.writeString(file, "{ not json");
        assertThrows(java.io.IOException.class, () -> ProjectStore.load(file));
        Files.writeString(file, "{\"format\":\"something-else\",\"version\":1,\"collections\":[]}");
        assertThrows(java.io.IOException.class, () -> ProjectStore.load(file));
        Files.writeString(file, "{\"format\":\"enchainer-project\",\"version\":999,\"collections\":[]}");
        assertThrows(java.io.IOException.class, () -> ProjectStore.load(file));
    }

    @Test
    void minimalProjectCanHaveNoCollections() {
        Project p = new Project("Empty");
        Project roundTrip = ProjectStore.fromMap(ProjectStore.toMap(p));
        assertEquals("Empty", roundTrip.name());
        assertTrue(roundTrip.collections().isEmpty());
    }

    @Test
    void colorParserAcceptsHexAndRejectsGarbage() {
        assertEquals(new Color(0x12ABEF), ProjectStore.parseColor("#12ABEF", null));
        assertEquals(new Color(0x12ABEF), ProjectStore.parseColor("0x12ABEF", null));
        assertEquals(Color.WHITE, ProjectStore.parseColor("", Color.WHITE));
        assertThrows(IllegalArgumentException.class, () -> ProjectStore.parseColor("reddish", null));
    }
}
