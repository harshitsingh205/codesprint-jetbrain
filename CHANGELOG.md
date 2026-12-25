# Changelog

All notable changes to CodeSprint for JetBrains IDEs are documented here.

## 1.1.1

- Replaced experimental list cell renderer helper in Settings with a standard Swing DefaultListCellRenderer for zero compatibility warnings across all IDE versions (2023.3 through latest).

## 1.1.0

- Added a timestamp-based Stopwatch mode alongside Pomodoro, accessible from a modern segmented switcher directly below the greeting.
- Stopwatch supports start, pause, resume, reset (with confirmation when unsaved time exists), lap recording with split and total times, and saving elapsed sessions (1m minimum) directly to today's focus goal, statistics, weekly chart, and streaks.
- Added a subtle running indicator dot on the inactive mode tab and full status bar / Tools menu support for both Stopwatch and Pomodoro.
- Stopwatch state, laps, and selected mode are persisted locally and survive IDE restarts seamlessly.
- Added a smooth, theme-aware shimmer loading skeleton UI matching the dashboard layout during initial tool window load.

## 1.0.2

- Replaced deprecated SimpleListCellRenderer with modern Kotlin UI DSL textListCellRenderer for full forward compatibility with future IntelliJ releases.

## 1.0.1

- Improved compatibility with latest IntelliJ Platform releases (removed deprecated status bar API override).

## 1.0.0

- Initial release for Android Studio and all IntelliJ-based IDEs (2023.3 and newer), ported from the CodeSprint VS Code extension.
- Tool window dashboard with a Pomodoro focus timer (25 / 5 / 15 minutes by default), start, pause, resume, reset and session-type switching.
- Timestamp-based timer that survives IDE restarts; a session that finishes while the IDE is closed is credited on the next start.
- Daily goal with presets and a custom target, plus statistics for today, sessions, weekly focus time, goal completion, current streak and longest streak.
- Seven day overview chart and daily motivational messages.
- Status bar timer widget; click to start, pause or resume.
- Notifications when a session ends, with a one-click action to start the suggested break or the next focus session.
- Periodic motivational quotes (status bar, notification or both), configurable from Settings | Tools | CodeSprint.
- Native look and feel: follows the IDE theme and scaling, with keyboard navigation and accessibility labels.
- All data stored locally; no account, no network access, no telemetry.
