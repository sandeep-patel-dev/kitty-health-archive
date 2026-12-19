# 小猫健康档案 · Kitty Health Archive

Android 9+ 原生中文健康手账，0.2.0-alpha。仅供合成数据测试。当前为临时签名，尚未在真机上验证，不能用于唯一一份重要记录。

## 首次使用

1. 安装预览 APK，在「手账」里用虚构信息新建一条记录，切换「日历」查看日期圆点。记录、补记、编辑、历史、回收站均可离线使用。
2. 在「连接」启动只读，点「检测本机连接」。复制地址到同一手机的 Android MCP Hub，传输方式选 Streamable HTTP。
3. 新增请求头 Authorization，粘贴「复制请求头值」的完整内容，已含 Bearer 前缀。不要发给其他人。建议配对后覆盖剪贴板。
4. 让 Hub 重新发现工具，按需授权。切换权限时先停止，再启动读写并刷新工具目录。通知栏或应用内可停止，停止不会删除档案。默认不自启。
5. 屏幕边缘状态灯可选。在「连接」选择尺寸，勾选显示，在系统无障碍中开启「小猫档案 · 状态灯」。无障碍不读取界面、执行手势或重启进程。亮点表示监听中，无法证明 Hub 在线。
6. 「管理」可用独立口令导出备份。仅能恢复至空档案。测试恢复前请保留原设备和备份。不同构建环境使用不同预览签名，直接卸载会删除本机档案。

本机服务仅绑定 127.0.0.1。Hub 获授权后，返回给远程助手的工具结果会经过 Hub 离开手机。建议从只读权限和小日期范围开始。备份文件位置由系统文件选择器决定。

## 构建和接力

使用 JDK 17、SDK 35、Build Tools 34.0.0，执行下方命令。

    bash ./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease

预览包位于 app/build/outputs/apk/release/app-release.apk。该变体关闭调试，但仍使用构建机的临时 debug 证书。正式发布前需改为独立的长期签名。CI 配置见 .github/workflows/android.yml，成功后在 Actions 中取 KittyHealth-preview。

参阅 [接力说明](HANDOFF.md)、[工具接口](docs/MCP_API.md)、[数据定义](docs/DATA_SCHEMA.md)、[测试报告](TEST_REPORT.md) 和 [安全边界](docs/SECURITY.md)。
