# JLPT N2 每日练习（安卓版）

「JLPT N2 每日练习」网页练习空间的安卓版本，与 iOS 版功能一致。
每天 10 道题（5+5，约 15 分钟），是常态化练习，不设考试日期、不倒计时。

- **今日**：今日卡片（日期、题数、类别、进度）、连续/累计天数、总正确率、
  各类别 A–F 正确率、历史记录。
- **练习**：一次一题，点选项即作答并锁定，答对/答错即时反馈，附中文解析；
  进入时自动跳到第一道未作答的题，离开自动保存进度。
- **结果**：最显眼的是百分制估分（见下「估分规则」），下面一行「答对 X / 10 题 ·
  正确率 Y%」，全对显示「全对，漂亮。」；下方是错题回顾。
- **错题**：所有答错过的题，最新在前，点开看完整卡片。
- **真题**：目前是空状态占位。等用户发来真题后拆分导入，按套卷
  （2024-07、2024-12 这种）列出，点开一套用现有练习界面一题一题刷；
  数据与每日题库一样走 GitHub 仓库的 JSON，另加套卷标识字段。
- **我的**：暂时留空，只有账号区一行「登录账号 / 即将上线」（后期可能
  做账号登入，先占位不做功能）和关于区一行版本号。
- **高亮 / 划线 / 查词**：长按文章或题干选中文字，可加黄色高亮或红色划线，
  也可以点「Moji辞書」在 Moji辞書 App 里打开选中的词（未安装时用浏览器打开
  Moji 网页版）；点一下已标记的文字可以改样式或取消。标记保存在本机，
  各处回顾时都会显示。
- **数据只存本机**：答题记录与标记用 Room 数据库存放在设备上，不上云。
- **备份**：今日页右上角菜单可导出 / 导入备份（JSON 文件），卸载重装、
  换手机时用导入恢复；导入只补缺失的记录，不覆盖本机已有数据。
- **深色模式跟随系统**：Android 12+ 用 Material 3 动态配色（按壁纸取色），
  系统切到深色时应用自动变深色；Android 12 以下用与 iOS 对应的固定浅/深
  两套配色。没有手动切换开关。深色下高亮黄色用 35% 透明度（与 iOS 1.0.3
  一致，深色从 45% 降到 35%），保证白色文字可读。

## 字体：日文内容用教科书体

所有日文内容（文章 passage、题干 stem、4 个选项 option）用 **Klee One**
教科书体渲染（Google Fonts，OFL 协议，免费开源）；题干用 SemiBold，
其余用 Regular。中文界面文字（标题、按钮、解析、说明等）保持系统字体。
字体文件在 `app/src/main/res/font/`（约 17 MB，两档字重），会让 APK
相应变大，这是接受的代价。

## 估分规则：百分制，难题分值高

每日练习做完后，结果页最显眼的数字是百分制**估分**；历史详情里做完的
套卷顶部也有一行估分（未做完的套卷不显示）。

参考 JLPT 的评分思路：官方用尺度得点（按题目难度与区分度换算，换算表
不公开），答对难题比答对易题得分高。这里用一个透明的近似——每道题在
题库里自带一个难度系数 `difficulty`（1.0–2.0，见 `docs/questions-schema.md`
「难度系数」），估分按系数加权：

| 系数规则 | 数值 |
| --- | --- |
| 基础分（按分组题型） | A 1.5、B 1.0、C 1.2、D 1.2、E 1.5、F 1.0 |
| B 拟声拟态词 | +0.3 |
| C 敬语题 | +0.2 |
| E 按文章长度 | +0.0–0.3 |
| F 多条件 | +0.2 |
| 上限 | 2.0 |

估分 = 答对题目的系数之和 / 全部题目的系数之和 × 100，四舍五入取整
（0–100）。题库里没有系数的旧题，按分组基础分兜底。

注意：这只是估算，不是 JLPT 官方分数。每日 10 题样本小，估分波动大，
仅供参考。实现在 `data/ScoreEstimator.kt`，与 iOS 1.1.1 同一规则。

## 题库：远程更新，不用重装

**不需要买云服务器。** 题库就是 iOS 仓库里的一个文件：

```
https://raw.githubusercontent.com/Sruka/jlpt-n2-ios/main/Questions/questions.json
```

安卓版与 iOS 版共用同一份题库（都在 `Sruka/jlpt-n2-ios` 仓库里维护），
内置题库是打包时拷进来的同一份 `app/src/main/assets/questions.json`。

