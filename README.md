# XposedSmsCode

在设备上识别短信验证码，按需自动输入、复制、通知、记录或拦截。

[English](README.en.md) · [下载（GitLab）](https://gitlab.com/linflame/xposedsmscode/-/releases/permalink/latest) · [下载（GitHub）](https://github.com/linflame5464/XposedSmsCode/releases/latest)

## 界面

- 参照 KernelSU 管理器实现 Material 3 与 MIUIX 双风格，首次安装默认 MIUIX
- MIUIX 玻璃顶栏、搜索、菜单与弹窗；Material 3 分段设置列表
- 可用宽度达到 840 dp 时切换为可折叠侧边导航栏，启用 MIUIX 悬浮底栏时除外
- 主题页可预览配色，调整纯黑背景、页面缩放和横向翻页手势

## 功能

- 验证码识别、自动输入、复制到剪贴板、Toast 与通知
- 短信拦截、标记已读、自动删除可分别设置；支持重复短信过滤
- 验证码规则集完全离线：先匹配自定义规则，再匹配内置规则。组内优先级从高到低（0–999），同分按 ID 升序；「测试解析」显示实际命中的规则
- 内置规则按关键词位置筛选候选，排除常见金额、日期、流量及链接等干扰，支持将 `123-456` 等分组数字合并。自定义规则按原文匹配公司和关键词，原样返回正则的首个完整匹配
- 在规则集里选择「重新匹配历史记录」，或在记录页重新匹配当前列表、所选记录或单条记录。确认后只更新选中的验证码。未命中记录可查看原因，默认保留，单独确认后方可删除未收藏的记录。不改系统短信，也不重新执行复制、输入或通知
- 验证码记录显示来源应用图标；记录、规则与设置支持 JSON 导入导出
- 记录按「卡」归属：显示卡名（备注 / 非本机SIM卡），号码只在详情里出现；换卡换槽不会错归类
- WebDAV 备份与恢复可选范围（设置 / 记录 / 全部），云端始终一个文件；定时同步同样可选范围
- 「设置 → 日志」点击导出、长按清空。每次处理按时间列出识别、去重、投递和各操作结果，不记录短信正文、验证码或发件人；详见[隐私与权限](PRIVACY.md)
- 系统应用固化（需 root）：解除部分后台限制，提升后台存活
- 后台与隐私选项：隐藏桌面图标、从最近任务隐藏

## 环境

- Android 13 及以上
- LibXposed API 102
- root 用于系统应用固化（含状态检查与升级同步），以及电源菜单中的重启作用域和重启手机

自动输入需要系统允许，锁屏或无法读取屏蔽列表时会跳过。开启拦截后，若系统无法提供当前短信的唯一标识，模块会保留正常投递，不再尝试从收件箱删除它。不同系统对长短信和服务号消息的处理可能不同。

## 下载

- [GitLab Releases](https://gitlab.com/linflame/xposedsmscode/-/releases/permalink/latest)
- [GitHub Releases](https://github.com/linflame5464/XposedSmsCode/releases/latest)
- APK 与系统应用模块均可在 Release 页面下载
- 应用内「设置 → 更新通道」可选择从 GitLab（默认）或 GitHub 检查更新

从 4.8 升级到 4.9 前，建议在「数据 → 备份数据」选择「全部数据」，并妥善保管未加密的备份。覆盖安装后请重启手机，旧电话进程在重启前仍可能使用旧规则。新版数据库不支持直接降级。

## 规则参考与鸣谢

特别感谢 [magisk317](https://github.com/magisk317) 和各位贡献者公开并持续维护验证码识别规则、测试样例和解析引擎。

- [magisk317/XposedSmsCode](https://github.com/magisk317/XposedSmsCode)：参考了自定义规则优先、通用规则兜底的分层匹配方式。
- [magisk-smscode-rules](https://gitlab.com/magisk3171/shared/magisk-smscode-rules/-/tree/f4c2855914e8e1d82397cf52b077c4f143e69a97)（GPLv3）：参考了多语言和机构专用规则，并使用公开样例验证识别结果。
- [magisk-smscode-core](https://gitlab.com/magisk3171/shared/magisk-smscode-core/-/blob/8dba4cc909fef6326515d4a19824e0a46964415a/rule/src/commonMain/kotlin/io/github/magisk317/smscode/rule/utils/SmsCodeUtils.kt)：参考了候选码过滤、单位排除和多关键词距离判定算法。

本项目将相近模板合并为可编辑的离线内置规则，不会联网下载规则或读取邮箱通知。

## 引用

基于 [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode)，使用LibXposed、Jetpack Compose、Material 3 与 Miuix。界面结构与主题系统参考 [KernelSU](https://github.com/tiann/KernelSU) 的 Compose 实现。短信拦截实现参考 [NekoSMS](https://github.com/apsun/NekoSMS)。源码按 [GPLv3](LICENSE) 发布，第三方组件保留各自许可。

## 更新日志

[查看完整更新日志](CHANGELOG.md)
