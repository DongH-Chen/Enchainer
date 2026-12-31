package dev.cdh.enchainer.ui;

import module java.desktop;
import java.io.IOException;
import java.net.URI;

import static java.lang.Math.clamp;

/** Modeless help window with a quick start, shortcuts and format notes. */
public final class HelpDialog extends JDialog {
    private static HelpDialog instance;

    private HelpDialog(Frame owner, int tab) {
        super(owner, I18n.tr("Help & quick start · Enchainer", "帮助与快速上手 · Enchainer"), false);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(720, 560));
        setPreferredSize(new Dimension(840, 700));
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Ui.font(12, Font.BOLD));
        tabs.addTab(I18n.tr("Quick start", "快速上手"), page(quickStart()));
        tabs.addTab(I18n.tr("Mouse & shortcuts", "鼠标与快捷键"), page(shortcuts()));
        tabs.addTab(I18n.tr("Formats & scope", "格式与范围"), page(formats()));
        tabs.addTab(I18n.tr("About", "关于"), page(about()));
        tabs.setSelectedIndex(clamp(tab, 0, 3));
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

    /** Closes an open help window so it is recreated in the new language. */
    public static void refreshLanguage() {
        if (instance != null) {
            instance.dispose();
            instance = null;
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
        return "<style>body{font-family:'Microsoft YaHei UI','Segoe UI',Arial,sans-serif;font-size:11pt;color:#1e293b;line-height:1.35;}"
                + "h1{font-size:20pt;color:#0f172a;margin-top:0;}h2{font-size:13pt;color:#0f766e;margin-top:20px;}"
                + "p,li{font-size:10.5pt;}code{font-family:Consolas,monospace;background:#f1f5f9;color:#0f766e;}"
                + "pre{font-family:Consolas,monospace;background:#f8fafc;border:1px solid #e2e8f0;padding:10px;}"
                + "table{border-collapse:collapse;}td,th{padding:5px 10px;border-bottom:1px solid #e2e8f0;text-align:left;}"
                + ".k{background:#e6f4f1;color:#0f5f58;font-weight:bold;padding:3px 7px;border-radius:6px;}"
                + ".muted{color:#64748b;}</style>";
    }

    private String quickStart() {
        if (I18n.isChinese()) return quickStartZh();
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
                + "<li>Wheel zooms around the pointer. In <b>Select</b> mode, drag to box-select residues; Shift-drag adds to the selection.</li>"
                + "<li>In <b>Move</b> mode, left-drag anywhere to pan the whole canvas. Right-click has no action.</li></ul>"
                + "<h2>3 · Restyle a region</h2>"
                + "<p>With nothing selected, the <b>Style</b> tab edits the whole structure. Select a helix, junction, residue, base pair or branch "
                + "and the tab switches to selection scope. Change colours, line widths, residue size, label size or detail level. "
                + "Pick a preset to apply it to the whole structure, or copy the current theme to every structure in its collection.</p>"
                + "<h2>4 · Refine the layout</h2>"
                + "<p>The automatic layout is generated for you. Select a helix, junction, residue or branch, then use the <b>Layout</b> tab "
                + "for ±15° rotations, ring-size changes and resets. Layout changes and theme edits have separate undo histories.</p>"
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
        if (I18n.isChinese()) return shortcutsZh();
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
                + "<tr><td>Left-drag on empty canvas or in Select mode</td><td>Pan</td></tr>"
                + "<tr><td>Select mode + left-drag</td><td>Box-select residues</td></tr>"
                + "<tr><td>Select mode + Shift-drag</td><td>Add box-selected residues to the selection</td></tr>"
                + "<tr><td>Move mode + left-drag</td><td>Pan the whole canvas</td></tr>"
                + "<tr><td>Right-click / right-drag</td><td>No action</td></tr>"
                + "<tr><td>Fit / 1:1 toolbar buttons</td><td>Fit structure or restore 100% zoom</td></tr></table>"
                + "<h2>Layout</h2>"
                + "<table><tr><th>Action</th><th>Result</th></tr>"
                + "<tr><td>Layout tab + ±15° buttons</td><td>Rotate the selected branch, helix, junction or residue</td></tr>"
                + "<tr><td>Layout tab + ring-size slider</td><td>Resize the selected ring (50%–250%)</td></tr>"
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
        if (I18n.isChinese()) return formatsZh();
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
        if (I18n.isChinese()) return aboutZh();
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

    private String quickStartZh() {
        return "<html><head>" + style() + "</head><body>"
                + "<h1>Enchainer 快速上手</h1>"
                + "<p class='muted'>一个基于 Java Swing / FlatLaf 的 RNA 二级结构二维构建、样式编辑与导出工作台。</p>"
                + "<h2>1 · 打开结构</h2>"
                + "<p>在左侧 <b>项目</b> 树中选择一个结构。内置示例集合包含 tRNA 三叶草、四路连接区、两层分支 RNA、假结、含内环的 BPSEQ 发夹以及由 PDB 推导的草图。"
                + "选择集合后，新建或导入的结构会进入该集合。</p>"
                + "<h2>2 · 浏览图形</h2>"
                + "<ul><li>悬停残基可在状态栏查看配对对象、所属螺旋和连接区。</li>"
                + "<li>单击残基进行选择；再次点击同一残基可按 残基 → 碱基对 → 螺旋 → 分支 逐级选择。</li>"
                + "<li>Shift-单击可加入多选。</li>"
                + "<li>滚轮围绕指针缩放；在<b>选择</b>模式下拖拽可框选残基，Shift-拖拽可加选。</li>"
                + "<li>在<b>移动</b>模式下按住左键在画布任意位置拖拽可平移整个画布；鼠标右键无作用。</li></ul>"
                + "<h2>3 · 修改样式</h2>"
                + "<p>未选择对象时，<b>样式</b> 标签页编辑整个结构；选择螺旋、连接区、残基、碱基对或分支后，编辑只作用于该选择。"
                + "可调整颜色、线宽、残基大小、标签字号和细节级别。主题预设应用于整个结构；也可以把当前主题复制到集合内其他结构。</p>"
                + "<h2>4 · 调整布局</h2>"
                + "<p>自动布局会自动生成。选择螺旋、连接区、残基或分支后，可使用<b>布局</b>标签页进行 ±15° 旋转、调整圆环大小和重置。"
                + "布局操作与主题编辑各自独立的撤销历史。</p>"
                + "<h2>5 · 编辑序列与配对</h2>"
                + "<p>点击画布工具栏的 <span class='k'>括号编辑器</span>（或 Ctrl+Shift+B）可打开底部面板，编辑序列和扩展点括号。"
                + "修改后按 <span class='k'>应用配对</span>。交叉配对使用额外括号类型，例如 <code>([)]</code>，会以虚线弧显示。</p>"
                + "<h2>6 · 保存与导出</h2>"
                + "<p><span class='k'>Ctrl+S</span> 保存原生 Enchainer 工程（<code>.enchainer</code>），其中包含主题、手动布局、所有集合与结构。"
                + "当前图形可导出为可编辑 SVG 或 Enchainer 脚本（<code>.ench</code>）。</p>"
                + "</body></html>";
    }

    private String shortcutsZh() {
        return "<html><head>" + style() + "</head><body>"
                + "<h1>画布、鼠标与快捷键</h1>"
                + "<h2>选择</h2>"
                + "<table><tr><th>操作</th><th>效果</th></tr>"
                + "<tr><td>单击残基</td><td>选择残基；重复点击可逐级选择碱基对、螺旋、连接区、分支</td></tr>"
                + "<tr><td>Shift-单击</td><td>向选择集中添加或移除整个对象</td></tr>"
                + "<tr><td>选择模式下拉框</td><td>强制点击选择残基、碱基对、螺旋、连接区或分支</td></tr>"
                + "<tr><td>单击空白画布</td><td>清除选择</td></tr></table>"
                + "<h2>视图</h2>"
                + "<table><tr><th>操作</th><th>效果</th></tr>"
                + "<tr><td>鼠标滚轮</td><td>围绕指针缩放</td></tr>"
                + "<tr><td>左键拖拽空白处或选择模式画布</td><td>平移画布</td></tr>"
                + "<tr><td>选择模式 + 左键拖拽</td><td>框选多个残基</td></tr>"
                + "<tr><td>选择模式 + Shift-拖拽</td><td>将框选残基加入当前选择集</td></tr>"
                + "<tr><td>移动模式 + 左键拖拽</td><td>平移整个画布</td></tr>"
                + "<tr><td>鼠标右键单击 / 拖拽</td><td>无作用</td></tr>"
                + "<tr><td>适配 / 1:1 按钮</td><td>适配结构或恢复 100% 缩放</td></tr></table>"
                + "<h2>布局</h2>"
                + "<table><tr><th>操作</th><th>效果</th></tr>"
                + "<tr><td>布局标签页 + ±15° 按钮</td><td>旋转所选的螺旋、连接区、残基或分支</td></tr>"
                + "<tr><td>布局标签页 + 圆环大小滑杆</td><td>调整所选圆环大小（50%–250%）</td></tr>"
                + "<tr><td>Ctrl+Alt+Z / Ctrl+Alt+Y</td><td>撤销 / 重做布局操作</td></tr></table>"
                + "<h2>键盘</h2>"
                + "<table>"
                + "<tr><td><b>Ctrl+N</b></td><td>新建结构</td><td><b>Ctrl+Shift+N</b></td><td>新建集合</td></tr>"
                + "<tr><td><b>Ctrl+O</b></td><td>打开工程</td><td><b>Ctrl+S</b></td><td>保存工程</td></tr>"
                + "<tr><td><b>Ctrl+Shift+S</b></td><td>工程另存为</td><td><b>Ctrl+I</b></td><td>导入结构</td></tr>"
                + "<tr><td><b>Ctrl+E</b></td><td>导出 SVG</td><td><b>Ctrl+Z / Ctrl+Y</b></td><td>撤销 / 重做主题编辑</td></tr>"
                + "<tr><td><b>Ctrl+Alt+Z / Ctrl+Alt+Y</b></td><td>撤销 / 重做布局</td><td><b>F1</b></td><td>打开帮助</td></tr>"
                + "<tr><td><b>Ctrl+L</b></td><td>重置手动布局</td><td><b>Ctrl+Shift+B</b></td><td>显示/隐藏括号面板</td></tr>"
                + "</table></body></html>";
    }

    private String formatsZh() {
        return "<html><head>" + style() + "</head><body>"
                + "<h1>文件格式与实现范围</h1>"
                + "<h2>导入</h2>"
                + "<ul>"
                + "<li><b>Vienna / 点括号</b>（<code>.vienna</code>、<code>.dbn</code>）：支持一条或多条 FASTA 风格记录。"
                + "支持 <code>()</code>、<code>[]</code>、<code>{}</code>、<code>&lt;&gt;</code> 以及 A–Z/a–z 括号；最大非交叉子集进入布局树，其余交叉配对显示为假结弧。</li>"
                + "<li><b>BPSEQ</b>（<code>.bpseq</code>）与 <b>CT</b>（<code>.ct</code>）：按排序后的残基编号映射；容忍标准字段后的缺失或额外列。</li>"
                + "<li><b>Stockholm</b>（<code>.stockholm</code>、<code>.sto</code>、<code>.stk</code>）：每个 <code>//</code> 块为一条比对；优先使用 <code>#=GC RF</code>，否则使用第一条序列作为共识，并用 <code>#=GC SS_cons</code> 定义配对。比对缺口按列删除。</li>"
                + "<li><b>PDB</b>（<code>.pdb</code>、<code>.ent</code>）：读取第一个模型中的 RNA 残基（包括常见修饰核苷酸和 DNA 名称）；根据糖苷键距离、重原子接触、碱基平面方向以及最大权重非交叉选择推断碱基对。这是几何草图，不替代 RNAView/DSSR 注释。</li>"
                + "<li><b>Enchainer 脚本</b>（<code>.ench</code>）：从 <code>structure { ... }</code> 块读取 <code>sequence</code> 和 <code>bracket</code>，可选 <code>name</code> 指定结构名。</li>"
                + "<li><b>FASTA</b>（<code>.fasta</code>、<code>.fa</code>）：仅导入序列，初始全部未配对。</li>"
                + "</ul>"
                + "<h2>导出</h2>"
                + "<ul><li><b>原生工程</b>（<code>.enchainer</code>）：格式化 JSON，包含全部集合、结构、主题与手动布局调整。</li>"
                + "<li><b>SVG</b>：包含标题、统计信息、残基圆与字母、编号、碱基对梯级以及假结虚线弧的矢量图，与当前主题和布局一致，不包含选择高亮。</li>"
                + "<li><b>Enchainer 脚本</b>（<code>.ench</code>）：可移植的序列 + 点括号以及全局细节级别；细粒度主题覆盖保留在原生工程中。</li></ul>"
                + "<h2>Enchainer 脚本示例</h2>"
                + "<pre>import dev.cdh.enchainer.script.*\n\nenchainer {\n    structure {\n        sequence = \"GCGAAACGC\"\n"
                + "        bracket = \"(((...)))\"\n    }\n    theme {\n        detail = 5\n    }\n}</pre>"
                + "<h2>范围与限制</h2>"
                + "<p>Enchainer 是一个独立的 Java/Swing RNA 二维工作台，实现了工程与集合管理、六种结构读取器、自动圆环布局、交互式分支旋转与圆环缩放、"
                + "按对象设置主题及独立撤销历史、层级选择、实时分析、点括号编辑、SVG 与脚本导出。它不内嵌浏览器，不进行在线查询，也不驱动 Chimera/ChimeraX。"
                + "自动布局满足确定性并保证残基不重叠；复杂假结以覆盖层方式显示在嵌套二级结构布局上。</p>"
                + "</body></html>";
    }

    private String aboutZh() {
        return "<html><head>" + style() + "</head><body>"
                + "<h1>Enchainer</h1>"
                + "<p><b>版本 1.0.0</b> · Java 25+ · Swing + FlatLaf</p>"
                + "<p>Enchainer 是用于构建、编辑、分析和导出 RNA 二级结构二维图的桌面工作台。结构解析器、布局引擎、渲染器和用户界面均使用 Java 在本项目中实现。</p>"
                + "<h2>内置数据</h2>"
                + "<p>内置 tRNA 三叶草、四路连接区、两层分支 RNA、假结示例和 BPSEQ 发夹均专为 Enchainer 创建。PDB 草图来自 RCSB PDB 条目 1EHZ（CC0 1.0 公有领域）。</p>"
                + "<h2>第三方软件</h2>"
                + "<table><tr><th>组件</th><th>用途</th><th>许可</th></tr>"
                + "<tr><td><a href='https://github.com/JFormDesigner/FlatLaf'>FlatLaf 3.8</a></td><td>现代 Swing 外观</td><td>Apache License 2.0</td></tr>"
                + "<tr><td><a href='https://github.com/junit-team/junit-framework'>JUnit 5</a></td><td>自动化测试（仅测试范围）</td><td>Eclipse Public License 2.0</td></tr></table>"
                + "<p class='muted'>运行时不使用 JavaFX、外部 JSON/XML/HTTP 或图表库；可执行 jar 仅打包 FlatLaf。</p>"
                + "</body></html>";
    }
}
