<!-- lang:zh-CN -->
## 4.8

- 减少短信重复提醒，修复双卡收到相同验证码时可能被误判为重复的问题
- 拦截时无法确认当前短信就正常投递；标记已读和删除只处理唯一匹配的消息
- 锁屏或无法读取屏蔽列表时跳过自动输入，修复多条验证码通知相互覆盖的问题
- 暂存记录逐条恢复，单条损坏不影响其他记录
- 诊断日志新增处理时间线、耗时和跳过原因，导出语言跟随应用设置，不记录短信正文、验证码和发件人
- 修复旧进程回报导致的激活状态误判，减少跨进程同步的配置项
- 优化二级页面转场，仅在加载数据、保存规则或同步时显示标题下方的进度条

**建议更新后重启手机。**

<!-- lang:zh-TW -->
## 4.8

- 減少簡訊重複提醒，修正雙卡收到相同驗證碼時可能被誤判為重複的問題
- 攔截時若無法確認目前的簡訊，就交由系統正常投遞；只對唯一符合的訊息標示為已讀或刪除
- 鎖定螢幕或無法讀取封鎖清單時略過自動輸入，修正多則驗證碼通知互相覆蓋的問題
- 逐筆還原暫存記錄，單筆損毀不影響其他記錄
- 診斷日誌新增處理時間軸、耗時及略過原因，匯出語言跟隨應用程式設定，不記錄簡訊內文、驗證碼及寄件者
- 修正舊程序的回報造成啟用狀態誤判的問題，減少跨程序同步的設定項目
- 改善子頁面的轉場，僅在載入資料、儲存規則或同步時於標題下方顯示進度列

**建議更新後重新啟動手機。**

<!-- lang:en -->
## 4.8

- Reduced duplicate alerts and fixed identical codes on different SIMs being treated as duplicates
- SMS delivery continues normally if blocking cannot identify the message. Marking as read and deletion require a unique match
- Auto-input skips locked screens and unreadable blocklists. Code notifications no longer replace one another
- Pending records are restored individually so one damaged entry cannot stop recovery
- Diagnostic logs show a timeline, timings and reasons for skipped steps. Exports follow the app language and omit message text, codes and senders
- Fixed stale activation reports and reduced the settings shared between processes
- Smoothed page transitions. Progress bars appear below the title only when loading data, saving rules or syncing

**We recommend restarting your phone after updating.**