- **新增题目**：在 `Sruka/jlpt-n2-ios` 仓库里更新 `Questions/questions.json`
  （保持原有结构：顶层 `meta` + `questions` 数组，每题有 `id` / `group` /
  `options` / `correctIndex` 等字段），提交到 `main` 分支即可。
- **App 自动取到**：App 启动、以及回到前台时（距上次尝试满 6 小时才再拉）
  在后台拉取这个文件，校验结构通过且套数不少于当前题库时才缓存到本机并
  用新题库出题；如果拉取时首页已经渲染完，题库更新后今日题集会自动刷新。
  拉取有 10 秒超时，GitHub raw 直链不通时自动试 jsDelivr 镜像。
  不用重装 App，也不用重新打包。
- **离线兜底**：拉取失败或没网时，先用上次缓存的远程题库（如果有），再没有就
  用 App 内置的题库（打包时一并带进去的 `app/src/main/assets/questions.json`）。
  整个过程静默进行，不阻塞界面、不弹失败提示。
- **今日选套**：按日期选——优先当天日期的套；当天没有新题时，补做日期早于
  今天、且还没做完的最早一套；都没有时今日页会提示「今天没有新题」并可去
  复习错题。历史里没做完的套点开可直接补做。
- **校验**：拉取到的题库要过 `BankValidator` 检查（题号唯一、每套 10 题、
  答案文本与选项一致等），不通过不应用；推送前请先跑
  `python3 scripts/validate_questions.py app/src/main/assets/questions.json`，
  详见 `docs/questions-schema.md`。

### 改远程题库地址

远程地址只有一个地方定义，改一处即可：

`app/src/main/java/com/runatsu/jlptn2practice/data/BankRepository.kt` →
`REMOTE_URLS`（按序尝试的地址数组：第 1 个是 GitHub raw 直链，
第 2 个是 jsDelivr 镜像）

```kotlin
val REMOTE_URLS = listOf(
    "https://raw.githubusercontent.com/Sruka/jlpt-n2-ios/main/Questions/questions.json",
    "https://cdn.jsdelivr.net/gh/Sruka/jlpt-n2-ios@main/Questions/questions.json",
)
```

注意：GitHub raw 直链要求仓库是公开的（或该文件可公开访问），否则 App 拉不到。

## 从源码构建（GitHub Actions，无需本地 SDK）

### 1. 创建仓库并推送

```bash
# 在 GitHub 新建一个空仓库（建议名 jlpt-n2-android，公开仓库）
git init
git add .
git commit -m "JLPT N2 每日练习安卓 App"
git branch -M main
git remote add origin https://github.com/Sruka/jlpt-n2-android.git
git push -u origin main
```

### 2. 触发构建

在仓库页面点 **Actions → Build debug APK → Run workflow** 手动触发。
推送代码到 `main` 分支不会自动构建（push 触发已暂停）。

构建在 `ubuntu-latest` runner 上用 Gradle 编译 debug 版 APK，
不需要签名、不需要开发者账号。

### 3. 下载 APK

构建完成后，在那次 Workflow run 的页面底部 **Artifacts** 里下载
`jlpt-n2-practice-debug-apk`，解压得到 `app-debug.apk`。

## 安装到安卓手机

APK 是 debug 版，直接传到手机上点安装即可（系统会提示允许安装未知来源
应用，按提示允许一次即可）。答题记录与标记保存在本机，卸载重装会丢失，
记得定期在今日页右上角导出备份。

## 备份与恢复

今日页右上角菜单 → **导出备份**：把全部答题记录与标记存成一个 JSON 文件
（默认文件名 `JLPT-N2-备份-YYYY-MM-DD.json`），自己保存好。
**导入备份**：选之前导出的 JSON 文件导入；导入只补缺失的记录，
不会覆盖本机已有的数据；文件损坏或格式不对时会弹提示。

## 本地开发

- Android Studio（Hedgehog 及以上），JDK 17。
- 打开本项目根目录即可（Gradle 项目），选 `app` 运行。
- minSdk 26，targetSdk 34。Kotlin + Jetpack Compose（Material 3），
  Room 存答题记录与标记，HttpURLConnection 拉远程题库。
- 零第三方 SDK，只有 Google 官方库（Compose BOM、Room、Navigation）。
- **改 Room 实体之前**：先加数据库迁移（目前版本升级时没有迁移会直接
  崩溃）；新增的可选字段可走 `autoMigrations` 或手动 `Migration`。

## 题库来源

