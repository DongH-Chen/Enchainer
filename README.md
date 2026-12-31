# Enchainer

English | [简体中文](README.zh-CN.md)

Enchainer is a desktop workbench for RNA secondary structure (RNA 2D), built with **Java 25 + Swing + FlatLaf**. It brings project management, structure-file import, automatic layout, interactive style editing, structural analysis and vector export together in one application.

The project does not use JavaFX and pulls in no additional JSON, HTTP, charting or drawing libraries: **FlatLaf 3.8 is the only third-party runtime dependency**, and JUnit 5 is used only for tests. The canvas, icons, theme palettes, structure parsers, automatic layout, SVG export and project-file I/O are all implemented in this repository.

![Enchainer main window](docs/screenshots/main.png)

## Key features

| Area | What is implemented |
| --- | --- |
| Projects and collections | One project can contain multiple collections; a tree view, structure counts, search by name or sequence, create/rename/duplicate/delete, and copying a theme across an entire collection |
| Structure import | Batch import of Vienna / dot-bracket, BPSEQ, CT, Stockholm, PDB, Enchainer `.ench` scripts and FASTA; import a whole folder as multiple collections grouped by subdirectory; import errors are summarized per file |
| RNA 2D parsing | Extended dot-bracket notation (`()`, `[]`, `{}`, `<>`, `A–Z/a–z`), crossing-pair detection, maximum noncrossing subtree, helix and junction classification, and direct assignment of unpaired residues |
| Automatic layout | Unpaired residues and child helices are distributed around a junction's circumference in sequence order; apical and internal loops use the full circle except for the parent helix entrance, with compact radii derived from local geometric constraints; deterministic, no residue overlap, and supports multilevel nesting |
| Pseudoknot display | The largest noncrossing backbone selected from crossing pairs enters the layout tree; the remaining crossing pairs are drawn as an overlay of directed dashed curves |
| Canvas interaction | Cursor-centered wheel zoom; in **Select** mode, left-drag box-selects multiple residues and Shift-drag adds them to the current selection; in **Move** mode, left-drag pans the whole canvas; right-click has no action; Fit and 1:1; hover shows residue, pair and region information; repeated clicks on a residue step from residue → base pair → helix → branch; Shift multi-select; forced selection type (Auto / Residue / Base pair / Helix / Junction / Branch) |
| Layout editing | The Move tool pans the canvas with left-drag; the Layout panel offers ±15° rotation buttons, a 50%–250% ring-size slider, reset branch and reset all manual layout; layout undo/redo is independent of theme history |
| Themes and styles | 5 theme presets (Enchainer, Botanical, Midnight, Blueprint, Slate & Ink); Fill / Outline / Backbone / Base pair / Label colors; line width, base-pair line width, residue size and label font size; Detail levels 1–5; selection-scoped and whole-structure styling; per-object overrides and resets for selected objects |
| Interface language | Chinese / English interface; switch at any time from the **Language** menu on the right of the menu bar without losing the current project, selection, view or panel state; follows the system locale by default; the interface, popup menus and file chooser use a font that supports Chinese |
| Undo / redo | Each structure has independent theme (Ctrl+Z / Ctrl+Y) and layout (Ctrl+Alt+Z / Ctrl+Alt+Y) undo stacks, each keeping the last 100 steps; the two histories never affect each other |
| Analysis panel | Residue count, base-pair count, helix count, junction count and pseudoknot-pair count; A/C/G/U composition bars; G-C / A-U / G-U / other pair classification; junction list (type, unpaired-residue count, child-helix count) and helix list (pair count, residue-number range, pair composition); clicking an entry selects the corresponding region on the canvas |
| Dot-bracket editing | A Bracket editor panel that is hidden by default and can be opened at any time; edit the sequence and dot-bracket notation together, validate in real time, and rebuild the layout on Apply; copy and restore are supported, and errors on Apply never corrupt the original structure |
| Export | Editable SVG (title, statistics, backbone, residue circles and letters, numbering, base-pair rungs, dashed pseudoknot arcs); native `.enchainer` project (JSON with theme, per-region overrides and manual layout); Enchainer `.ench` script |

### Screenshots

| Bracket editor open | Analysis panel |
| --- | --- |
| ![Bracket editor](docs/screenshots/bracket-editor.png) | ![Analysis panel](docs/screenshots/analysis.png) |

