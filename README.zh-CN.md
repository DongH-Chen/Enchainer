# Enchainer

[English](README.md) | 简体中文

Enchainer 是一个面向 RNA 二级结构（RNA 2D）的桌面工作台，使用 **Java 25 + Swing + FlatLaf** 构建。它把工程管理、结构文件导入、自动布局、交互式样式编辑、结构分析和矢量导出集中在一个应用里。

项目不依赖 JavaFX，也不引入额外的 JSON、HTTP、图表或绘图库：**运行时唯一的第三方依赖是 FlatLaf 3.8**，JUnit 5 只用于测试。画布、图标、主题色板、结构解析器、自动布局、SVG 导出和工程文件读写均为本项目自行实现。

![Enchainer 主界面](docs/screenshots/main.png)

## 主要功能

| 模块 | 已实现能力 |
| --- | --- |
| 工程与集合 | 一个工程可以包含多个 Collection；树形项目浏览器、结构计数、按名称/序列搜索、新建/重命名/复制/删除、把主题复制到整个 Collection |
| 结构导入 | 批量导入 Vienna / dot-bracket、BPSEQ、CT、Stockholm、PDB、Enchainer 脚本 `.ench` 和 FASTA；可把整个文件夹按子目录导入为多个 Collection；导入错误逐文件汇总 |
| RNA 2D 解析 | 扩展点括号（`()`、`[]`、`{}`、`<>`、`A–Z/a–z`）、交叉配对识别、最大非交叉子树、螺旋（Helix）与连接区（Junction）分类、直接非配对残基归属 |
| 自动布局 | 按序列顺序把非配对残基和子螺旋分布到连接区圆周；末端环和内部环使用除父螺旋入口外的整圆，按局部几何约束计算紧凑半径；确定性、无残基重叠；支持多层嵌套 |
| 伪结显示 | 从交叉配对中选取最大非交叉主干进入布局树，其余交叉配对作为覆盖层，用带方向的虚线曲线绘制 |
| 画布交互 | 滚轮定点缩放；**选择**模式下左键拖拽框选多个残基，Shift-拖拽将框选结果加入当前选择集；**移动**模式下左键拖拽平移整个画布；鼠标右键无作用；Fit、1:1；悬停显示残基/配对/区域信息；连续点击残基按“残基 → 碱基对 → 螺旋 → 分支”逐级选择；Shift 多选；强制选择类型（Auto/Residue/Base pair/Helix/Junction/Branch） |
| 布局编辑 | Move 工具左键拖拽用于平移画布；Layout 面板提供 ±15° 旋转按钮、50%–250% 圆环大小滑杆、重置分支、重置全部手动布局；布局撤销/重做独立于主题历史 |
| 主题与样式 | 5 套主题预设（Enchainer、Botanical、Midnight、Blueprint、Slate & Ink）；Fill / Outline / Backbone / Base pair / Label 颜色；线宽、碱基对线宽、残基大小、标签字号；Detail 1–5 级；当前选择与整结构两种样式作用域；选中对象单独覆盖、重置 |
| 界面语言 | 中文 / English 双语界面；菜单栏右侧 **语言 / Language** 菜单可随时切换，切换后保留当前工程、选择、视图与面板状态；默认跟随系统区域设置；界面、弹出菜单与文件选择器统一使用支持中文的字体 |
| 撤销/重做 | 每个结构拥有独立的主题撤销栈（Ctrl+Z / Ctrl+Y）和布局撤销栈（Ctrl+Alt+Z / Ctrl+Alt+Y），各自保留最近 100 步；两个历史互不影响 |
| 分析面板 | 残基数、碱基对数、螺旋数、连接区数、伪结对数；A/C/G/U 组成条；G-C / A-U / G-U / 其他配对分类；连接区清单（类型、非配对残基数、子螺旋数）；螺旋清单（对数、残基编号范围、配对组成）；点击清单可在画布中选中对应区域 |
| 点括号编辑 | 默认隐藏、可随时呼出的 Bracket editor 面板；同时编辑序列和点括号、实时校验、应用后重建布局；支持复制、恢复；应用错误不会破坏原结构 |
| 导出 | 可编辑 SVG（标题、统计、骨架、残基圆与字母、编号、碱基对梯级、伪结虚线弧）；原生 `.enchainer` 工程（JSON，含主题、区域覆盖和手动布局）；Enchainer `.ench` 脚本 |

### 界面截图

| 打开 Bracket editor | 分析面板 |
| --- | --- |
| ![Bracket editor](docs/screenshots/bracket-editor.png) | ![分析面板](docs/screenshots/analysis.png) |

