# Changelog

[中文](CHANGELOG.md)

## 5.1

### LibXposed and activation

- LibXposed API 103 compatibility: runtime compatibility is now based on the module's minimum API instead of requiring version 102, so hooks load, heartbeats are accepted and scope requests work on API 103
- Fixed scope services being ignored on API 103, restoring activation detection, scope access and hook reloading in the phone and SMS processes

### System-app persistence

- Status now follows the system-app identity reported by the package manager; a meta module no longer blocks installation or determines activation
- A mount-component hint appears only while inactive and no meta module is detected; no hint is shown once active
- Apps mounted by a third-party persistence module are identified separately instead of being reported as this module active or pending

## 5.0

### Simplified rules

- Simplified the built-in rules while keeping existing databases and older rule backups compatible during migration

### Android and module compatibility

- Minimum Android version is now 8.0 (API 26), with compatibility for Android 8–12L splash themes, app lists, notifications, clipboard and ContentProvider interfaces
- LibXposed API 102 only: removed the legacy API 82 dependency, module metadata and calls; permission, input-injection and SMS hooks are selected by Android version
- Updated MIUIX to 0.9.5-rc08. Android 8–12L uses plain backgrounds and static color seeds, while Android 13 and newer keeps glass and blur effects

### Auto-input and notifications

- Restored the pre-4.8 auto-input trigger behavior: skip only when the foreground app is explicitly on the input blocklist or the system confirms the device is locked. Uncertain permission state or an unreadable blocklist or foreground app no longer skips input
- Notifications fall back to the phone service when app-sent notifications fail, have no permission or are disabled by the notification channel
- Notification runtime permission, the app-wide notification switch and the code-notification channel are checked separately; permission is requested again only when restored settings enable app sending

### Fixes and adjustments

- Removed the forced clipboard-preview masking and sensitive-content flag; copied verification codes are shown as plain text again
- Fixed stale scope data after the framework service reconnects; scope restart is not attempted until the current service is confirmed

## 4.9

### Code recognition and rules

- Replaced hard-coded matching logic with nine offline built-in rules for WhatsApp, banks, carriers, a unified login portal and multilingual messages. Each rule has a name and description and can be searched, edited, disabled, deleted or restored
- Custom rules run before built-ins. Both groups support priorities from 0 to 999, highest first. Test parsing shows which rule matched
- Built-ins can extract `123456` from grouped codes such as `123-456` and `123 456`. Matching considers multiple keywords and filters common amounts, dates, data quantities, links and trailing app hashes
- Older custom rule backups are supported. New rule backups preserve names, descriptions, enabled states and priorities. Merging during WebDAV backup keeps existing local rules instead of overwriting them with older cloud copies

### Code history

- Recheck all history, the current filtered list, selected records or a single record. Preview old and new codes and choose which to update, without triggering copying, auto-input or notifications
- Review unmatched entries, the reasons and original messages. Entries are kept by default. Deletion requires separate confirmation and excludes favorites. None of these actions changes system messages

### Other improvements

- Wait for the first unlock after boot before reading settings and retry temporary failures
- Updated MIUIX, improved button spacing and restored the progress indicator while waiting for the rules list to appear on subsequent visits
- Updated the build tools to Gradle 9.9.4, AGP 9.5.3 and Kotlin 2.5.0

**This update upgrades the local database. Back up all data before updating, install over the existing app and restart your phone. Do not downgrade in place.**

## 4.8

### Message handling

- Reduced duplicate notifications, clipboard updates and records when the same message arrives through multiple channels. Identical codes on different SIMs are handled separately when the SIMs can be identified
- If the current SMS cannot be identified for blocking, the system delivers it normally. The module no longer searches the inbox afterward to modify it
- Marking as read and automatic deletion require a unique match. A partial service message preview is no longer enough to act on the most recent message
- Auto-input is skipped when the screen is locked, permissions are missing or the input blocklist cannot be read
- Fixed code notifications replacing one another, taps copying the wrong code and incorrect timeouts for notifications sent by the app

### Records, logs and privacy

- Pending records are restored individually and removed from temporary storage only after the database confirms the write. A corrupt entry no longer stops recovery of the others
- Diagnostic logs now show a timeline for each processing attempt, including timings, outcomes and reasons for skipped steps. Exports use the app language
- New logs omit message bodies, codes, senders and foreground app names. Processes receive only the settings they need, and the duplicate detection cache stores fingerprints and timestamps instead of message text

### Interface and module status

- The phone process and system framework are tracked separately so late responses from an older process cannot overwrite the current activation status
- Records, rules, the input blocklist and SIM management show a progress bar under the title only when needed. Saving rules and syncing with WebDAV use the same bar without shifting the list

**We recommend restarting your phone after updating.**

## 4.7

- Added a power menu option to restart apps in the module scope without restarting the system framework
- Added a WebDAV connection test before saving and prevented backups, restores and scheduled syncs from overlapping
- Expanded the Hook fingerprint coverage to improve module activation detection
- Read localized release notes from the repository for the selected update channel
- Restricted cross-process access to code records and preferences and updated the privacy notice
- Removed the gray background behind verification codes in Miuix and added a four-pointed star to the notification icon
- Fixed lists jumping when opening certain screens

**We recommend restarting your phone after updating.**

## 4.6

- Synced the repository to GitHub and added an update channel selector

## 4.5

### New interface

- Synced the latest KernelSU interface style
- Main navigation simplified to four tabs: Home, Actions, Data, Settings; notifications moved to a separate page under Actions
- Added a system launch animation based on the app icon

