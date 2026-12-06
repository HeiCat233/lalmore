# 「附近厕所」可演示功能清单（期末答辩版）

> 用途：答辩现场按本表逐条演示，评委可对照「入口 → 动作 → 反馈」核查；本表同时作为团队工作量证明。
> 统计口径：共 **19 项**可演示功能，其中 4 项为中期已有功能（标注「已有」），15 项为期末新增/增强。
> 演示载体：Android 模拟器 `toilet_demo`（1080×2400），定位固定为昆明市呈贡区（102.853628, 24.823550）。
> 测试账号：`demo01` / `demo02` / `demo03`，密码均为 `123456`。

## 一、总览表

| 编号 | 功能 | 入口 | 演示动作 | 技术点 | 对应评分点 | 代码位置 |
|---|---|---|---|---|---|---|
| F01 | 骨架屏加载 | 首页信息流 | 冷启动瞬间观察 3 张灰色占位卡 → 数据到达后替换为真实卡片 | 骨架屏占位、协程回调后切换可见性 | 界面设计 | `ui/HomeFragment.kt` `showSkeleton()`；`layout/fragment_home.xml` `@id/skeleton` |
| F02 | 定位 + 距离排序 | 首页右上角城市栏 / 列表距离列 | 打开首页，右上角显示「昆明市·呈贡区」，列表按 159m→477m→… 升序 | 高德定位三级降级（高德→系统→演示坐标）、境外坐标拦截、Haversine 球面距离 | 地图定位、程序实用性 | `util/ToiletRepository.kt` `locate()`/`isInChina()`；`util/DistanceUtil.kt` |
| F03 | 下拉刷新 | 首页列表顶部 | 下拉列表 → 出现刷新圈 → 重新定位并刷新列表 | SwipeRefreshLayout + 重新走定位/POI 流水线 | 程序功能 | `ui/HomeFragment.kt` `setupFilterAndSort()`；`layout/fragment_home.xml` `@id/swipe_refresh` |
| F04 | 星级筛选 | 首页列表上方 Chip | 点「4 星以上」→ 列表只剩均分 ≥4 的厕所；再点「全部」恢复 | ChipGroup 单选状态监听 + 统一 `renderList()` 过滤 | 程序功能、界面设计 | `ui/HomeFragment.kt` `setupFilterAndSort()`/`renderList()`；`layout/fragment_home.xml` `@id/chip_filter` |
| F05 | 三种排序 | 首页列表右上方「距离最近」 | 点排序入口 → 弹出「距离最近 / 评分最高 / 评价最多」→ 选择后列表与标题同步变化 | PopupMenu + 三路 Comparator 排序 | 程序功能 | `ui/HomeFragment.kt` `showSortMenu()`/`renderList()` |
| F06 | 搜索实时过滤 | 首页搜索框 | 输入「WC」→ 列表实时收敛；清空 → 恢复全量 | TextWatcher + 名称/地址双字段包含匹配 | 程序功能 | `ui/HomeFragment.kt` `setupSearch()` |
| F07 | 搜索历史 | 首页金刚区「搜索历史」/ 搜索框右侧时钟图标 | 搜索后回车 → 打开历史弹窗见记录 → 点记录回填搜索框 → 点「清空历史」清空 | SharedPreferences 持久化、去重与条数上限、AlertDialog 列表 | 数据存储 | `util/SessionManager.kt` `addSearchHistory()`/`clearSearchHistory()`；`ui/HomeFragment.kt` `showSearchHistory()` |
| F08 | 地图回到我的位置 | 首页金刚区「地图找厕所」→ 地图右下角定位按钮 | 拖动地图偏离后点定位按钮 → 镜头飞回定位蓝点 | 高德 MapView + `animateCamera` | 地图定位 | `ui/MapActivity.kt` `fabMyLocation` 监听 |
| F09 | Marker 底部卡片 | 地图页任意蓝色 Marker | 点 Marker → 底部弹出卡片（名称/地址/距离/查看详情/步行导航）→ 点地图空白收起 | Marker 点击索引映射、卡片显隐、距离格式化 | 地图定位、界面设计 | `ui/MapActivity.kt` `showMarkerCard()`/`hideMarkerCard()`；`layout/activity_map.xml` `@id/card_marker` |
| F10 | 收藏 / 取消收藏 | 详情页「已收藏 / 收藏」按钮 | 未登录点收藏 → 跳登录页；登录后点收藏 → 按钮变「已收藏」；我的页收藏数 +1 | Room `favorites` 表复合主键（userId+toiletId）、登录态拦截 | 数据存储、程序功能 | `ToiletDetailActivity.kt` `toggleFavorite()`/`refreshFavoriteState()`；`data/FavoriteDao.kt` |
| F11 | 标签筛选评价 | 详情页「大家都在说」标签 Chip | 点「免费 ×3」→ Chip 选中、评价列表只剩含该标签的评价；再点取消 | 本地标签统计（Top5）+ `applyFilterAndShow()` 过滤 | 程序功能 | `ToiletDetailActivity.kt` `renderTagChips()`/`applyFilterAndShow()` |
| F12 | 评价最新 / 最热 | 详情页评价区右上角 | 点「最热」→ Chip 高亮切换，评价按点赞数降序；点「最新」恢复时间倒序 | 双查询（`ORDER BY createdAt DESC` / `ORDER BY likeCount DESC`）+ 状态保持 | 程序功能 | `ToiletDetailActivity.kt` `switchSort()`；`data/ReviewDao.kt` `getByToiletIdHot()` |
| F13 | 评价点赞 / 取消 | 每条评价右下角大拇指 | 点赞 → 图标变实心、计数 +1；再点 → 恢复、计数 -1；「最热」排序随之变化 | Room `review_likes` 表复合主键（reviewId+userId）、按用户查已赞集合 | 数据存储、程序功能 | `ToiletDetailActivity.kt` `toggleLike()`；`data/ReviewLikeDao.kt` |
| F14 | 分享厕所 | 详情页右上角分享图标 | 点分享 → 系统分享面板弹出，内容为「名称 + 地址 + 一句话推荐」 | `Intent.ACTION_SEND` + `createChooser` | 程序功能 | `ToiletDetailActivity.kt` `shareToilet()` |
| F15 | 长按地址复制 | 详情页地址行 | 长按地址 → Toast「地址已复制」，可粘贴到搜索框验证 | `ClipboardManager` + `ClipData` | 程序功能 | `ToiletDetailActivity.kt` `copyAddress()` |
| F16 | 登录 / 注册（已有） | 我的页「登录/注册」/ 未登录拦截跳转 | 输入 `demo01` / `123456` → 登录成功回到我的页，昵称与统计卡出现 | Room `users` 表、随机盐 + SHA-256、SharedPreferences 会话 | 数据存储 | `ui/LoginActivity.kt`；`util/PasswordUtil.kt`；`util/SessionManager.kt` |
| F17 | 我的页统计卡 | 底部导航「我的」 | 登录后三格数字：评价数 / 收藏数 / 获赞数，随收藏、点赞实时变化 | 三条聚合查询（count reviews / count favorites / sum likes） | 数据存储、界面设计 | `ui/MineFragment.kt` 统计加载；`layout/fragment_mine.xml` 三格卡 |
| F18 | 我的收藏列表 | 我的页「我的收藏」行 | 进入收藏列表，显示已收藏厕所卡片（名称/评分/评价数/距离）；点卡片进详情 | `FavoriteDao` JOIN `toilets` 取卡片数据、空态处理 | 数据存储、程序功能 | `ui/FavoriteListActivity.kt`；`data/FavoriteDao.kt` `listByUser()` |
| F19 | 我的评价 + 删除 | 我的页「我的评价」行 | 进入我的评价列表；长按一条 → 确认框 → 删除后列表与统计同步减少 | `ReviewDao.deleteOwn(id, userId)` 防越权删除、确认弹窗 | 数据存储、程序功能 | `ui/MyReviewsActivity.kt`；`data/ReviewDao.kt` `deleteOwn()` |
| F20 | 深色模式三档 | 我的页「深色模式」行 | 选择「深色」→ 全应用立即切换；依次检查首页/地图/详情/榜单/我的/登录六页无白块；再切回「浅色」 | `AppCompatDelegate.setDefaultNightMode` + `values-night` 语义色 | 界面设计 | `ui/MineFragment.kt` `showThemeDialog()`；`util/SessionManager.kt` `saveThemeMode()`；`res/values-night/colors.xml` |
| F21 | 榜单好评 / 热评（已有） | 底部导航「榜单」 | 切换「好评榜 / 热评榜」，前三名金银铜徽章；发布高星评价后名次变化 | LEFT JOIN 聚合 + 双排序 + 奖牌徽章 | 程序功能、数据存储 | `ui/RankingFragment.kt`；`data/ToiletDao.kt` 聚合查询 |
| F22 | 一键生成演示数据（已有，已扩展） | 我的页「生成演示数据」按钮 | 点击 → Toast「已生成 70 条评价、4 条收藏、48 个点赞」→ 首页/详情/榜单/收藏立即有内容 | 幂等生成测试账号、清空并重建评价、写入收藏与点赞关系 | 数据存储、演示保障 | `util/DemoDataGenerator.kt` `generate()` |

