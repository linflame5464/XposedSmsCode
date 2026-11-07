# XposedSmsCode

在设备上识别短信验证码，按需自动输入、复制、通知、记录或拦截。

[English](README.en.md) · [下载](https://gitlab.com/linflame/xposedsmscode/-/releases/permalink/latest)

## 界面

- 参照 KernelSU 实现彻底重写
- Material 3 与 MIUIX 双风格，首次安装默认 MIUIX
- KernelSU 同款悬浮液态玻璃底栏、分段设置列表与可折叠大标题顶栏

## 功能

- 验证码识别、自动输入、复制到剪贴板、Toast 与通知
- 短信拦截、重复短信过滤、自定义规则与内置规则示例
- 验证码记录显示来源应用图标；记录、规则与设置支持 JSON 导入导出
- 系统应用固化（需 root）：解除部分后台限制，提升后台存活
- 后台与隐私选项：隐藏桌面图标、从最近任务隐藏

## 环境

- Android 13 及以上
- LibXposed api 102
- root 仅用于系统应用固化

## 下载

- [最新 Release](https://gitlab.com/linflame/xposedsmscode/-/releases/permalink/latest)
- APK 与系统应用模块均可在 Release 页面下载

## 引用

基于 [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode)，使用LibXposed、Jetpack Compose、Material 3 与 Miuix。界面结构与主题系统参考 [KernelSU](https://github.com/tiann/KernelSU) 的 Compose 实现。短信拦截实现参考 [NekoSMS](https://github.com/apsun/NekoSMS)。源码按 [GPLv3](LICENSE) 发布，第三方组件保留各自许可。

## 更新日志

[查看完整更新日志](CHANGELOG.md)
