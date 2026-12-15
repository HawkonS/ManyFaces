# AGENTS.md — AI 协作约定

> 约束在这台机器、这个仓库上工作的 AI（Claude Code、Codex、Cursor、任意 shell agent）。
> 人也要按同样的流程走，否则这套约定没有意义。
>
> **优先级**：本文件只补空缺。项目里若已有自己的 `AGENTS.md`、`CONTRIBUTING.md`、commit 钩子或 commitlint 配置，**一律以项目为准**；与本文件冲突时照项目走，不要顺手去改它。判断依据与决策表见 `SKILL.md`。

## 三条铁律

1. **AI 不主动 `git push`。** 提交做完就停，等人确认。
2. **每次 push 都要人明确同意**，一次同意只对当次推送有效，不继承到下一个提交、下一个仓库、下一次会话。
3. **commit message 必须给出英文原文 + 中文释义**，人确认后才能提交。

## 标准流程

### 第 1 步：AI 起草并展示

AI 写好 commit message 后，**不要直接提交**，先按下面的固定结构输出：

```text
拟提交 1/1
仓库     HawkonS/slide-flow
分支     main
文件     README.md (+2 −2)、CONTRIBUTING.md (+10 −10)
英文     docs(repo): standardize README and CONTRIBUTING structure
中文     把 README 与 CONTRIBUTING 的结构规范化
         docs＝只动文档；repo＝仓库级配置与文档；standardize＝按统一标准做规范化
状态     尚未提交。回复「可以」「提交」或提出修改意见。
```

要求：

- **英文与中文都要给**，中文不是可有可无的附注。
- 中文必须拆三部分：`type` / `scope` 的含义、整句动宾结构、以及一句「为什么这么措辞」。
- 文件清单要带增删行数，让人能判断改动范围。

### 第 2 步：人确认

- 回「可以」「提交」→ AI 执行 `git commit`，然后**停下**，报告「已本地提交，等待你确认 push」。
- 回「push」→ 才允许执行 `git push`。
- 回「改成 xxx」「这词不好」→ 进入第 3 步。

**「可以」只代表同意提交，不等于同意 push。** 两个动作分开确认。

提交完成后，报告里**必须重复英文与中文**，不能只在提案时给过一次就省略：

```text
已提交（未推送）
提交     9fe76c8
仓库     HawkonS/opensource-standards
分支     main
英文     feat(repo): require human approval before every push
中文     要求每次推送前必须由人批准
         feat＝新增能力；repo＝仓库级配置与约定；before every push＝每一次都要
状态     领先 origin/main 1 个提交，等你确认 push
```

### 第 3 步：修订循环

人提的修改意见通常是中文，AI 必须：

1. 先产出**新的英文标题**；
2. 再把新英文**重新翻译成中文**，并按第 1 步的格式完整重发；
3. 再次等待确认。

禁止行为：

- 把人的中文意见直接塞进英文标题（例如人写「太泛了」，AI 直接写 `docs(repo): 太泛了`）。
- 只回「已按你的意见修改」，不重新给英文和中文。
- 拿第 1 轮的确认去提交第 2 轮改过的内容。

### 第 4 步：批量与多仓

- 一次涉及多个仓库时，**逐个列出**（拟提交 1/4 … 4/4），每仓一行英文 + 一行中文。
- 人可以一次确认这一批；但清单里**新增**一个仓库，必须重新确认。
- 已确认 A 仓后，不得顺手把 B 仓一起推走。

## 禁止事项

- 不用 `git commit --no-verify` 绕过 `.githooks/` 里的任何钩子。
- 不把「push」当默认收尾动作，尤其不能沿用上一轮的授权。
- 未确认前不创建 PR、不打 tag、不改远端分支、不 `git push --force`。
- 人没说「push」时，任务终点是「已本地提交，等待确认」。
- 报告已提交状态时，**不要只给 SHA 和英文**；每次汇报都要把中文释义重复一遍。
- 不替人执行 `GIT_PUSH_APPROVED=1`。这是留给人用的开关，AI 用了等于绕过本条约定。

## 强制手段

```bash
git config core.hooksPath .githooks
```

- `.githooks/commit-msg`：校验标题格式（类型、必填 scope、≤72 字符、单行、无结尾句号）。
- `.githooks/pre-push`：拦截未经确认的推送。
  - 有终端时要求输入 `yes`；
  - 无终端（AI 环境）直接拒绝，提示要么人自己推，要么 `GIT_PUSH_APPROVED=1 git push`。

要说明清楚：这是**减速带，不是安全边界**。AI 完全有能力设置 `GIT_PUSH_APPROVED=1`，所以真正的约束是这里写的约定 + 人事后 review。钩子的价值在于让「顺手推一下」这个动作必须先停下来。

## 适用范围

本文件随仓库走。新项目初始化时把 `AGENTS.md` 与 `.githooks/` 一并复制过去：

```bash
cp AGENTS.md ../new-project/
cp -r .githooks ../new-project/
cd ../new-project && chmod +x .githooks/* && git config core.hooksPath .githooks
```