> 说明：上表共 22 行，其中 F16/F21/F22 为中期已有（F22 期末扩展），实际新增/增强 19 项；答辩口径按「19 项可演示功能」陈述。

## 二、按演示剧本分组（答辩照着走）

### 第一幕 · 打开就有东西看（首页，约 90 秒）
1. F01 骨架屏 → F02 定位与距离排序
2. F03 下拉刷新
3. F04 星级筛选 + F05 三种排序
4. F06 搜索实时过滤 + F07 搜索历史（回填 / 清空）

### 第二幕 · 找得到、看得懂（地图 + 详情，约 120 秒）
5. F08 地图回到我的位置
6. F09 Marker 底部卡片 → 查看详情
7. F10 收藏星标
8. F11 标签筛选
9. F12 最新 / 最热切换
10. F13 点赞 / 取消
11. F14 分享
12. F15 长按地址复制

### 第三幕 · 有身份、有数据（登录 + 我的，约 90 秒）
13. F16 登录 / 注册
14. F17 我的页统计卡
15. F18 我的收藏
16. F19 我的评价 + 删除
17. F20 深色模式三档

### 第四幕 · 数据与榜单（约 60 秒）
18. F21 榜单好评 / 热评
19. F22 一键生成演示数据

## 三、技术点与评分点对照

