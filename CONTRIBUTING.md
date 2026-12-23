# 转机 · 双平台提交规范

**每一次提交都必须在同一轮操作中分别提交并推送到 GitHub 和课程 GitLab。** 代码、资源、文档和修复都适用。两边均验证成功后，才能交付或开始下一笔提交。

**禁止直接向两个平台的默认分支提交或推送。** 每位提交者必须在两个平台分别创建自己的功能分支，在功能分支完成提交并推送，然后分别创建 GitHub PR 和 GitLab MR。只有评审通过后，才由组长（郑又祥）将 PR/MR 合并到默认分支。禁止用强推绕过评审。

| 平台 | 远端与默认分支 | 提交分支与作者 |
| --- | --- | --- |
| GitHub | `origin/main` | `feature/<本人用户名>-<简短主题>`，使用本人的 GitHub 用户名和账号关联邮箱 |
| 课程 GitLab | `course/master` | 与 GitHub 同名的功能分支，使用本人的课程平台中文姓名和分配的 GitLab 邮箱 |

两边逐笔对应，文件内容和提交说明一致。姓名、邮箱和父提交不同，提交哈希也会不同。不要把同一个提交直接推到两个远端，切换登录账号不会改变已有提交的署名。

## 首次配置

使用两个独立克隆。以下 PowerShell 命令从两个目录的共同工作区运行。已有目录跳过对应的克隆命令。课程仓库地址由组内提供。

```powershell
git clone -o origin https://github.com/ACha-xwx/Chambyrinth.git game-demo
$courseUrl = Read-Host '粘贴课程仓库克隆地址'
git clone -o course -b master $courseUrl work/game-demo-course
```

将下面四个身份字段换成本人信息。配置只对当前克隆生效。各平台推送时也应登录本人的对应账号。

```powershell
$gh = (Resolve-Path ./game-demo).Path
$gl = (Resolve-Path ./work/game-demo-course).Path
git -C $gh config --local user.name  "本人 GitHub 用户名"
git -C $gh config --local user.email "本人 GitHub 关联邮箱"
git -C $gl config --local user.name  "本人课程平台姓名"
git -C $gl config --local user.email "本人课程 GitLab 邮箱"
```

## 每次提交

各步骤依次执行。**任何命令报错、署名不符或内容不一致时立即停下**，保留已有工作，按文末说明处理。

### 1. 开工前同步

新开 PowerShell 时重新设置 `$gh` 和 `$gl`。确认两个目录都干净、分支正确，再分别拉取各自的上游。以下以组长维护默认分支为例。

```powershell
$gh = (Resolve-Path ./game-demo).Path
$gl = (Resolve-Path ./work/game-demo-course).Path
git -C $gh status -sb
git -C $gl status -sb
git -C $gh pull --ff-only origin main
git -C $gl pull --ff-only course master
if ((git -C $gh rev-parse 'HEAD^{tree}') -ne (git -C $gl rev-parse 'HEAD^{tree}')) {
    throw '起点文件不同，请先核对两边的改动'
}
$branch = Read-Host '输入本次功能分支名，例如 feature-a-cha-ui'
if ($branch -match '^(main|master)$' -or $branch -notmatch '^[A-Za-z0-9._/-]+$') {
    throw '必须使用合法的功能分支名，不能是 main 或 master'
}
git -C $gh switch -c $branch origin/main
git -C $gl switch -c $branch course/master
```

走评审流程时，在上述两个起点分别创建同名功能分支。第 4 步的推送和回查都使用功能分支名，分别以 `main` 为目标向 GitHub 提 PR、以 `master` 为目标向 GitLab 提 MR。两边分别合并并核对默认分支。保留每位成员的提交，避免把多人记录压成一人的提交。

### 2. 在 GitHub 目录完成改动

只在 `game-demo` 编辑。先验证改动，涉及游戏逻辑时在该目录运行 `.\mvnw.cmd test`。只暂存本次涉及的文件，检查差异后提交。下面以更新文档为例。

```powershell
git -C $gh add -- README.md CONTRIBUTING.md
git -C $gh diff --cached --check
git -C $gh diff --cached --stat
git -C $gh commit -m "明确双平台提交与署名规范"
if ($LASTEXITCODE -ne 0) { throw 'GitHub 目录提交失败' }
```

### 3. 在课程目录用本人课程身份单独提交

从本地读取刚才那一次普通提交。先检查课程目录仍然干净，且文件与该提交的父版本一致。只应用改动，用 `--reset-author` 让作者和提交者都采用课程目录的身份。

```powershell
if (git -C $gl status --porcelain) { throw '课程目录有未提交改动' }
git -C $gl fetch --no-tags $gh HEAD
if ($LASTEXITCODE -ne 0) { throw '读取提交失败' }
if ((git -C $gl rev-parse 'FETCH_HEAD^1^{tree}') -ne (git -C $gl rev-parse 'HEAD^{tree}')) {
    throw '课程目录与本次改动的起点不同'
}
git -C $gl cherry-pick --no-commit FETCH_HEAD
if ($LASTEXITCODE -ne 0) { throw '应用改动失败，请先处理冲突' }
git -C $gl commit -C FETCH_HEAD --reset-author
if ($LASTEXITCODE -ne 0) { throw '课程目录提交失败' }
```

### 4. 核对署名、推送并回查

检查两行输出里的作者、提交者和说明。确认两边都使用了本人对应的身份，再执行推送。

```powershell
git -C $gh log -1 --format='%h %an <%ae> / %cn <%ce> %s'
git -C $gl log -1 --format='%h %an <%ae> / %cn <%ce> %s'
if ((git -C $gh rev-parse 'HEAD^{tree}') -ne (git -C $gl rev-parse 'HEAD^{tree}')) {
    throw '两边提交的文件不同'
}
```

```powershell
git -C $gh push -u origin HEAD:$branch
if ($LASTEXITCODE -ne 0) { throw 'GitHub 推送失败' }
git -C $gl push -u course HEAD:$branch
if ($LASTEXITCODE -ne 0) { throw 'GitLab 待补推' }
git -C $gh rev-parse HEAD
git -C $gh ls-remote --exit-code origin refs/heads/$branch
git -C $gl rev-parse HEAD
git -C $gl ls-remote --exit-code course refs/heads/$branch
```

每个平台的本地哈希应与紧随其后的远端功能分支哈希相同。然后创建 GitHub PR（目标 `main`）和 GitLab MR（目标 `master`），等待评审和合并。合并后由组长（郑又祥）删除两个平台的功能分支，再回查默认分支。交付时记录 PR、MR 和两条合并提交链接。

## 异常处理

- **只有一边成功**。两个平台无法跨站原子推送。标记为「待补推」，保留已成功的提交，修复权限或网络问题后只补推缺失的一边，再回查两边。
- **远端已有新改动**。先与组员核对缺失提交和合并顺序，分别在各自的功能分支上解决冲突。禁止用强推覆盖他人工作，也不要把 GitHub 分支直接合并到课程分支。默认分支只能通过 PR/MR 更新。
- **署名有误**。未推送时先修正当前克隆的身份，再用 `git commit --amend --reset-author --no-edit` 修正本人最后一笔提交。已推送时通知组长（郑又祥）协调处理。