| Local style editing after selecting a helix | Midnight theme with a branch selected |
| --- | --- |
| ![Local style editing](docs/screenshots/selection-style.png) | ![Midnight](docs/screenshots/midnight.png) |

More screenshots and notes are in [docs/README.md](docs/README.md).

## Running

Requirements: **JDK 25 or later** (Java 25 is the project's compile and runtime baseline). The repository includes the Gradle Wrapper, so you do not need to install Gradle or Maven separately.

```powershell
# Run directly
.\gradlew.bat run

# Build a single-file executable package
.\gradlew.bat jar
java -jar build\libs\Enchainer-1.0.0-exec.jar

# Build an installation directory with launch scripts
.\gradlew.bat installDist
.\build\install\Enchainer\bin\Enchainer.bat

# Open a native project directly
java -jar build\libs\Enchainer-1.0.0-exec.jar .\my-project.enchainer
```

On first launch, Enchainer loads the built-in **Starter collection** (6 examples, no network required) and an empty **My workspace**:

- `tRNA-Phe · cloverleaf`: yeast tRNA-Phe cloverleaf structure (76 nt, 21 bp, 4 helices / 5 junctions / one four-way junction).
- `Four-way junction · designed`: a 62 nt four-way junction designed for Enchainer, with three hairpins inside the outer stem.
- `Branched RNA · two-level junction`: a 64 nt two-level branching example designed for Enchainer, useful for trying region styles and layouts.
- `Pseudoknot · designed`: a 59 nt crossing-pair example designed for Enchainer that demonstrates the pseudoknot overlay.
- `Hairpin with internal loop · BPSEQ`: a 29 nt BPSEQ example designed for Enchainer with a 3×3 internal loop.
- `1EHZ · tRNA-Phe from PDB`: a 2D draft extracted from RCSB PDB entry 1EHZ, with base pairs inferred from geometric rules.

## Quick start

1. **Pick a structure.** Click any structure in the Project tree on the left. On startup, the tRNA-Phe cloverleaf opens by default; click a Collection to make it the target for new or imported structures.
2. **Explore the structure.** Hover over a residue and the status bar shows its residue number, base and containing object. The wheel zooms around the pointer. In **Select** mode, drag a rectangle to select multiple bases (Shift-drag adds them to the current selection). Switch to **Move** and left-drag to pan the whole canvas. Fit and 1:1 are on the canvas toolbar.
3. **Select objects.** Click a residue to select it; click the same residue again to step up to the base pair, helix and branch. For paired residues the click sequence is `R → P → H → BR`; for an unpaired residue in a four-way junction it is `R → J → BR`. Shift-click adds multiple objects to the selection; Inspector edits then apply only to the current selection.
4. **Change styles.** Use the **Style** tab on the right. With nothing selected you edit the whole structure; with a selection you edit that selection (for example, a branch expands to all helices and junctions in its subtree). Click a swatch to open the preset palette and a custom color picker. `Reset whole theme` and `Reset selection style` restore the preset baseline.
5. **Switch themes.** Choose a preset at the top of Style and click Apply. A preset always applies to the whole structure, including the background color, palette, white residue-label color and geometry defaults.
6. **Adjust the layout.** Select a helix, junction, residue or branch, then use the **Layout** tab: its ±15° buttons rotate the selection around its parent, and its ring-size slider scales a junction (100% is the automatic radius, adjustable from 50% to 250%). Use the reset controls for individual objects or `Reset manual layout` / Ctrl+L to return to the automatic layout and fit the view. Switch the canvas toolbar from **Select** to **Move** when you want to drag the canvas with the left mouse button.
7. **Edit pairing.** Click **Bracket editor** at the right of the canvas toolbar (or press Ctrl+Shift+B) to open the bottom editor. After changing the sequence or dot-bracket notation, click **Apply pairing**. Sequence length, bracket pairing and invalid characters are validated before applying; on success the layout is rebuilt for the new structure and fitted automatically.
8. **Save and export.** Ctrl+S saves the `.enchainer` project (including all collections, theme overrides, manual rotations and pseudoknot information). Ctrl+E exports the current diagram as SVG; the save icon on the canvas toolbar exports an Enchainer `.ench` script.
9. **Import.** Use Import at the top to import one or more structure files; the folder button on the left imports an entire directory as collections grouped by subdirectory. For text files with unknown extensions, the importer detects the format from its content.
10. **Change language.** The **Language** menu on the right of the menu bar offers **中文** and **English**. Switching rebuilds the interface text without clearing the current project, selection, manual layout or undo history; Chinese text in JFileChooser dialogs and other popup windows is displayed with the same Chinese-capable font.

### Keyboard shortcuts

| Shortcut | Action |
| --- | --- |
| Ctrl+N / Ctrl+Shift+N | New structure / new collection |
| Ctrl+O / Ctrl+S / Ctrl+Shift+S | Open project / save / save as |
| Ctrl+Alt+N | New project |
| Ctrl+I | Import structure files |
| Ctrl+E | Export SVG |
| Ctrl+Z / Ctrl+Y | Undo / redo theme edits |
| Ctrl+Alt+Z / Ctrl+Alt+Y | Undo / redo layout moves |
| Ctrl+L | Reset manual layout |
| Ctrl+Shift+B | Show/hide Bracket editor |
| Ctrl+= / Ctrl+- / Ctrl+0 / Ctrl+1 | Zoom in / zoom out / fit to window / 100% |
| F1 | Open the built-in quick start |

## File formats

| Format | Extensions | Notes |
| --- | --- | --- |
| Vienna / dot-bracket | `.vienna`, `.dbn` | Supports one or more `>` records; the dot-bracket line after the last sequence provides the pairing; extended and letter brackets are supported. `T` in the sequence is normalized to `U`. |
| BPSEQ | `.bpseq` | `index base partner-index`, where a partner index of 0 means unpaired; comments and blank lines are allowed. |
| CT | `.ct` | Skips the header line and reads six columns: `i base prev next partner natural`; non-contiguous numbering is supported. |
| Stockholm | `.stockholm`, `.sto`, `.stk` | Each `//` block becomes one structure; `#=GC RF` is preferred, falling back to the first sequence as the consensus; `#=GC SS_cons` provides the structure; sequence gaps are removed column by column. |
| PDB | `.pdb`, `.ent` | Reads RNA residues from the first model and recognizes common modified nucleotides and DNA names; infers noncrossing base pairs from base geometry. |
| Enchainer script | `.ench` | Parses `structure { sequence = "..."; bracket = "..." }`; also supports an optional `name = "..."`; when sequence is missing, the sequence is padded with `N`. |
| FASTA | `.fasta`, `.fa`, `.fna` | Imports the sequence only, with all positions initially unpaired (`.`). |
| Native project | `.enchainer` | UTF-8, pretty-printed JSON; contains all collections, structures, themes (defaults and overrides), manual layouts, source paths and more. |

Example Enchainer script:

```text
import dev.cdh.enchainer.script.*

enchainer {
    structure {
        sequence = "GCGAAACGC"
        bracket = "(((...)))"
    }
    theme {
        detail = 5
    }
}
```

For text files with no recognized extension, the content is sniffed (Stockholm markers, PDB ATOM/HETATM records, BPSEQ/CT line patterns, Enchainer scripts, Vienna headers, etc.).

## Automatic layout algorithm

The layout engine lives in `dev.cdh.enchainer.layout.LayoutEngine`. Its goal is to produce a deterministic, residue-overlap-free 2D diagram for any valid secondary structure without a constraint solver or external libraries.

1. **Structure decomposition.** Consecutive stacked base pairs are merged into helices according to nesting. Unpaired residues inside a helix, between helices or outside them form junctions. J0 is the exterior junction, and each helix end creates a junction on its inner side. The junction type is determined by the number of child helices and the distribution of unpaired residues: Apical loop, Bulge, Internal loop, 3-way, 4-way, etc.
2. **Pseudoknot backbone.** The maximum-cardinality noncrossing subset of all pairs forms the layout tree, and the remaining crossing pairs become a dashed overlay. Consequently, of two crossing stems one complete stem is kept as a regular helix instead of turning every pair into an arc.
3. **Recursive placement.** Each junction is laid out on a circle. Its directly owned unpaired residues and child-helix ports occupy angular slots in sequence order: each unpaired residue takes one slot of equal width, and each child helix takes `PORT_UNITS` slots. Apical loops (hairpins) and internal loops are no longer squeezed into a wedge by child helices; instead they use the full circle minus a small arc for the parent helix entrance. Small loops therefore stay round and compact, and the distance between loops is determined by helix length.
4. **Radius constraints.** A junction's radius is the smallest value that satisfies all of the following: (a) all unpaired-residue centers on the loop are at least `MIN_RESIDUE_SPACING` apart; (b) endpoints of each child helix's first base pair, endpoints of the parent helix's closing base pair, and the residues above obey the same minimum spacing; (c) the minimum circle radius is `MIN_LOOP_RADIUS`. The candidate radius is found by binary search. Constants such as `STEP = 13` and `HALF_RUNG = 8.5` follow typical proportions in publication figures while retaining the minimum spacing used for overlap checks.
5. **Helix geometry.** A helix extends radially along its port direction, with each base pair perpendicular to the helix axis and stacking separated by `STEP`. The first base pair is `OUTER_GAP × STEP` from the parent junction center, and the child junction center is `INNER_GAP × STEP + child loop radius` beyond the helix's inner end, so base-pair rungs and loop backbones never cut through each other.
6. **Determinism.** The same structure and the same manual-rotation model always produce the same layout; no random numbers are involved.

The automatic layout tests verify on every built-in example that the distance between any two residue centers is at least the minimum threshold, every regular base pair has distance `2 × HALF_RUNG`, and all coordinates are finite and within the bounding box.

Manual layout stores only deltas relative to the automatic layout: helix branch angle (around the parent junction), overall angle of a junction's child branches (around its own center), and a junction ring's radius scale (`junctionScale`, with 1.0 being the automatic radius). After editing the dot-bracket notation, any manual adjustments whose helix/junction IDs still exist are therefore reused naturally; resetting the manual layout returns to the automatic layout for the new structure.

## Theme model

Style resolution merges in this order: global defaults → region (`H:<id>` / `J:<id>`) → finer object (`P:<left>` / `R:<index>`) → selected-object overrides:

- `H:<id>`: fill/outline, backbone line, base-pair lines, labels and other properties of all residues in a helix.
- `J:<id>`: directly owned unpaired residues of a junction and the loop backbone.
- `P:<left>`: line color/width of one base pair (`left` is the 0-based index of the pair's left residue).
- `R:<index>`: fill, outline, label, size and other properties of a single residue.

Editing a global property (with no object selected) sets it as the new default and clears the same property from all regional overrides, so a whole-structure edit never leaves some regions out of date. Default and preset residue labels are white. Changing Fill (without a separate Label change) still automatically chooses a sufficiently contrasting Label color for the new fill; Label can still be overridden separately afterwards.

Detail levels: `1` minimal (small dots, no rungs, no text), `2` clean (circles + thin rungs, no text), `3` letters, `4` letters + numbers, `5` full. Numbering is shown according to the theme's `numberEvery` value (default 10); the first and last residues are always shown as well.

Themes and layouts use separate `StateHistory` instances (limit 100 each). Project files persist only the final Theme and LayoutModel, not the undo stacks.

## Interface defaults (UIManager)

`Ui.setupLookAndFeel()` no longer hardcodes `UIManager.put(...)` entries. Instead, at runtime it reads
`src/main/resources/ui-defaults.properties` from the classpath and injects the values into `UIManager`. Values are parsed automatically by type:

- `#RRGGBB` is parsed as a `Color`, integers as `Integer`, and `true/false` as `Boolean`; everything else stays a string.
- `@defaultFont`, `@font` and `@font:<size>` resolve to the runtime-selected interface font that supports Chinese; `font:<family>,<style>,<size>` is also supported.
- Keys with a `.zh` suffix, such as `OptionPane.okButtonText.zh`, override the base key only in Chinese mode and are never injected directly into `UIManager`.

Editing the properties file adjusts Swing defaults for trees, tabs, scroll bars, dividers, dialogs, fonts and localized buttons without changing `Ui.java`.

### Button client-property styles

The FlatLaf style strings applied by the button factories in `Ui.java` live in `src/main/resources/ui-styles.properties`. The file is read once at startup, and each value is passed verbatim to `FlatClientProperties.STYLE`:

- `button.primary.style`: filled accent button for the main action in a region
- `button.secondary.style`: white bordered button for regular actions
- `button.soft.style`: light accent button used in the project panel
- `button.icon.style`: borderless icon button

`Ui.applyStyle(component, key)` applies any named style from this file to a component. To adjust button colors, borders, margins or state colors, edit the properties file and restart the application; no Java code needs to be recompiled.

## Project structure

```text
src/main/java/dev/cdh/
├── Main.java                          Application entry point
└── enchainer/
    ├── model/                        RnaStructure, BracketNotation, Helix, Junction,
    │                                 StructureIndex, Theme/StylePatch, LayoutModel, StateHistory, etc.
    ├── io/                           StructureParser, PdbParser, Json, ProjectStore, SampleLibrary
    ├── layout/                       LayoutEngine, LayoutResult
    ├── render/                       VectorSink, GraphicsSink, SvgSink, DiagramRenderer,
    │                                 SvgExporter, ScriptExporter
    └── ui/                           EnchainerApp, CanvasPanel, ProjectPanel, InspectorPanel,
                                      BracketEditorPanel, dialogs, custom Icons, FlatLaf setup
src/main/resources/samples/           Built-in offline sample data
src/main/resources/ui-defaults.properties  UIManager defaults loaded at runtime
src/main/resources/ui-styles.properties    FlatLaf button styles loaded at runtime
src/test/java/                        Automated tests and off-screen UI snapshot tool
docs/screenshots/                     UI screenshots used by the README and docs
```

The canvas and SVG export share the same `DiagramRenderer` and `VectorSink` abstraction, so exported diagrams match the on-screen ones in geometry, colors, labels and pseudoknot arcs. Selection halos, hover feedback and marquee outlines are drawn only by the canvas layer and never appear in SVG.

## Testing and verification

```powershell
.\gradlew.bat test          # Run all automated tests
.\gradlew.bat snapshot      # Render the UI off-screen into build\snapshots for visual inspection
.\gradlew.bat build jar     # Full build and single-file package
```

Test coverage includes:

- Extended dot-bracket parsing and serialization, and selection of a noncrossing backbone from crossing pairs
- Topological invariants of structure decomposition (every residue belongs to exactly one region, a parent junction really contains its child helices, junction classification)
- All importers, format sniffing and invalid input
- Determinism of automatic layout, absence of residue overlap, base-pair geometry and the scope of manual rotation
- Local/global theme overrides, presets, contrast colors, deep copies, independent undo/redo and redo-clearing edge cases
- Native project JSON round trips (including quotes, Unicode, theme overrides, manual angles and pseudoknots)
- SVG XML validity, title escaping, label counts and dashed pseudoknot arcs; round-trip readability of exported Enchainer scripts
- Off-screen UI controller behavior: style editing, layout rotation, presets, resets, copying themes, dot-bracket changes and panel show/hide
- Synthetic mouse events: click-through selection escalation, Shift multi-select, click-empty-to-clear, forced selection mode, Select-mode box selection, Move-mode left-drag panning, right-button no-op and wheel zoom

The `snapshot` task needs no visible window and renders the main window, Bracket editor, style panel, Layout tab, Analysis tab, Midnight preset and every built-in structure in sequence. Without a display device, the graphics-related parts of `UiControllerTest` / `CanvasInteractionTest` are skipped through JUnit assumptions.

## Scope and limitations

- There is no embedded browser and no online RNACentral / Rfam lookup; all data comes from local files or built-in examples.
- There are no interactive online tutorials, video tutorials, Chimera/ChimeraX integration, experimental-data mapping or animations.
- PDB base pairing uses heuristics implemented in this project: glycosidic-bond distances, heavy-atom contacts and base-plane normal angles are cross-checked, then a noncrossing dynamic program selects the backbone. It is not a replacement for RNAView/DSSR; complex structures, noncanonical pairs or modified residues may lead to over- or under-prediction. Treat the result as a 2D draft and correct it in the Bracket editor where necessary.
- Pseudoknots use a "noncrossing backbone + overlay arcs" representation and do not re-solve global 2D coordinates for crossing pairs. Complex pseudoknots are therefore clear schematics rather than physically separated topological diagrams.
- `.ench` export covers the sequence, dot-bracket notation and global Detail setting; save fine-grained theme color overrides and manual layout in the `.enchainer` native project format.
- Automatic layout prioritizes determinism, reproducibility and testable residue-overlap avoidance; it does not aim to match any other tool pixel for pixel.

## Data sources and license

- The project source code is licensed under the MIT License; see [LICENSE](LICENSE).
- The built-in `trna_cloverleaf.vienna`, `four_way_junction.vienna`, `branched_rna.vienna`, `pseudoknot_demo.vienna` and `hairpin_internal_loop.bpseq` are sample data created or constructed for Enchainer.
- The PDB example is RCSB PDB entry [1EHZ](https://www.rcsb.org/structure/1EHZ), used only to demonstrate PDB import and 2D draft generation.