| 选中螺旋后的局部样式编辑 | Midnight 主题与分支选中 |
| --- | --- |
| ![局部样式](docs/screenshots/selection-style.png) | ![Midnight](docs/screenshots/midnight.png) |

更多截图与说明见 [docs/README.zh-CN.md](docs/README.zh-CN.md)。

## 运行

环境要求：**JDK 25 或更高版本**（项目以 Java 25 为编译和运行基线）。仓库自带 Gradle Wrapper，不需要另装 Gradle 或 Maven。

```powershell
# 直接运行
.\gradlew.bat run

# 生成单文件可执行包
.\gradlew.bat jar
java -jar build\libs\Enchainer-1.0.0-exec.jar

# 生成包含启动脚本的安装目录
.\gradlew.bat installDist
.\build\install\Enchainer\bin\Enchainer.bat

# 直接打开一个原生工程
java -jar build\libs\Enchainer-1.0.0-exec.jar .\my-project.enchainer
```

首次启动会加载内置的 **Starter collection**（6 个示例，无需联网）和一个空的 **My workspace**：

- `tRNA-Phe · cloverleaf`：酵母 tRNA-Phe 三叶草结构（76 nt，21 bp，4 螺旋 / 5 连接区 / 一个四路连接区）
- `Four-way junction · designed`：为 Enchainer 设计的 62 nt 四路连接区示例，外 stem 内含三条发夹
- `Branched RNA · two-level junction`：为 Enchainer 设计的 64 nt 两层分支示例，适合试用区域样式与布局
- `Pseudoknot · designed`：为 Enchainer 设计的 59 nt 交叉配对示例，演示假结覆盖层
- `Hairpin with internal loop · BPSEQ`：为 Enchainer 设计的 29 nt BPSEQ 示例，含 3×3 内环
- `1EHZ · tRNA-Phe from PDB`：从 RCSB PDB 条目 1EHZ 提取、由几何规则推断碱基对的 2D 草稿

## 快速上手

1. **选结构**：在左侧 Project 树中点击任意结构。启动时默认打开 tRNA-Phe 三叶草；点击 Collection 可把它设为新建/导入操作的目标集合。
2. **看结构**：鼠标悬停残基，状态栏会显示残基序号、碱基和所属对象。滚轮围绕指针缩放。在 **选择** 模式下拖拽矩形可框选多个碱基（Shift-拖拽可加入当前选择集）；切换到 **移动** 模式后按住左键拖拽可平移整个画布。画布工具栏提供 Fit 和 1:1。
3. **选择对象**：单击残基选中它；再次点击同一残基依次升级到碱基对、螺旋、分支。配对残基的点击链是 `R → P → H → BR`，四路连接区中的非配对残基是 `R → J → BR`。Shift-单击可把多个对象加入选择集；此时 Inspector 的编辑只作用于当前选择。
4. **改样式**：右侧 **Style** 标签页。未选择对象时编辑整个结构；选中对象后编辑该选择（例如一个分支会同时展开为子树中的所有螺旋和连接区）。点击色块打开预设色板和自定义取色器。`Reset whole theme` / `Reset selection style` 恢复预设基线。
5. **换主题**：在 Style 顶部选择预设后点击 Apply。预设总是应用于整个结构，包括背景色、色板、白色碱基标签与几何默认值。
6. **调布局**：选择螺旋、连接区、残基或分支后，使用 **Layout** 标签页：±15° 按钮让所选对象绕父对象旋转，圆环大小滑杆可缩放连接区（100% 为自动半径，可调 50%–250%）。可使用单个对象的重置按钮，或 `Reset manual layout` / Ctrl+L 回到自动布局并适配视图。需要按住鼠标左键拖动画布时，把画布工具栏从 **Select** 切换到 **Move**。
7. **改配对**：点击画布工具栏右侧的 **Bracket editor**（或 Ctrl+Shift+B）展开底部编辑器，修改序列/点括号后点击 **Apply pairing**。序列长度、括号配对与非法字符会在应用前校验；应用成功后布局会按新结构重建并自动适配。
8. **保存/导出**：Ctrl+S 保存 `.enchainer` 工程（同时保存所有 Collection、Theme 覆盖、手动旋转和假结信息）。Ctrl+E 导出当前图形的 SVG；画布工具栏的保存图标导出 Enchainer `.ench` 脚本。
9. **导入**：顶部 Import 导入一个或多个结构文件；左侧文件夹按钮把整个目录按子目录分组导入为 Collection。对于扩展名未知的文本文件，导入器会根据内容嗅探格式。
10. **切换语言**：菜单栏右侧的 **语言 / Language** 菜单提供 **中文** 和 **English** 两个选项。切换语言后会重建界面文字，但不会清除当前工程、选择、手动布局或撤销历史；JFileChooser 等弹出窗口中的中文也会使用同一套中文字体正常显示。