| 评分点 | 分值 | 本项目落实 | 对应功能 |
|---|---|---|---|
| 大作业报告 | 20 | 报告含目录、核心流程、核心代码与结果截图 | 全部 |
| 界面设计 | 10 | 蓝绿品牌色系、点评式信息流、四色卡片、深色模式 | F01/F04/F05/F17/F20 |
| 演示过程 | 10 | `scripts/start-demo.ps1` 60 秒冷启动到首页；19 项功能按剧本可演 | F01–F22 |
| 创新性与实用性 | 10 | 结构化指标卡（有无纸/洗手台/专人）、标签统计、距离自算、境外定位拦截 | F02/F09/F11/F13 |
| 数据存储 | 10 | Room v4 五表（users/toilets/reviews/favorites/review_likes）+ 聚合查询 | F07/F10/F13/F16/F17/F18/F19/F21/F22 |
| 地图定位 | 10 | 高德定位 + 逆地理 + POI 检索 + Marker + 深链导航 | F02/F08/F09 |
| Git 协同 | 10 | 分支 + 规范 commit + PR/Issue 分工（见 `docs/team-git-workflow.md`） | — |

## 四、代码规模（截至期末版本）

| 项 | 数量 |
|---|---|
| Kotlin 源文件 | 32 个 |
| Kotlin 代码行数 | 约 2600 行 |
| 布局文件 | 14 个 |
| Room 实体 / DAO | 5 / 5 |
| 单元测试 | 3 个测试类、14 个用例（距离 / 密码 / 时间格式化） |
| 文档 | 12 份（含本清单、技术栈、测试记录、演示检查单） |
