# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Markdown Todo Widget: an Android home screen widget (Kotlin, Gradle) that reads markdown notes (e.g. in an Obsidian vault) from device storage and renders interactive todo lists via Jetpack Glance (AppWidget DSL built on Compose).

- Namespace: `org.dermah.markdowntodowidget`
- Min SDK 26, compile and target SDK 37
- Toolchain: AGP 9.4 with built-in Kotlin (Compose compiler plugin 2.4.21), Gradle 9.6, JDK 17, Compose BOM 2026.09, Glance 1.2
- Version: 0.0.12

## Commands

```bash
# Needs JDK 17 (e.g. JAVA_HOME=/path/to/jdk17 ./gradlew build)
./gradlew build          # compile and run checks
./gradlew assemble       # build APK
./gradlew test           # unit tests (minimal stubs only)
./gradlew connectedCheck # instrumented tests (requires device/emulator)
```

CI builds and signs a release APK on tag push via `.github/workflows/main.yml`. Tags containing `+` (e.g. `v0.0.12+abc1234`) are published as pre-releases.

Debug builds use the application ID suffix `.debug` and the label "Markdown Todo Widget Debug", so they install next to the release build (which is signed with a different key).

## Architecture

### Core data flow

1. Widget instance created → `TodoWidgetConfigurationActivity` saves config to SharedPreferences as JSON (GSON).
2. `WidgetConfig` loads config and resolves the markdown file path, including dynamic date patterns like `{{yyyy-MM-dd}}`.
3. `TodoFactory.getTodosFromFile()` reads the file via `FsHelper` and extracts todo items using the regex:  
   `^([^\S\r\n]*)- \[(.)] ([^#\n]*#?(\d)?.*)$`
4. Results flow through `TodoRepo` (singleton `StateFlow<List<TodoItem>>`).
5. `TodoWidget` (extends `GlanceAppWidget`) renders the list as a `LazyColumn` of `CheckBoxItem` composables.
6. User interactions (checkbox toggle) invoke Glance `Action` callbacks that write changes back to the markdown file via `FsHelper.overwriteFile()` then call `TodoRepo.updateTodos()`.
7. The header's plus button opens `AddTodoActivity`, which inserts a task with `TodoFactory.addTodo()` and refreshes the widgets directly.
8. `NoteChangeWatcher` schedules a JobScheduler content-trigger job on MediaStore files, so edits from Obsidian or a sync refresh the widgets even when the app is not running. Android may defer the job in battery saver.

### Key files

| File | Role |
|------|------|
| `TodoWidget.kt` | Widget UI, `TodoWidgetReceiver` (Glance receiver), action callbacks |
| `TodoWidgetConfigurationActivity.kt` | Per-instance config UI |
| `AddTodoActivity.kt` | Add-task pop-up opened from the widget's plus button |
| `WidgetConfig.kt` | Config data class; date-pattern substitution in filenames |
| `todo/TodoFactory.kt` | Markdown parser; header filtering logic |
| `todo/TodoRepo.kt` | Singleton state holder |
| `todo/TodoItem.kt` | Data class; state→emoji mapping; file update logic |
| `reminder/` | AlarmManager wrapper + BroadcastReceivers for task reminders |
| `util/FsHelper.kt` | External storage read/write |
| `util/NoteChangeWatcher.kt` | Content-trigger job that refreshes widgets when a note changes |

### Glance vs standard Compose

The widget UI uses **Glance** (`androidx.glance`), not regular Compose. Glance has a restricted component set (no arbitrary Composables) and uses `GlanceTheme` instead of `MaterialTheme`. Interactions must go through `Action` objects, not lambdas.

### Config persistence

`WidgetConfig` is serialized to SharedPreferences with GSON. One preference entry per widget instance, keyed by `appWidgetId`. Dynamic filenames substitute date patterns at read time, not at save time.
