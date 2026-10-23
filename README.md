# XposedSmsCode

在设备上识别短信验证码，按需自动输入、复制、通知、记录或拦截。

[English](README.en.md)

## 界面

- Jetpack Compose 主界面，五个底栏：识别 / 自动化 / 通知 / 数据 / 设置
- Material 3 与 MIUIX 双风格，首次安装默认 Material 3
- 液态玻璃底栏为可选效果，默认关闭；切换风格时保留当前页面

## 功能

- 验证码识别、自动输入、复制到剪贴板、Toast 与通知
- 短信拦截、重复短信过滤与自定义规则
- 验证码历史记录，设置与记录备份 / 恢复
- 模块连接状态、隐私说明与检查更新

## 引用

基于 [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode)，使用 Xposed / LibXposed、Jetpack Compose、Material 3 与 Miuix。短信拦截实现参考 [NekoSMS](https://github.com/apsun/NekoSMS)。源码按 [GPLv3](LICENSE) 发布，第三方组件保留各自许可。
