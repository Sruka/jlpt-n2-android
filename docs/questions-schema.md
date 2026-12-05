# questions.json Schema

题库文件：`app/src/main/assets/questions.json`。它是 iOS 仓库
`Sruka/jlpt-n2-ios` 里 `Questions/questions.json` 的同一份拷贝——
安卓版与 iOS 版共用同一份题库，维护只在 iOS 仓库做，改完后把新文件
拷到这里（同时也是远程题库的源文件，见 `BankRepository.REMOTE_URLS`）。

校验脚本 `scripts/validate_questions.py` 与 App 内的 `BankValidator`
按同一规则检查；推送前请先跑一遍校验脚本。

## 顶层

```json
{
  "meta": { "...": "..." },
  "questions": [ { "...": "..." } ]
}
```

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `meta` | 对象 | 是 | 题库元信息（见下） |
| `questions` | 数组 | 是 | 全部题目，按套组织 |

### meta

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `title` | string | 题库标题，如 `JLPT N2 每日练习题库` |
| `source` | string | 题目来源说明。**不要写本机路径**（如 `~/workspace/...`），公开仓库里没必要 |
| `sets` | int | 套数 |
| `totalQuestions` | int | 总题数 |
| `byGroup` | 对象 | 各类别题数，如 `{"A": 45, "B": 45, ...}` |
| `perSet` | 对象 | 每套的来源文件与类别，如 `"2026-11-10": {"file": "...md", "groups": ["C", "D"]}` |
| `ePassageChars` | 对象 | E 类文章字数统计（可选） |
| `problems` | 数组 | 已知问题记录（可选） |

App 只读 `meta.title` / `meta.sets` / `meta.totalQuestions`，
其余字段供校验脚本与人工核对用。

## 一道题

### 必填字段（280 题全部有）

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | string | 题号，格式 `YYYY-MM-DD-Gn`，如 `2026-11-10-C1`。**全库唯一**，重复会导致 App 拒绝该题库 |
| `group` | string | 类别字母，`A`–`F` |
| `groupName` | string | 类别中文名，如 `文法·敬语授受接续` |
| `setDate` | string | 所属套的日期，`yyyy-MM-dd`，须能解析为合法日期 |
| `sourceFile` | string | 题目来源的 md 文件名，如 `JLPT-N2-11月10日专项练习.md` |
| `stem` | string | 题干原文 |
| `options` | string[4] | 恰好 4 个选项 |
| `correctIndex` | int | 正确答案下标，`0`–`3` |
| `answerText` | string | 正确答案文本，**必须与 `options[correctIndex]` 去空白后一致** |
| `explanation` | string | 中文解析 |
| `difficulty` | number | 难度系数，`1.0`–`2.0`，步长 0.1（见下“难度系数”） |

## 难度系数 difficulty

每道题自带一个难度系数，用于结果页的百分制估分加权（见 README「估分规则」）：
估分 = 答对题目的系数之和 / 全部题目的系数之和 × 100。

系数由规则脚本生成，保证每次新题都用同一标准；iOS 仓库
`scripts/assign_difficulty.py`（幂等，已有的 difficulty 会被同一规则重算覆盖）：

| 规则 | 加分 |
| --- | --- |
| 基础分（按分组题型难度） | A 1.5、B 1.0、C 1.2、D 1.2、E 1.5、F 1.0 |
| B：拟声拟态词（选项含平假名叠词） | +0.3 |
| C：敬语题（题干/选项/解析含敬语相关词） | +0.2 |
| E：按文章长度 | ≥300 字 +0.3、200–300 字 +0.2、100–200 字 +0.1、<100 字 +0.0 |
| F：多条件（题干 ≥100 字） | +0.2 |
| A、D | 无可靠区分信号，保持基础分 |
| 上限 | 2.0（目前最高 1.8） |

App 端读取系数时：有 `difficulty` 就用它，缺失（旧题库）时按分组基础分兜底
（`ScoreEstimator.coefficientOf`，与 iOS `ScoreEstimator` 同一规则）。

### 可选字段

| 字段 | 类型 | 出现于 | 说明 |
| --- | --- | --- | --- |
| `passage` | string | E / F | 文章或通知正文 |
| `question` | string | E / F | 问题句 |
| `instruction` | string | E | 导入语 |
| `format` | string | E | `short-quote`（短引用）或 `full-article`（整篇） |
| `passageChars` | int | E | 文章字数统计 |

## 类别 A–F

| 字母 | 中文名 | 日文名 |
| --- | --- | --- |
| A | 文法·句子排序 | 文法・並べ替え |
| B | 词汇·用法与近义 | 語彙 |
| C | 文法·敬语授受接续 | 文法・敬語 |
| D | 短篇阅读 | 読解・短文 |
| E | 长篇阅读·作者观点 | 読解・長文 |
| F | 信息检索 | 情報検索 |

## 一套的组织

- 每套 10 道题，覆盖两个类别（5+5），如 `A`+`B`、`C`+`D`、`E`+`F` 轮换。
- 同一套的 `setDate` 相同；App 按 `setDate` 分组，日期升序排列。
- **日期必须连续**：任何两套相邻日期之间不能断档（断档会打乱今日选套，
  校验脚本会报错）。补题时先把缺的日期补满。
- 新套的选项顺序建议按题号做种子随机打乱并同步 `correctIndex`，
  避免正确答案长期集中在第 1 项；
  **不要改已有题的选项顺序**，已存的答题记录按位置存，改了会错位。

## 校验规则（BankValidator + 校验脚本）

1. `meta` 存在，`questions` 非空。
2. 每题 `id` 唯一且非空。
3. `group` 在 `A`–`F` 内；`groupName` / `stem` / `answerText` /
   `explanation` / `setDate` 非空。
4. `options` 恰好 4 项；`correctIndex` 在 `0`–`3` 内；
   `answerText` 与 `options[correctIndex]` 去空白后相等。
5. `setDate` 能解析为 `yyyy-MM-dd` 日期。
6. 至少能分出 1 套；每套恰好 10 题。
7. 各套日期连续，无断档（仅校验脚本检查）。
8. 单套内某一答案位置超过 6 题时，校验脚本给警告（不阻断）。
9. 每题必须有 `difficulty`，且在 `1.0`–`2.0` 范围内（仅校验脚本检查；
   App 内缺失时按分组基础分兜底，不拒绝题库）。

另外 App 拉取远程题库时还有一道防线：新题库的套数少于当前题库时拒绝应用
（防止误推送导致题库缩水）。
