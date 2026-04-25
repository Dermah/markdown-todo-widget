# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Android home screen widget (Kotlin, Gradle) that reads Obsidian markdown files from device storage and renders interactive todo lists via Jetpack Glance (AppWidget DSL built on Compose).

- Namespace: `de.yukigasai.obsidiantodowidget`
- Min SDK 26, Compile SDK 34
- Version: 0.0.10

## Commands

```bash
./gradlew build          # compile and run checks
./gradlew assemble       # build APK
./gradlew test           # unit tests (minimal stubs only)
./gradlew connectedCheck # instrumented tests (requires device/emulator)
```

CI builds and signs a release APK on tag push via `.github/workflows/main.yml`.

## Architecture

### Core data flow

1. Widget instance created → `TodoWidgetConfigurationActivity` saves config to SharedPreferences as JSON (GSON).
2. `WidgetConfig` loads config and resolves the markdown file path, including dynamic date patterns like `{{yyyy-MM-dd}}`.
3. `TodoFactory.getTodosFromFile()` reads the file via `FsHelper` and extracts todo items using the regex:  
   `^([^\S\r\n]*)- \[(.)] ([^#\n]*#?(\d)?.*)$`
4. Results flow through `TodoRepo` (singleton `StateFlow<List<TodoItem>>`).
5. `TodoWidget` (extends `GlanceAppWidget`) renders the list as a `LazyColumn` of `CheckBoxItem` composables.
6. User interactions (checkbox toggle, refresh) invoke Glance `Action` callbacks that write changes back to the markdown file via `FsHelper.overwriteFile()` then call `TodoRepo.updateTodos()`.

### Key files

| File | Role |
|------|------|
| `TodoWidget.kt` | Widget UI, Glance receiver, action callbacks |
| `TodoWidgetReceiver.kt` | `GlanceAppWidgetReceiver` entry point |
| `TodoWidgetConfigurationActivity.kt` | Per-instance config UI |
| `WidgetConfig.kt` | Config data class; date-pattern substitution in filenames |
| `todo/TodoFactory.kt` | Markdown parser; header filtering logic |
| `todo/TodoRepo.kt` | Singleton state holder |
| `todo/TodoItem.kt` | Data class; state→emoji mapping; file update logic |
| `reminder/` | AlarmManager wrapper + BroadcastReceivers for task reminders |
| `util/FsHelper.kt` | External storage read/write |

### Glance vs standard Compose

The widget UI uses **Glance** (`androidx.glance`), not regular Compose. Glance has a restricted component set (no arbitrary Composables) and uses `GlanceTheme` instead of `MaterialTheme`. Interactions must go through `Action` objects, not lambdas.

### Config persistence

`WidgetConfig` is serialized to SharedPreferences with GSON. One preference entry per widget instance, keyed by `appWidgetId`. Dynamic filenames substitute date patterns at read time, not at save time.
