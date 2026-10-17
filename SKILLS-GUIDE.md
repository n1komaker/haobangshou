# 项目 Skills 使用指南：ponytail + grill-me

> 适用：Cursor 桌面端 + 本项目 `E:\Good Helper`
> 已安装日期：2026-10-14

---

## 1. 安装位置一览


| Skill              | 位置                                                | 作用域        |
| ------------------ | ------------------------------------------------- | ---------- |
| ponytail（全局 Skill） | `C:\Users\86177\.cursor\skills\ponytail\SKILL.md` | 所有项目可用     |
| ponytail（项目规则）     | `E:\Good Helper\.cursor\rules\ponytail.mdc`       | 仅本项目，常驻生效  |
| grill-me（转发器）      | `C:\Users\86177\.cursor\skills\grill-me\SKILL.md` | 所有项目，需主动调用 |
| grilling（本体）       | `C:\Users\86177\.cursor\skills\grilling\SKILL.md` | 所有项目，需主动调用 |


验证方法：上面 4 个文件都存在即安装成功。改完需**重启 Cursor** 让 Skill 生效。

---

## 2. ponytail：最懒的高级工程师

来源：`https://github.com/DietrichGebert/ponytail`

一句话：**能不写就不写，能复用就复用，能一行就一行，但绝不砍校验 / 报错 / 安全 / 无障碍。**

### 2.1 在本项目中是如何生效的

- `E:\Good Helper\.cursor\rules\ponytail.mdc` 是常驻规则，Cursor 每次写代码前都会读到，不用你手动触发。
- 你会感受到的变化：
  1. 先读相关代码再动手，改动会顺手修调用方、测试、配置。
  2. 优先复用项目里已有的 helper / 组件 / pattern，其次用标准库 / 已安装依赖，绝不为几行代码加新依赖。
  3. 回答变短，结尾多一两行“跳过了什么 / 没检查什么 / 风险是什么”。

### 2.2 三档强度


| 档位         | 怎么开                            | 适合场景           |
| ---------- | ------------------------------ | -------------- |
| `lite`     | 对话里说“用 ponytail lite”          | 小修小补，不想被追问     |
| `full`（默认） | 不说也默认这个，说“用 ponytail full”显式开启 | 日常写功能、修 bug、重构 |
| `ultra`    | 说“用 ponytail ultra，代码库已经惹到我了”  | 代码又臭又长，下决心砍    |


关闭：说“关闭 ponytail / 正常模式”即可，当前对话不再套用。

注意：Cursor 是**指令型适配**，`/ponytail lite|full|ultra` 不是真正的斜杠命令，只是普通聊天内容，靠 AI 自觉切换。不用加 `/` 也行，说人话一样生效。

### 2.3 常用说法（直接复制用）

```text
用 ponytail full 模式实现这个需求，先复用项目里现有的东西。

按 ponytail 的标准 review 一下当前未提交的改动，
按“代码做了什么、会怎么挂、怎么修、不修会怎样”逐条输出。

全仓按 ponytail-audit 的思路扫一遍，按重要性排序，告诉我先修哪个。

把代码里的 shortcut: 注释收成一张欠账表。
```

### 2.4 Cursor 下没有的功能

原仓库在 Claude Code / Codex 下有 `/ponytail-review`、`/ponytail-audit`、`/ponytail-debt`、`/ponytail-gain` 等一键命令，Cursor 不支持 Skill 命令系统，所以：

- 没有按钮，全部用人话触发，效果接近但格式没那么固定。
- `shortcut:` 欠账不会自动维护台账，需要你定期让它收一次。
- 觉得太啰嗦：删掉 `E:\Good Helper\.cursor\rules\ponytail.mdc` 就只剩全局 Skill，按需调用。

---

## 3. grill-me / grilling：无情拷打方案

来源：`https://github.com/mattpocock/skills/blob/main/skills/productivity/grill-me`

一句话：**动手前先把方案问穿，不许带着没想清楚的假设去写代码。**

### 3.1 两个文件的关系

- `grill-me/SKILL.md` 只有一句 `Call the Skill tool with "grilling"`，是个转发器。
- `grilling/SKILL.md` 才是本体，核心机制：
  1. 把你的方案看成一棵**设计树**：每个决策会分叉出依赖它的子决策。
  2. 按**轮次**问，每轮只问**前提已确定的 frontier 问题**：现在不猜就能问的问题，一次全问完，每题编号 + 给推荐答案。
  3. 你回一轮，它根据答案重算 frontier，再问下一轮，直到整棵树问完、没有沉默假设为止。
  4. 事实它自己去查（读文件、搜代码），决策才问你。确认“达成共识”之前不动手。

原版写了 `disable-model-invocation: true`，意思是**不会自动触发，必须你显式点名**。

### 3.2 在本项目中怎么用

重启 Cursor 后，新开一个 Chat（建议用 `Plan` 模式），说：

```text
用 grill-me 拷打一下我这个方案：<把你的想法粘进来>

用 grilling 模式帮我 stress-test 这个设计，一轮一轮问，
每题给推荐答案，，没共识前别写代码。
```

问答格式示例（它会这样问你）：

```text
Q1 - 数据存哪：存本地 JSON 还是 SQLite？多端同步要不要做？
➡️ 推荐：先本地 JSON，同步以后再说

---

Q2 - 谁来触发：手动点按钮还是定时任务？
➡️ 推荐：手动，定时以后加
```

你每轮直接答 `Q1 选推荐 / Q2 要定时` 即可。

### 3.3 Cursor 下的退化点

- 原设计里“查事实派 sub-agent 并行去查”是 Claude Code 的能力，Cursor 没有子 agent，会退化成当前 agent 自己去读文件再回来问，流程不变，只是慢半拍。
- 适合前置使用：需求评审、技术选型、定接口、排期前，先 grill 一遍再开工。

### 3.4 结束信号

当它说“frontier 已空 / 达成共识”，会停下来等你确认。此时你说：

```text
共识达成，按刚才定的方案，用 ponytail full 模式实现。
```

---

## 4. 组合工作流（推荐）

```text
1. 开 Plan 模式新 chat：用 grill-me 把方案问穿
2. 切 Agent 模式：用 ponytail full 按共识实现，只写最少够用的代码
3. 同一改动内：按 ponytail 标准 review 当前 diff
4. 定期：全仓 audit 一次 + 收 shortcut: 欠账表
```

写 + 审分开两个 chat 效果最好：一个负责写，一个只负责按 ponytail 格式挑刺、不改代码。

---

## 5. 卸载 / 停用


| 需求             | 操作                                                       |
| -------------- | -------------------------------------------------------- |
| 本项目停用 ponytail | 删除 `E:\Good Helper\.cursor\rules\ponytail.mdc`           |
| 全局停用 ponytail  | 删除 `C:\Users\86177\.cursor\skills\ponytail`              |
| 停用 grill-me    | 删除 `C:\Users\86177\.cursor\skills\grill-me` 和 `grilling` |
| 临时关闭（不删文件）     | 对话里说“这轮不用 ponytail / 不用 grill，按正常模式来”                    |


---

## 6. 一句话备忘

- 想少写代码：`用 ponytail full 模式做`
- 想砍臃肿代码：`用 ponytail ultra 重构`
- 想审代码：`按 ponytail 标准 review 下 diff`
- 想法没想透不敢动手：`用 grill-me 拷打我这个方案`

