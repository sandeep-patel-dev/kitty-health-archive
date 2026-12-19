# 小猫健康档案 · Kitty Health Archive
本地个人手账，Android 9+，中文。开发预览版只用虚构数据验收。MIT。
使用 JDK 17、SDK 35、Build Tools 34.0.0，在根目录运行
`./gradlew testDebugUnitTest lintDebug assembleDebug`。
本地产物在 app/build/outputs/apk/debug/app-debug.apk。远端推送成功且 CI 通过后，登录 GitHub 进入 Actions → Android → 对应提交 → Artifacts → KittyHealth-debug 解压安装。
不同 runner 的 debug 证书可能不同，卸载会销毁数据，先验证加密备份。未发布长期签名版本。
