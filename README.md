# 校伴 2.0.0 · 校园生活与学习效率助手
让校园生活更简单

Android Views + Kotlin，Android 8.0 以上。无账号门槛。首页固定三个快递入口、课表卡片、可拖动工具。水印相机位于照片水印内。成功日记仅本地保存。随记客户端已移除；保留历史文件及旧倒数日提醒兼容能力。参赛版不依赖 CloudBase。

## 构建
在 ASCII 路径解压，JDK 21、Android SDK Platform 36、Build Tools 36.0.0；设置 ANDROID_HOME，按 local.properties.example 配置。联网首次运行 gradlew.bat -PuseChinaMirrors=true :app:assembleDebug :app:testDebugUnitTest :watermark-core:test 。不使用镜像可去掉该参数。Wrapper 固定 8.14.3。APK 在 app/build/outputs/apk/debug/。调试签名不能保证覆盖正式用户，请用独立测试机。默认含两个 ARM ABI。x86 模拟器可加 -PmapUiTestWithoutNative=true，仅界面测试，不能交付。
正式构建：在受控环境提供 CAMPUS_SIGNING_STORE_FILE、CAMPUS_SIGNING_STORE_PASSWORD、CAMPUS_SIGNING_KEY_ALIAS、CAMPUS_SIGNING_KEY_PASSWORD，再运行 gradlew.bat :app:assembleRelease :app:lintRelease 。无签名参数只有未签名产物。禁止提交本机配置或密钥。独立开发者需自行申请匹配签名的高德 Android Key，留空不保证地图及定位可用。
网络依赖：学校平台、每日60秒、GitHub/CNB、反馈表单及高德；三项快递功能依赖对应客户端。系统密码管理器按需填充，不自动提交密码。每日检查默认关闭，授权后凭据由 Android Keystore 保护。备份仅导出课表，含个人课程，请自行保管。不包含学校登录状态、个人照片、日记、水印配置。历史资料保留，不卸载清数据。
第三方资料见 THIRD_PARTY_NOTICES.md、LICENSES。测试数据为独立夹具，禁止对日常使用设备运行破坏性测试。
