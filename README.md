# XposedSmsCode

在设备上识别短信验证码，按需自动输入、复制、通知、记录或拦截。当前版本：**3.2**。

[English](README.en.md) · [下载](https://gitlab.com/linflame/xposedsmscode/-/releases/v3.2)

## 界面

- 参照 KernelSU 的 Compose 实现彻底重写：五个底栏页面为识别 / 自动化 / 通知 / 数据 / 设置
- Material 3 与 MIUIX 双风格，首次安装默认 MIUIX；切换风格时保留当前页面
- KernelSU 同款悬浮液态玻璃底栏、分段设置列表与可折叠大标题顶栏
- 设置 → 主题设置：跟随系统 / 浅色 / 深色 / AMOLED、Monet、强调色、色彩风格与色彩标准、模糊、悬浮底栏、液态玻璃、界面缩放

## 功能

- 验证码识别、自动输入、复制到剪贴板、Toast 与通知
- 短信拦截、重复短信过滤、自定义规则与内置规则示例
- 验证码记录显示来源应用图标；记录、规则与设置支持 JSON 导入导出
- 系统应用固化（需 root）：解除小米系统对第三方应用读取系统广播的限制，解决部分应用验证码延迟问题；支持开机同步新版 APK
- 后台与隐私选项：隐藏桌面图标、从最近任务隐藏
- 启动或手动检查更新，支持直接下载 APK 或浏览器打开 Release
- 隐私政策、模块连接状态与可选打赏入口

## 环境

- Android 13 及以上
- LSPosed / Xposed
- root 仅用于系统应用固化

## 下载

- [最新 Release](https://gitlab.com/linflame/xposedsmscode/-/releases/v3.2)
- APK 与系统应用模块均可在 Release 页面下载

## 引用

基于 [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode)，使用 Xposed / LibXposed、Jetpack Compose、Material 3 与 Miuix。界面结构与主题系统参考 [KernelSU](https://github.com/tiann/KernelSU) 的 Compose 实现。短信拦截实现参考 [NekoSMS](https://github.com/apsun/NekoSMS)。源码按 [GPLv3](LICENSE) 发布，第三方组件保留各自许可。