### Performance

- Major performance improvements that reduce UI stutter
- Optimized cold start by reducing duplicate work and blocking during startup
- Secondary pages now defer heavy content until after the navigation transition for smoother page changes
- Added Baseline Profile precompilation for key paths including startup, home navigation and theme settings
- Rewrote the input-block settings page: the app list loads row by row, shares scan results, and improves icon caching and alphabet indexing
- Optimized data loading for code records and rules, reducing repeated queries and unnecessary waits

### Other improvements

- Added an "Include WebDAV settings" switch to the local backup dialog, off by default. When enabled, backing up app settings or all data includes the WebDAV URL, credentials and sync settings; restoring reapplies the scheduled sync configuration.
- Fixed WebDAV scope boundaries, stale alarms firing after scheduled sync was disabled, and possible data loss while restoring record files.
- Fixed import/export dialogs losing state after Activity recreation, SIM permission handling, and UI scale percentage display.

## 4.4

- Added: detect and support third-party modules that persist the app as a system app
- Fixed: thread leak in the phone process after long uptime
- Fixed: exception-safe init, parsing timeout and pass-through on repeated failures
- Fixed: hook signature not invalidating after module updates
- Improved: modernized SMS pipeline, permission hooks and package layout

## 4.3

- Fixed restored settings overwriting the device's own SIM settings
- Improved cloud sync: scheduled sync always merges records, backup mode can be merge or overwrite, and the server is checked before backing up

## 4.2

- Fixed: deleting verification-code messages in ColorOS
- Fixed: log output scope and completeness
- UI changes

## 4.1

- Support for service/RCS verification codes in ColorOS / HyperOS
- Added "mark as read"; blocking, reading and deleting are independent
- Cross-channel deduplication and automatic scope requests on startup

## 4.0

- SIM settings are stored per phone number, so codes stay attributed correctly after swapping cards or slots
- Fixed code recognition and interception for HyperOS cloud SMS (push / secondary-SIM channel)
- WebDAV: backup, restore and scheduled sync can each target a scope
- Fixed the app list not loading after granting the app-list permission until the app restarts
- The log can now be exported from settings

## 3.9

- Improved floating bottom-bar label coloring
- Added an icons-only floating bottom-bar mode

## 3.8

- Refined system-app wording and added background keep-alive settings
- Added battery-optimization exemption and system-app reminders for app-sent notifications
- Disabled "kill app process" while app-sent notifications are enabled
- Added KernelSU meta-module support: mounting is required and a reminder is shown on install

## 3.7

- Completed predictive back and swipe-back gestures
- Improved the display rules of the auto-input block page

## 3.6

- Improved module activation detection: accurately distinguishes active, restart-required and inactive states

## 3.5

- Code history now filters by app and SIM card, with favorites, search and batch management
- Record details open from a three-dot action in a dialog, with app name, time and SIM info centered, the code highlighted and the raw SMS left-aligned
- Custom app icons can be assigned per record and applied automatically by the app name found in SMS
- SIM management reads and labels phone numbers; records are attributed to the matching slot
- Added automatic and manual cleanup for code history
- Added full data backup and restore
- Added WebDAV sync with manual and scheduled runs, merge deduplication, record trimming, and record-only merging without overwriting local settings
- The system-app module now refreshes to the current version after app updates

## 3.3

- Added import and export for settings, rules and verification-code records, with JSON backup and migration
- Added background and privacy options such as hiding the app from recent tasks
- Added filtering by app and keyword search for verification-code records

## 3.1

- Added Advanced options: install the app as a system app to lift some background restrictions
- The system-app module now syncs newer APKs automatically on boot

## 2.6

- Update dialog now offers three choices: don't remind, update now, or open in browser; update now downloads the APK to Download and opens the installer
- Silent startup update checks skip versions marked as "don't remind"

## 2.5

- Unified the home module status card with normal settings rows in layout, height and icon size
- Module status now uses the standard segmented list item with vector CheckCircle / Cancel, and the Miuix title weight matches settings rows

## 2.4

- Fixed Miuix input dialogs (keywords, parser test, etc.) being pushed under the status bar by the keyboard
- Unified bottom-bar icons at 24dp; labels use the smallest font size that fits and are centered
- Material 3 bottom bar keeps a full-width background while edge labels avoid the screen corner radius
- Automation now uses the SmartToy icon; removed legacy three-mode bottom-bar preferences

## 2.3

- Rewrote the UI after KernelSU's Compose implementation: Material 3 / Miuix modes, floating liquid-glass bottom bar, collapsing large app bars and segmented settings lists
- Added KernelSU-style theme settings: color mode, Monet, accent color, color style/spec, AMOLED, blur, floating bottom bar and interface scale
- Unified secondary screens (records, rules, app block); Material lists now use LazyColumn, with pull-to-refresh and haptic feedback restored
- Added a changelog section to update prompts and update-check dialogs

## 2.2

- First stable release built on Jetpack Compose, with five tabs: Recognition / Automation / Notifications / Data / Settings
- Material 3 and Miuix styles, with Material 3 as the default on first install
- Bottom bar supports icons only, icons with labels, and long-press to expand labels
- Floating liquid-glass bottom bar with press/slide animation and icon tinting
- Code history rewritten in Compose, with search, multi-select, delete and import/export
- Auto-input delay supports fractional seconds
- Moved to GitLab; update checks now read GitLab Releases
- Simplified Chinese / English / Traditional Chinese
- Settings and code-history backup/restore, privacy notice and module connection status
