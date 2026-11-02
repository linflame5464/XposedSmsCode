# Changelog

## 3.6

- 完善模块激活检测：结合 Hook 心跳中的模块版本与源码指纹，准确区分「已激活」「需要重启」「未激活」
- 首次启用模块，或更新后 Hook 尚未重新加载时提示重启，不再误报为已生效
- 未检测到运行中的 Hook 时明确提示未激活，并给出在 LSPosed 中启用的指引
- 首页状态卡片对齐 KernelSU 布局：Material 3 使用列表行，Miuix 使用卡片，空心状态图标，配色随主题动态取色
- 修复状态卡片与下方设置区域宽度不一致的问题
- 清理冗余代码与资源

### English

- Improved activation detection: the module now compares the running hook version and hook source fingerprint to tell active, restart-required and inactive states apart
- Shows a restart prompt on first activation or when updated hooks have not been reloaded yet, instead of reporting the module as active
- Clearly reports an inactive module and points to enabling it in LSPosed
- Home status card now follows KernelSU's layout: a list row on Material 3, a card on Miuix, with outlined status icons and theme-driven dynamic colors
- Fixed the status card width not matching the settings sections below
- Removed redundant code and resources

## 3.5

- 验证码记录新增按应用、按 SIM 卡筛选，支持收藏夹、搜索与批量管理
- 记录详情改为三点入口打开弹窗，应用名、时间与 SIM 卡信息居中显示，验证码居中突出，短信原文左对齐
- 新增自定义应用图标：可为记录指定应用图标，并按短信中的应用名自动套用
- 新增 SIM 卡管理：读取与备注号码，记录自动归属对应卡槽
- 新增记录自动清理规则与手动清理入口
- 新增全部数据备份与恢复
- 新增 WebDAV 云同步，支持手动与定时同步、合并去重和记录裁剪
- 拉取同步只合并验证码记录，不再覆盖本机设置
- 系统固化模块在应用更新后自动同步到当前版本
- 清理无用代码、资源与冗余文件

### English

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

- 参照 KernelSU 界面彻底重写，统一 Material 3 与 MIUIX 双风格，重新整理设置、记录、规则和弹窗体验
- 新增设置、规则与验证码记录的导入导出，支持 JSON 备份和迁移
- 新增系统应用固化：解除小米系统对第三方应用读取系统广播的限制，解决部分应用验证码延迟问题
- 新增从最近任务隐藏等后台等功能
- 新增验证码记录按应用筛选和关键词搜索

### English

- Fully rebuilt the UI around KernelSU: unified Material 3 and MIUIX styles, and reorganized settings, records, rules and dialogs
- Added import and export for settings, rules and verification-code records, with JSON backup and migration
- Added system-app persistence to remove Xiaomi's restriction on third-party apps reading system broadcasts and fix verification-code delays in some apps
- Added background and privacy options such as hiding the app from recent tasks
- Added filtering by app and keyword search for verification-code records

## 3.2

- 参照 KernelSU 界面彻底重写，统一 Material 3 与 MIUIX 双风格，重新整理设置、记录、规则和弹窗体验
- 新增设置、规则与验证码记录的导入导出，支持 JSON 备份和迁移
- 新增系统应用固化：解除小米系统对第三方应用读取系统广播的限制，解决部分应用验证码延迟问题
- 新增从最近任务隐藏等后台等功能

### English

- Fully rebuilt the UI around KernelSU: unified Material 3 and MIUIX styles, and reorganized settings, records, rules and dialogs
- Added import and export for settings, rules and verification-code records, with JSON backup and migration
- Added system-app persistence to remove Xiaomi's restriction on third-party apps reading system broadcasts and fix verification-code delays in some apps
- Added background and privacy options such as hiding the app from recent tasks

## 3.1

- 新增高级选项：将应用固化为系统应用，解除小米系统对第三方应用读取系统广播的限制，解决部分应用验证码接收与识别延迟过长的问题
- 系统应用模块支持开机自动同步新版 APK

### English

- Added Advanced options: install the app as a system app to bypass Xiaomi's restrictions on third-party apps reading system broadcasts, fixing long verification-code delays in some apps
- The system-app module now syncs newer APKs automatically on boot

## 3.0

- 采用kernelsu界面全面重构

## 2.6

- 更新弹窗改为三个选项：不再提醒、直接更新、浏览器更新
- 直接更新下载 APK 到系统 Download 目录，完成后自动拉起安装器
- 启动静默更新检查会跳过“不再提醒”的版本

### English

- Update dialog now offers three choices: don't remind, update now, or open in browser
- Update now downloads the APK to the system Download folder and opens the installer when complete
- Silent startup update checks skip versions marked as "don't remind"

## 2.5

- 首页模块状态卡与普通设置项统一布局、高度和图标尺寸
- MD3 模块状态直接使用标准分段列表项，改用矢量 CheckCircle / Cancel
- MIUIX 模块状态标题字重与普通设置项统一

### English

- Unified the home module status card with normal settings rows in layout, height and icon size
- Material 3 module status now uses the standard segmented list item with vector CheckCircle / Cancel
- Matched the MIUIX module status title weight to normal settings rows

## 2.4

- 修复 MIUIX 下验证码关键词、测试解析等输入弹窗被键盘顶到状态栏的问题
- 两种主题的底栏图标统一为 24dp；标签统一使用能容纳全部标签的最小字号，图标与文字居中对齐
- MD3 底栏首尾标签避让屏幕圆角，底栏背景保持通栏
- 自动化页图标改用 SmartToy；清理三态底栏遗留配置与冗余代码

### English

- Fixed MIUIX input dialogs (keywords, parser test, etc.) being pushed under the status bar by the keyboard
- Unified bottom-bar icons at 24dp; all labels now share the smallest font size that fits, with centered icon/label alignment
- Material 3 bottom bar keeps a full-width background while edge labels avoid the screen corner radius
- Automation now uses the SmartToy icon; removed legacy three-mode bottom-bar preferences and redundant code

## 2.3

- 界面完全按 KernelSU 的 Compose 实现重写：Material 3 / MIUIX 双风格、悬浮液态玻璃底栏、可折叠大标题与分段设置列表
- 新增 KernelSU 同款主题设置：颜色模式、Monet、强调色、色彩风格/标准、AMOLED、模糊、悬浮底栏、界面缩放
- 统一记录、规则、应用黑名单等二级页面；Material 列表改为 LazyColumn
- 修复二级页面下拉刷新，并为 Material / MIUIX 下拉刷新补充震动反馈
- 更新提示与检查更新弹窗新增 Changelog 区域
- 清理冗余代码、空目录与未使用资源

### English

- Rewrote the UI after KernelSU's Compose implementation: Material 3 / MIUIX modes, floating liquid-glass bottom bar, collapsing large app bars and segmented settings lists
- Added KernelSU-style theme settings: color mode, Monet, accent color, color style/spec, AMOLED, blur, floating bottom bar and interface scale
- Unified secondary screens (records, rules, app block); Material lists now use LazyColumn
- Restored pull-to-refresh on secondary screens and added haptic feedback on both styles
- Added a changelog section to update prompts and update-check dialogs
- Removed redundant code, empty directories and unused resources
