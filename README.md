# XposedSmsCode

在设备上识别短信验证码，按需自动输入、复制、通知、记录或拦截。

[English](README.en.md)

## 界面

- 界面完全依照 KernelSU 的 Compose 实现重写：五个底栏页面为识别 / 自动化 / 通知 / 数据 / 设置
- Material 3 与 MIUIX 双风格，首次安装默认 MIUIX；切换风格时保留当前页面
- KernelSU 同款悬浮液态玻璃底栏、分段设置列表与可折叠大标题顶栏
- 设置 → 主题设置：跟随系统 / 浅色 / 深色 / AMOLED、Monet、强调色、色彩风格与色彩标准、模糊、悬浮底栏、液态玻璃、界面缩放

## 功能

- 验证码识别、自动输入、复制到剪贴板、Toast 与通知
- 短信拦截、重复短信过滤与自定义规则
- 验证码历史记录，设置与记录备份 / 恢复
- 模块连接状态、隐私说明与检查更新

## 引用

基于 [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode)，使用 Xposed / LibXposed、Jetpack Compose、Material 3 与 Miuix。界面结构与主题系统参考 [KernelSU](https://github.com/tiann/KernelSU) 的 Compose 实现。短信拦截实现参考 [NekoSMS](https://github.com/apsun/NekoSMS)。源码按 [GPLv3](LICENSE) 发布，第三方组件保留各自许可。