`app/src/main/assets/questions.json` 里的题目是为本 App 编写的原创练习题，
不是官方真题或教材原文。代码用 MIT 协议开源（见 `LICENSE`），
题库内容不在该协议范围内，如需转载或商用请先联系作者。

## 与 iOS 版的界面对照

| iOS 版 | 安卓版 | 差异 |
| --- | --- | --- |
| TabView（今日 / 错题 / 真题 / 我的） | 底部 NavigationBar（今日 / 错题 / 真题 / 我的），各页内 Scaffold 标题栏 | 标题栏：今日/错题/真题/我的用大标题，其余页用居中标题；iOS 的大标题可折叠，安卓为固定大标题 |
| QuestionCardView | QuestionCard | 同一布局；选项数字圆圈、反馈色一致 |
| MarkableTextView（UITextView，双击选词） | MarkableText（TextView + 自定义 ActionMode，长按选词） | 选词手势不同：iOS 双击，安卓长按；红色划线是 onDraw 手绘（Android 的 UnderlineSpan 只能用文字颜色）；其余规则一致（已标记文字的改样式/取消、点一下已标记文字弹工具栏） |
| 底部导航 Liquid Glass | 圆角 + 轻微阴影的 Material 表面 | 安卓没有 Liquid Glass，用 Material 表面代替 |
| 动态取色 | Material 3 动态配色（Android 12+），12 以下用固定浅/深配色 | iOS 用系统语义色；安卓 12+ 按壁纸取色，卡片/文章框底色随配色走 |
| 日文字体 | Klee One（与 iOS 版同步） | 渲染细节随平台字体引擎略有不同 |
| 备份（文件导出/导入） | 系统文件选择器（SAF）导出/导入 | iOS 用文件 App 导出器，安卓用 SAF；行为一致 |

## 工程结构

```
settings.gradle.kts              Gradle 工程设置
build.gradle.kts                 插件版本（AGP、Kotlin、Compose、KSP）
app/
  build.gradle.kts               应用配置（applicationId、版本、依赖）
  src/main/
    AndroidManifest.xml          INTERNET 权限、Moji scheme 查询
    assets/questions.json        内置题库（每日 10 题，按日期成套），与 iOS 版同一份
    res/font/                    Klee One 教科书体（Regular / SemiBold）
    res/values/                  应用名、主题、颜色
    res/drawable/、res/mipmap-*/ App 图标（简易书本矢量占位图）
    java/com/runatsu/jlptn2practice/
      MainActivity.kt            入口（主题 + 导航）
      data/
        Models.kt                题库数据模型、类别 A–F、今日选套、标记合并规则
        BankRepository.kt        题库加载：内置 → 缓存 → 远程拉取 + 校验 + 断路器
        AppDatabase.kt           Room 数据库（答题记录、标记）
        Stats.kt                 统计（连续/累计天数、正确率）与备份导出/导入
        Moji.kt                  Moji辞書跳转（App scheme → 网页版）
      ui/
        App.kt                   根导航（底部栏 + 路由）
        AppViewModel.kt          全局状态（题库 + 答案 + 标记 + 统计）
        HomeScreen.kt            今日卡片、统计、历史记录、备份菜单
        PracticeScreen.kt        练习页（一次一题）
        QuestionCard.kt          题目卡片（文章、题干、选项、解析）
        ResultsScreen.kt         结果页与错题回顾
        HistoryScreen.kt         历史详情（整套只读回顾）
        MistakesScreen.kt        错题列表与详情
        PastPapersScreen.kt      真题页（目前只有空状态占位）
        ProfileScreen.kt         我的页（账号占位 + 版本号）
        MarkableText.kt          TextView 原生选词 + 高亮/划线工具栏
      ui/theme/
        Theme.kt                 Material 3 动态配色 + Klee One 字体定义
      util/
        DateUtils.kt             日期格式（zh_CN，与 iOS 一致）
scripts/
  validate_questions.py          题库校验脚本（推送前跑一遍）
docs/
  questions-schema.md            questions.json 的字段与校验规则
.github/workflows/
  build-apk.yml                  GitHub Actions：构建 debug APK（仅手动触发）
  validate-questions.yml         GitHub Actions：题库变动时自动校验
LICENSE                          代码 MIT 协议（题库内容不在此协议内）
```

- Application ID：`com.runatsu.jlptn2practice`（安卓 applicationId 不能含
  连字符，iOS 的 Bundle ID 是 `com.runatsu.jlpt-n2-practice`）
- 显示名：`JLPT N2 每日练习`
- 版本：1.1.1（versionCode 6，与 iOS 版同步）
