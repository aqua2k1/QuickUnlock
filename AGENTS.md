# AGENTS.md

产品功能与系统交互说明见 [README.md](README.md)，详细架构与实机验证记录见 [docs/DESIGN.md](docs/DESIGN.md)。

## 工程与环境

- **上游与框架**：基于 `libxposed/example`（`b94ee7e5f53d7039d38446b61605d6fa2a393c8f`），Apache-2.0，libxposed API `102.0.0`（与 Vector v2.2 的 `39cac0845771547c9c67a3e3ce255af110a54a0e` 同版本）。
- **包名与作用域**：开发阶段保留包名 `io.github.libxposed.example`（已移除模板 Hook），作用域仅 `com.android.systemui` 主进程；当前适配实机 Android 16 / API 36（LineageOS 23.2）传统 PIN 锁屏实现。
- **本地构建环境**：JDK 21、Android SDK Platform 37、Build Tools 37.0.0，使用仓库内 `./gradlew`。

## 构建、测试与 CI

- **本地验证**：
  ```sh
  ./gradlew testDebugUnitTest lintDebug assembleDebug
  ```
- **产物路径**：`app/build/outputs/apk/debug/app-debug.apk`。
- **单元测试**：位于 `app/src/test`，覆盖纯 Java 状态机（动态长度、短输入/超长输入、重复事件、重复提交、删除、清空重输、排队任务失效、手动提交竞争与页面停用）。
- **CI**：`.github/workflows/build.yml` 在 `push` / `pull_request` / `workflow_dispatch` 时运行上述检查并上传 Debug APK（Artifact：`QuickUnlock-debug-<sha>`，保留 14 天，不创建 Release，无需签名 Secrets）。

## 实机部署与恢复

- **启用前检查**：确保 adb 连接、root 与恢复命令可用：
  ```sh
  ./scripts/recover-device.sh --check
  ```
- **安装与启用**：通过 `adb.exe install -r <Windows 可访问的 APK 路径>` 安装，在 Vector 中启用模块并仅勾选 SystemUI；也可使用设备 CLI：
  ```sh
  adb.exe shell 'su -c "/data/adb/lspd/cli scope add io.github.libxposed.example com.android.systemui/0"'
  adb.exe shell 'su -c "/data/adb/lspd/cli modules enable io.github.libxposed.example"'
  adb.exe shell 'su -c "killall com.android.systemui"'
  ```
  更新 APK 后同样需要重启 SystemUI（禁用热重载，避免残留 UI 所有权或重复 Hook）；不要在通话、支付等关键操作中重启 SystemUI。
- **状态与日志**：应用主界面仅显示框架连接和作用域，不代表锁屏功能已启用；初始化/停用日志标签为 `QuickUnlock`，不包含凭证内容。
- **停用恢复**：项目根目录执行 `./scripts/recover-device.sh`（需要 Bash、Python 3、`adb.exe` 及已授权 root，可用 `ADB` 环境变量指定路径）。脚本仅停用本模块并校验停用状态后再重启 SystemUI，不默认禁用整个 Vector。若 Vector CLI 不可用，可卸载模块并重启 SystemUI（不清除锁屏凭证）：
  ```sh
  adb.exe uninstall io.github.libxposed.example
  adb.exe shell 'su -c "killall com.android.systemui"'
  ```

## 开发约定与边界

- 不提交构建缓存、设备日志、密码、Token 或签名私钥；`release` 当前沿用 debug 签名，仅供开发。
- 仅调整 PIN 提交时机和位数显示，不绕过系统验证、不记录或保存 PIN；不修改确认键/数字键/删除键。
- 新增或调整 `SystemUI` Hook 前须验证兼容性并确保恢复方案可用；不支持或长度未知时不启用，运行能力失效时恢复原始显示并停用本进程 Hook。当前实机已验证动态圆点与自动解锁正常，保留确认键版本已部署，未完成回归的边界场景见 [docs/DESIGN.md](docs/DESIGN.md)。
