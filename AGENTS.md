# AGENTS.md

产品说明见 [README.md](README.md)。

## 工程信息

- 基于 `libxposed/example`（`b94ee7e5f53d7039d38446b61605d6fa2a393c8f`），Apache-2.0，libxposed API `102.0.0`（与 Vector v2.2 的 `39cac0845771547c9c67a3e3ce255af110a54a0e` 同版本）。
- 当前仅模板初始化，未实现 PIN 自动确认，保留原包名 `io.github.libxposed.example` 与示例代码；尚未实机验证。

## 构建

- 环境：JDK 21、Android SDK Platform 37、Build Tools 37.0.0，使用仓库内 `./gradlew`。
- 本地构建：`./gradlew assembleDebug`，产物为 `app/build/outputs/apk/debug/app-debug.apk`。
- CI：`.github/workflows/build.yml` 在 `push` / `pull_request` / `workflow_dispatch` 时构建并上传 Debug APK（Artifact：`QuickUnlock-debug-<sha>`，保留 14 天，不创建 Release，无需签名 Secrets）。

## 约定与边界

- 不提交构建缓存、设备日志、密码、Token 或签名私钥；`release` 当前沿用 debug 签名，仅供开发。
- 后续实现仅调整 PIN 提交时机，不绕过系统验证、不记录或保存 PIN；涉及 `SystemUI` 的 Hook 需先验证兼容性并准备停用恢复方案。
