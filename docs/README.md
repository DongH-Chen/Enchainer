# Enchainer screenshots and documentation

English | [简体中文](README.zh-CN.md)

This directory contains only Enchainer's own interface screenshots. All images are rendered off-screen by `.\gradlew.bat snapshot` and then copied here; they show the current Enchainer version (Java 25 / Swing / FlatLaf).

| File | Contents |
| --- | --- |
| [screenshots/main.png](screenshots/main.png) | Main window: project tree, tRNA-Phe cloverleaf canvas and Style panel |
| [screenshots/bracket-editor.png](screenshots/bracket-editor.png) | Sequence and dot-bracket editing with the Bracket editor open |
| [screenshots/selection-style.png](screenshots/selection-style.png) | Local style editing after selecting helix H0 |
| [screenshots/layout.png](screenshots/layout.png) | Layout tab: manual rotation, ring size, reset controls and usage hints |
| [screenshots/analysis.png](screenshots/analysis.png) | Analysis tab: statistics, composition, pair classification and junction list |
| [screenshots/midnight.png](screenshots/midnight.png) | Midnight theme with branch-selection highlighting |

To regenerate them:

```powershell
.\gradlew.bat snapshot
# Then copy the corresponding PNGs from build\snapshots to docs\screenshots.
```

For the project overview, keyboard shortcuts, file formats and algorithm notes, see [README.md](../README.md) in the repository root.
