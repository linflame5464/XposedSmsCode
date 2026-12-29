# XposedSmsCode

An on-device SMS verification-code module with optional auto-input, clipboard copying, notifications, history and interception.

[中文](README.md) · [Download (GitLab)](https://gitlab.com/linflame/xposedsmscode/-/releases/permalink/latest) · [Download (GitHub)](https://github.com/linflame5464/XposedSmsCode/releases/latest)

## Interface

- Material 3 and MIUIX styles based on KernelSU Manager, with MIUIX as the default on first install
- Glass app bars, search, menus and dialogs in MIUIX; segmented settings lists in Material 3
- A collapsible navigation rail at 840 dp of available width or more, unless the MIUIX floating bar is enabled
- Theme previews, pure black backgrounds, page scaling and swipe gesture settings

## Features

- Code recognition, auto-input, clipboard copying, Toast and notifications
- Separate settings for SMS interception, marking as read and automatic deletion; duplicate filtering
- Offline rule sets: custom rules run before built-ins. Within each group, higher priorities (0–999) run first, with lower IDs breaking ties. Test parsing shows the matching rule
- Built-ins prefer candidates near keywords, reject common amounts, dates, data quantities and links, and join grouped digits such as `123-456`. Custom rules use literal company and keyword filters and return the first full regex match unchanged
- Recheck all saved history, the current list, selected records or a single message. Confirmation updates only the chosen codes. Review why entries did not match and optionally remove non-favorites with separate confirmation. This does not change system messages or trigger copying, auto-input or notifications
- Code history with source-app icons; JSON import and export for records, rules and settings
- Records are attributed per SIM card: shows the card name (nickname / "Not in this device"), the number only in details, and swapping cards or slots never misattributes them
- WebDAV backup and restore support scopes (settings / records / all) while the cloud keeps a single file; scheduled sync can pick a scope too
- Tap Settings → Logs to export a timeline per processing attempt, or long-press to clear. Logs omit message text, codes and senders. See [Privacy and permissions (Chinese)](PRIVACY.md)
- System-app persistence (root required): lifts some background restrictions
- Background and privacy options: hide the launcher icon and hide from recent tasks

## Requirements

- Android 13 or newer
- LibXposed API 102
- Root is used for system-app persistence (including status checks and update sync) and for restarting the scope or phone from the power menu

Auto-input requires system permission and is skipped when the phone is locked or the blocklist is unavailable. If interception is enabled but Android cannot uniquely identify the current SMS, the module allows normal delivery and does not try to delete it from the inbox. Multipart and service messages may behave differently across devices.

## Download

- [GitLab Releases](https://gitlab.com/linflame/xposedsmscode/-/releases/permalink/latest)
- [GitHub Releases](https://github.com/linflame5464/XposedSmsCode/releases/latest)
- The APK and system-app module are available on the release page
- In the app, use Settings → Update channel to choose GitLab (default) or GitHub

Before upgrading from 4.8 to 4.9, back up all data from the Data tab and keep the unencrypted backup safe. Install over the existing app and restart the phone so the phone process loads the new rules. The upgraded database does not support downgrading in place.

## Rule sources and acknowledgments

Special thanks to [magisk317](https://github.com/magisk317) and all contributors for sharing and maintaining their verification rules, test cases and parsing engine.

- [magisk317/XposedSmsCode](https://github.com/magisk317/XposedSmsCode) inspired the layered matching order, with custom rules first and general rules as a fallback.
- [magisk-smscode-rules](https://gitlab.com/magisk3171/shared/magisk-smscode-rules/-/tree/f4c2855914e8e1d82397cf52b077c4f143e69a97) (GPLv3) informed the multilingual and service-specific rules. We also used its public examples to verify extraction results.
- [magisk-smscode-core](https://gitlab.com/magisk3171/shared/magisk-smscode-core/-/blob/8dba4cc909fef6326515d4a19824e0a46964415a/rule/src/commonMain/kotlin/io/github/magisk317/smscode/rule/utils/SmsCodeUtils.kt) informed candidate filtering, unit exclusions and distance calculations across multiple keywords.

This project combines related templates into editable offline rules. The app does not fetch remote rules or read email notifications.

## Credits

Based on [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode). Uses LibXposed, Jetpack Compose, Material 3 and Miuix. The UI structure and theme system follow [KernelSU](https://github.com/tiann/KernelSU)'s Compose implementation. SMS interception references [NekoSMS](https://github.com/apsun/NekoSMS). Licensed under [GPLv3](LICENSE); third-party components retain their respective licenses.

## Changelog

[View the full changelog](CHANGELOG.en.md)
