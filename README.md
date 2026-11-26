# QuickUnlock

基于 libxposed API 102 的 Android 锁屏 PIN 自动确认模块，仅作用于 `com.android.systemui` 主进程，不注入 Settings 或 `system_server`。

## 产品功能

- **动态 PIN 长度**：按当前用户已设置的实际 PIN 长度工作，不固定为 4 位或 6 位。
- **动态位数圆点**：未输入时按目标长度显示对应数量的空心圆，输入后逐位填充为实心圆，沿用原输入框的位置、尺寸与主题色。
- **输满自动确认**：当输入长度增长并恰好达到目标长度时，自动触发系统原有的锁屏验证入口；删除到目标长度不会自动提交。
- **保留手动确认键**：不修改或隐藏确认键、删除键、数字键盘和壁纸，可随时照常手动确认。
- **按条件接管与异常回退**：环境或会话条件不满足时保持系统原样；会话中状态变化或发生运行异常时，立即撤销排队提交、恢复原生显示并停用本进程 Hook（正常退出页面仅清理本次会话）。

## 启用前检查什么

模块采用两阶段检查，所有条件满足后才会接管当前锁屏会话：

1. **进程与框架检查**（加载时只读探测，不修改视图）：
   - libxposed 框架 API ≥ 102，系统版本为 Android 16（API 36）。
   - `KeyguardPinViewController` 与 `PasswordTextView` 类及所需字段、方法与签名完全匹配。
2. **会话接管检查**（每次 PIN 页面 attach / resume 时）：
   - 当前页面确为设备锁屏 PIN 控制器（`KeyguardPinViewController`），排除 SIM PIN/PUK、密码、图案及工作资料凭证页。
   - 当前用户已设置的 PIN 长度可读取且 ≥ 4。若接口返回 `-1`（例如重启后首次验证之前），不猜测长度、不读取磁盘凭证、不跨重启缓存，本次保持手动确认，下次进入页面时重新检查。
   - 系统原生自动确认未开启，且当前连续失败次数小于 5。
   - 页面与输入框已挂载到窗口，确认键与删除键具备点击监听，输入框内部仅包含预期的原生 PIN 形状子视图，且输入缓冲为空。
3. **提交前二次复核**（主线程触发验证前）：
   - 再次核对当前用户、目标长度、原生自动确认状态、失败次数与视图结构均未变化。
   - 确认页面可见且处于 resumed 状态、输入启用、未正在验证、未处于锁定倒计时、未正在退出。

## 会调用哪些系统 API 做什么

- **只读查询（通过 SystemUI 内部实例）**：
  - `SelectedUserInteractor.getSelectedUserId()`：获取当前锁屏用户 ID。
  - `LockPatternUtils.getPinLength(userId)`：查询当前用户已设置的 PIN 长度。
  - `LockPatternUtils.isAutoPinConfirmEnabled(userId)`：检查系统原生自动确认是否已开启。
  - `LockPatternUtils.getCurrentFailedPasswordAttempts(userId)`：检查当前失败次数是否低于原生停用阈值（5）。
  - `PinShapeInput.getView()`：定位原生 PIN 形状子视图，在接管期间临时隐藏并在退出时恢复可见性。
  - 瞬时读取 `PasswordTextView.mText.length()` 与 `mDrawColor`：仅获取已输入位数与绘制颜色，不读取或保存 PIN 内容。
- **监听与界面绘制（Hook）**：
  - `KeyguardPinViewController` 的 `onViewAttached`、`onViewDetached`、`onResume(int)`、`onPause`：跟踪锁屏页面生命周期与会话启停。
  - `KeyguardPinViewController` 的 `onUserInput`、`updateAutoConfirmationState`、`verifyPasswordAndUnlock`：感知输入变化、同步状态，并在用户手动确认时取消排队任务。
  - `PasswordTextView` 的 `reset(boolean, boolean)`、`onDraw(Canvas)`：在清空输入时重置状态，并在接管期间绘制动态位数圆点。
- **触发解锁验证**：
  - 输满且复核通过后，调用 `KeyguardPinViewController.verifyPasswordAndUnlock()`，将凭证验证、成败反馈、错误计数与锁定倒计时完全交由系统处理。

## 兼容性与安全边界

- **适用范围**：当前适配实机核对过的 Android 16（API 36）/ LineageOS 23.2 传统 PIN 锁屏界面与 Vector v2.2（API 102），不保证兼容所有 Android 16 ROM。
- **不接触凭证验证**：仅改变提交时机，不绕过系统验证，不复制、保存、记录或上传 PIN、按键与验证结果。
- **交互与隐私权衡**：保留手动确认键，避免模块失效时丢失提交入口；自动确认会减少输错最后一位后修改的机会，位数圆点也会直接展示 PIN 总长度。

## 许可证

遵循 Apache-2.0 许可证，详见 [LICENSE](LICENSE)。