### 快捷键

| 快捷键 | 动作 |
| --- | --- |
| Ctrl+N / Ctrl+Shift+N | 新建结构 / 新建 Collection |
| Ctrl+O / Ctrl+S / Ctrl+Shift+S | 打开工程 / 保存 / 另存为 |
| Ctrl+Alt+N | 新建工程 |
| Ctrl+I | 导入结构文件 |
| Ctrl+E | 导出 SVG |
| Ctrl+Z / Ctrl+Y | 撤销 / 重做主题编辑 |
| Ctrl+Alt+Z / Ctrl+Alt+Y | 撤销 / 重做布局移动 |
| Ctrl+L | 重置手动布局 |
| Ctrl+Shift+B | 显示/隐藏 Bracket editor |
| Ctrl+= / Ctrl+- / Ctrl+0 / Ctrl+1 | 放大 / 缩小 / 适配窗口 / 100% |
| F1 | 打开内置快速上手 |

## 文件格式

| 格式 | 扩展名 | 说明 |
| --- | --- | --- |
| Vienna / dot-bracket | `.vienna`, `.dbn` | 支持一条或多条 `>` 记录；最后一条序列后的点括号行作为配对；支持扩展括号与字母括号。序列中的 `T` 规范化为 `U`。 |
| BPSEQ | `.bpseq` | `序号 碱基 配对序号`，配对序号为 0 表示未配对；允许注释与空行。 |
| CT | `.ct` | 跳过标题行，读取 `i base prev next partner natural` 六列；支持不连续编号。 |
| Stockholm | `.stockholm`, `.sto`, `.stk` | 每个 `//` 块解析为一个结构；优先用 `#=GC RF`，没有时使用第一条序列作为共识；`#=GC SS_cons` 为结构；按列删除序列缺口。 |
| PDB | `.pdb`, `.ent` | 读取第一个 model 中的 RNA 残基，识别常见修饰核苷酸与 DNA 命名；按碱基几何推断非交叉碱基对。 |
| Enchainer 脚本 | `.ench` | 解析 `structure { sequence = "..."; bracket = "..." }`；同时支持可选的 `name = "..."`；缺少 sequence 时用 `N` 补齐序列。 |
| FASTA | `.fasta`, `.fa`, `.fna` | 仅导入序列，初始配对全为未配对（`.`）。 |
| 原生工程 | `.enchainer` | UTF-8、格式化 JSON；包含全部 Collection、结构、主题（默认值/覆盖）、手动布局、来源路径等。 |

Enchainer 脚本示例：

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

对没有已知扩展名的文本文件会做内容嗅探（Stockholm 标识、PDB ATOM/HETATM、BPSEQ/CT 行模式、Enchainer 脚本、Vienna 头等）。

## 自动布局算法

布局器位于 `dev.cdh.enchainer.layout.LayoutEngine`，目标是在不使用约束求解器或外部库的前提下，为任意合法的二级结构生成确定且无残基重叠的 2D 图。

1. **结构分解**：按嵌套关系把连续堆叠的碱基对合并为螺旋；螺旋内侧、螺旋之间或外部的非配对残基组成连接区。J0 为外部连接区，每个螺旋的末端内侧产生一个连接区。连接区类型根据子螺旋数量和非配对残基分布判定为 Apical loop、Bulge、Internal loop、3-way、4-way 等。
2. **伪结主干**：对所有配对计算最大基数非交叉子集作为布局树，其余交叉配对作为虚线覆盖层。因此互相交叉的两条茎中会保留一条完整茎为正常螺旋，而不是把所有配对都变成弧线。
3. **递归放置**：每个连接区画在圆周上。沿序列顺序把其直接非配对残基和子螺旋端口放入角槽：非配对残基各占一个等宽角槽，子螺旋占 `PORT_UNITS` 个角槽。末端环（发夹环）和内部环不再被子螺旋的楔形角挤压，而是使用整圆减去父螺旋入口处的一小段圆弧；因此小环保持圆而紧凑，环与环之间的距离由螺旋长度决定。
4. **半径约束**：连接区半径取满足下述条件的最小值：(a) 环上所有非配对残基中心彼此至少相距 `MIN_RESIDUE_SPACING`；(b) 各子螺旋第一对碱基对的端点、父螺旋闭合碱基对的端点与上述残基之间也满足同样的最小间距；(c) 最小圆半径 `MIN_LOOP_RADIUS`。候选半径通过二分求根求得。`STEP = 13`、`HALF_RUNG = 8.5` 等常量按论文插图的常见比例设置，同时保留用于无重叠验证的最小间距。
5. **螺旋几何**：螺旋沿端口方向径向延伸，每对碱基垂直于螺旋轴，堆叠间距为 `STEP`；第一对碱基对距父连接区圆心为 `OUTER_GAP × STEP`，子连接区中心位于螺旋内侧末端之外 `INNER_GAP × STEP + 子环半径` 处，因此碱基对梯级和环骨架不会互相穿插。
6. **确定性**：同一结构、同一手动旋转模型总是产生同一布局，不依赖随机数。

