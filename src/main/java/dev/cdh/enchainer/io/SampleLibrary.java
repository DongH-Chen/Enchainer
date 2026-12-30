package dev.cdh.enchainer.io;

import dev.cdh.enchainer.model.Project;
import dev.cdh.enchainer.model.RnaStructure;
import dev.cdh.enchainer.model.StructureCollection;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Built-in starter collection. All data is bundled; no network is required. */
public final class SampleLibrary {

    private SampleLibrary() {
    }

    public static Project starterProject() {
        Project project = new Project("Enchainer samples");
        StructureCollection starters = project.addCollection("Starter collection");

        starters.add(sample("trna_cloverleaf.vienna", "tRNA-Phe · cloverleaf",
                "Classic cloverleaf fold of yeast tRNA-Phe (76 nt) with acceptor, D, anticodon and T arms."));
        starters.add(sample("four_way_junction.vienna", "Four-way junction · designed",
                "Synthetic 62 nt outer stem enclosing three hairpins around a four-way junction."));
        starters.add(sample("branched_rna.vienna", "Branched RNA · two-level junction",
                "Synthetic 64 nt RNA with nested junctions, useful for trying region styles and layout."));
        starters.add(sample("pseudoknot_demo.vienna", "Pseudoknot · designed",
                "Synthetic 59 nt example with crossing stems. A dashed overlay shows the non-tree pairs."));
        starters.add(sample("hairpin_internal_loop.bpseq", "Hairpin with internal loop · BPSEQ",
                "Synthetic 29 nt BPSEQ sample with a 3x3 internal loop between two stems."));
        starters.add(sample("1ehz.pdb", "1EHZ · tRNA-Phe from PDB",
                "RNA residues extracted from the 1EHZ PDB entry. Base pairs are inferred from base geometry."));

        // Ready for the user's own imports; deliberately left empty.
        project.addCollection("My workspace");
        return project;
    }

    private static RnaStructure sample(String resource, String displayName, String description) {
        String text = resource("/samples/" + resource, resource);
        List<RnaStructure> parsed = StructureParser.parse(text, resource, resource);
        RnaStructure s = parsed.getFirst();
        s.setName(displayName);
        s.setDescription(description);
        s.setSourcePath("Bundled sample: " + resource);
        return s;
    }

    private static String resource(String path, String label) {
        try (InputStream in = SampleLibrary.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing bundled sample: " + label);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Could not read bundled sample: " + label, ex);
        }
    }
}
