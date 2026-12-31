<!-- lang:zh-CN -->
## 5.0

- 最低支持 Android 8.0；部分特效仅 A13 以上支持
- 仅支持 LibXposed API 102，移除旧版 API 82 依赖
- 恢复 4.8 之前的自动输入行为，仅在应用被屏蔽或确认锁屏时跳过
- 应用通知失败时回退到电话服务发送
- 移除剪贴板的强制隐藏预览，复制后直接显示原始验证码
- 精简内置规则，移除 WhatsApp 专用规则；`código` 并入多语言规则

**本版会升级数据库并清理已移除的 WhatsApp 内置规则，建议先备份全部数据。覆盖安装后请重启手机，请勿直接降级到旧版。**

<!-- lang:zh-TW -->
## 5.0

- 最低支援 Android 8.0；部分特效僅 A13 以上支援
- 僅支援 LibXposed API 102，移除舊版 API 82 相依
- 恢復 4.8 之前的自動輸入行為，僅在應用程式被封鎖或確認鎖定畫面時略過
- 應用程式通知失敗時改由電話服務傳送
- 移除剪貼簿的強制隱藏預覽，複製後直接顯示原始驗證碼
- 精簡內建規則，移除 WhatsApp 專用規則；`código` 併入多語言規則

**本版會升級資料庫並清理已移除的 WhatsApp 內建規則，建議先備份全部資料。覆蓋安裝後請重新啟動手機，請勿直接降級至舊版。**

<!-- lang:en -->
## 5.0

- Android 8.0 is now the minimum version; some visual effects are available only on Android 13 and newer
- LibXposed API 102 only; removed the legacy API 82 dependency
- Restored pre-4.8 auto-input behavior: skip only when the app is blocked or the device is confirmed locked
- Notifications fall back to the phone service when app-sent notifications fail
- Removed forced clipboard-preview masking so copied codes are shown as plain text again
- Simplified the built-in rules by removing the standalone WhatsApp rule and moving `código` into the multilingual rule

**This build upgrades the local database and removes the obsolete WhatsApp built-in rule. Back up all data first. Install over the existing app and restart your phone; do not downgrade in place.**
