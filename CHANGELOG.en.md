# Changelog

[中文](CHANGELOG.md)

## 4.0

SIM & attribution
- SIM settings are now stored per card (ICCID), so codes stay attributed correctly after swapping slots or cards; records identify the card by the number captured at receive time
- History list shows only the card name: nickname for inserted cards (falls back to SIM 1/2), "Not in this device" for removed ones
- The SIM filter groups by card name; removed cards collapse into a single option
- Detail header is now two lines: date left / time right, card name left / number right; the full number only appears in details

Interception
- Cloud-SMS slot is resolved from sim_id using its real meaning (subscriptionId)
- Fixed raw-table rows never being deleted after blocking (HyperOS uses message_body), plus periodic cleanup of stale rows so they are not re-dispatched on boot
- Duplicate delivery across cloud and telephony channels is always de-duplicated, independent of the "filter duplicate SMS" switch

Logging
- File logging always on (including DEBUG details): 1 MB rotation, 2 backups, 7-day expiry
- Export the log from settings (choose path, defaults to Download); long-press to clear (with confirmation)
- New SMS delivery lag metric to separate upstream delay from module processing time

WebDAV
- Backup/restore supports scopes (settings / records / all) while keeping a single cloud file
- Scheduled sync can pick a scope; interval and scope collapse when scheduling is off

UI
- Unified backup/restore wording and secondary text colors (custom rows now follow the active theme)
- Updated the system-app module script
## 3.9

- Improved floating bottom-bar label coloring
- Added an icons-only floating bottom-bar mode

## 3.8

- Refined system-app wording and added background keep-alive settings
- Added battery-optimization exemption and system-app reminders for app-sent notifications
- Disabled "kill app process" while app-sent notifications are enabled

## 3.7

- Completed predictive back and swipe-back gestures
- Improved the display rules of the auto-input block page

## 3.6

- Improved module activation detection: accurately distinguishes active, restart-required and inactive states

## 3.5

- Code history now filters by app and SIM card, with favorites, search and batch management
- Record details open from a three-dot action in a dialog with app name, time and SIM info centered, the code highlighted and the raw SMS left-aligned
- Custom app icons can be assigned per record and applied automatically by the app name found in SMS
- SIM management reads and labels phone numbers; records are attributed to the matching slot
- Added automatic and manual cleanup for code history
- Added full data backup and restore
- Added WebDAV sync with manual and scheduled runs, merge deduplication and record trimming
- Pulling from the cloud now merges code history without replacing local settings
- The system-app module now refreshes to the current version after app updates
- Removed unused code, resources and redundant files

## 3.3

- Added import and export for settings, rules and verification-code records, with JSON backup and migration
- Added background and privacy options such as hiding the app from recent tasks
- Added filtering by app and keyword search for verification-code records

## 3.1

- Added Advanced options: install the app as a system app to lift some background restrictions
- The system-app module now syncs newer APKs automatically on boot

## 2.6

- Update dialog now offers three choices: don't remind, update now, or open in browser
- Update now downloads the APK to the system Download folder and opens the installer when complete
- Silent startup update checks skip versions marked as "don't remind"

## 2.5

- Unified the home module status card with normal settings rows in layout, height and icon size
- Material 3 module status now uses the standard segmented list item with vector CheckCircle / Cancel
- Matched the MIUIX module status title weight to normal settings rows

## 2.4

- Fixed MIUIX input dialogs (keywords, parser test, etc.) being pushed under the status bar by the keyboard
- Unified bottom-bar icons at 24dp; all labels now share the smallest font size that fits, with centered icon/label alignment
- Material 3 bottom bar keeps a full-width background while edge labels avoid the screen corner radius
- Automation now uses the SmartToy icon; removed legacy three-mode bottom-bar preferences and redundant code

## 2.3

- Rewrote the UI after KernelSU's Compose implementation: Material 3 / MIUIX modes, floating liquid-glass bottom bar, collapsing large app bars and segmented settings lists
- Added KernelSU-style theme settings: color mode, Monet, accent color, color style/spec, AMOLED, blur, floating bottom bar and interface scale
- Unified secondary screens (records, rules, app block); Material lists now use LazyColumn
- Restored pull-to-refresh on secondary screens and added haptic feedback on both styles
- Added a changelog section to update prompts and update-check dialogs
- Removed redundant code, empty directories and unused resources

## 2.2

- First stable release built on Jetpack Compose, with five tabs: Recognition / Automation / Notifications / Data / Settings
- Material 3 and MIUIX styles, with Material 3 as the default on first install
- Bottom bar supports icons only, icons with labels, and long-press to expand labels
- Floating liquid-glass bottom bar with press/slide animation and icon tinting
- Code history rewritten in Compose with search, multi-select, deletion, import and export
- Auto-input delay supports fractional seconds
- Moved to GitLab; update checks now read GitLab Releases
- Simplified Chinese, English and Traditional Chinese support
- Settings and record backup/restore, privacy notice and module connection status

