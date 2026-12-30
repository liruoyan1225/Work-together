# Work Together (Android MVP)

双人学习打卡与专注伴学应用，基于工作区既有的 **Android (Kotlin + Jetpack Compose)** 技术栈与 **Firebase Firestore + Google Sign-In (Jetpack Credential Manager)** 构建。

## 核心架构与工程决策

- **技术栈对齐**：遵循当前工作区既有的 Android Gradle / Kotlin / Jetpack Compose 项目结构，未推倒重来。
- **云端持久化与双人同步**：使用 Firebase Firestore（企业版命名数据库 `R.string.firestore_database_id`）实现双账号实时同步，无写死演示数据。
- **登录与账号绑定**：
  - 主云端认证采用 Jetpack Credential Manager Google Sign-In（首次登录自动建档，符合 AI Studio Android Firebase 安全规范）。
  - 手机号/邮箱验证码绑定通过可插拔的 `OtpVerificationAdapter` 实现：开发环境使用明确标记的 `LocalDevOtpAdapter`（验证码仅驻留内存，不写入日志），生产环境通过 `.env` 注入短信/邮件网关凭据，禁止硬编码密钥。
- **三档隐私隔离（零标题泄露）**：
  - 个人任务与专注日志严格存放在 `/users/{uid}/tasks` 与 `/users/{uid}/sessions`（仅本人可读）。
  - 写入共享 `/desks/{deskId}/members` 与 `/desks/{deskId}/activities` 之前，所有状态文案与动态文本均经过 `PrivacySanitizer` 脱敏；在 `SUBJECT_ONLY` 与 `HIDDEN` 档位下，隐藏任务标题绝不会进入云端共享集合。
- **邀请码安全**：邀请码采用 6 位去混淆字符集，仅在云端 `/desk_invites/{sha256Hash}` 以 64 位 SHA-256 哈希存储，且禁止枚举 `list`；单个 Desk 在规则层严格限制最多 2 人，解除关系后立即同步回收伙伴访问权限。
- **时间戳专注状态机**：`FocusTimerEngine` 以时间戳计算已专注时长，结合 `DataStore` 持久化状态，锁屏、切后台或进程恢复后均能精确还原番茄轮次与正向计时。

## 目录结构

```text
├── firebase-blueprint.json        # Firestore 数据模型蓝图 (IR)
├── firestore.rules                # 零信任行级安全规则
├── firestore.test.js              # Firestore 模拟器权限隔离自动化测试
├── firebase.json                  # 单库本地模拟器配置 (port 8085)
├── .env.example                   # 环境变量占位模板（不含真实密钥）
└── app/src/
    ├── main/java/com/example/
    │   ├── MainActivity.kt                        # 认证门控、深链解析、生命周期校准、4 Tab 导航
    │   ├── domain/model/Models.kt                 # Firestore 领域模型与枚举
    │   ├── domain/logic/FocusTimerEngine.kt       # 时间戳专注状态机
    │   ├── domain/logic/PrivacySanitizer.kt       # 三档隐私脱敏引擎
    │   ├── domain/logic/InviteCodeManager.kt      # 邀请码生成、SHA-256 哈希、深链与过期校验
    │   ├── domain/logic/StreakCalculator.kt       # 连续打卡与周圆环计算
    │   ├── domain/logic/DateKeyUtils.kt           # 时区安全本地日期工具
    │   ├── domain/auth/OtpVerificationAdapter.kt  # 可插拔验证码适配器（含 LocalDevOtpAdapter）
    │   ├── data/WorkTogetherRepository.kt         # Firestore 实时流与原子批处理仓库
    │   ├── data/FocusTimerPreferencesStore.kt     # 专注状态本地 DataStore 持久化
    │   ├── data/GoogleAuthHelper.kt               # Credential Manager 登录与 NonCancellable 登出
    │   ├── data/FirestoreErrorHandler.kt          # 结构化 JSON Firestore 错误日志
    │   └── ui/
    │       ├── WorkTogetherViewModel.kt           # 状态编排与双人状态同步
    │       ├── theme/{Color,Type,Theme}.kt        # 奶油色 + 番茄红设计系统与内置字体
    │       ├── components/SharedComponents.kt     # 无表情双人番茄图标、整段渐变 Work Together 等
    │       └── screens/{Login,Onboarding,Home,Focus,Desk,Profile}Screen.kt
    └── test/java/com/example/
        ├── WorkTogetherDomainTest.kt              # 计时状态机、连续打卡、邀请码、隐私与 OTP 单测
        └── WorkTogetherScreensRobolectricTest.kt  # 5 个主页面 Robolectric Compose UI 测试
```

## 本地构建与测试命令

```bash
# 1. 运行 Firestore 行级安全规则测试（需 8085 端口 Firestore Emulator）
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js

# 2. 运行 JVM 单元测试 + Robolectric Compose UI 测试
./gradlew :app:testDebugUnitTest

# 3. 编译 Debug APK
./gradlew :app:assembleDebug
```

## 双账号配对与同步验证步骤

1. 在设备 A 上使用 Google 账号 A 登录，完成 3 步首次引导并选择「创建新的双人 Desk」，在 **Desk** 页面复制 6 位邀请码或 `worktogether://join?code=XXXXXX` 链接。
2. 在设备 B 上使用 Google 账号 B 登录，在引导第 3 步或 **Desk** 页面输入该邀请码并加入。
3. 验证实时同步：
   - 账号 A 在「专注」页开始专注，账号 B 的 **Desk** 页实时显示 A 的学习状态与隐私脱敏文案。
   - 账号 A 在「我的」页将隐私切换为「只显示科目」或「完全隐藏」，账号 B 端展示立即更新且不泄露具体任务名。
   - 账号 B 点击「戳一下」或在「今日动态」点击表情反应（🍅/👏/🔥/💪），账号 A 端实时收到更新。
   - 账号 C 尝试使用同一邀请码或加入该 2 人 Desk 时被规则拒绝；任一方点击「解除关系」后立即无法再读取对方 Desk 状态。
