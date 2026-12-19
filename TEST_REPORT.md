# 0.2.0-alpha 验收记录

交付的本地预览包 KittyHealth-0.2.0-alpha.apk，91,908 字节，SHA-256 为 805e8af5607e2c472f30b01439b9c10b4cd2e50e8b9b4889916031de445780b2。apksigner 验证 APK Signature Scheme v2 通过。应用 ID kitty.health，min 28，target 35。

本地 JDK 21、Gradle 8.9、SDK 35。testDebugUnitTest、lintDebug、assembleDebug 和 assembleRelease 通过。Lint 仍提示工具版本、备份规则、低版本忽略无障碍属性和文本国际化。未跳过错误。首次布局与授权检查的 WrongConstant 已修正。

8 项 JVM 测试通过，0 失败，0 跳过。
- BookTest 4 项覆盖经期时区与统计、重试、未知字段值、疼痛校验、密文篡改和综合时间线。
- LoopTest 3 项覆盖真实回环 TCP、握手与通知、令牌与 Origin 拒绝、工具读写、分页、只读隔离、版本冲突、结束经期、软删除与恢复。
- BackupTest 1 项覆盖独立口令导出、恢复、错误口令和篡改拒绝、空档案保护及令牌排除。

未验证 GitHub Actions 结果、手机安装、Android Keystore 重启持久化、真实 Hub 联调、ColorOS 锁屏与省电行为、无障碍显示、系统文件选择器和跨设备恢复。JVM 测试使用合成数据和内存存储。当前未接入真实档案。
