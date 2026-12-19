# main · A 开始
已建原生工程、Gradle wrapper、CI 和文档。首次构建中，无已验证版本。远端待创建，Actions 未运行。Hub 设备离线。
Java 17 + Android 原生控件便于在精简 SDK 环境直接编译和审计。接下来验证 APK、实现 B–G。未做安全或真机验收。
复现用 ./gradlew testDebugUnitTest lintDebug assembleDebug，安装用 adb install -r app/build/outputs/apk/debug/app-debug.apk。

A · SDK 35 手工编译、D8、打包和 apksigner v3 验签通过。Gradle 首次代理连接失败，修正环境后重试中。未安装。

B · Keystore AES-GCM 整档加密、版本与幂等事务、经期校验统计。3 项 JVM 测试通过。Android 持久化待设备验证。

C · 增加伤病、用药、饮食、日常字段与跨模块时间轴查询。4 项 JVM 测试通过。界面待 F。

B–C · 已接通公开 main，改用 KeyProperties 常量修正 Lint WrongConstant。本地 Gradle 8.9 测试、lintDebug、assembleDebug 均通过，远端待查。

D · 本机 MCP 六项工具、读写隔离、回收站和 TCP 验证。6 项测试与 lint、APK 构建通过，待接入 Android 服务。

D2 · 增加用户启动的前台服务、加密配对令牌及可选无障碍状态灯，未订阅界面事件。Gradle 通过，待界面和设备验证。

F · 0.2.0-alpha 手账、日历、配对、回收站和加密备份。修复布局与授权常量 lint 错误。7 项测试、lintDebug、双变体构建及预览包 v2 验签通过，设备离线。
