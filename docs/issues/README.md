# Issue 草稿使用说明

本目录存放 3 个 Issue 的标题与正文草稿（对应期末答辩分工）：

| 文件 | 标题 | 负责人 |
|---|---|---|
| `01-dark-mode-review.md` | 复核深色模式在六个页面的可读性 | 组员 B |
| `02-test-records.md` | 按测试记录模板补全手工用例结果 | 组员 C |
| `03-readme.md` | 补全仓库 README | 组员 B |

## 创建方式（二选一）

### 方式 A：网页创建（无需安装工具）

1. 打开 https://github.com/HeiCat233/lalmore/issues/new
2. 把对应 md 文件的一级标题填入 Title，其余内容粘贴到正文
3. 在右侧 Assignees 选择负责人，Labels 选 `documentation` 或 `testing`
4. 点击 Submit new issue

### 方式 B：GitHub CLI（已登录时）

```powershell
gh issue create --title "复核深色模式在六个页面的可读性" --body-file docs/issues/01-dark-mode-review.md
gh issue create --title "按测试记录模板补全手工用例结果" --body-file docs/issues/02-test-records.md
gh issue create --title "补全仓库 README（运行说明 + 功能清单 + 演示步骤）" --body-file docs/issues/03-readme.md
```