自动布局测试会对所有内置示例验证：任意两残基中心距离不小于最小阈值、所有普通碱基对距离等于 `2 × HALF_RUNG`、所有坐标有限且在包围盒内。

手动布局只保存“相对自动布局”的增量：螺旋分支角度（绕父连接区）、连接区子分支整体角度（绕自身中心）以及连接区圆环的半径比例（`junctionScale`，1.0 为自动半径）。因此修改点括号后，只要螺旋/连接区 ID 仍存在，原有手动调整就会自然复用；重置手动布局即可回到基于新结构的自动布局。

## 主题模型

样式解析按“全局默认值 → 区域（`H:<id>` / `J:<id>`）→ 更细对象（`P:<left>` / `R:<index>`）→ 选中对象覆盖”的顺序合并：

- `H:<id>`：螺旋中所有残基的填充/描边、骨架线、碱基对线、标签等
- `J:<id>`：连接区直接非配对残基与环骨架
- `P:<left>`：某一碱基对的连线颜色/线宽（`left` 为 0 起始的配对左端残基）
- `R:<index>`：单个残基的填充、描边、标签、大小等

修改全局属性（没有选择对象时）会把它设为新的默认值并清理所有区域覆盖中的同名属性，所以整结构编辑不会出现“某些区域不更新”的情况。默认主题和所有内置预设中的残基标签均为白色。修改 Fill（未同时指定 Label）时，仍会自动为新填充色选择对比度足够的 Label 颜色；之后也可以单独覆盖 Label。

Detail 级别：`1` 极简（小点、无梯级、无文字）、`2` 干净（圆 + 细梯级、无文字）、`3` 字母、`4` 字母 + 编号、`5` 完整。编号按主题的 `numberEvery`（默认 10）显示，另外始终显示首尾残基。

主题与布局分别走独立的 `StateHistory`（上限 100），工程文件只持久化最终的 Theme 与 LayoutModel，不持久化撤销栈。

## 界面默认值（UIManager）

`Ui.setupLookAndFeel()` 不再硬编码 `UIManager.put(...)` 条目，而是在运行时读取 classpath 中的
`src/main/resources/ui-defaults.properties` 并注入 `UIManager`。文件中的值按类型自动解析：

- `#RRGGBB` 解析为 `Color`，整数解析为 `Integer`，`true/false` 解析为 `Boolean`，其余保留为字符串
- `@defaultFont`、`@font`、`@font:<size>` 解析为运行时选定的支持中文的界面字体；也支持 `font:<family>,<style>,<size>`
- `OptionPane.okButtonText.zh` 等 `.zh` 后缀键只在中文本模式下覆盖同名基础键，不会被直接注入 `UIManager`

修改 properties 文件即可调整树、标签页、滚动条、分隔条、提示框、字体和本地化按钮等 Swing 默认值，无需改动 `Ui.java`。

### 按钮的客户端属性样式

`Ui.java` 中各按钮工厂传入 `FlatClientProperties.STYLE` 的样式字符串，现已集中放在
`src/main/resources/ui-styles.properties`。该文件在启动时读取一次，每个值都会原样应用到对应按钮：

- `button.primary.style`：区域内主要操作使用的实心强调色按钮
- `button.secondary.style`：普通操作使用的白底描边按钮
- `button.soft.style`：项目面板使用的浅青色按钮
- `button.icon.style`：无边框图标按钮

`Ui.applyStyle(component, key)` 可以把文件中的任意命名样式应用到组件。修改按钮的颜色、边框、边距或状态色时，只需编辑该 properties 文件并重启应用，无需重新编译 Java 代码。

## 工程结构

