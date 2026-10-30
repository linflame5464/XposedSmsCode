# XposedSmsCode

An on-device SMS verification-code module with optional auto-input, clipboard copying, notifications, history and interception.

[中文](README.md)

## Interface

- The UI is rewritten after KernelSU's Compose implementation, with five tabs: Recognition, Automation, Notifications, Data and Settings
- Material 3 and MIUIX styles, with MIUIX as the default; switching styles keeps the current page
- KernelSU-style floating liquid-glass bottom bar, segmented settings lists and collapsing large top app bars
- Settings → Theme: system / light / dark / AMOLED, Monet, accent color, color style and spec, blur, floating bottom bar, liquid glass and interface scale

## Features

- Code recognition, auto-input, clipboard copying, Toast and notifications
- SMS interception, duplicate filtering and custom rules
- Code history, plus settings and history backup/restore
- Module connection status, privacy notice and update check

## Credits

Based on [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode). Uses Xposed / LibXposed, Jetpack Compose, Material 3 and Miuix. The UI structure and theme system follow [KernelSU](https://github.com/tiann/KernelSU)'s Compose implementation. SMS interception references [NekoSMS](https://github.com/apsun/NekoSMS). Licensed under [GPLv3](LICENSE); third-party components retain their respective licenses.
