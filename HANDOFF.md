# main · A 开始
已建原生工程、Gradle wrapper、CI 和文档。首次构建中，无已验证版本。远端待创建，Actions 未运行。Hub 设备离线。
Java 17 + Android 原生控件便于在精简 SDK 环境直接编译和审计。接下来验证 APK、实现 B–G。未做安全或真机验收。
复现用 ./gradlew testDebugUnitTest lintDebug assembleDebug，安装用 adb install -r app/build/outputs/apk/debug/app-debug.apk。