```text
src/main/java/dev/cdh/
├── Main.java                         应用入口
└── enchainer/
    ├── model/                        RnaStructure、BracketNotation、Helix、Junction、
    │                                 StructureIndex、Theme/StylePatch、LayoutModel、StateHistory 等
    ├── io/                           StructureParser、PdbParser、Json、ProjectStore、SampleLibrary
    ├── layout/                       LayoutEngine、LayoutResult
    ├── render/                       VectorSink、GraphicsSink、SvgSink、DiagramRenderer、
    │                                 SvgExporter、ScriptExporter
    └── ui/                           EnchainerApp、CanvasPanel、ProjectPanel、InspectorPanel、
                                      BracketEditorPanel、各对话框、手绘 Icons、FlatLaf 配置
src/main/resources/samples/           离线内置示例数据
src/main/resources/ui-defaults.properties  UIManager 界面默认值（运行时读取注入）
src/main/resources/ui-styles.properties    FlatLaf 按钮样式（运行时读取）
src/test/java/                        自动化测试与离屏 UI 快照工具
docs/screenshots/                     README 与 docs 使用的界面截图
```

画布和 SVG 共用同一个 `DiagramRenderer` 与 `VectorSink` 抽象，所以导出图与屏幕图在几何、颜色、标签和伪结弧上保持一致；选择光环、悬停与框选矩形只由画布层绘制，不会进入 SVG。

## 测试与验证

```powershell
.\gradlew.bat test          # 运行全部自动化测试
.\gradlew.bat snapshot      # 将 UI 离屏渲染到 build\snapshots，用于视觉检查
.\gradlew.bat build jar  # 完整构建与单文件包
```

测试覆盖：

- 扩展点括号解析/回写、交叉配对的非交叉主干选择
- 结构分解的拓扑不变量（每个残基恰好属于一个区域、父连接区确实包含子螺旋、连接区分类）
- 各类导入器、格式嗅探与错误输入
- 自动布局的确定性、无残基重叠、碱基对几何、手动旋转影响范围
- 主题局部/全局覆盖、预设、对比色、深拷贝、独立撤销/重做、清除 redo 的边界
- 原生工程 JSON 往返（含引号、Unicode、主题覆盖、手动角度、假结）
- SVG 的 XML 合法性、标题转义、标签数量、假结虚线；Enchainer 脚本导出的可回读性
- 离屏 UI 控制器：样式编辑、布局旋转、预设、重置、复制主题、点括号修改、面板显示/隐藏
- 合成鼠标事件：连续点击升级选择、Shift 多选、空白取消、强制选择模式、选择模式框选、移动模式左键平移、右键无动作与滚轮缩放

`snapshot` 任务不需要可见窗口，会依次渲染主界面、Bracket editor、样式、Layout、Analysis、Midnight 预设和所有内置结构。无显示设备时，`UiControllerTest` / `CanvasInteractionTest` 会通过 JUnit Assumption 跳过图形相关部分。

## 功能边界

- 不内嵌浏览器，不执行在线 RNACentral / Rfam 查询；所有数据都来自本地文件或内置示例。
- 不包含在线交互教程、视频教程、Chimera/ChimeraX 联动、实验数据映射和动画。
- PDB 碱基对是在本项目中实现的几何启发式：糖苷键距离、重原子接触、碱基平面法向夹角相互验证，再用非交叉动态规划选主干。它不是 RNAView/DSSR 的替代品；对复杂结构、非经典配对或修饰残基可能多推/少推，建议把它当作 2D 草稿，必要时在 Bracket editor 中修正。
- 伪结采用“非交叉主干 + 覆盖弧”的表达，不会为交叉配对重新求解整体 2D 坐标；因此复杂假结是清楚的示意，而不是物理上分离的拓扑图。
- `.ench` 导出覆盖序列、点括号和全局 Detail；细粒度主题颜色覆盖和手动布局请使用 `.enchainer` 原生工程保存。
- 自动布局优先保证确定性、可重复和可测试的无残基重叠，不追求与任何其他工具的逐像素形状一致。

## 数据来源与许可

- 项目源代码采用 MIT License，见 [LICENSE](LICENSE)。
- 内置的 `trna_cloverleaf.vienna`、`four_way_junction.vienna`、`branched_rna.vienna`、`pseudoknot_demo.vienna` 和 `hairpin_internal_loop.bpseq` 是为 Enchainer 创建或构造的示例数据。
- PDB 示例为 RCSB PDB 条目 [1EHZ](https://www.rcsb.org/structure/1EHZ)，仅用于演示 PDB 导入与 2D 草稿生成。
