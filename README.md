# QuickUnlock

基于官方 `libxposed/example` 创建的独立 Android / Xposed 模块工程，计划用于研究锁屏 PIN 自动确认。

## 当前状态

- **仅初始化模板，尚未实现四位 PIN 自动确认。**
- 保留上游示例代码、包名和作用域；不要将它作为已完成的锁屏模块启用。
- 未向手机安装本工程，未修改手机密码或锁屏配置。

## 来源与版本

- 模板：https://github.com/libxposed/example
- 基础提交：`b94ee7e5f53d7039d38446b61605d6fa2a393c8f`
- 上游许可证：Apache-2.0，见 `LICENSE`，保留现有版权声明。
- 模板使用现代 libxposed API `102.0.0`。
- Vector v2.2 固定的 API 提交为 `39cac0845771547c9c67a3e3ce255af110a54a0e`，其版本同为 `102.0.0`；接口版本匹配不等于锁屏功能已经验证。

## 构建

沿用模板的构建配置：JDK 21、Android SDK Platform 37、Build Tools 37.0.0。Gradle 由仓库内 Wrapper 获取。

```sh
# 先安装 JDK 和 SDK，配置 JAVA_HOME、ANDROID_HOME 或 local.properties
./gradlew assembleDebug
```

默认 APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

初始化时本机仅检测到 JDK 17，未配置 ANDROID_HOME / ANDROID_SDK_ROOT，因此尚未执行 APK 构建或设备测试。

## Git 与备份

本目录是独立 Git 仓库。尚未创建 GitHub 远端、尚未推送。

提交源码、构建配置和 Gradle Wrapper；不提交构建缓存、设备日志、密码、Token 或签名私钥。

签名密钥应另行安全备份。当前模板的 release 配置沿用上游 debug 签名，仅供开发，不应当作正式发布签名方案。

## 安全边界

后续实现仅调整提交时机，不绕过系统凭证验证，不记录或保存 PIN。

涉及 SystemUI 的 Hook 在安装前需要验证兼容性，并准备停用模块的恢复方案。
