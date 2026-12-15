# XposedSmsCode

An on-device SMS verification-code module with optional auto-input, clipboard copying, notifications, history and interception.

[中文](README.md) · [Download](https://gitlab.com/linflame/xposedsmscode/-/releases/permalink/latest)

## Interface

- Material 3 and MIUIX styles based on KernelSU Manager, with MIUIX as the default on first install
- Glass app bars, search, menus and dialogs in MIUIX; segmented settings lists in Material 3
- A collapsible navigation rail at 840 dp of available width or more, unless the MIUIX floating bar is enabled
- Theme previews, pure black backgrounds, page scaling and swipe gesture settings

## Features

- Code recognition, auto-input, clipboard copying, Toast and notifications
- SMS interception, duplicate filtering, custom rules and built-in rule examples
- Code history with source-app icons; JSON import and export for records, rules and settings
- Records are attributed per SIM card: shows the card name (nickname / "Not in this device"), the number only in details, and swapping cards or slots never misattributes them
- WebDAV backup and restore support scopes (settings / records / all) while the cloud keeps a single file; scheduled sync can pick a scope too
- Module runtime log is always written to a file and can be exported to any location or cleared on demand
- System-app persistence (root required): lifts some background restrictions
- Background and privacy options: hide the launcher icon and hide from recent tasks

## Requirements

- Android 13 or newer
- LibXposed API 102
- Root is used only for system-app persistence and restarting the phone from the power menu

## Download

- [Latest release](https://gitlab.com/linflame/xposedsmscode/-/releases/permalink/latest)
- The APK and system-app module are available on the release page

## Credits

Based on [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode). Uses LibXposed, Jetpack Compose, Material 3 and Miuix. The UI structure and theme system follow [KernelSU](https://github.com/tiann/KernelSU)'s Compose implementation. SMS interception references [NekoSMS](https://github.com/apsun/NekoSMS). Licensed under [GPLv3](LICENSE); third-party components retain their respective licenses.

## Changelog

[View the full changelog](CHANGELOG.en.md)
