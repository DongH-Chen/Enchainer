package dev.cdh.enchainer.ui;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.border.EmptyBorder;
import javax.swing.event.HyperlinkEvent;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.HeadlessException;
import java.io.IOException;
import java.net.URI;

/** Modeless help window with a quick start, shortcuts and format notes. */
public final class HelpDialog extends JDialog {
    private static HelpDialog instance;

    private HelpDialog(Frame owner, int tab) {
        super(owner, "Help & quick start · Enchainer", false);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(720, 560));
        setPreferredSize(new Dimension(840, 700));
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Ui.font(12, Font.BOLD));
        tabs.addTab("Quick start", page(quickStart()));
        tabs.addTab("Mouse & shortcuts", page(shortcuts()));
        tabs.addTab("Formats & scope", page(formats()));
        tabs.addTab("About", page(about()));
        tabs.setSelectedIndex(Math.max(0, Math.min(3, tab)));
        tabs.setBorder(new EmptyBorder(10, 12, 12, 12));
        setContentPane(tabs);
        getContentPane().setBackground(Ui.BG);
        setLocationRelativeTo(owner);
    }

    public static void showHelp(Frame owner, int tab) {
        if (instance != null && instance.isDisplayable()) {
            instance.setVisible(true);
            instance.toFront();
        } else {
            instance = new HelpDialog(owner, tab);
            instance.setVisible(true);
        }
    }

    private JScrollPane page(String html) {
        JEditorPane pane = new JEditorPane("text/html", html);
        pane.setEditable(false);
        pane.setBorder(new EmptyBorder(18, 22, 22, 22));
        pane.setBackground(Ui.SURFACE);
        pane.setCaretPosition(0);
        pane.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED && e.getURL() != null) {
                openUri(e.getURL().toString());
            }
        });
        JScrollPane scroll = new JScrollPane(pane);
        scroll.setBorder(BorderFactory.createLineBorder(Ui.BORDER, 1, true));
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        return scroll;
    }

    private static void openUri(String uri) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(uri));
        } catch (HeadlessException | IOException | IllegalArgumentException ignored) {
            // Browsing is best-effort only.
        }
    }

    private static String style() {
        return "<style>body{font-family:'Segoe UI',Arial,sans-serif;font-size:11pt;color:#1e293b;line-height:1.35;}"
                + "h1{font-size:20pt;color:#0f172a;margin-top:0;}h2{font-size:13pt;color:#0f766e;margin-top:20px;}"
                + "p,li{font-size:10.5pt;}code{font-family:Consolas,monospace;background:#f1f5f9;color:#0f766e;}"
                + "pre{font-family:Consolas,monospace;background:#f8fafc;border:1px solid #e2e8f0;padding:10px;}"
                + "table{border-collapse:collapse;}td,th{padding:5px 10px;border-bottom:1px solid #e2e8f0;text-align:left;}"
                + ".k{background:#e6f4f1;color:#0f5f58;font-weight:bold;padding:3px 7px;border-radius:6px;}"
                + ".muted{color:#64748b;}</style>";
    }

    private String quickStart() {
        return "<html><head>" + style() + "</head><body>"
                + "<h1>Quick start with Enchainer</h1>"
                + "<p class='muted'>A Java Swing / FlatLaf workbench for RNA secondary-structure 2D construction, styling and export.</p>"
                + "<h2>1 · Open a structure</h2>"
                + "<p>Pick a structure in the <b>Project</b> tree on the left. The Starter collection contains a tRNA cloverleaf, "
                + "a designed four-way junction, a two-level branched RNA, a pseudoknot example, an internal-loop BPSEQ hairpin and a PDB-derived draft. "
                + "Select a collection to make it the target for new or imported structures.</p>"
                + "<h2>2 · Explore the diagram</h2>"
                + "<ul><li>Hover a residue to see its partner, helix and junction in the status bar.</li>"
                + "<li>Click a residue to select it. Click the same residue again to climb: residue → base pair → helix → branch.</li>"
                + "<li>Shift-click adds another object to the selection.</li>"
                + "<li>Wheel zooms around the pointer. Drag on empty canvas for a zoom window. Right-drag pans.</li></ul>"
                + "<h2>3 · Restyle a region</h2>"
                + "<p>With nothing selected, the <b>Style</b> tab edits the whole structure. Select a helix, junction, residue, base pair or branch "
                + "and the tab switches to selection scope. Change colours, line widths, residue size, label size or detail level. "
                + "Pick a preset to apply it to the whole structure, or copy the current theme to every structure in its collection.</p>"
                + "<h2>4 · Refine the layout</h2>"
                + "<p>The automatic layout is generated for you. Switch the canvas from <b>Select</b> to <b>Move</b> and drag a helix branch around its parent junction. "
                + "Drag inside a loop to rotate all of its child branches. The <b>Layout</b> tab offers 15° steps and resets. "
                + "Layout moves and theme edits have separate undo histories.</p>"
                + "<h2>5 · Edit sequence & pairing</h2>"
                + "<p>Click <span class='k'>Bracket editor</span> in the canvas toolbar (or press <span class='k'>Ctrl+Shift+B</span>) to open the bottom "
                + "bracket-notation panel. It shows the sequence and its extended dot-bracket string. Edit either field and press "
                + "<span class='k'>Apply pairing</span>. Crossing pairs use additional bracket types, e.g. <code>([)]</code>, and are drawn as dashed arcs.</p>"
                + "<h2>6 · Save and export</h2>"
                + "<p><span class='k'>Ctrl+S</span> writes a native Enchainer project (<code>.enchainer</code>) with themes, layout moves, collections and all structures. "
                + "Export the current drawing as editable SVG or as an Enchainer script (<code>.ench</code>).</p>"
                + "</body></html>";
    }

    private String shortcuts() {
        return "<html><head>" + style() + "</head><body>"
                + "<h1>Canvas, mouse & shortcuts</h1>"
                + "<h2>Selection</h2>"
                + "<table><tr><th>Action</th><th>Result</th></tr>"
                + "<tr><td>Click a residue</td><td>Select residue; repeated clicks climb to pair, helix, junction, branch</td></tr>"
                + "<tr><td>Shift-click</td><td>Add/remove a whole object from the selection</td></tr>"
                + "<tr><td>Selection mode dropdown</td><td>Force clicks to select Residue, Base pair, Helix, Junction or Branch</td></tr>"
                + "<tr><td>Click empty canvas</td><td>Clear selection</td></tr></table>"
                + "<h2>View</h2>"
                + "<table><tr><th>Action</th><th>Result</th></tr>"
                + "<tr><td>Mouse wheel</td><td>Zoom around pointer</td></tr>"
                + "<tr><td>Left-drag on empty canvas</td><td>Rubber-band zoom window</td></tr>"
                + "<tr><td>Right-drag or middle-drag</td><td>Pan</td></tr>"
                + "<tr><td>Fit / 1:1 toolbar buttons</td><td>Fit structure or restore 100% zoom</td></tr></table>"
                + "<h2>Layout</h2>"
                + "<table><tr><th>Action</th><th>Result</th></tr>"
                + "<tr><td>Move mode + drag helix</td><td>Rotate that helix branch around its parent junction</td></tr>"
                + "<tr><td>Move mode + drag in a loop</td><td>Rotate the junction's child branches around its centre</td></tr>"
                + "<tr><td>Ctrl+Alt+Z / Ctrl+Alt+Y</td><td>Undo / redo layout moves</td></tr></table>"
                + "<h2>Keyboard</h2>"
                + "<table>"
                + "<tr><td><b>Ctrl+N</b></td><td>New structure</td><td><b>Ctrl+Shift+N</b></td><td>New collection</td></tr>"
                + "<tr><td><b>Ctrl+O</b></td><td>Open project</td><td><b>Ctrl+S</b></td><td>Save project</td></tr>"
                + "<tr><td><b>Ctrl+Shift+S</b></td><td>Save project as</td><td><b>Ctrl+I</b></td><td>Import structures</td></tr>"
                + "<tr><td><b>Ctrl+E</b></td><td>Export SVG</td><td><b>Ctrl+Z / Ctrl+Y</b></td><td>Undo / redo theme edits</td></tr>"
                + "<tr><td><b>Ctrl+Alt+Z / Ctrl+Alt+Y</b></td><td>Undo / redo layout</td><td><b>F1</b></td><td>Open this help</td></tr>"
                + "<tr><td><b>Ctrl+L</b></td><td>Reset manual layout</td><td><b>Ctrl+Shift+B</b></td><td>Show/hide bracket panel</td></tr>"
                + "</table></body></html>";
    }

    private String formats() {
        return "<html><head>" + style() + "</head><body>"
                + "<h1>File formats & implementation scope</h1>"
                + "<h2>Import</h2>"
                + "<ul>"
                + "<li><b>Vienna / dot-bracket</b> (<code>.vienna</code>, <code>.dbn</code>): one or multiple FASTA-like records. "
                + "Bracket styles <code>()</code>, <code>[]</code>, <code>{}</code>, <code>&lt;&gt;</code> and A–Z/a–z are accepted; "
                + "a maximum non-crossing subset becomes the layout tree and the remaining crossing pairs are shown as pseudoknot arcs.</li>"
                + "<li><b>BPSEQ</b> (<code>.bpseq</code>) and <b>CT</b> (<code>.ct</code>): residue numbers are mapped in sorted order; missing/extra columns after the standard fields are tolerated.</li>"
                + "<li><b>Stockholm</b> (<code>.stockholm</code>, <code>.sto</code>, <code>.stk</code>): first alignment per <code>//</code> block; uses <code>#=GC RF</code> "
                + "or the first sequence as consensus and <code>#=GC SS_cons</code> for pairing. Alignment gaps are removed column-wise.</li>"
                + "<li><b>PDB</b> (<code>.pdb</code>, <code>.ent</code>): RNA residues (including common modified nucleotides and DNA names) are read from the first model. "
                + "Base pairs are inferred from glycosidic distances, heavy-atom contacts, base-plane orientation and a maximum-weight non-crossing selection. "
                + "This is a geometry draft, not a replacement for RNAView/DSSR annotation, and tertiary contacts are intentionally not forced into the secondary-structure tree.</li>"
                + "<li><b>Enchainer script</b> (<code>.ench</code>): reads <code>sequence</code> and <code>bracket</code> from the <code>structure { ... }</code> block; "
                + "an optional <code>name</code> assignment names the structure.</li>"
                + "<li><b>FASTA</b> (<code>.fasta</code>, <code>.fa</code>): sequence-only import; residues are initially unpaired.</li>"
                + "</ul>"
                + "<h2>Export</h2>"
                + "<ul><li><b>Native project</b> (<code>.enchainer</code>): pretty-printed JSON containing all collections, structures, themes and manual layout offsets.</li>"
                + "<li><b>SVG</b>: vector diagram with title, statistics, residue labels, numbers, base-pair ladders and dashed pseudoknot arcs. "
                + "It matches the current theme and layout, without selection highlights.</li>"
                + "<li><b>Enchainer script</b> (<code>.ench</code>): portable sequence + bracket notation and the global detail value. "
                + "Fine-grained theme overrides stay in the native project format.</li></ul>"
                + "<h2>Enchainer script example</h2>"
                + "<pre>import dev.cdh.enchainer.script.*\n\nenchainer {\n    structure {\n        sequence = \"GCGAAACGC\"\n"
                + "        bracket = \"(((...)))\"\n    }\n    theme {\n        detail = 5\n    }\n}</pre>"
                + "<h2>Scope & limitations</h2>"
                + "<p>Enchainer is an independent Java/Swing RNA 2D workbench. "
                + "It implements project/collection management, six structure readers, automatic circle/wedge layout, interactive branch rotation, "
                + "per-object theming with separate undo histories, hierarchical selection, live analysis, bracket editing, SVG export and script export. "
                + "It does not embed a web browser, query RNACentral/Rfam online, or drive Chimera/ChimeraX. "
                + "The automatic layout is deterministic and non-overlapping by construction; complex pseudoknots are shown as overlays on the nested secondary-structure layout.</p>"
                + "</body></html>";
    }

    private String about() {
        return "<html><head>" + style() + "</head><body>"
                + "<h1>Enchainer</h1>"
                + "<p><b>Version 1.0.0</b> · Java 25+ · Swing with FlatLaf</p>"
                + "<p>Enchainer is a desktop workbench for constructing, editing, analysing and exporting RNA secondary-structure 2D diagrams. "
                + "The structure parsers, layout engine, renderer and user interface are implemented in Java for this project.</p>"
                + "<h2>Bundled data</h2>"
                + "<p>The starter tRNA cloverleaf, designed four-way junction, two-level branched RNA, pseudoknot demo and BPSEQ hairpin were created for Enchainer. "
                + "The PDB draft comes from RCSB PDB entry 1EHZ (CC0 1.0 public-domain dedication).</p>"
                + "<h2>Third-party software</h2>"
                + "<table><tr><th>Component</th><th>Purpose</th><th>Licence</th></tr>"
                + "<tr><td><a href='https://github.com/JFormDesigner/FlatLaf'>FlatLaf 3.8</a></td><td>Modern Swing look and feel</td><td>Apache License 2.0</td></tr>"
                + "<tr><td><a href='https://github.com/junit-team/junit-framework'>JUnit 5</a></td><td>Automated tests (test scope only)</td><td>Eclipse Public License 2.0</td></tr></table>"
                + "<p class='muted'>No JavaFX, no external JSON/XML/HTTP or charting libraries are used at runtime. "
                + "The runnable jar bundles only FlatLaf.</p>"
                + "</body></html>";
    }
}
