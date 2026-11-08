# Obsidian Todo Widget
An Android home-screen widget that shows the tasks from an Obsidian markdown note and lets you tick them off, add new ones and get reminders, all without opening Obsidian. Based on [YukiGasai/obsidian-todo-widget](https://github.com/YukiGasai/obsidian-todo-widget).

## Screenshots
<table>
  <tr>
    <td align="center"><img src="docs/screenshots/widget-light.png" width="150" alt="Widget in light mode"></td>
    <td align="center"><img src="docs/screenshots/widget-dark.png" width="150" alt="Widget in dark mode"></td>
    <td align="center"><img src="docs/screenshots/widget-green.png" width="150" alt="Widget with a green Material You theme"></td>
    <td align="center"><img src="docs/screenshots/widget-salmon.png" width="150" alt="Widget with a salmon Material You theme"></td>
    <td align="center"><img src="docs/screenshots/widget-brown.png" width="150" alt="Widget with a brown Material You theme"></td>
  </tr>
</table>
<table>
  <tr>
    <td align="center"><img src="docs/screenshots/add-panel.png" width="220" alt="Add-task panel with the keyboard open"><br>Add a task</td>
    <td align="center"><img src="docs/screenshots/reminders.png" width="220" alt="App main screen with upcoming reminders and vaults"><br>Reminders and vaults</td>
    <td align="center"><img src="docs/screenshots/config.png" width="220" alt="Widget configuration screen"><br>Widget setup</td>
  </tr>
</table>

## Features
- **Tasks from any note:** a fixed file or a daily note (`{{yyyy-MM-dd}}`), optionally limited to one heading. Tick tasks off right on the home screen. Use several widgets for different notes.
- **Quick add:** the + button adds a task to the note, with an optional reminder.
- **Reminders:** `📅 2026-10-24 18:20`, `📅 2026-10-24`, `@2026-10-24 18:20`, `@2026-10-24` or `@18:20` (time only means today). Date-only reminders use the default time set in the app (09:00 unless changed).
- **The app's main screen** lists upcoming reminders and the vaults your widgets pick from.
- **Stays in sync** with edits from Obsidian or a sync app (Android may delay this in battery saver). Follows your Material You colours and dark mode.
- **Options per widget:** hide done tasks, add a completion date (`✅ YYYY-MM-DD`) when ticking, and limit how many tasks show before a "See more" link. The footer has "Open note" and "Refresh".

## Install
1. Download the APK from the [latest release](https://github.com/Dermah/obsidian-todo-widget/releases/latest) and install it.
1. Open the app once. It opens Android's "All files access" settings page; turn it on for the app so it can read and update your notes. (On Android 8–10 it asks for the storage permission instead.) If you skip it, the main screen has a "Grant file access" button.
1. Allow notifications if you want reminders.

## Setup
1. Optional: add your vaults on the app's main screen with "Add vault".
1. Long-press the home screen, open Widgets and drag the widget onto the home screen.
1. Pick the vault, or press "Select" next to Folder Path to choose a folder. The vault name is detected from the vault's `.obsidian` folder.
1. In File Name, press "Browse" to pick a note or type a name or date pattern.
1. Optional: pick or type a heading in "Limit to Header", and turn on "Include Sub Header" to include the headings below it.
1. Optional: set "Hide task that are done", "Add completion date" and the number of tasks shown before "See more" (0 shows all).
1. Press Done.

Note:
- The widget needs Android 8.0 (API 26) or later.
- Make sure the date format inside the curly brackets exists. Here are some [options](https://www.datetimeformatter.com/how-to-format-date-time-in-java-8/)

## Filename examples
### Static file
- `Quicknote`
- `Todos`

### Daily note
- `{{yyyy-MM-dd}}`
- `Daily-{{dd}}-{{MM}}-{{yyyy}}`
