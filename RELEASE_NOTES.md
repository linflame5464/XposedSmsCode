<!-- lang:zh-CN -->
## 4.9

- 重构验证码识别引擎，支持 WhatsApp 等带短横线或空格的分组验证码，改进多语言识别
- 过滤常见金额、日期、流量和链接等干扰，减少误识别
- 新增 9 条可编辑的离线内置规则，支持启停、删除、还原和优先级调整，测试解析可查看命中规则
- 支持重新匹配历史记录，预览并选择要更新的验证码，查看未命中原因并单独清理
- 规则备份保留名称、说明、启用状态和优先级，兼容旧版备份
- 修复开机首次解锁前读取配置失败的问题
- 更新 MIUIX 和构建工具，优化规则页按钮间距及加载提示

**本次更新会升级本地数据库。建议先备份全部数据，覆盖安装后重启手机。请勿直接降级到旧版。**

<!-- lang:zh-TW -->
## 4.9

- 重構驗證碼辨識引擎，支援 WhatsApp 等以連字號或空格分組的驗證碼，改善多語言辨識
- 過濾常見的金額、日期、流量和連結等干擾，減少誤判
- 新增 9 條可編輯的離線內建規則，支援啟用、停用、刪除、還原及調整優先順序，測試解析時可查看符合的規則
- 支援重新比對歷史記錄，預覽並選取要更新的驗證碼，查看未符合的原因並另行清理
- 規則備份保留名稱、說明、啟用狀態和優先順序，相容於舊版備份
- 修正開機後首次解鎖前讀取設定失敗的問題
- 更新 MIUIX 和建置工具，改善規則頁按鈕間距及載入提示

**本次更新會升級本機資料庫。建議先備份全部資料，覆蓋安裝後重新啟動手機。請勿直接降級至舊版。**

<!-- lang:en -->
## 4.9

- Improved multilingual recognition and support for codes grouped with spaces or hyphens, including WhatsApp codes
- Filtered out common amounts, dates, data quantities and links to reduce false matches
- Added nine editable offline rules with toggles, deletion, restore and priorities. Test parsing shows which rule matched
- Recheck history, preview and select code changes, and review why records did not match before removing any of them
- Rule backups preserve names, descriptions, enabled states and priorities. Older backups remain supported
- Fixed settings read failures before the first unlock after boot
- Updated MIUIX and the build tools, improved button spacing and fixed loading feedback on the rules screen

**This update upgrades the local database. Back up all data before updating, install over the existing app and restart your phone. Do not downgrade in place.**
