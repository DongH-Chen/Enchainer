# Enchainer 截图与文档资源

[English](README.md) | 简体中文

本目录只包含 Enchainer 自己的界面截图。所有图片均由 `.\gradlew.bat snapshot` 离屏渲染后复制到这里，展示的是当前 Enchainer 版本（Java 25 / Swing / FlatLaf）。

| 文件 | 内容 |
| --- | --- |
| [screenshots/main.png](screenshots/main.png) | 主界面：项目树、tRNA-Phe 三叶草画布、Style 面板 |
| [screenshots/bracket-editor.png](screenshots/bracket-editor.png) | 打开 Bracket editor 后的序列与点括号编辑界面 |
| [screenshots/selection-style.png](screenshots/selection-style.png) | 选中螺旋 H0 后的局部样式编辑 |
| [screenshots/layout.png](screenshots/layout.png) | Layout 标签页：手动旋转、圆环大小、重置与操作提示 |
| [screenshots/analysis.png](screenshots/analysis.png) | Analysis 标签页：统计、组成、配对分类与连接区清单 |
| [screenshots/midnight.png](screenshots/midnight.png) | Midnight 主题与分支选择高亮 |

重新生成：

```powershell
.\gradlew.bat snapshot
# 然后将 build\snapshots 中的对应 PNG 覆盖到 docs\screenshots
```

项目总览、快捷键、格式和算法说明见上级目录的 [README.zh-CN.md](../README.zh-CN.md)。
