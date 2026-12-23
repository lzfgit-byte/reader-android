# 变更日志

格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)。

**本项目约定（见 `AGENTS.md` §3）：功能的新增、删除、改名、范围变更，必须同时更新
`docs/01-product/design.md` 与 `docs/01-product/feature-registry.md`，并在本文件记录。**

分类：`Added` 新增 / `Changed` 变更 / `Removed` 删除 / `Deprecated` 弃用 / `Fixed` 修复 / `Docs` 文档。

---

## [Unreleased]

### Fixed

- **收藏星标恒显于每张卡片、圆底收小（F02）**：HWD 配置去掉「标题当 tag」后，无 tag 的图片卡连收藏星一起消失——星标原来渲染在 `if (item.tags.isNotEmpty())` 条件块里，配置不返回 tag 时整块（含星）被删。现在星标移出该条件、**每张卡恒有**；同时圆底从 48dp 收小到 36dp、星形 22→18dp（外围 6dp 留白凑满 48dp 触摸区，触控下限不变）。design.md §5.2（v6.47）、功能登记表 F02、[ui-implementation](docs/02-architecture/ui-implementation.md) §5 `CollectStar`（v1.46）同步。验证（真机 LENOVO TB320FC，debug APK 0.1.101）：首页列表无 tag 的图片卡（第 3、4 行）封面右上角出现星标、有 tag 的卡只留形态标签 chip（[h1](tmp/h1.png)）；收藏页卡片实心星恒在（[k3](tmp/k3.png)）；圆底目测比改前收小一圈（对照用户反馈截图的红框空位）。
- **胶囊菜单选中高亮改滑动指示块（F01）**：以前每个格子各自淡入淡出选中背景，切换没有「滑过去」的感觉。现在高亮改成**单一指示块**：位置与宽度由选中格决定（按各格宽度累加计算，不依赖坐标 API），切换时 220ms 滑动过渡、首帧直落目标位（不从左缘滑进来）、减少动效时直落；格子本身只保留文字/图标颜色的 150ms 过渡。[ui-implementation](docs/02-architecture/ui-implementation.md) §4.2（v1.46）同步。验证：设备内连拍抓滑动中间帧——tap 后 120ms 蓝块横跨「首页/收藏」两格正在挪（[k1](tmp/k1.png)），终态蓝块只盖「收藏」一格（[k3](tmp/k3.png)）；胶囊位置回到底部（dump 标签 y≈2400-2440，中途一版 `fillMaxHeight` 指示块把白底容器撑到整屏高、改 `matchParentSize` 修掉）。
- **`rememberReduceMotion` 误读不存在的设置键，吞掉全部自定义动画（F01/F02 共同根因）**：原来读 `Settings.System` 的 `settings_system_animation_duration_scale`——该键不存在，两参 `getFloat` 未设置时取回 0，`< 0.5f` 恒真 → 「减少动效」恒开 → 星标回弹、底栏选中过渡全部直落（用户反馈「菜单切换没有动画」的真正根因，不止胶囊）。改读 `Settings.Global.ANIMATOR_DURATION_SCALE`（默认 1f）。验证：设备三档缩放实为 1.0/默认（`settings get global`），修复后连拍能抓到滑动中间帧（见上条）。
- **收藏星改纯星形、胶囊指示块精确盖选中格、列表内容铺到屏幕底（F01/F02）**：① 星标去掉圆底与光晕——已收藏=实心星、未收藏=空心星，均白色纯星形（用户两轮反馈：不要蓝包裹、连浅灰包裹也不要）；② 滑动指示块改盖**选中整格（含内边距）**：位置/宽高取格子与行的真实窗口坐标差（`boundsInWindow`），修掉前一版 `matchParentSize` 吞掉内层 `width`（蓝块画到整行宽、右缘被胶囊裁掉，看着跨格压错位置）与宽度累加测漂两个问题；③ Scaffold `contentWindowInsets` 底部归零——手势条那条白色带取消，列表滚动到手势条底下（用户反馈：白边也要用来展示内容）。design.md §5.2（v6.48）、功能登记表 F02、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.2 / §5（v1.47）同步。验证（真机 LENOVO TB320FC，debug APK 0.1.106）：首页/收藏两态像素扫描指示块蓝区 `590-727` / `732-869`，与选中格整格边界逐像素吻合（[t1](tmp/t1.png)、[t2](tmp/t2.png)）；纯星形无底无光晕；列表内容到屏幕底无白边。
- **收藏星改主色实心贴角、列表边到边铺到屏幕底、胶囊底距与指示块首帧修复（F01/F02）**：① 收藏星实心改**主题主色（与底栏选中指示块同色）**、空心仍白色描边；星形放大到 24dp 贴封面右上角（视觉角距约 8dp）——上一版修饰符链 `size(18).padding(5)` 写反成「18dp 容器内缩」，星形只剩 8dp 小点（用户反馈：缩得太小，放大三倍）；② 窗口改**全局 edge-to-edge 且 targetSdk 取 35**：Android 15 个别 ROM 对 targetSdk<35 强制 legacy 布局（运行时 `setDecorFitsSystemWindows(false)` 无效，dumpsys 仍 `LAYOUT_INSET_DECOR`），取 35 后系统加 `EDGE_TO_EDGE_ENFORCED`，列表铺到手势条底下、白带消失；网格底部内边距 96dp→0（滚到底露出容器白底——用户反馈白边的根因）；③ 胶囊底距 8dp→16dp（贴手势条太近后用户反馈往上稍微移动）；④ 指示块**首帧等真实测量到位才直落**：退出播放等重新组合时零值帧不再消耗 `indicatorPlaced`，退出后指示块直接落在当前格、不再从首页格滑入（用户反馈：退出播放后从首页跳到收藏）。design.md §5.2（v6.49）、功能登记表 F02（v0.44）、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.2/§5/§6（v1.48）、build.md §2.1（v3.11）同步。验证（真机 LENOVO TB320FC，release APK 0.1.115）：dumpsys 窗口带 `EDGE_TO_EDGE_ENFORCED`、底部像素扫描 2532-2556 为内容色无白带（[a0](tmp/a0-bottom.png)）；收藏星 bbox 48×45px 主色实心贴角（[b0-star](tmp/b0-star.png)）；退出播放 120ms 指示块已贴收藏格（[d1](tmp/d1-pill.png)）；胶囊底距 16dp、手势条手柄在胶囊下方。
- **胶囊格点按不再闪矩形灰框（F01/F02）**：胶囊菜单每个格子的 `clickable` 用默认涟漪，而默认涟漪是**矩形边界、不跟胶囊圆角**——点按瞬间整格（含内边距）闪出一块直角浅灰框、松手淡出（用户反馈：点击胶囊菜单还是会有矩形的灰色框一闪而没）。现在格子 `indication = null` 关掉涟漪（带 indication 的重载里 `interactionSource` 无默认值，显式传 null）；选中反馈由滑动指示块 + 文字/图标颜色过渡 + 震动承担，不丢任何反馈。design.md §5.2（v6.50）、功能登记表 F02（v0.45）、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.2（v1.49）同步。验证（真机 LENOVO TB320FC，release APK 0.1.117）：同条件按住首页格截屏对比——改前整格一块直角灰框（[x0](tmp/p5-hold-crop.png)），改后干净无框（[x1](tmp/x4-hold-crop.png)）；点按切 tab 正常、指示块滑动与颜色过渡照常。

### Added

- **下拉刷新落地 + Apple HIG 交互优化批次（F02）**：设计文档 §5.2 承诺的下拉刷新此前只有触底加载，现在列表用 `PullToRefreshBox` 补上（下拉手势与指示器由组件提供，刷新期间全局遮罩继续显示批次进度）。同批次按 Apple HIG 优化交互：① 星标从标题行移到**封面右上角**——48dp 触摸区 + 圆底（已收藏=实心星+主题色底、未收藏=空心星+半透明深色底），标题行不再被撑出空带、与相邻控件间距达标；② 触觉反馈按语义用：选择类值变化（切 Tab / 布局 / 倍速 / 播放暂停 / 全屏 / 锁屏）用 tick、有后果的操作成功（收藏/取消收藏）用 confirm，系统「触摸反馈」开关自动生效；③ 自定义动效（星标回弹、底栏选中高亮）跟随系统「移除动画」设置（动画时长缩放为 0 时直落目标态）；④ 自绘图标（全屏、锁屏）补无障碍标签；⑤ 底栏胶囊选中高亮改短动画过渡。设计文档 §5.2（v6.46）、功能登记表 F02、[ui-implementation](docs/02-architecture/ui-implementation.md) §5 / §8.3 / §9（v1.41）同步。验证（真机 LENOVO TB320FC，debug APK）：列表卡片星标已在封面右上角圆底上、标题行不再带星（[hig-list](tmp/hig-list.png)）；列表顶部下拉触发刷新——下拉指示器出现、刷新遮罩盖列表显示转圈（无批次进度阶段）（[hig-pull](tmp/hig-pull.png)）；触觉与减少动效走 framework / 系统设置，真机点击无异常日志。

- **启动代理校验与切换弹窗（F31）**：以前代理死了只能等首页「解析失败」才发现，且不知道坏在哪一层。现在启动后（设置加载完、仅总开关打开且端点完整时）校验一次生效代理：让请求**经过该代理**发到**当前来源的 `homeUrl`**（配置给，代码不内置测试地址），**拿到任何 HTTP 响应（含 4xx/5xx）都算代理可用**——站点回错误状态码说明隧道是通的；只有连接层失败（拒绝 / 超时 / 不可达）才算不可用；连接 5s、调用上限 12s，后台执行不阻塞首页。不可用弹 `ProxyUnavailableDialog` 切换弹窗：显示不可用地址；**切其它已存代理**与**新增一条**都先校验、通过才落库生效（失败弹窗保持打开：被切条目标「校验失败：连不上」、新增在输入框下方报错）；成功副作用同代理页手动切换（清 HTML/图片缓存 + 重套 WebView 规则），并**自动重试当前列表**——首页停在用旧代理取页失败的解析失败页时自动复活；**跳过**关闭且本次会话不再弹（冷启动重新校验），返回键 = 跳过；代理未配置 / 关闭时不校验。实现：`ProxyProbe`（显式 `Proxy` 钉住候选地址，不走 `RulesProxySelector`——selector 读的是「当前规则」，校验的是「候选」）、`ProxyUnavailableDialog`（只管展示与忙碌 / 错误态，校验与落库在调用方）、`ProxyReloadHub`（切换 / 新增成功信号，主界面据此重试列表）、`MainActivity` 接线（当前来源与主界面选站同一套规则取 `homeUrl`）。设计文档 §5.25（v6.43）、功能登记表 F31（v0.41）、[ui-implementation](docs/02-architecture/ui-implementation.md) §5 / §6（v1.35）同步。**第一版（0.1.63）没有自动重试**：弹窗里切完代理首页仍停在解析失败页等手动点重试，0.1.65 加 `ProxyReloadHub` 修掉。验证（真机 LENOVO TB320FC，APK 0.1.65）：代理可用时启动不弹窗、日志 `proxy check http://192.168.31.245:10808 via https://jcomic.net/cat/… -> ok`、首页正常（[f31-1-healthy](tmp/f31-1-healthy.png)，清理后终检同结论 [f31-8-final](tmp/f31-8-final.png)）；把生效代理切到死地址 `http://192.168.31.245:1` 冷启动→ `-> unavailable` 且弹窗出现（含其它已存代理与新增框，[f31-2-dialog](tmp/f31-2-dialog.png)）；弹窗里点可用代理的「切换」→ `proxy switched to http://192.168.31.245:10808`、弹窗关闭、首页自动恢复成正常列表没点重试（[f31-4-auto-recover](tmp/f31-4-auto-recover.png)）；弹窗新增框填死地址点「校验并添加」→ 输入框下方「这个代理连不上」、弹窗不关（[f31-5-add-error](tmp/f31-5-add-error.png)），改填可用地址 → `proxy added and switched to …`、弹窗关闭并自动重试（[f31-6-add-success](tmp/f31-6-add-success.png)）；点「跳过」→ 弹窗关闭、6 秒后本次会话不再弹。验证后设备代理列表清理回一条可用代理、输入法恢复原状。

- **历史页清空入口（F08）**：历史页顶栏新增「清空」动作（仅历史页且非详情态出现），点出二次确认框「清空浏览历史 / 删除当前站点的全部浏览历史？不可恢复」，确认后 `clearHistory(siteKey)` + 重载库数据；左侧抽屉「清空本站历史」改走同一确认框（此前无确认直接清）。design.md §5.7（v6.42）、feature-registry F08（v0.39）、ui-implementation §6（v1.34）同步。

- **沙箱新增取字节与解密原语（`getBytes` / `getBytesBatch` / `aesCbcDecrypt`）**：脚本沙箱补三条通用能力——`getBytes(url, referer?)` 取原始响应字节（base64，与取页同一套代理判定）、`getBytesBatch(urls)` 宿主并发批量取、`aesCbcDecrypt(dataB64, keyB64, ivB64)` AES-CBC/PKCS5 解密。此前「加密图床」类站点（图片字节 AES 加密下发、解密密钥在站点 Worker 里）在应用内封面与插图一律解不开：无头 WebView 连不上图床、沙箱又拿不到原始字节。现在配置侧用这三条原语即可还原（51吃瓜配置已用）。规范见 [config-spec](docs/03-api/config-spec.md) §8，d.ts 同步（`pnpm check:dts` 通过）。宿主实现：`ScriptHostTransport.fetchBytes/fetchBytesBatch`（默认抛异常）+ `HttpScriptHost` OkHttp 实现（8 并发池）+ `ReaderHost` 透传（demo 域名单元返回空字节、单项失败不牵连整批）。
- **备份含阅读进度、恢复支持 http(s) 链接（F20）**：备份文件从「配置 + 收藏」扩到**三类**——多了**全部阅读进度**（文本章节、图集页码、视频位置；漫画的"读到第几话第几页"就是 `chapterIndex` + `chapterOffset`），恢复仍是 replace：文件里有的类别整体替换。`GET /api/backup/export` 多一个 `sections.progress`，`POST /api/backup/restore` 多一段 `progress { imported, removed }`。恢复多了第二个来源：**填一个 http(s) 链接**（换机时备份常放网盘 / NAS，不必先存到手机），下载限 16MB、15s 连接 / 30s 读超时，**先按设备代理规则取、失败再直连重试一次**（来源级代理策略是按站点算的，照它去局域网地址必然连不上），下载完与"选文件"走同一条「解析 → 预览 → 确认（确认框里写明来源）→ 全量替换」，链接失败归同一套 `E-BAK-*`（新增 `E-BAK-008`）。校验新增 `E-BAK-007`：进度的 `itemUrl` 为空或重复、`kind` 不是 `text` / `image` / `video` 一律拒绝且零写入；**老备份没有 progress 段时恢复不动本机进度**。格式见 [local-store](docs/03-api/local-store.md) §5.1 / §6.4，接口见 [web-admin-api](docs/03-api/web-admin-api.md) §4.4，设计见 [design.md](docs/01-product/design.md) §5.14，功能登记表 F20 已同步。验证（真机 emulator-5554，APK 0.1.31/32）：导出得到「配置 21 份 · 收藏 3 条 · 进度 86 条」，其中 rman8《姨见钟情》为 `chapterIndex 2 / chapterOffset 9`（第3話 10/151 · 6%）；把它读到第5話第5页后再导出变成 `ch 4 / off 4`（[b17-ch5](tmp/b17-ch5.png)）；App「备份与恢复」里填 `http://127.0.0.1:8765/bk1.json`（本地 HTTP + `adb reverse`）点「从链接恢复」，确认框显示「配置 21 份 · 收藏 3 条 · 进度 86 条 · 来自 0.1.31 / 来源：链接 http://…bk1.json」（[b22-confirm](tmp/b22-confirm.png)），确认后状态条「恢复完成 · 配置：新增 0 · 覆盖 21 · 删除 0；收藏：写入 3 条（原有 3 条已清空）；进度：写入 86 条（原有 86 条已清空）」（[b23-restored](tmp/b23-restored.png)）；再次导出与备份逐字段一致（`ch 2 / off 9`、6.62%），从历史重新打开该漫画直接落在「第3話 · 10/151 · 6%」（[b26-resume2](tmp/b26-resume2.png)）。错误路径：404 链接显示「链接返回 HTTP 404」且进度仍是 86 条 / `ch2 off9`（[b28-404](tmp/b28-404.png)）；非 http 链接显示「链接要以 http:// 或 https:// 开头」；`kind: weird` 的样本返回 400 `E-BAK-007 progress[0] 的 kind 不合法：weird`，配置 21 / 收藏 3 / 进度 86 零变化；把 `progress` 段去掉的老格式文件恢复返回 `progress 0/0`，进度表仍是原来的 86 条。

- **站点抽屉支持长按拖动排序（F01）**：以前只能去 Web 控制台一条条「上移 / 下移」，手机上想把自己常看的站点挪到最前面办不到。现在顶栏点站点名打开「选择站点」抽屉，**长按卡片就能拖**：拿起来的那张**贴在手指下面跟着走**（不是一格一格跳），同时浮到最上层、换成实心底色、加 8dp 阴影并轻微放大（一眼看出"这张正被拿着"），原格子留出空位；越过相邻卡片即换位；拖到抽屉上下边缘时列表自动滚动，末尾的站点一次可以拖到最前面；松手即落库（写回 `ConfigStore` 的 `sort`），下次打开抽屉、重启应用都保持这个顺序，与 Web 控制台写的是**同一份顺序**。抽屉只列启用中的站点，保存时把新顺序并回全量列表原来的格子，停用站点不会错位；搜索框有内容时禁用拖动（看到的是子集，拖它表达不了整体顺序）。设计文档 §5.1 / §5.3、[ui-implementation](docs/02-architecture/ui-implementation.md) §5（新增 `SitePickerSheet` 组件行）、功能登记表 F01 已同步。**"拿起"样式改过一版**：最初只给拖动中的卡片加半透明放大 + 阴影，结果卡片是透明底的，阴影层直接透成一块白板（放大 1.05 时白边还比卡片宽）、顶部拖拽时像贴了一张纸，实际效果很丑。现在抬起态先换成实心底色（`surfaceContainerHighest`）+ 主色描边，阴影与缩放合并到**同一个** `graphicsLayer`（拆两层时阴影按未缩放边界绘制，会在卡片边上留一条白边），放大收到 1.03、阴影 8dp；**拿起与换位都补了动画**——「拿起」是 0→1 的连续量（140ms）同时驱动底色/阴影/缩放，换位用 `Modifier.animateItem`（160ms placement）让卡片滑到新格，不再瞬移（[dragstyle-05-lift](tmp/dragstyle-05-lift.png)、[anim-3](tmp/anim-3.png)）。**跟手改了两版才对**：第一版只让卡片在槽位间跳，看着"不跟手"；第二版用位移**累加**（手指增量 + 换位格子差 + 滚动量），结果每次换位都会重复补偿一次，拖两行卡片就漂到手指上方一格、还会被网格裁掉一块（现场：卡片浮在两行之间、下半截被邻格盖住）；顺带踩到另一个坑——`onGloballyPositioned` 当时放在 `graphicsLayer` 里面，上报坐标带上了本层位移，位移拿上一帧的自己修正自己，卡片直接飞出屏幕。现在改成**每帧从当前格子重算**：`translation = (手指 - 抓取点) - 卡片格子左上角`，`onGloballyPositioned` 移到最外层只做命中判断，公式自校正、不可能攒误差。验证（APK 0.1.24/25）：把倒数第六张「HWD」从第 5 行一路拖到第 1 行（4 行、约 800px、20s），每隔 5.6s 截图测卡片描边顶边——`1744 / 1514 / 1283`，与按手指插值算出的期望值 `1743 / 1506 / 1269` 逐帧吻合（差值就是截图本身的延迟），不再累计漂移（[follow5-2](tmp/follow5-2.png)）；短距离拖动同样贴手（[follow4-1](tmp/follow4-1.png)）。真机验证（BD 站点，APK 0.1.15/16）：把第一张「18C」长按拖到第 7 格「KC」处，松手后落到 KC 之后（[reorder-13-dropped](tmp/reorder-13-dropped.png)）；`GET /api/configs` 从「20 份全是 `sort: 0`」变为 `18comic=6`、其余 0–5 / 7–19 连续；`am force-stop` 后重启再开抽屉，顺序保持不变（[reorder-14-after-restart](tmp/reorder-14-after-restart.png)）；同一次点击仍能正常切站（点第一张「51」→ `/api/state` 的 `configKey` 变为 `51baoliao01`）。边缘自动滚动也单独验证过：把「18C」按到列表底边不动，抽屉里列表自己向上滚，卡片一路跟着走到第 19 位（[reorder-20-scroll2](tmp/reorder-20-scroll2.png)，此时顶部已滚到「51 / CG」，拿起来的卡片悬在下方），松手后 `GET /api/configs` 里 `18comic=18`，其余顺序连续。验证完用 `POST /api/configs/order` 把顺序恢复成测试前的字典序（`count: 20`），并把当前站点切回 BD，不留测试痕迹。

- **播完自动重播（F06）**：以前一次播放到底就停在最后一帧，短片段要手动点底栏的「重播」。现在 `STATE_ENDED` 一到就自动从头再播，并在屏幕上闪一句「自动重播」约 2 秒；时长未知（直播 / 长度为 0）的流不重播，避免原地空转。重播时把上一轮的「已看完」标记清掉，后续轮次照常回写进度、也照常触发下一轮。验证（BD 站首条，19 秒 HLS，APK 0.1.13/14）：日志两次 `video ended → 自动重播 …/ZBxbCUPqy3BsITdl.m3u8`（`11:32:04.401`、`11:32:46.481`，0.1.13 复测 `11:36:12.613`），截图里播完后进度条回到 ~12% 又继续前进（[replay-03-looping](tmp/replay-03-looping.png)、[replay-06-verify](tmp/replay-06-verify.png)）。

- **控制层隐藏时，屏幕最底部保留一条细进度条（F06）**：控制层 3.5 秒后自动隐藏，此前整屏只剩画面，看不出播到哪。现在隐藏态在**屏幕最底部画一条 3dp 的进度条**（已播部分紫色高亮，纯展示、不吃点击、不拦手势）。验证（同一段 BD 视频）：隐藏态截图底部左侧一条紫线约 45%，随播放增长（[replay-01-progressbar](tmp/replay-01-progressbar.png)）；单击唤出控制层后细条消失，换成完整进度条/时间/按钮。

- **播放中断自动重连（重拨，F06）**：连接/传输类中断（`ERROR_CODE_IO_*`、超时、HTTP 4xx/5xx、直播落后窗口、远端错误）不再直接停在错误页：按 **2s / 4s / 8s** 自动重拨三次，每次都从**中断位置**续播（`setMediaSource(source, startPositionMs)`）；倒计时期间叠层显示「播放中断 · 正在自动重连（第 N/3 次）」「X 秒后自动重拨」和「立即重连」，三次仍失败则显示「自动重连 3 次仍失败」并保留「重连 / 换线路 / 用外部播放器打开」。解析/解码/容器不支持这类错误不重拨（重连解决不了格式问题）。"是否真的恢复"按**位置前进 10 秒**判断，而不是 `playing` 变 true——断网时播放器会短暂报告 playing，按时间判断会把计数清零、变成无限重试（本轮实测踩到并修掉了）。验证（BD 首条，飞行模式下从缓存详情页重开）：`11:28:31.234 自动重连 1/3，2000ms 后从 0ms` → `11:28:33.257 redial 1/3` → `11:28:36.283 2/3，4000ms` → `11:28:40.308 redial 2/3` → `11:28:43.333 3/3，8000ms` → `11:28:45.295 redial 3/3`；Pornhub 片段上验证断点续播：`11:21:52` 在 `82645ms` 处失败，`11:21:54` / `11:22:12` 两次重拨都从 `82645ms` 起，恢复网络后自动接着播（无需任何操作）。倒计时叠层见 [bd-02-redial](tmp/bd-02-redial.png)。

- **备份与恢复：一个文件装全部配置与收藏（F20）**：换机时最不可重建的两样数据——站点配置与收藏——现在可以整包带走：`GET /api/backup/export` 输出单文件 JSON（`$schema: ghs-backup/1`，配置存源码 + 启用状态 + 顺序，收藏存 payload + **看过次数**），`POST /api/backup/restore` 按文件**全量替换**这两类数据并返回「新增 / 覆盖 / 删除 + 收藏写入」计数；端口、绑定、代理、Cookie、WebDAV 凭证一律不进文件。恢复是**先校验后落库**：整个文件解析通过才开始写，任何一条不合法都返回 `E-BAK-*` 且数据零变化；`configs` 为空数组会被当成误操作直接拒绝（`E-BAK-006`），避免一个空文件把站点全清掉。两个入口共用同一套实现：App 抽屉「备份与恢复」（系统文件选择器，不申请存储权限）与 Web 控制台顶栏「备份 / 恢复」（选文件后先弹确认框列出将替换的数量）。格式见 [local-store](docs/03-api/local-store.md) §5.1 / §6.4，接口见 [web-admin-api](docs/03-api/web-admin-api.md) §4.4，设计见 [design.md](docs/01-product/design.md) §5.14。验证：接口导出 19 份配置 / 2 条收藏（162,706 字节）；临时加 1 份配置与 1 条收藏后恢复，返回 `configs {added:0, updated:19, removed:1}`、`collects {imported:2, removed:3}`，复查 `zz-temp` 与测试收藏都已消失；App 侧导出到 Downloads 的文件同样是 162,706 字节 / 19 份 / 2 条，再用它恢复，界面显示「恢复完成 · 配置：新增 0 · 覆盖 19 · 删除 1；收藏：写入 2 条（原有 3 条已清空）」；Web 控制台点「备份」状态条显示「已导出备份：配置 19 份 · 收藏 2 条」并由 Chrome 下载成 `ghs-backup-20261027-1317.json`，点「恢复」选同一文件后确认框显示「配置 19 份 · 收藏 2 条 · 来自 0.1.5」，确认后状态条「已恢复：配置 +0 / 覆盖 19 / 删除 1 · 收藏 2 条」；三个错误样本（`E-BAK-001` / `E-BAK-006` / `E-BAK-003`）均返回 400，恢复前后配置数都是 19。

- **配置新增代理策略字段 `isProxy` / `forceProxy`（F28）**：来源是否走代理交给配置声明——`isProxy` 默认 `true`，**只有显式写 `false` 才直连**；`forceProxy` 是地址数组（`example.com` 同时覆盖子域、`host:port` 限定端口、`*` 表示全部），**命中即走代理，优先于 `isProxy`**，用来表达"站点整体直连、但图床/视频 CDN 必须过代理"这类拓扑。字段写在配置顶层，随配置导入生效；设备侧代理总开关仍是最终闸门（关掉时任何来源都直连）。字段与语义见 [config-spec](docs/03-api/config-spec.md) §3.1。

### Added

- **首页卡片长按放大预览（F02）**：长按首页卡片（双列/单列都生效）弹出放大预览——封面放大到 86% 屏宽且**不裁切**（Fit 完整显示整张图）+ 完整标题**不截断**，保留卡片本身的白底圆角阴影效果；长按带振动反馈，点卡片或点外面关闭、回到列表滚动位置不变。点击进详情不受影响；收藏/历史页长按无动作（预览只挂首页）。实现：`ItemCard` 加 `onLongPress`（点击与长按共用一个 `combinedClickable` 检测器，避免互吞事件），`ItemPreviewDialog` 复用 `Cover`；首页 `ListScreen` 接 `onPreview`。验证（51吃瓜真机）：长按首卡弹出预览（[sc-23](tmp/sc-23.png)），关闭后点同一卡进详情（[sc-24](tmp/sc-24.png)）。设计文档 §5.2（v6.38）、ui-implementation §6（v1.32）同步。

### Changed

- **底栏胶囊随列表滚动方向隐藏/展示（F01/F02）**：列表**向上滑动**（看更下面的条目）时胶囊菜单**隐藏**，动画**向下落**（向下平移 + 淡出，220ms）；**向下滑动**（内容回顶）时**展示**，动画与隐藏相反（从下方**向上浮** + 淡入）。只跟当前 tab 的主列表（首页/收藏/历史各自 gridState 的滚动位置，`snapshotFlow` 单调增量判方向）；详情页没有可观察的主列表滚动，胶囊常显；减少动效时直落。胶囊块用 `AnimatedVisibility` 包裹——隐藏后整块移出组合、不挡列表点击。design.md §5.2（v6.51）、功能登记表 F02（v0.46）、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.2（v1.50）同步。验证（真机 LENOVO TB320FC，release APK 0.1.118）：顶部胶囊可见（[s0](tmp/s0-pill.png)）→ 上滑后隐藏（[s1](tmp/s1-pill.png)）→ 下滑后重现（[s2](tmp/s2-pill.png)）；录屏逐帧测指示块位移：静止 y=2375-2504，上滑后逐帧下移 2394→2406→…（边下移边淡出）= 向下落（[s8](tmp/s8-fall3-montage.png)）。
- **底栏胶囊改白底 + 悬浮阴影（全局外观）**：胶囊底色不再固定深色半透明（和白色界面冲突），改**跟界面主题走**——浅色主题白底、深色主题深色 surface，加 8dp 悬浮阴影与页面分离；未选中图标/文字用 `onSurfaceVariant`、选中仍主色圆角块。放置修正：胶囊改放 Scaffold 悬浮槽（恒绘制——收藏/历史 tab 提前 return 也照画；之前误放进「解析详情」遮罩作用域里导致菜单消失）。验证（真机截图）：[pill-back2](tmp/pill-back2.png)。

- **顶栏紧凑化 + 底栏胶囊改悬浮叠加（全局外观）**：顶栏从 `TopAppBar` 的 64dp 居中排布改为**贴住状态栏下方的 48dp 紧凑行**，去掉状态栏与标题之间的空带（用户反馈"额头太宽"）；底栏胶囊**不再占 Scaffold 底栏槽**——占槽会在列表下方留一条容器底色空白带（用户截图里的"白色矩形"），改为叠在内容上悬浮、列表滚到底边，各列表底部预留胶囊高度内边距（76dp）保证最后一项不被压住。验证（真机 LENOVO TB320FC）：顶栏贴住状态栏、胶囊下无空白带（[overlay-fix2](tmp/overlay-fix2.png)）。ui-implementation §4.1 / §4.2（v1.43）同步。

- **底栏改悬浮胶囊菜单（全局外观）**：整宽 `NavigationBar` 换成**居中悬浮的半透明深色胶囊**——图标在上、文字在下的竖排小格，当前 Tab 用主色圆角块高亮、未选中浅灰；胶囊底色不随主题变。Tab 仍由配置推导（首页/收藏/历史），交互不变。实现：`DemoApp` 的 `bottomBar` 槽改自定义胶囊行。验证（真机 LENOVO TB320FC，debug APK）：首页底栏为居中悬浮的半透明深色胶囊，首页/收藏/历史三个「图标上、文字下」竖排小格，当前 Tab 主色圆角块高亮（[menu-pill-1](tmp/menu-pill-1.png) 底部裁剪 [menu-pill-crop](tmp/menu-pill-crop.png)）；ui-implementation §4.2（v1.40）同步。

- **系统状态栏不再隐藏、颜色跟界面主题走（全局外观）**：手机系统状态栏（应用头部上方那条）从默认深灰改为**常驻可见**，颜色与界面背景一致而不是固定纯白：新增 `app/src/main/res/values/themes.xml`（`GhsTheme` 初始白底 + 深色图标，三个 Activity 统一应用），`MainActivity` 按主题同步——纯跟应用主题色：浅色主题取浅色 `surface`（淡紫白、与顶栏/页面背景同色）、深色主题取深色 `surface`，不写死、播放器也不单独覆盖；图标深浅按背景明暗定（浅底深图标、深底浅图标），时间等状态栏文字始终有对比度。视频全屏（F06）为**沉浸式**：全屏时状态栏与导航栏一起隐藏、退出恢复可见（此前经历过「全屏也保留状态栏」一版，按反馈改回）。验证（真机横屏全屏，像素采样顶部行全黑、无状态栏底与时间图标，画面顶到边；顶部中央三 dot 为系统挖孔位置标记、与状态栏无关）：[hig-fullscreen2](tmp/hig-fullscreen2.png)。验证（真机 LENOVO TB320FC，debug APK，像素采样）：浅色主题（跟随系统、系统非夜间）状态栏取主题 surface 色 `#FEF7FF`(254,247,255)、与页面背景同色、不再是一条纯白带（[sb-light2](tmp/sb-light2.png)）；深色主题状态栏取深色 surface `#141218`(20,18,24)、浅色图标、时间正常展示（[sb-light-main](tmp/sb-light-main.png) 顶部裁剪 [sb-topcrop](tmp/sb-topcrop.png)）；切主题后进内容页状态栏同样同步、播放器不再单独覆盖（[sb-player-dark](tmp/sb-player-dark.png)）；全屏横屏只隐藏导航栏、状态栏保留。验证后设备主题恢复「跟随系统」（与改动前外观一致）。

- **产物交付约定补充：代码没改就不交付安装包（构建约定）**：修复若落在配置侧 / 文档侧、变更集里没有代码改动，就不打 release、不拷 Downloads、也不自增版本号——APK 代码与上次交付完全一致，再交付一份只是噪音；交付物就是变更本身（配置 / 文档）加验证结论。判定：相对上次交付的提交，`git diff <commit>..HEAD -- app core web/console` 为 0 行。build.md §2.3（v3.9）同步。回溯：0.1.71 相对 0.1.68 代码差异 0 行、仍走了 release 交付流程，按新约定不该交付（文件留在 Downloads，去留由用户定）。

- **APK 产物一律以 release 包交付（构建约定）**：以后交给用户的 APK 统一用 release 变体——`assembleRelease` → zipalign + apksigner 以工程现成的 debug 密钥签名（工程没有 release keystore，**每次交付披露「debug 密钥签名」**，真 release 签名需先建 keystore），拷到 `Downloads\reader-<version>-release.apk` 并校验 SHA256 与包内版本；debug 包只用于真机验证、不交付。新约定下首次交付即 [reader-0.1.68-release.apk](<C:\Users\18074\Downloads\reader-0.1.68-release.apk>)（含 F31 取消按钮与直连站点门禁；门禁与取消按钮在 debug 包 0.1.67 上真机取证过，release 包本身只核对 SHA256 与 aapt 版本、未重装真机）。build.md §2.3（v3.8）同步。

- **启动代理校验范围调整（F31）**：启动弹窗与校验门禁两处变化——① 弹窗去掉「跳过」按钮，改「**取消**」（点弹窗外 / 返回键同效关闭；关闭只是关掉弹窗，不携带「容忍坏代理继续用」的语义）；② 启动校验加**来源门禁**：当前来源是完全直连站点（配置 `isProxy: false` 且 `forceProxy` 为空）时**不校验、不弹窗**——这个站点的请求根本不经过设备代理，校验它没有意义；`forceProxy` 非空表示仍有地址强制走代理，照常校验。门禁只管启动校验，代理页手动切换不受影响。实现：`MainActivity` 的 `currentSourceProbe()` 与 `homeUrl` 一起读配置的 `isProxy` / `forceProxy`（选站规则与主界面一致），校验条件加 `probe.usesProxy`；`ProxyUnavailableDialog` 的关闭按钮由「跳过」改「取消」。设计文档 §5.25（v6.44）、功能登记表 F31（v0.42）、[ui-implementation](docs/02-architecture/ui-implementation.md) §5 / §6（v1.36）同步。验证（真机 LENOVO TB320FC，APK 0.1.67）：死代理 `http://192.168.31.245:1` 生效、当前来源 JComic（走代理）→ 弹窗出现，dump 里有「取消」无「跳过」（[f31a-cancel](tmp/f31a-cancel.png)），返回键关闭弹窗；把当前来源切到完全直连的 MYCOMIC（`isProxy: false`、无 `forceProxy`）重启 → **日志无 proxy check 行、无弹窗**（[f31b-direct](tmp/f31b-direct.png)；该页取页失败发生在直连链路上——日志 `proxy mycomic.com:443 -> 直连` 后 `connection closed`，与代理校验无关，该站点本就声明直连）。验证后设备清理回单条可用代理、当前来源 JComic、输入法恢复原状。

- **单列封面不裁切（F02）**：单列卡片封面改 `ContentScale.Fit` 整张图完整显示（比例不合留白边），不再裁切铺满；双列维持裁切。design.md §5.2（v6.41）同步。

- **单列改为同卡片等比放大（F02）**：单列不再换"左图右文"横向卡片——单列/双列共用同一封面卡片样式，单列一行一个、卡片等比放大（更宽、封面更大）；删掉 `ListCard` 横向形态，`ItemCard` 不再收列数参数（列数只影响网格列数）。design.md §5.2（v6.40）、build.md 列表形态行同步。

- **标签入口移到悬浮刷新按钮上方（F10）**：首页顶栏不再放标签图标；「选择标签」入口改为右下角**悬浮标签按钮**，与刷新悬浮按钮同列右对齐、悬浮在它上方（[sc-26](tmp/sc-26.png) 入口位置、[sc-27](tmp/sc-27.png) 点开抽屉）。无标签不渲染入口的语义不变；配置语义不变（`getTags`）。design.md §5.8/结构树（v6.39）、feature-registry F10（v0.38）、config-spec §3.4（v1.19）、ui-implementation §4/§5/§6（v1.33）同步。

- **首页刷新提速 + 封面批次进度条（F02）**：首页刷新慢由两件事叠加——① `ReaderHost.fetchBytesBatch` 把宿主的 8 并发池绕成了逐张串行 `fetchBytes`（30 张封面串行约 4 秒）：现改为 demo/真实网络分流后整批交回宿主并发池；② 配置的 `getItems` 在脚本里**同步**整批取封面字节并 AES 还原（加密图床类站点），列表必须等全部封面就绪才能渲染。修复后 51爆料首页刷新实测（19:10 真机日志）：取页 212ms、30 张封面 8 并发 0.3 秒取完（`31.906→32.214`），整次刷新 9.6s→5.5s；余下约 4.6s 是沙箱 JS 的 AES/base64 还原，未动，记为后续优化项。刷新遮罩补**确定性进度**：批量取字节期间显示线性进度条 + 「正在加载封面 已取/总数」（引擎 `HttpScriptHost.fetchBytesBatch` 逐张回报，回调跳回主线程改状态），其余阶段仍转圈（[sc-21](tmp/sc-21.png)）。设计文档 §5.2（v6.37）、ui-implementation §6（v1.31）同步。

- **规则补充：站点逻辑归配置（AGENTS.md §7）**：代码里不得出现站点特定逻辑——具体域名 / 站点名、路径前缀或节点号（如 `/dmNNN/`）、站点专属请求头或 Cookie 名、为某一个站点的页面结构写的兜底分支。这类差异一律由配置承担（`getItems` / `getDetailInfo` / `getUrlReplace` 等），代码只提供通用能力。写了配置能解决的东西却去改代码，按违规处理：回滚代码、把逻辑落到配置、记 `CHANGELOG.md`。设计文档 §5.23 同步新增「站点差异只在配置里」一条。

- **规则补充：反爬不硬闯（AGENTS.md §8）**：站点风控（Cloudflare 托管挑战 / Turnstile / 指纹识别）**同一个问题换过两轮身份**（UA、代理、窗口、请求头）仍不通时，停止盲试——把已排除的假设、卡在哪一步、还剩哪些路写进文档，结论交给用户定；不得用"再改一版试试"代替结论，也不得让未验证的改动留在工作区。规则落在 `AGENTS.md` §8 表格新增一行「反爬不硬闯」，与已有的「交互受阻先问」配套。

- **规则补充：交互受阻先停下来问用户（AGENTS.md §8）**：有些步骤只有人能过——人机校验、系统弹窗、外部登录、页面上的按钮 / 拖动 / 输入。代理反复试仍推不动时，不再硬撑或盲试，而是**停下来说明卡在哪一步、需要用户做什么、有哪些可选做法**，等用户决定后继续；同时明确"没验证成功"不得写成"已修复"。规则落在 `AGENTS.md` §8 表格新增一行「交互受阻先问」。

- **隐藏态细进度条删掉，改成右上角「当前时间 / 总时长」（F06）**：控制层自动隐藏后，屏幕最底部那条 3dp 细进度条贴在系统手势条那一带，既挡画面边缘、又容易被系统栏裁成一条粗线（上一轮才为它定过高度）。现在整条删掉，改成**右上角常驻一行时间**——`00:44 / 2:41:40`，半透明圆角底、不吃点击（点它仍然是"唤出控制层"）、用 `statusBarsPadding` 让开状态栏；总时长未知（直播 / 长度为 0）时显示 `--:--`；控制层唤出后这行消失（底栏本来就有时间，不重复）。设计文档 §5.6、[ui-implementation](docs/02-architecture/ui-implementation.md) §6、功能登记表 F06 已同步。验证（avjoy 配置首条，APK 0.1.34，真机 emulator-5554）：控制层隐藏时截图右上角「00:16 / 2:41:40」（[c3-hidden](tmp/c3-hidden.png)）、7 秒后同一位置变成「00:44 / 2:41:40」（[c4-hidden2](tmp/c4-hidden2.png)），对两张图做品牌紫色像素扫描（`#7C4DFF` ±40）**0 行命中**——底部那条紫线确实没了；单击唤出控制层后右上角时间消失、底栏显示「00:46 / 2:41:40」（[c5-controls](tmp/c5-controls.png)）。**未验证**：横屏 / 全屏下的位置（模拟器没跟随 `user_rotation` 与全屏请求旋转，仍停在 1080×2400 竖屏）；布局按 `TopEnd` 锚定，横屏应在右上角，但没有截图证据。

- **漫画切话不再"像卡住"：整屏 loading 遮罩（F05）**：从目录或底部「下一话」切话是一次网络请求（取新一话的图片列表），此前请求期间屏幕还停在上一话、什么提示都没有，点完像没反应。现在请求期间盖一层遮罩 + 转圈，写明「正在打开第 N 话…」和目标话标题，遮罩吃掉所有触摸（连点不会叠出第二个请求）；失败（取不到图片 / 请求异常）时收起遮罩、弹一句「第 N 话没取到图片，稍后再试」并留在原话；成功才换页并回到该话第 1 页；等待期间用户退出阅读器，结果回来也不再把人拽回阅读器。设计文档 §5.5、[ui-implementation](docs/02-architecture/ui-implementation.md) §6、功能登记表 F05 已同步。验证（rman8《姨见钟情》，APK 0.1.32/33）：点目录「第6話」后 0.7s 截到遮罩「正在打开第 6 话…／第6話-被「磋磨」掉的理性」（[b35-overlay6](tmp/b35-overlay6.png)），日志 `chapter switch start #6` `10:42:17.610` → `chapter switch done #6: 157 pages` `10:42:19.783`（2.17s），随后落到「第6話 · 1/157」（[b36-after6](tmp/b36-after6.png)）；另一次从目录切第 3 话同样截到遮罩（[b14-switch2](tmp/b14-switch2.png)，`start #3` `10:30:42.736` → `done #3: 151 pages` `10:30:45.005`）。

- **收藏 / 历史页顶栏不再重复写一遍 tab 名（F07/F08）**：以前切到收藏，顶栏是「站点名 + 收藏」，切到历史变成「站点名 + 历史」——底栏已经把当前 tab 高亮了，这一位纯属重复，还把来源名挤窄（站点名本身就有省略号）。现在收藏与历史页顶栏只显示**站点图标 + 站点名**，标签名只在首页处在标签态时出现（那是本页的筛选条件，不看就不知道列表是什么）。设计文档 §5.7、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.1、功能登记表 F07/F08 已同步。真机验证（APK 0.1.14/15）：收藏页顶栏只有「BD」（[fav-02-favorites](tmp/fav-02-favorites.png)）、历史页同样只有「BD」（[fav-03-history](tmp/fav-03-history.png)）；首页选中标签「长视频」时顶栏仍是「BD 长视频」（[fav-17-tag-list](tmp/fav-17-tag-list.png)），此时切到收藏，顶栏回到只显示「BD」（[fav-18-tag-then-fav](tmp/fav-18-tag-then-fav.png)）。

- **播放器：长按右半屏快进、左半屏快退，倍速可设（F06）**：以前长按只有「2x 倍速」一种，且不分左右。现在**按住右半屏 = 快进、按住左半屏 = 快退**（350ms 触发，松手还原），屏幕顶部显示「快进 3.0x / 快退 3.0x」。快进用播放速率实现；播放器没有负速率，快退是**先暂停、再按倍率往回 seek**（每 100ms 退 `rate×100ms`），松手恢复到原来的播放/暂停状态。两个倍速在顶栏新增的齿轮里设置（1.5x / 2.0x / 3.0x / 4.0x，默认 3.0x），写进设备设置、重启后保持。验证（APK 0.1.29/30，avjoy 配置）：长按右半屏截到「快进 4.0x」并可见画面加速（[new-15-ff4](tmp/new-15-ff4.png)）；长按左半屏截到「快退 3.0x」、进度由 `01:36` 退到 `01:30`（按住约 2.5s ≈ 3×2.5s，[new-17-rewind](tmp/new-17-rewind.png)）；设置改成 4.0x 后 force-stop 重启，齿轮里仍是 4.0x（[dbg-04](tmp/dbg-04.png)）。

- **播放器：进度条去掉圆点，隐藏态细条不再变粗（F06）**：底栏进度条自绘的圆点（12dp 白点）与轨道不在同一基线上、看着永远偏上，干脆删掉，只留 3dp 轨道 + 已播高亮（[new-04-bottom](tmp/new-04-bottom.png)）。控制层隐藏时那条 3dp 细进度条改成 `Canvas` 按固定高度绘制、并用 `navigationBarsPadding()` 让开系统手势条——之前是嵌套 Box，播到结尾时会被撑成一条粗紫条（用户截图 1080×2344 上实测 56px 高，正好是系统手势条那一带）。验证：结束前后连拍 6 帧量紫色行高度，稳定 8px（=3dp @2.625），不再变粗（[end-5](tmp/end-5.png)）。

- **搜索改成「顶栏放大镜 + 居中搜索弹窗」，搜索期间弹 loading 弹窗（F09）**：以前点放大镜是在列表顶上摊开一条输入框，边看列表边打字，提交入口只是一个 64dp 宽的 `TextButton`，还和列表抢垂直空间。现在点放大镜打开一个**屏幕居中的「搜索」弹窗**（不是底部抽屉——居中后键盘弹出时上下都还有余量，输入框不会被顶到屏幕边缘；整块内容再按 IME insets 上移）：输入框**打开即聚焦**（键盘直接弹出，带一键清空），**右下角「搜索」按钮提交**（空词置灰，键盘搜索键同效，「取消」在左侧）。提交后弹窗收起、屏幕中央弹 **loading 弹窗**（`Dialog` 模态：点外部与返回键都不关，文案「正在搜索「关键词」…」，期间不接受第二次提交），把「在搜」和「没反应」分开。失败时搜索弹窗**不关**：错误以红字留在输入框下方，改词即可再提交；已在结果页时再点放大镜会带着上次关键词打开。设计文档 §5.8、[ui-implementation](docs/02-architecture/ui-implementation.md) §5/§6、[config-spec](docs/03-api/config-spec.md) §3.2（`inputWidth` 不再影响布局）、功能登记表 F09 与 [build](docs/04-engineering/build.md) 演示清单已同步。真机验证（Pornhub 配置，APK 0.1.9/10）：放大镜 → 弹窗在屏幕中部打开、输入框获得焦点、空词时「搜索」置灰；输入 `asian` 后按钮可点，提交瞬间截到居中 loading 弹窗「正在搜索「asian」…」（叠在变暗的搜索弹窗之上），约 8 秒后进结果页「「asian」的结果 · 32 项」，顶部筛选/标签/页码/双列/放大镜齐全。失败路径（同版本 0.1.8/9 的同一套状态机）：开飞行模式搜未缓存的关键词 `stockings`，loading 弹窗一直挂到站点验证窗（应用既有的人机校验兜底）被取消，随后弹窗消失、搜索弹窗保持打开并显示红字 `Failed to connect to /192.168.31.245:10808`，「搜索」按钮恢复可点；恢复网络后同一关键词搜出 32 项。

- **F20 从 v1.1 提前到 v1，范围收窄为「配置 + 收藏」（F20）**：原计划导出整个本地仓库（偏好、进度、收藏、历史、设备设置）并支持 `dry-run` / `merge` / `replace` 三种导入模式；现在 v1 只做**全部配置 + 全部收藏**的整包备份与**全量替换**恢复，进度、历史与合并/预演模式留到 v1.1。归属规则同步调整：备份与恢复不再"仅 Web"，改为 **App + Web 双入口**（换机现场往往没有电脑，手机端必须能就地导出）。设计文档 §2.6 / §5.10 / §5.14 / §11-Q2、功能登记表与 [ui-implementation](docs/02-architecture/ui-implementation.md) 抽屉入口、[web-console](docs/02-architecture/web-console.md) §6.2.1 已同步。

- **应用显示名改为 `Reader`，版本号每次打包自增（工程配置）**：桌面图标 / 任务切换 / 应用信息里看到的名字改成 **Reader**（`app/src/main/res/values/strings.xml` 的 `app_name`，manifest 两处 `android:label` 引用它；Web 管理界面标题同步改为「Reader · 配置管理」）。**包名 `com.ghs.mobile` 与工程代号 GHS Mobile 不变**，覆盖安装仍是同一个应用，不会变成另一个包。版本号从手写常量改为工程根目录的 `version.properties`（唯一来源）：只要构建请求了打包任务（`assemble*` / `bundle*` / `package*`），配置阶段先把 `versionCode` +1、`versionName` 末段 +1 写回文件，再写进 APK——同一个 commit 连打两次包就是两个版本号；单测 / lint / IDE 同步不动它。`/api/meta` 的 `appVersion` 与关于信息改取 `BuildConfig.VERSION_NAME`，不再手写 `0.1.0`。

- **网络代理收敛成「开关 + 列表」两件事（F28）**：设备侧不再维护白名单与强制名单，代理设置页只剩**总开关**与**代理列表**两张卡（拨开关、点圆点切换、增删代理都即时生效，页面没有「应用」按钮了）。判定顺序改为：总开关关 / 端点不完整 → 直连；目标是代理自己 → 直连；命中来源的 `forceProxy` → 走代理；其余按来源 `isProxy`。判定仍是一处（`ProxyRules.shouldProxy`），OkHttp 逐请求调用，WebView 每次导航前按目标地址算一次，图片兜底也按该图地址重算。切来源即换策略（进程级 `SiteProxyPolicy`），不需要重建会话。取页前会打一行判定日志（`proxy jcomic.net:443 -> 经 192.168.31.245:10808` / `-> 直连`），排障时能直接分清"代理没生效"与"代理本身不通"。决策与新模型见 [design.md](docs/01-product/design.md) §5.22、§8.13 与 [ADR-0018](docs/02-architecture/adr/ADR-0018-proxy-per-config-policy.md)（取代 ADR-0009）。

- **标签入口从底栏 Tab 收进首页顶栏（F10）**：标签本质是"换一批内容"，和分页、筛选同类，单独占一个底栏 Tab 既多余又暗示它是并列的导航目标。现在首页顶栏有一个标签图标（配置 `getTags` 返回标签时才渲染，没有就不显示），点开是「选择标签」底部抽屉：三列网格、当前标签高亮、处在该标签列表时首项为「全部」，空 `url` 的占位项照旧渲染但不可点。选中后按该标签地址重载列表、回到顶部，并在顶栏来源名后面显示标签名。底栏恢复为首页 / 收藏 / 历史三项。标签数据顺手缓存在界面层：某次点进标签后的列表页没有再返回标签时，入口不会凭空消失。设计文档 §5.8、§6 与 [feature-registry](docs/01-product/feature-registry.md) F10 已同步。

### Removed

- **回滚 0.1.43 的 F29 取页改动（含站点特定逻辑）**：那轮为"校验过一次以后不再被挡"改了四处——① 把校验过的站点记入**进程级**集合并让后续取页保持设备 UA；② 校验窗复用取页窗口时若还是桌面 UA 先切设备 UA 重载；③ 校验后读正文前先等窗口落到目标页；④ 比较窗口地址时把 `/dmNNN/` 这类**节点号前缀**归一化。前三处是通用机制、可以再做，但第 ④ 处把**某个具体站点的地址形态**写进了代码（节点号是该站点自己的路由写法，换一个站点就完全不成立），整轮改动因此一并回滚（`HttpScriptHost.kt`、`ChallengeActivity.kt` 回到提交前状态，`design.md` 里对应的 v6.35 描述同步撤掉）。**今后站点特定的地址形态、跳转与请求头一律由配置承担**（`getItems` / `getDetailInfo` / `getUrlReplace`），代码只保留通用能力——规则落在 `AGENTS.md` §7，设计文档 §5.23 新增「站点差异只在配置里」。回滚后行为回到 ADR-0019 原样：挑战阶段切设备 UA、通过后原地读页、会话内记住该站点。

- **删除设置里的白名单 / 强制代理名单（F28）**：两栏自由文本、对应的 `proxy_whitelist` / `proxy_force` 存储键与「应用」按钮一并移除。旧版本写入的这两个键仍留在 `device` 作用域里，但新模型不再读取，不会出现"半生效"；想直连的来源改为在配置里写 `isProxy: false`，想强制代理的地址写 `forceProxy`。

### Fixed

- **Web 接口恢复备份后，应用内收藏 / 历史停在旧数据（F20）**：两层问题。① `POST /api/backup/restore` 是全量替换，落库后只发配置重载通知，而通知采集处（`DemoScreens` 的 `reloadSignal`）原来只重载列表页，收藏 / 历史 / 收藏集不重读：走 Web 接口恢复后界面上还是恢复前的库（本次实测：设备原本收藏 0 条，恢复 222 条后收藏页仍显示「还没有收藏」，重启才出来；应用内恢复靠返回主屏重进组合会自然重读，Web 路径没这个救济）。② 给通知采集处补 `refreshLibrary()` 后界面变成**空**而不是新数据：`LaunchedEffect(Unit)` 的采集器拿的是首次组合的闭包，里面的 `val siteKey` 停在启动早期 `configKey` 还是 null 时的 `demo` 兜底值——日志 `library refreshed site=demo collects=0`，读的是 demo 名下的空库；切 tab 触发的刷新来自最新组合的闭包所以是对的。现在 `refreshLibrary` 改为**调用时**读 `configKey`，不再捕获组合期站点。验证（真机 LENOVO TB320FC，debug APK，全程停在收藏页不重启）：Web 恢复一份**收藏裁到 5 条**的同款备份（`collects imported 5 / removed 222`，HTTP 200）→ 收藏页立刻只剩 5 张卡（[restore-live-5](tmp/restore-live-5.png)），日志 `library refreshed site=hentaiWord collects=5 favorites=5`；再 Web 恢复整份备份（`imported 222 / removed 0`）→ 立刻回到 66 条 hentaiWord 收藏的满屏网格（[restore-live-66](tmp/restore-live-66.png)），日志 `site=hentaiWord collects=66 favorites=66`；库内终态与备份逐键一致（配置 22 / 收藏 222 / 进度 539）。**内容级核对**（`tmp/check-favorites.py`，比对 UI 层级卡片标题与备份 payload 里的标题、只比当前站点）：缩减恢复后收藏页可见标题与备份 5 条**逐条相等、无多无缺**（EXACT MATCH，[acc5](tmp/acc5.png)）；整份恢复后懒加载可见的 6 张卡标题全部落在备份 hentaiWord 的 61 个去重标题内（SUBSET OK，[acc66](tmp/acc66.png)）。文档：[build](docs/04-engineering/build.md) §7.4（v3.10）。

- **悬浮胶囊菜单贴悬浮槽顶部、悬在半空还左偏（F01）**：Scaffold 把悬浮槽按**整块**放置——块高取槽内内容的最大高度、块底固定在布局底上方 16dp（Scaffold 固定间距）。槽内容是全宽 Box，胶囊原先默认顶部对齐：同槽的刷新/标签 FAB 列（含 76dp 底部留白，整块约 500px 高）把块撑高，胶囊贴在块顶、离内容底边约 152dp；且 `FabPosition.End` 的放置公式（`placement.left = 布局宽 - 16dp - 块宽`）在块为全宽时把整块左移 16dp，胶囊跟着偏。现在改 `FabPosition.Center`（块宽=全宽时 `placement.left` 恰为 0，水平真居中），胶囊在块内显式**底部居中对齐**（`align(BottomCenter)` + 8dp 底距）；刷新/标签 FAB 列仍靠右、抬在胶囊上方。列表底部预留内边距 76dp → **96dp**（胶囊顶边在内容底边上方 88dp，给最后一项留 8dp 余量），收藏/历史网格同改。文档：[ui-implementation](docs/02-architecture/ui-implementation.md) §4.2（v1.45）补槽内定位约定。验证（真机 LENOVO TB320FC，debug APK）：修前胶囊标签底边 y=2120、胶囊中心 x=760（屏幕中心 800）；修后标签底边 y=2440、中心 x=800 正居中（[pillfix](tmp/pillfix.png)）；切收藏 tab 位置一致、提前 return 的分支照画（[pillfix2](tmp/pillfix2.png)）；刷新/标签 FAB 回到距右缘 16dp 的标准位置。

- **P3D 分页停在第一页、触底自动加载下一页失效（F03）**：P3D 来源的 `getPagination` 读配置内部 `currentPage` 字段判当前页，而该字段只在 `adapterLoadUrl` 里同步；应用的翻页链路（页码抽屉跳转、触底自动加载、搜索结果翻页）按 `getPagination` 给的地址**直接取页**、不过 `adapterLoadUrl`——于是翻页后配置的页码停在 1：顶栏页码与页码抽屉高亮停在第一页，触底又反复重取当前页、条目被去重全吃掉，表现为「自动加载下一页失效」。修复落在配置侧（应用代码的翻页契约本就直接取分页）：`getPagination` 改从 `this.currentUrl` 的 `p` 参数派生当前页码（解析前引擎把当前列表地址写进 `config.currentUrl`）；`adapterLoadUrl` 改为只接排序/筛选切换——页码复位回第 1 页并去掉页参数（同时满足「换筛选回第 1 页」）。**翻页为什么不过 `adapterLoadUrl`**：设备上 25 份配置逐个核对过，多份（18mh / avjoy / pornhub / ppp / spankbang）把 `adapterLoadUrl` 写成「按排序返回固定地址」，翻页过它会被拉回第 1 页——这个契约先在代码里试过并真机实测（18mh 翻页掉回第 1 页）后回滚，契约改为：翻页直接取分页、`adapterLoadUrl` 只接排序切换。文档：[config-spec](docs/03-api/config-spec.md) §4.1 / §4.1.1 第 7 条（v1.20）、设计文档 §5.3（v6.45）、功能登记表 F03（v0.43）。验证（真机 LENOVO TB320FC，debug 0.1.70 + 新配置）：修前选第二页——列表内容已是第二页但顶栏页码仍 `1`（[p3d-repro-4](tmp/p3d-repro-4.png)，页码抽屉当前页 1 见 [p3d-repro-3](tmp/p3d-repro-3.png)），触底日志 `fetchHtml cache hit https://porcore.com/?ajax&p=2`（重取当前页被去重）；修后选第二页——顶栏页码跟随 `2`（[p3d-fix2-2](tmp/p3d-fix2-2.png)），触底按序取 `https://porcore.com/?ajax&p=3` → `?ajax&p=4` 不再重复当前页；切排序回第 1 页（顶栏 `1`、请求地址 `?ajax=&sort=newest`、页参数已去掉）。回归：18mh（`adapterLoadUrl` 忽略 url）翻页仍直接取 `https://18mh.net/comic/all/page/2`（[p3d-fix2-3](tmp/p3d-fix2-3.png)）——它顶栏恒显示 1 是因为配置返回分页从不标 `isCurrent`，既有怪癖、与本轮无关，未动。**顺带披露既有怪癖**：P3D 的 `adapterLoadUrl` 取 `urlAppend[0]`（恒为 newest），点其它排序项不改排序——配置原有行为，本轮未动。

- **人机校验过一次只对当前页生效：下一条又是 403、校验窗空白（F29）**：校验换来的 `cf_clearance` 绑定 UA / IP / 指纹，而取页任务每次开始都会把窗口重置回桌面 UA——人工在校验窗里过掉之后，下一条详情立刻又换回桌面身份，凭证作废，于是「首页能开、点收藏还是打不开」，且校验窗复用了一张桌面 UA 下加载到一半的空白页、点「我已完成」也读不回正文。现在：① 校验成功后把该站点记入**进程级** `DEVICE_UA_HOSTS`，后续取页保持设备 UA（同一窗口、同一凭证）；② 校验窗复用取页窗口时若窗口仍是桌面 UA，**先切设备 UA 重载**再展示（已经是设备 UA 的挑战中途不重载，避免清掉跑了一半的校验）。设计文档 §5.22 / §5.23 / §8.14 已同步（v6.35）。验证（真机 emulator-5554，APK 0.1.42，MissAV 经代理）：首页 `13:18:33 fetchHtml 403 → webview fallback` → `13:18:34.937 webview DOM ready`（页面 329,538 字符）→ `13:18:35.167 fetchHtml done 1716ms` → `page items=55`，不再需要手动过一次校验；收藏 `fns-281` 仍先 403（OkHttp 无凭证），校验窗日志 `13:20:14 校验窗复用了桌面 UA 的窗口，切设备 UA 重载`，重载后该页最终加载成功（`13:21:38 challenge page finished`，整次 `fetchHtml done 151312ms`）。**未验证**：详情是否稳定解析出 m3u8 并起播（151 秒那次之后界面回到列表，`detail result` 日志已被冲掉；紧接着的 `snos-529` 又弹空白校验窗，CF 挑战页在模拟器 WebView 里加载极慢/白屏，无法确认是解析问题还是挑战未过）；移动版详情页的 `eval-packer` 是否存在、需不需要补移动版解析。**未覆盖**：换代理节点/出口 IP 后的表现。**已回滚（2026-12-04）**：这轮改动里的 `/dmNNN` 路径归一化是具体站点的路由写法，属于"站点特定逻辑进代码"，整轮撤回（见 `### Removed` 第一条），行为回到 ADR-0019 原样。

- **人机校验：校验窗口与「显示 webview」不是同一个 WebView，校验过了页面照样打不开（F29）**：Cloudflare 一类站点的挑战页会比对 UA 与 JS 侧指纹（`navigator.userAgentData` / Client Hints），原先的校验窗口是**另开**的 WebView（设备 UA），通过后再用 OkHttp（桌面 UA）重放原请求——凭证 `cf_clearance` 绑定 IP / UA / 浏览器指纹，换实例换通道等于没校验，现场就是「校验明明过了，主页刷新还是打不开」；右上角「显示 webview」显示的又是第三个页面，用户看不到自己刚校验的那一页。现在**校验就在取页窗口里做**：取页被挡 → 同一个窗口切设备 UA 重载 → 托管挑战通常 0.8~2 秒自动通过 → 校验后**原地读 DOM**，不再重放请求；只有需要人点时才把**同一个窗口**挂到 `ChallengeActivity` 上（「显示 webview」看到的就是校验页）。每个取页任务开始重置回桌面 UA，避免上一个站点的身份串味；同时修掉一个复用时序坑——窗口里还留着上一个站点的大页面时，DOM 就绪判定会在导航提交前把旧文档当成就绪，于是「取 shasha 却解析出 bad.news 的 HTML、列表 0 条」，现在就绪判定会核对 `location.href`。另：Cloudflare 保护来源在设备 UA 下只会返回**移动版**，桌面选择器一条都命中不了，所以把 `bedNews` 配置的 `getItems` 补了一段移动版选择器（`div.twi.hasMedia.link` + `video.my-videos[data-source]`，第一个标签取 `data-type` 以便 `getDetailInfo` 直接走播放）。决策与取证见 [ADR-0019](docs/02-architecture/adr/ADR-0019-challenge-in-fetch-window.md)，设计文档 §5.22 / §5.23 / §8.14、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.1 / §4.1.1、功能登记表 F29 已同步。验证（真机 emulator-5554，APK 0.1.35~0.1.39，`bad.news` 经代理）：修复前 `13:14:56 fetchHtml 403` → 校验窗口（设备 UA）11 秒自动通过 → `13:15:08 人机校验后仍被挡（挑战页）`，界面「没有更多了」；改成桌面 UA 的校验窗口则点「验证」后 `13:18:45 / 13:19:46` 连续两次 403 放弃。修复后 `13:35:27 验证页已通过（830ms, title=成人短视频精选…, body=4121）` → `设备 UA 挑战结果 len=273094` → `page items=25`，列表 25 张卡片带封面与标题（[g4-list](tmp/g4-list.png)），点开首条直接起播 `00:10 / 1:11:07`（[g6-player](tmp/g6-player.png)）；回归 `shasha` 48 条、`18comic` 80 条。**未验证**：需要人手点「验证」再点「我已完成」的那条分支（本轮挑战都在 1 秒内自动通过，没能造出手动样本）；`ChallengeGate` 单飞合并与后台通知的验收仍未做。站点适配技能补一条坑（[pitfalls](.dsh/skills/ghs-site-to-config/references/pitfalls.md) 第 30 条）：Cloudflare 保护的来源只能拿到移动版，getItems 要同时写移动版选择器，且移动版列表块的第一个 tag 必须是播放类型。
- **配置重载 / 切站时会话被换掉，进行中的详情解析会一直等（F04）**：网页端保存配置、恢复备份都会通知 App 重载，重载要先关掉旧 `ReaderSession` 再建新的；如果这时正点着条目解析详情，旧会话已经没了、解析协程还在等一个永远不会回来的取页结果——界面停在「正在解析详情… 已用 55s」，只能点取消（本轮实测遇到一次，日志停在 `detail start` 之后没有任何 `fetchHtml start`）。现在重载/切站时先取消这次解析、收起浮层，重建完会话再让用户重新点。0.1.33 上重复同一操作未再卡住，条目照常打开（`chapter switch` 与 `comic pages=` 日志齐全）。

- **详情地址带中文时，视频一进播放器就失败（F06）**：媒体请求的 Referer 取的是详情页地址，而 OkHttp 的 `Headers.checkValue` 只接受可见 ASCII——`https://avjoy.me/video/103701/國產av-…` 这样的中文地址会让 `Request.Builder.header("Referer", …)` 直接抛 `IllegalArgumentException: Unexpected char 0x570b at 30 in Referer value`，请求根本没发出去，表现成「播放器打开就报错、自动重拨三次全失败」（而站点本身正常：同一 URL 用 curl 带 Referer 是 200，不带则是 302 跳到 `/403.mp4`）。现在 Referer 统一先做百分号编码（`URI.toASCIIString()`，失败时按 UTF-8 逐字节编码）再挂到请求头，`playbackReferer` 与播放器的 `setDefaultRequestProperties` 两处都过一遍；顺手在播放器加一行 `video source referer=…` 日志，下次遇到媒体 403 能直接看出 Referer 是什么。设计文档 §5.6 已补这条约束。验证（APK 0.1.26/27，avjoy 配置）：修复前日志是上面那条 `Unexpected char`；修复后同一条目 `video source referer=https://avjoy.me/video/103701/%E5%9C%8B%E7%94%A2av-…` → 播放器正常出画面、`00:22 / 33:57` 并继续推进（[avjoy-05-play2](tmp/avjoy-05-play2.png)），全程无 `video error` / 无重拨。

- **WebView 网络错误页被当成正文：站点打不开却显示「没有更多了」（F29）**：上一轮把"短页"归成了取页失败，但 Android WebView 打不开页面时渲染的**本地错误页有两千多字节**（标题 `Webpage not available`，正文带 `net::ERR_PROXY_CONNECTION_FAILED` 之类的错误码和样例链接），既不是挑战页、又不算短，于是被当正常页面交给解析层：列表 0 条、界面显示「没有更多了」，用户只会以为站点没内容了。现在 `PageClassifier` 单独认错误页（标题 `Webpage not available` / `This site can't be reached`，或正文含 `net::ERR_*`、`chrome-error://`）：命中就按**取页失败**处理——不缓存、不弹校验窗、不进等待，失败文案写成「取页失败：WebView 打不开页面（<页面标题>）」，让人一眼看出是网络/代理问题。顺带给失败页的文字加了左右边距并居中换行（原来长文案会顶到屏幕两侧）。设计文档 §8.14 新增「错误页」一行、功能登记表 F29 已同步。验证（本机 emulator-5554，APK 0.1.16/17）：开飞行模式后点「重试」，日志 `webview html len=2266 title=Webpage not available` → `webview 取回错误页（Webpage not available），不作为正文` → `webview 取回非正文页（WebView 打不开页面（Webpage not available）），按取页失败处理`，`fetchHtml done 355ms`（不再空转、不弹窗），界面显示「解析失败 · 取页失败：WebView 打不开页面（Webpage not available） https://bad.news/tag/porn」（[errclass-04-fixed](tmp/errclass-04-fixed.png)）；关掉飞行模式后同一站点恢复 25 条，Pornhub 配置加载 61 条 / 42 个标签，正常页未被误判。单测 `PageClassifierTest` 由 8 条扩到 **11 条**（新增：够长的 WebView 错误页仍判错误页、`chrome-error://` 命中、正常长页不误判），`core:script:testDebugUnitTest` 11/11 通过。
- **网络失败被误判成人机校验：白等两分钟，再弹一个空白校验窗（F29）**：取页的挑战判定里有一条「`html.length < 512` 就算挑战页」的长度启发式。WebView 兜底在离线 / 代理不通时拿回的正是这种几十字节的错误页，于是纯网络故障也走进了人机校验流程——先在「等它通过」里空转满 120 秒，再弹一个写着「该来源需要确认」、却没有任何可确认内容的空白窗口；用户只能点「取消」，请求才按失败返回。现在判定**只认标题与结构标记**（抽成 `PageClassifier`，「Just a moment / 请稍候 / _cf_chl_opt / challenge-platform」等），空白页与短于 512 字节且不含挑战特征的响应一律按**取页失败**处理：不进等待、不弹窗，把原始网络错误直接交给调用方；只有响应体或 WebView 页面**确实命中挑战特征**时才弹窗。设计文档 §8.14 判定规则、功能登记表 F29 已同步。验证：真机（Pornhub 配置，APK 0.1.10/11）飞行模式下搜索 `milf`，日志 `fetchHtml 连接失败(Failed to connect to /192.168.31.245:10808) → webview fallback` → `webview html len=39 title=` → `webview 取回短页（39 字符），不作为正文` → `webview 取回空白/短页（39 字符），按取页失败处理`，`fetchHtml done 397ms`，**全程未弹校验窗**，搜索弹窗里红字显示 `Failed to connect to /192.168.31.245:10808`；恢复网络后同一关键词搜出 32 项（「milf」的结果 · 32 项），列表与详情加载无回归。修复前同一场景为：120 秒后弹空白窗口、日志 `challenge error net::ERR_PROXY_CONNECTION_FAILED`。另加 JVM 单测 `PageClassifierTest`（8 条：空白/错误页不算挑战、正常页不算挑战、中英文标题命中、标记命中、带标记的短页仍算挑战），`core:script:testDebugUnitTest` 8/8 通过。**未验证**：真实 Cloudflare 挑战页上的弹窗（本轮设备没有可复现的挑战样本；该路径的判据未变，只是去掉了长度启发式）。

- **搜索结果页没有筛选入口，筛选面板只在普通列表出现（F03）**：`urlReplace` 面板的显示条件与 `applyFilter` 都只认 `Screen.List`，于是「搜索关键词 → 想按最新排序」这条路走不通——站点搜索页明明带了 `js-filterMenu`，App 里却没有「筛选」。现在搜索结果页同样显示筛选按钮：面板取该次搜索页解析出的分组，`applyFilter` 在**搜索地址**上改参数（`search=` 与已有筛选都保留），并按原页面形态回填（仍是搜索结果页，关键词与「清除」都在）。顺带把 `runSearch` 里漏记的 `currentListUrl` 补上——否则筛选会以 `homeUrl` 为基准，关键词直接丢掉；换筛选时统一删 `page` 回第 1 页。验证（Pornhub 配置，搜索 `panty`）：筛选「最新」→ `fetchHtml start https://cn.pornhub.com/video/search?search=panty&o=mr`；先跳到第 3 页再改「出品=专业」→ `...search=panty&o=mr&p=professional`（`page=3` 已去掉）；清「出品」回到 `...&o=mr`、清「排序」回到 `...?search=panty`，每次都是 32 条、当前项在面板里高亮正确。设计文档 §5.3、UI 规范 §6、功能登记表 F03 已同步。

- **Web 配置编辑器缺少 `isProxy` / `forceProxy` 的类型提示（F24）**：上一轮把这两个字段加进了 `config-spec` §3.1，但派生物 `web/console/config-api.d.ts` 没跟上——编辑器里既没有补全，也会把这两个键当成未知成员（`pnpm check:dts` 直接报 `d.ts 缺少：forceProxy, isProxy`）。现在补进 `ConfigMeta` 并带上 hover 说明：默认 `true`、只有显式 `false` 才直连、`forceProxy` 命中即代理且优先于 `isProxy`、`example.com` 同时覆盖子域 / `host:port` 限端口 / `*` 全部。验证：`node scripts/check-dts.mjs` 由「1 项不一致」转为「通过」；真机 Chrome 打开控制台（`http://127.0.0.1:18600/console/`，走的就是 APK 内置的那份包），在 `WebConfig` 对象里输入 `isP` / `forc`，补全分别给出 `isProxy` / `forceProxy`。

- **单页阅读按返回键退出会丢进度（F12）**：在单图阅读里翻到第 N 页后按系统返回键，漫画阅读器回到的却是**进入单图时**那一页，而且它一进来就按这个旧页码上报，把单图里已经写进去的进度覆盖回去（实测：单图里读到 4/6，返回后阅读器显示 `1/6 · 16%`）。根因是"当前页"只存在单图分支的**局部** `remember` 里，返回键那一层拿不到，只能读 `SinglePage.startIndex`。现在把当前页提到 `DemoApp` 层（`singlePageIndex`），系统返回键与「×」都用它回填阅读器位置，并在退出时按该页显式写一次进度；进度写入抽成 `saveImageProgress()`，漫画阅读器与单图共用，避免两处各写一份逻辑再次漂移。验证：单图 4/19 按返回键 → 阅读器显示 `4/19 · 21%`；退出阅读器后重新打开同一本，仍从 4/19 续看；「×」路径同样回到 6/19 · 31%。

- **JComic 站内搜索 0 条（F09，配置修正）**：站点搜索页里有结果（页面上写着「找到 1 本相關本子」），App 里却是 0 项。原因是同一套卡片版式下**链接前缀按作品分话数变**——分类/标签页卡片是 `/page/<slug>`（阅读页），搜索结果卡片对**多话作品**给的是 `/eps/<slug>`（目录页）；`getItems` 只查 `a[href^="/page/"]`，多话作品整条被跳过。现在两种前缀都收，并统一换算成 `/page/<slug>` 当 `jumpUrl`，详情、目录（由 `/page/` 推 `/eps/`）、页图三条路径复用同一套地址。验证：`/api/debug/run` 直接跑 `config.getItems(cheerio.load(getHtml('…/search/迷宫干')))` → 1 项（标题 `迷宫干/던전 속 사정 (4122)`、封面、标签 `長篇/同人/WEBTOON` 齐全）；真机在搜索框搜 `ELFEN` → 2 项（其中一条正是 `/eps/` 卡片），点进阅读器 `第1話 1/19 · 5%` 正常出图。另：这类卡片的 `<img src>` 对多话作品给的是**目录 URL**（没有文件名），封面 404 是站点自己的数据问题。

- **图床返回硬拦截页时不再弹人机校验（F29）**：图片兜底把「contentType 不是图片」一律当成挑战页，于是图床回一个 Cloudflare 硬拦截（`Sorry, you have been blocked`）也弹全屏校验窗口——用户点什么都没用，窗口还盖住界面、吞掉下一次点击（实测：重装后封面刷新时被它挡住，点标签图标那一下直接丢了）。现在先读页面结构标记（`_cf_chl_opt` / `challenge-platform` / `cf-turnstile` / `Just a moment`）：只有**可交互**的挑战页才弹窗，硬拦截按取图失败处理并计入该 host 冷却；日志把 `challenge=` 与 `blocked=` 分开，便于判断是"要人过"还是"被拦死"。设计文档 §8.14 新增「图片来源」一行。

- **打开「选择站点」会突然弹出人机校验窗（F01）**：站点选择器要显示每个站点的 `favicon`，其中某个站点的图标请求被 Cloudflare 挡成挑战页，图片兜底（`WebViewImageFallback`）把它当成"需要人过校验"的图，于是给一个用户根本没打开的站点弹了全屏校验窗口。现在站点图标这类装饰图标带着 `ghs.skipImageFallback` 参数，失败就按失败处理、退回首字色块，不触发兜底与校验（实测开抽屉不再弹窗，KC 图标显示为「K」色块）。

- **标签抽屉在有多条占位标签时崩溃（F10）**：MissAV 的 `getTags` 会返回三个 `url` 为空、标题同为「—」的分隔占位项，抽屉的 LazyGrid 用「标题#地址」当 key，直接撞成重复 key 抛 `Key "—#" was already used` 崩掉。改为按下标取 key（实测 MissAV 24 个标签正常展示，21 个可点 + 3 个描边占位）。

- **图片/视频请求补上站点 Cookie（F04/F06）：页面能开、图全 403**：取页管线一直用 `WebViewCookieJar`（与 WebView 共享 Cookie），但**图片/视频走的是另一个 OkHttp 客户端**（`GhsApp.proxiedClient()`），没有 CookieJar——站点用 `Set-Cookie` 下发的通行凭证（如 JComic 的 `jcomic_access=verified_user`，domain=`.jcomic.net`）只到了页面请求，图床收到的是"未验证"请求，于是整片 403，还连带把每张图都推进校验窗。现在 `proxiedClient()` 接上同一个 jar（设计文档 §8.5「Cookie 维持：WebView 与 OkHttp 共享」的落地）：凭证对齐后实测 JComic 列表 26 张封面全部出图、阅读器 `第1話 1/22` 逐页正常渲染、不再弹校验窗。顺带纠正上一轮的错误结论——当时判的"图床按请求速率拦"是假象：`net.request` 走的是取页管线（带 cookie）所以 200，Coil 取图走图片客户端（无 cookie）所以 403，两条管线对比出的差异不是站点的限速策略。

- **视频播放补上 Referer（F06）：详情页直连播放的 m3u8 一律 403**：`Screen.VideoPlayer` 早就有 `referer` 参数、剧集播放也传了，但**条目直接进播放器那条路径没传**，`HttpDataSource` 因此不带 `Referer`；视频 CDN（如 `surrit.com`）缺它整站 403，表现成"m3u8 地址解析成功、播放器报 `ERROR_CODE_IO_BAD_HTTP_STATUS`"，很容易被误判成出口 IP 被封。现在按设计文档 §5.6「媒体请求带站点 Referer」补齐：新增 `playbackReferer()`，优先用条目来源页 `jumpUrl`（与站点自己的播放器一致），非绝对地址时退回站点 origin；Referer 挂在 DataSource 的默认请求头上，所以 playlist 之后返回的子播放列表与分片也带同一个头。实测 `https://missav.ws/cn/caribbeancom-102626-001`：`00:20 / 1:07:06` 正常出画面并推进，A/B 对照（`net.request` 带 Referer=200 返回 `#EXTM3U`、不带=403）见 `.dsh/skills/ghs-site-to-config/references/pitfalls.md` 第 23 条。

### Docs

- **§5.23 补两条游客路径已知限制（2026-12-13 真机取证）**：抽某视频站配置时确认两类来源的详情链路在游客路径下取不到媒体——① 受托管挑战保护的详情页（同上表；并确认 `executeJs` 这类运行时取源手段在托管挑战页同样拿不到 DOM，配置不得依赖它取播放器源）；② 站点自带「新视频仅限登录」游客门槛的来源（游客页根本不下发播放器标记）。此类来源配置按规范返回 `null`（UI 提示不支持后返回），列表 / 标签 / 搜索入口不受影响；是否支持此类来源的播放（需登录态）交产品层面决定。见 [design.md](docs/01-product/design.md) §5.23。
- **F29 记录「托管挑战」卡点，本轮实验改动已回滚**：为搞清楚"为什么 WebView 不能像真机浏览器一样访问"，本轮改了三处并在模拟器上实测，**全部已回滚**（`UserAgents.kt` 回到设备默认 UA，`HttpScriptHost` / `ChallengeActivity` 去掉"挑战即记站点"与诊断日志；`version.properties` 恢复到 0.1.44 / 45，不产生空版本号）：
  1. 设备 UA 去掉 `; wv` 与 `Version/4.0`（WebView 默认 UA 是兼容性定义强制的格式，见 [AOSP CDD](https://source.android.google.cn/docs/compatibility/9/android-9-cdd)、[Chromium 博客](https://android-developers.googleblog.com/2024/12/user-agent-reduction-on-android-webview.html)）；
  2. 一检测到挑战就记住该站点，不再等校验通过；
  3. 给校验窗与取页超时加状态诊断日志。

  **实测结论（模拟器 emulator-5554，2026-12-04）**：改完只解决了一半——列表页从「45s 超时 → 白屏 → 弹校验窗」变成 **1.3~1.6s 拿到 328~343KB 正文**；**详情页仍然白屏**：主框架 403 之后 WebView 的主线程被卡死，`onPageFinished` 不触发、连每 800ms 一次的状态探测脚本都拿不到返回。取证：同一 URL 用 curl 经同一代理拿到 `403` + `Just a moment...`（5.9KB，`cType: 'managed'`，托管挑战，**没有勾选框**）；Cookie 库里 `.missav.ws` 的 `cf_clearance` 是 21:45:39 点 Turnstile 勾选框那次签发的（有效期一年），说明**交互式 Turnstile 能过、托管挑战过不了**。**已排除**：网络（curl 能拿到挑战页）、缺 Cookie（清空 Cookie 库后复现）、`; wv`/`Version/4.0`（去掉后详情仍白屏）。**未排除**：出口 IP 被站点判定高风险、模拟器 WebGL/WebAssembly 环境异常（两者都要真机或换出口才能复测）。

  落文档：设计文档 §5.23 新增「已知限制：托管挑战」表（交互式 Turnstile vs 托管挑战）与取证、功能登记表 F29 备注同步、`AGENTS.md` §8 新增「反爬不硬闯」。**这条线到此暂停**，受托管挑战保护的详情页要不要支持，属产品决策。

- **技能补第 29 条坑：筛选/排序别手写选项表，参数名与当前值都在页面里**（`.dsh/skills/ghs-site-to-config/`）：站点把筛选菜单做成 `<ul data-filter="o"><li data-value="mr">最新</li>…`，参数名就是 `data-filter`、当前值只能从 canonical URL 的 query 读；手写选项表会出现「选项对不上、点不限清不掉、翻页后当前项全错」。正确做法是解析 `.js-filterMenu ul[data-filter]`（跳过无标题/单选项/隐藏组），`adapterLoadUrl` 取每组 `current` 项、空值删参数并删 `page`，不要用 `this.*` 存筛选状态。另附：Pornhub 的 playlist 页首次访问会弹年龄确认（WebView 兜底里点一次「我年满18岁」后 cookie 才齐）。

- **技能补第 27、28 条坑：内联 JSON 的播放地址按括号深度取 / PowerShell 拼 JSON 别把 ETS 属性写进去**（`.dsh/skills/ghs-site-to-config/`）：① 有站点（Pornhub 系）把 `mediaDefinitions` 内嵌在详情页 `<script>` 里（本站在约 600KB 处），数组项带 `segmentFormats` 嵌套；`\[.*?\]` 这类非贪婪正则在 WebView 渲染后的大 HTML 里会截错位置导致 `JSON.parse` 抛错，表现为详情返回 `null`。正确写法是按括号深度扫描、跳过字符串里的括号，取到原文再 `JSON.parse`，按 `format` 映射 `m3u8`/`mp4`、按 `quality || height` 定清晰度，并且每次进详情重新取（签名 URL 有有效期）。② 用 PowerShell 组装请求体时，`Get-Content -Raw` 的字符串带 `PSPath`/`PSDrive`/`Credential` 等 ETS 属性，直接 `| ConvertTo-Json` 会序列化成 `{"value":…,"PSPath":…}` 一整包；服务端把 4KB 源码存成 380KB 的包装对象，站点列表能出来但四个方法同时报 `config.getItems is not a function`。改用 `[IO.File]::ReadAllText()` 取纯字符串，存完抽查开头是 `key:` 而不是 `{"value":`。

- **技能补第 24、25 条坑：页图地址加密（`data-locked`）+ S3 预签名 60 秒 / 图床 403 是缺通行 Cookie**（`.dsh/skills/ghs-site-to-config/`）：① 有站点的阅读页 `<img>` 全是空 `src`，真地址在 `data-locked="JCOMIC_TRAPS_<base64>"`，站点自己的 JS 是「去前缀 → 整串反转 → `atob`」（沙箱里 `atob` 可用），解出来是 `images.` 主机的 S3 预签名地址、`X-Amz-Expires=60`——60 秒后必然 403，是站点设计不是配置错。② 图床 403 的真因是**缺站点用 `Set-Cookie` 下发的通行 cookie**（`xxx_access=verified_user` 一类），而"单发 200、连发 403"是假象——`net.request` 走取页管线（带 cookie）、Coil 取图走图片客户端（当时没 cookie），A/B 比出来的是客户端差异。教训写进坑里：做 A/B 必须同一条管线、只改一个变量；图床 403 且响应头有 `Set-Cookie` 时先怀疑 cookie。

- **技能补第 23 条坑：视频 m3u8 报 403 是缺 Referer，别急着判「IP 被封」**（`.dsh/skills/ghs-site-to-config/`）：视频 CDN 按 Referer 放行，缺了整站 403（连根路径也 403，很像 IP 封禁）；而用 `curl` 复现时它自己的 TLS 指纹本来就会被挡，带不带 Referer 都是 403，证明不了任何事。取证要用应用内 `net.request` 做 A/B（同一条 m3u8 带 / 不带 Referer 各请求一次，期望 200 / 403），并注意 playlist 之后返回的子列表与分片也要带同一个 Referer——应用侧靠播放器 DataSource 的默认请求头覆盖。

- **技能补第 21、22 条坑：播放地址藏在 eval-packer 里 / 改配置时 JSON body 写坏会伪装成站点 404**（`.dsh/skills/ghs-site-to-config/`）：① 有站点的详情页只给一个没有 `src` 的 `<video class="player">`，真正的 m3u8 压在 Dean Edwards packer（`eval(function(p,a,c,k,e,d){…}('…',16,16,'词表'.split('|'),0,{}))`）里，解包后是 `source` / `source842` / `source1280` 三条赋值；解码要先把打包串里的 `\'` 还原成 `'`，再按 base36 token 替换词表，取地址的正则必须带 `\s*=`（否则 `source` 会吃掉 `source1280`），且没有 1080p 的片子会让 `source1280` 指向 `720p/video.m3u8`——要按 URL 判重、按路径定清晰度，别信变量名。② 用 shell 拼 `{"config": "…"}` body 更新配置时，一旦引号/反斜杠没转义对，存进去的源码会变成 `{"value":"…"}` 或被 JSON 二次转义（`/` → `\/`），扫描器取出的 `homeUrl` 带反斜杠，取页 path 变成 `\/path`，站点如实回 404——现象是「首页 404，但调试接口 `getHtml` 同一个 URL 返回 200」，极易误判成镜像/节点问题。正确做法是用脚本生成 UTF-8 JSON（`json.dumps`）再 `curl --data-binary @body.json`，改完立刻用 `GET /api/configs/<key>/raw` 核对原文长度与 `homeUrl` 是否全斜杠。

- **技能补第 20 条坑：目录被拆成多段（单话 / 单行本 / 番外），别只抓第一个数组**（`.dsh/skills/ghs-site-to-config/`）：书目页把目录拆成多个 `<div x-data='{ … chapters: [...] … }'>`，每段标题紧跟在属性后面的 `data-flux-subheading` 里；只 `indexOf('chapters: [')` 取第一个就只拿到一段（番外全丢），全拼上又会混进「第N卷」整卷合集。正确做法是遍历所有数组、按"数组之后最近的段标题"归类，再按站点语义取舍排序（本例：单话 + 番外，跳过单行本，番外排最后）。

- **技能补第 18、19 条坑：语言前缀把绝对地址正则打空 / lozad 的 1x1 占位封面**（`.dsh/skills/ghs-site-to-config/`）：① 站点把首页从 `/` 换成 `/cn` 后，所有链接都带上语言前缀（`https://site.com/cn/comics/1128`），`getItems` 里 `^https?://site\.com/comics/\d+$` 这种精确正则一条都匹配不上，整页变 0 条（`tags` 还正常，最容易误判成选择器坏了）；正确做法是正则留可选前缀、或只判 path，且配置里手工拼的地址一律用 `this.homeUrl` 算。② 列表用 lozad 懒加载时，非首屏卡片的 `src` 是 `data:image/png;base64,…` 的 1x1 透明占位、真地址在 `data-src`，只读 `src` 就会「第一张有封面、其余全灰」；要 `data-src || src` 并丢掉 `data:` 开头的值。`SKILL.md` §1 侦察清单与 §3 `homeUrl` 约束已加指针。

- **技能补第 17 条坑：配置里调用 `getHtml` 拿到的还是相对地址**（`.dsh/skills/ghs-site-to-config/`）：站点给的 `href` 都是站内相对路径，引擎只在条目入库时补全 `jumpUrl`；配置自己在 `getDetailInfo` / `getContents` / `getComicImages` 里再取页时拿到的是原样字符串，OkHttp 直接抛 `Expected URL scheme 'http' or 'https'`，表现为「列表正常、一点条目就失败」。现在 `SKILL.md` §3 硬约束要求 `jumpUrl` / 分页 `url` / 目录 `url` 一律在 `getItems` 里拼成绝对地址，坑列表也记下了这条的判据（先看 `jumpUrl` 是不是以 `/` 开头，别急着查选择器）。

- **技能补第 16 条坑：同一站点里搜索页与列表页是两个列表块**（`.dsh/skills/ghs-site-to-config/`）：某站点的搜索结果单独渲染成 `#list_videos_videos_list_search_result_*`，页码参数是 `from_videos+from_albums:N`；分类页/标签页才是 `#list_videos_common_videos_list_*` + `from:N`。分页选择器只写后者时，搜索结果页分页全空（列表有 24 条、但没有下一页）。一并记下三个连带事实：搜索页翻页没有路由（`/search/<kw>/2/` 返回 404，`?page=` 被忽略，只有 `?from_videos=N` 有效）、末页的"下一页"是 `--disabled` 的假链接（值比总页数大 1，顺着用就是 404）、canonical 在该页是解码后的中文（要重新编码，但不能整串 `encodeURI`，否则 `%E5` 变 `%25E5`）。`SKILL.md` §1 侦察清单同步要求「搜索页/筛选页分别抓一次、分别验证」。

- **新增项目级技能 `ghs-site-to-config`**（`.dsh/skills/ghs-site-to-config/`）：把「一个站点」做成动态配置的完整流程——先侦察取证（含需要代理时的出口核对），再写列表 / 分页 / 排序 / 详情选择器，最后在设备上验证条目与媒体，交付时逐项标明已验证与未验证。附 `references/pitfalls.md`（15 条实战坑：Cloudflare 挑战、懒加载封面、AJAX 假分页、`127.0.0.1` 代理陷阱、调试接口只吃单行等）与 inline / manifest 两套模板。配套把 `AGENTS.md` §1 增加 `.dsh/skills/` 目录行与补充规则 6、§7 放开唯一例外（`SKILL.md` 与 `references/*.md`），`docs/README.md` 与 `docs/00-process/document-policy.md` 登记该目录定位——技能只承载**操作流程**，配置格式仍以 `docs/03-api/config-spec.md` 为 SSOT。

- **人机校验复盘按新证据重写（F29）**：13:55–15:57 的连续抓包把原来的「窗口白屏」结论改写成 4 个可修缺陷——① 不带 CF 标记的拦截页被判成「校验通过」（开窗后 2.5 s 自动放行，重放请求仍被挡）；② `403` 两连击把正在进行的校验窗掐死（挑战页自身就是 403，首次加载即计 1，第二次 403 就关窗）；③ 闸门 5 分钟到点判死后没人接收迟到的成功（两次都是超时 300.0 s、页面在 1.4–2.0 s 后才完成）；④ 兜底 WebView 在 `documentElement` 为 null 时抛错。详见 `docs/04-engineering/postmortem-2026-10-25-challenge-loop.md` §5。

- **新增复盘文档**（`docs/04-engineering/postmortem-2026-10-25-challenge-loop.md`）：记录人机校验死循环的现象、三条根因（窗口 `loadUrl` 被注释吞掉 / 验证期间反复重载 / 挑战页被当正文缓存）、取证日志与截图口径、已修复清单，以及仍未解决的部分（Challenge 页在应用内仍白屏）与下一步验证假设。

- **人机校验窗口改用设备真实标识（F29）**：校验窗口不再套桌面 UA（原先 `navigator.userAgent` 声称 Windows 而 `userAgentData` 仍是 Android，Turnstile 判为伪造、永远不过），也不再复用取页窗口与桌面 Client Hints；取页侧仍用桌面 UA，凭证靠共享 Cookie 传递。

- **新增 §8「验证与取证纪律」**（`AGENTS.md`）：调试与验证是代理自己的工作，**用户只做最终结果校验**。日志、截图、接口返回一律自行获取（`adb logcat` / `adb shell screencap` / 内置 Web 服务调试接口 / 应用内日志云），不得要求用户粘贴日志或"帮忙看一下 logcat"；设备不可达时先自救再说明卡点；"已修复/已验证"的结论必须附自取证据，没证据只能写"待验证"；自己没验证到的部分必须明说。同时补入 DoD 第 6 条。

### Changed

- **外观 / Web 管理 / 阅读拆成独立二级页，抽屉只当导航（F28）**：这三组设置原来以表单形式内嵌在左侧抽屉里（和引擎日志、清缓存混在一起往下滚），现在一项一类一页：抽屉里点「外观」「Web 管理」「阅读」各进一个二级页，返回键退回主界面。抽出台阶外壳 `SettingsPage`（顶栏返回 + 可滚动内容），旧 `SettingsScreen` / `SettingsContent` 删除；`DemoApp` 的 `drawerSettings` 复合参数与从没人用的 `Page.SETTINGS` 一并删掉。规范补 §4.5：抽屉只放入口、不得内嵌输入控件/开关/chip。实测四页（外观 / Web 管理 / 网络代理 / 阅读）都能打开，外观页切「深色」立刻变暗、返回后恢复。

- **网络代理改成独立页面，开关与代理列表即时生效（F28）**：代理设置从「设置 / 抽屉里的内嵌表单」拆成独立页（抽屉 → 网络代理）。**启用开关**、**代理列表的选中 / 删除 / 新增**一拨即生效——不用点「应用」，也不用重启；「应用」只负责保存**白名单与强制代理名单**这两个自由文本（边打边存会写很多次库）。规则改成按请求实时读取（`ReaderSession` / `ReaderHost` / `WebViewScriptEngine` / `HttpScriptHost` 全部走 provider，不再把 `ProxyRules` 快照进会话），所以改完立刻作用于已打开的会话：取页、图片、视频、WebView 兜底四条路径一起换；变更后按设计文档 §8.13 清 HTML/图片缓存并重新套用 WebView 代理。顺带修掉两个旧毛病：① 拨开关时会把输入框里的**未保存草稿**一并写库；② 关掉代理后旧会话仍按旧规则取页。补了两条单测锁住「selector 跟随实时规则」。

- **漫画阅读预取窗口从 3 页扩到 12 页，且不再依赖视窗（F05）**：原来只预取当前页后 3 页，而且 `LazyColumn` 只组合视窗内的 item——"没滚到就不加载"，快速下滑时会先看到占位块。现在从当前页起按从上到下的顺序把后面 12 页主动入队（`PREFETCH_AHEAD`），已在位图缓存里的页跳过；挂载与解码仍按页顺序推进，内存不会一次被几十页撑爆。

### Fixed

- **人机校验：校验窗口与「显示 webview」不是同一个 WebView，校验过了页面照样打不开（F29）**：Cloudflare 一类站点的挑战页会比对 UA 与 JS 侧指纹（`navigator.userAgentData` / Client Hints），原先的校验窗口是**另开**的 WebView（设备 UA），通过后再用 OkHttp（桌面 UA）重放原请求——凭证 `cf_clearance` 绑定 IP / UA / 浏览器指纹，换实例换通道等于没校验，现场就是「校验明明过了，主页刷新还是打不开」；右上角「显示 webview」显示的又是第三个页面，用户看不到自己刚校验的那一页。现在**校验就在取页窗口里做**：取页被挡 → 同一个窗口切设备 UA 重载 → 托管挑战通常 0.8~2 秒自动通过 → 校验后**原地读 DOM**，不再重放请求；只有需要人点时才把**同一个窗口**挂到 `ChallengeActivity` 上（「显示 webview」看到的就是校验页）。每个取页任务开始重置回桌面 UA，避免上一个站点的身份串味；同时修掉一个复用时序坑——窗口里还留着上一个站点的大页面时，DOM 就绪判定会在导航提交前把旧文档当成就绪，于是「取 shasha 却解析出 bad.news 的 HTML、列表 0 条」，现在就绪判定会核对 `location.href`。另：Cloudflare 保护来源在设备 UA 下只会返回**移动版**，桌面选择器一条都命中不了，所以把 `bedNews` 配置的 `getItems` 补了一段移动版选择器（`div.twi.hasMedia.link` + `video.my-videos[data-source]`，第一个标签取 `data-type` 以便 `getDetailInfo` 直接走播放）。决策与取证见 [ADR-0019](docs/02-architecture/adr/ADR-0019-challenge-in-fetch-window.md)，设计文档 §5.22 / §5.23 / §8.14、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.1 / §4.1.1、功能登记表 F29 已同步。验证（真机 emulator-5554，APK 0.1.35~0.1.39，`bad.news` 经代理）：修复前 `13:14:56 fetchHtml 403` → 校验窗口（设备 UA）11 秒自动通过 → `13:15:08 人机校验后仍被挡（挑战页）`，界面「没有更多了」；改成桌面 UA 的校验窗口则点「验证」后 `13:18:45 / 13:19:46` 连续两次 403 放弃。修复后 `13:35:27 验证页已通过（830ms, title=成人短视频精选…, body=4121）` → `设备 UA 挑战结果 len=273094` → `page items=25`，列表 25 张卡片带封面与标题（[g4-list](tmp/g4-list.png)），点开首条直接起播 `00:10 / 1:11:07`（[g6-player](tmp/g6-player.png)）；回归 `shasha` 48 条、`18comic` 80 条。**未验证**：需要人手点「验证」再点「我已完成」的那条分支（本轮挑战都在 1 秒内自动通过，没能造出手动样本）；`ChallengeGate` 单飞合并与后台通知的验收仍未做。站点适配技能补一条坑（[pitfalls](.dsh/skills/ghs-site-to-config/references/pitfalls.md) 第 30 条）：Cloudflare 保护的来源只能拿到移动版，getItems 要同时写移动版选择器，且移动版列表块的第一个 tag 必须是播放类型。
- **站点图标：不带自己的 Referer、透明图标上浮出首字色块（F01）**：两件事。① 图标请求原先只吃到「当前站点」的 Referer——站点选择器里同时加载十几个站点的图标，等于拿着 A 站的 Referer 去拉 B 站的图标，被防盗链拦了也说不清；现在每个图标用它**自己站点**的 `homeUrl` 当 Referer（新增 `rememberSiteFaviconModel`，顶栏「来源切换」与选择器共用）。② 上一版为了让失败时不退成空方块，把首字色块垫在图标下面，可 ico/png/svg 常有透明背景，字母会从图标里透出来——`91md` 的图标上就浮着一个白色 9。现在改用 `SubcomposeAsyncImage` 的 `loading` / `error` 槽：只有没加载出来时才画色块，成功时只有图标本身。实测（emulator-5554，release 包）：本地起探针服务器（`10.0.2.2:18999`，记录请求头）→ 图标请求到达时是 `referer: https://reftest.example/`（该站点自己的 homeUrl，不是当前站点的）；91md 的图标放大后只剩图标本身，9 与色块都不见了。

- **图床缺 Referer：封面与页图整片 403（F02/F05/F01）**：mycomic 的书封与章节页图都在 `biccam.com`，不带 Referer 一律 403——同一张 `https://biccam.com/comics/1128-6f942d.jpg`，裸请求 403，带 `Referer: https://mycomic.com/` 就是 200 `image/jpeg`（与 UA 无关，桌面/移动/无 UA 都试过），表现就是「列表、目录、章节全都正常，只剩图是空的」。现在图片请求按浏览器的规则补 Referer：取**当前站点的首页地址**（`homeUrl` 的 origin，如 `https://mycomic.com/`），OkHttp 图片请求与 `adapterImageCode` 解图请求都带上；WebView 兜底那条路带上没用——Android WebView 对程序化 `loadUrl` 只发自己算的 Referer，额外传入的会被丢掉（实测服务端收到空），代码里留了注释说明。`ImageSaver` 与播放器原本就按站点 origin 传 Referer，未改。放在应用侧而不是写进配置的原因：图床认的是「你从哪个站点来」，按首页地址就能推导，任何站点都不用逐个声明；`behavior.headers`（配置里写请求头）规范里有、引擎其实没实现，已在 `config-spec.md` §3.3 标注清楚。实测（emulator-5554，release 包）：切到 MYCOMIC 后 36 条书目封面全部出图，进《ONE PIECE》第00話 `1/23` 与 `2/23` 两页连续正常渲染；回切 18C / HWD 封面照旧、站点图标也都正常，无回归。

- **图片的 WebView 兜底与 `data:` 图标其实都没生效（F01/F05）**：`ImageLoader.Builder.components {}` 在 Coil 2 里是**整体替换**组件注册表而不是追加（实现就是 `components(ComponentRegistry.Builder().apply(builder).build())`），连续三次调用让前两次注册的东西被后一次吃掉——`withWebViewFallback` 的拦截器、`withImageDecoding` 的解图取值器、还有这次新加的 svg 解码器只有一个能留下，留下的永远是最后注册的那个。现在四组组件写在同一个 `components {}` 里（svg 解码器 / `data:` 取值器 / 解图取值器 / WebView 兜底拦截器），并删掉两个「往 builder 上挂组件」的扩展函数，避免下一个人再踩同一脚。取证：修复前 svg 图标报的是 `BitmapFactory returned a null bitmap`（说明走的是内置解码器，svg 解码器根本不在链上），修复后同一 URL 记 `Successful (DISK)`；`rman8.com/favicon.ico`（站点本身 404）修复后开始出现 `image http error(HTTP 404) → webview` 行，说明兜底拦截器重新回到了链上。顺带补上 `DataUriFetcher`：配置里 `favicon: 'data:image/png;base64,...'` 以前直接报 `Unable to create a fetcher that supports: data:...`（Coil 2 没有内置 `data:` 取值器），图标位置永远空着；修复后记 `Successful (MEMORY)`。

- **二级页面按返回键直接退出应用（F28 等）**：网络代理是从主界面打开的独立页，但返回键没人接管，按返回就把整个应用退掉了（引擎自检、设置、网页浏览是同一个坑，只是没被撞上）。现在 `AppRoot` 用一个 `BackHandler` 接管所有非主界面页：返回 = 回主界面；内容页（详情 / 阅读器 / 单图 / 播放器 / 搜索结果 / 解析中）继续由 `DemoApp` 的分层逻辑处理，抽屉与 Sheet 优先消费返回。同时把这条写成**强制规范**：`ui-implementation.md` 新增 §4.4「返回键」——返回键永远只退一层，只有主界面才允许退出应用；新增二级页面必须同时接返回键，并列入 §12 验收清单。

- **漫画目录打开后从第一话开始，不定位当前话（F05）**：目录列表每次都从 `1/N` 开始渲染，几十上百话的作品要自己一路翻到当前这一话。现在打开目录直接停在当前话（列表状态随 sheet 重建，每次打开都按当前话定位）。实测《秘密教学》325 话：从第 149 话打开目录，首行即 `154/335 第149话… 当前`；换到第 151 话再打开，首行变成 `156/335 第151话… 当前`。

- **顶栏元素间距过大（F02）**：顶部动作原来是四个 `TextButton`，Material 给的 58–64dp 最小宽度把每个词都撑成一整格，一行并排在 393dp 宽的屏上留下 45–52dp 的可见空隙——看着像哪儿都不挨着。现在全部换成**宽度随内容**的紧凑按钮（水平内边距 6dp、高度仍保留 48dp 触控下限），并重排顶栏：左侧只留一个主体元素（列表页＝来源切换，库页在来源后跟一个次要 Tab 名，详情页＝内容标题），右侧紧凑排列动作，中间留弹性空白。同一台 1080×2344 实测：`筛选↔1` 52.8→15.6dp、`1↔双列` 50.7→16.0dp、`双列↔搜索` 45.4→25.5dp（搜索是 48dp 图标按钮，视觉留白另计）；`来源↔筛选` 由 64.4dp 变成中间那处弹性留白（120.4dp），不再是夹在两个控件之间的缝隙。规则已写进 `docs/02-architecture/ui-implementation.md` §2.3 与 §4.1。

- **标签跳转 / 分页切换后首页列表不回到顶部（F02/F03）**：上一轮为了「返回保持滚动位置」把首页网格的滚动状态提到了外层，结果这份状态在换页时也被沿用——从标签页点标签、或从右上角选页跳转，新列表仍停在旧偏移量上（可能直接落在第 3 屏，还以为没加载出来）。现在把「换页」与「返回」分开：标签跳转、页码跳转、下拉刷新、筛选/排序、换站点、发起新搜索都回到顶部；从详情/播放器/阅读器返回不换页，位置照旧保留。实现上用一次性「回顶待办」（`listScrollPending`），消费一次即清零，避免列表每次重新进入组合（返回上一级、切 tab 回来）都再回一次顶。

- **加了缩放后单图右滑翻页失效（F12）**：缩放手势用 `detectTransformGestures` 常驻接管，1x 下单指横滑也被它消费，Pager 收不到拖动。改为只接管「双指」与「已放大后的单指平移」，1x 下单指横滑放行给 Pager。

- **单图阅读的进度不回写漫画阅读器（F12）**：关闭单图时用进入时的旧 `startIndex` 重建 `Screen.ComicReader`，外面永远停在第一张（单图看到第 6 张、外层仍显示 1/20）。现在记住单图里最后停留的页码并在关闭时作为 `startIndex`。

- **预加载下一话会直接跳话（F12）**：读到本话 60% 时实现里直接调 `onChapterSelected(chapterIndex + 1)`，等于"预加载一触发就切到下一话"，用户还在看当前话就被带走。现在只预取下一话图片进缓存（新增 `preloadChapterPages` 回调 + Coil 预取），**不切话**，切话仍只由用户操作触发。

- **灵动岛位置偏低（UI）**：`Popup` 的 `offset` 是像素，写死 `120` 在长屏机型上落在标题栏上。改为按内容区顶部 6dp 定位，贴合状态栏下方。

### Added

- **站点图标支持矢量图 svg（F01）**：`favicon` 以前只能放位图——Coil 核心不带 svg 解码器，配置里写了 svg，那块图标就是空的（同一 CDN 的 png 能正常显示，说明不是网络问题）。现在挂上 `coil-svg` 的 `SvgDecoder`：svg 按 `viewBox`（缺失时退回 `width`/`height`）解码成位图，站点选择器与顶栏「来源切换」两处一起生效；同时把「图标取不到 / 解不开」与「没配图标」统一按无图标处理——站点卡片退回首字色块，不再留一个空方块（做法是把色块画在底层、图标画在上面，不用状态分支：`AsyncImagePainter` 必须先被 `onDraw` 才会推进加载，用 `painter.state` 在外层分支会让它永远停在 Loading，这条也写进了 `ui-implementation.md` §5）。实测（模拟器 emulator-5554，release 包）：同一 CDN 上 `android.svg` 与 `1f600.png` 两份对照配置，前者由空白变为正常显示（黑色安卓机器人图标），把它设为当前站点后顶栏「来源切换」同样显示该图标。规范写进 `config-spec.md` §3.1 的 `favicon` 行（v1.11）。

- **单图阅读器支持缩放（F12）**：双指捏合 1x~5x、拖动平移（限制在画面内）、双击在 1x 与 2.5x 间切换（双击点作为放大中心），放大时暂停左右翻页手势；每张图各自记忆缩放与位移。

- **人机校验窗口一直是空白页（F29）**：`ChallengeActivity` 里 `view.loadUrl(url, pageHeaders)` 整行被并进了上一行的 `//` 注释，编译照样通过，但窗口**从未加载过任何页面**——用户看到的是白底加「取消 / 我已完成」，没有可点的验证控件，于是原请求超时后又弹一次，表现为「人机校验一直在循环、点了还重新验证」。现已恢复加载，并让窗口复用**正在取页的那个 WebView**（验证与请求在同一个页面上下文里完成），关闭窗口只摘不销毁。

- **验证页被反复重载，验证进度作废（F29）**：兜底取页遇到验证页时每 2.5s 重载一次、等待流程里每 10s 又重载一次。Cloudflare 挑战页的组件状态挂在文档上，重载后 `[Cloudflare Turnstile] Cannot find Widget` 报错、验证从头再来。现在**只探测不重载**：需要人点选的托管挑战直接交给用户窗口；只有会自己算完的（工作量验证）才在原地等，通过后用同一文档取正文。

- **验证页被当成正文缓存（F04 / F29）**：挑战页标题会按浏览器语言本地化（中文环境是「请稍候…」而不是 "Just a moment..."），原标题表只收英文，于是 403 挑战页被判定为正文、写进 HTML 缓存，首页直接显示「没有更多了」。现在标题表补中英文变体，并新增结构标记（`_cf_chl_opt` / `cf-chl-` / `challenge-platform` / `cf-browser-verification`）判据；非 2xx 状态码集合补上 492。

- **取页无上限等待（F04）**：页面卡在验证脚本里时 `awaitLoaded` 没有上限，界面会一直转圈。现在页面就绪最多等 45s，到点按当前 DOM 处理。

- **工作量验证站点详情打不开（F04 / F29）**：站点在详情页返回 `HTTP 492` + 「安全防御 - 工作量验证」挑战页。此前只对 403/429/503 走 WebView 兜底，且只按状态码判断，492 直接被当成普通失败抛出。现在非 2xx 会读一次正文，命中挑战标题（`工作量验证` / `安全防御`）同样走兜底；验证脚本会占满渲染线程，因此新增「短超时探标题 → 仍是验证页则重载 → 上限 180s」的等待流程，取回仍是验证页则按 2.5s 间隔重试，最多 3 次。

- **WebView 取回的整页 HTML 被 JSON 转义（F04）**：`evaluateJavascript` 的回传值会把 `<` `>` `&` `'` 转成 `\u003C` 等转义，原 `normalize` 只处理引号与换行，交给 jsoup 的 HTML 变成 `\u003Chtml...`，所有选择器都取不到节点（表现：线路为空、图文详情为空）。现改用 `JSONTokener` 完整还原。

- **网页浏览的 WebView 从不销毁（F14）**：`AndroidView` 只把 View 从视图树摘下，WebView 的原生资源与渲染器不会释放，每进一次「网页浏览」就多留一份实例直到进程结束。现在离开页面即 `destroy()`。

- **「显示 webview」关闭后实例挂在已销毁页面上（F29）**：镜像窗口把取页 WebView 摘下挂到自己窗口，`finish()` 时没有摘回，导致 `destroy()` 时它仍有父容器（`WebView.destroy() called while still attached`）。现在窗口关闭时从容器摘回，实例与取页任务继续存活。

- **播放器锁定改成「全禁」（F06）**：锁定的含义是「点一下之后所有播放操作都不生效」。现在锁定后除「点锁图标解锁 / 按返回键解锁」外任何触摸都不改变播放——不再快进快退、不再拖动进度条、不再暂停播放、不再调亮度音量、不再长按倍速；锁定态控制层只显示锁按钮与「已锁定」提示，同样 3.5s 自动隐藏，因此解锁入口始终可达。

- **锁图标常驻（F06）**：锁按钮原先有「未锁定且控制层隐藏」的兜底分支，控制条隐藏后仍画着一个闭锁图标，看起来像「自动上锁」，再点一下又变成开锁图标，看起来像「点击就解锁」。现删除该分支与多余的 `lockButtonVisible` 状态：锁按钮只随控制层显隐，是控制层的一部分；位置从贴边 4dp 改为 24dp，避开手势导航的返回热区。

- **暂停/播放图标不跟随状态（F06）**：播放状态原先只由 500ms 轮询镜像，双击中央暂停后图标滞后、连点还会切反。现由 `Player.Listener`（`onIsPlayingChanged` / `onPlayWhenReadyChanged` / `onPlaybackStateChanged`）即时驱动；双击中央与按钮共用同一个 `togglePlayPause()`（按 `playWhenReady` 判断、播完先回开头），双击中央另加 700ms 的 ▶/⏸ 中央反馈，且不再强制弹出整条控制层。

- **从收藏/历史打开条目：先跳首页、返回丢滚动位置（F07/F08）**：打开条目时把 tab 切到首页，收藏页被整棵销毁；返回时又因 `count + 1` 触发重排，滚动位置既没记住也对不上。现在原 tab 原地打开（浮层盖在原页面上）、滚动状态提升到上一层持有、返回时不再重排，退出播放器/阅读器仍停留在收藏页的同一位置；解析中按返回改为取消这次打开，不再甩回首页。

- **搜索结果固定一页（F09）**：`loadMore` 只处理列表页，搜索结果滑到底不再取；现同时处理搜索结果并合并分页，新搜索时重置「没有更多」。

- **收藏导入未保留次数（F07）**：导入流程仍调用累加式 `collect`，迁移后所有条目的 `count` 相同、按次数排序形同失效。改为读取 JSON 里的 `count`/`createTime` 走 `collectWithCount`，并在 `collects()` 里加代码层倒序兜底。

### Changed

- **WebView 统一为受管窗口（F06 / F29 / F14）**：五处各自 `new WebView` 改为从 `WebWindows` 取窗口（决策见 ADR-0017）。
  - `fetch` 取页兜底从「每次新建、用完销毁」改为**常驻隐藏窗口复用**，省掉每次 1.5–3s 冷启动；同一时刻只跑一个取页任务（`tryLock` 15s）
  - `image` 图片兜底从「每次新建」改为**对象池**（保活 1、封顶 3、空闲 5s 回收）
  - `engine` 脚本引擎、`browser` 网页浏览、`challenge` 人机校验同样走注册表；校验窗口改为每次新建（用完即销毁）
  - 创建/销毁不在锁内做，避免"持锁等主线程建 WebView"与主线程取窗口互相死锁

- **返回层级（F07）**：从收藏/历史点开的条目，退出播放器/详情后回到原 tab；搜索进来仍回搜索结果，列表进来回列表。

- **收藏与历史（F07）**：入库只存相对地址（`path?query`），打开时按当前 `homeUrl` 拼回域名，站点换域名无需迁移

- **Web 管理：启用开关与配置排序（F25）**：`PUT /api/configs/{key}` 改为按请求体的 `enabled` 落库（此前固定沿用旧值，勾选无效）；控制台配置列表支持 ↑/↓ 调整顺序，调用 `POST /api/configs/order`

- **User-Agent（F05/F29）**：所有取页通道统一为桌面 Chrome UA（`UserAgents.DESKTOP_CHROME`），避免站点返回移动版页面导致解析不到条目

- **打开收藏累加观看次数（F07）**：打开已收藏条目时 `count + 1`（未收藏不变），收藏列表据此倒序。

### Added

- **WebView 窗口抽象（WebWindow / WebWindows）**：`:core:script` 新增 `window` 包。
  - `WebWindow`：状态机（IDLE/LOADING/READY/CLOSED）、`load`/`eval`/`attachTo`/`detachFromParent`/`destroy`、页面/错误/进度回调、`__ghsWin` 结果桥
  - `WebWindows`：命名注册表 + 三种复用策略（`SINGLETON` / `PER_TASK` / `POOL(min,max)`）+ 空闲回收线程
  - 新增真机测试 `WebWindowsInstrumentedTest`：单例复用、池化归还复用、销毁后重建（3 条用例通过）

- **强制代理名单（F28）**：与白名单同样写法，命中即走代理且优先于白名单

- **收藏导入 / 导出（F07）**
  - Web 管理界面新增「导出收藏」「导入收藏」：导出下载含 `configKey/url/payload/count/createTime` 的 JSON，导入按 `configKey+url` 覆盖写入
  - 新增接口 `GET /api/favorites/export`、`POST /api/favorites/import`（见 `docs/03-api/web-admin-api.md`）
  - 用于换机与多设备迁移；设计见 `docs/01-product/design.md` §5.7

- **QuickJS 运行时接入（真机主通道）**
  - `:core:engine` 新增 `ScriptEngine` 接口 + `GhsScriptBridge` + `ConfigSource`：句柄表、方法派发、JS prelude、18 个宿主函数、`break` 标记切分，**纯 JVM 可单测**（新增 15 个测试）
  - `:core:script`（Android library）：`QuickJsScriptEngine` 把 `io.github.taoweiji.quickjs:quickjs-android:1.4.6` 适配到 `ScriptEngine`；`ScriptProbe` 提供真机自检（启动耗时 / ES2020 探测 / 选择器取值 / 配置求值与 `this` 绑定）
  - `:app` 引擎探针页新增"脚本运行时 · QuickJS"卡片；APK 13.8MB（含 arm64-v8a / armeabi-v7a / x86 / x86_64 的 `libquickjs*.so`）
  - 选型理由与排除项（`app.cash.quickjs` 无函数注入能力）见 ADR-0015
- **`:app` 壳层 + 可安装 APK（M1 里程碑）**
  - Kotlin + Compose 应用模块（AGP 8.5.2 / Kotlin 2.0.21 / Compose BOM 2024.09.03），`minSdk 26`（与设计 Q4 一致）/ `targetSdk 34`
  - 启动页为「引擎探针」：直接渲染 `PlainTextToBlocks` 与 `InlineConfigScanner` 的**真实输出**，用于证明 `:core:*` 在 Android 运行时可用；不是演示界面
  - `:app:assembleDebug` → `app-debug.apk` 9.2MB（`com.ghs.mobile` 0.1.0，launcher activity 就位）
  - 工具链补齐 Android SDK：cmdline-tools 12.0 + platform-tools 37.0.1 + `platforms;android-34` + `build-tools;34.0.0`（解压在 `.toolchain/`，不入库）；NDK 待 QuickJS 落地时再装
- **脚本运行时 spike（JVM 侧 GraalJS，7 个测试）**
  - `JsConfigRuntime`（仅测试期）：按 `break 标记` 切分配置、求值、绑定 `this`、以**整型句柄 + 方法派发**暴露 `$`
  - 桥接协议与真机 QuickJS 走 JNI 的形态一致（只传基本类型与句柄），结论可直接迁移到 ADR-0003 的实现
  - 验证结论：5/5 份真实配置可求值、7 个必需方法齐全、`this` 绑定成立、静态 `getTags` 条数符合预期（12/22/18/0）、含旧式 `net.request(...).on` 的配置求值不炸
- **GHS Select（Jsoup 桥）+ 配置预检 + 键归一化（新增 42 个单测，累计 59 全绿）**
  - `core/engine/select`：`GhsSelect` / `Selection` —— 覆盖设计 §8.4 的选择器与取值语义：`hasClass`、`toString()`（outerHTML，空集为 `''`）、属性等值、`:eq`/`:first`/`:last`（含中间位置）、逗号与子代选择器、`each`/`find`/`parent`/`children`/`next`/`prev`/`closest`/`filter`；**取值一律返回 `''`，永不返回 null**
  - `core/engine/config`：`InlineConfigScanner` —— 内联脚本的**文本级预检**（抽 key/name/homeUrl 与方法集、检出 7 必需方法缺失、旧式 `net.request(...).on` 警告、1MB 上限），并带两个读取 `tmp/configs` 的真实样本测试（缺失自动跳过）
  - `core/engine/net`：`UrlNormalizer` —— 进度/收藏/历史的键归一化（去 fragment、去 `utm_*`/`from`/`spm`、去尾斜杠、幂等）
- **Gradle 骨架 + 首批 JVM 代码（22 个单测全绿）**
  - `settings.gradle.kts` / `build.gradle.kts` / `gradle.properties`：Kotlin JVM 多模块，`jvmToolchain(21)`
  - `core/model`：领域模型（Item/Tag/Page/Detail/CComic/TextBlock/TextContent/ReadingProgress…）与错误码（`E-CFG-*` / `E-CHALLENGE-*`），含归一化、占位判定、`fullUrl` 回落等语义方法
  - `core/engine`：`PlainTextToBlocks` —— 纯文本＋内嵌 `<img>` 转结构块（实体解码、`<br>` 归一、分段、图片提取与 scheme 校验、2MB 截断）
- **施工开工**：`web/console/`（首个代码目录）
  - `config-api.d.ts`：GHS Script API v1 类型声明，供 Monaco 注入以提供补全/hover/签名/诊断（ADR-0014）
  - `scripts/check-dts.mjs`：**零依赖**一致性检查器，从 `config-spec` §3/§8 与 `rest-contract` §3 解析规范要求，与 d.ts 逐项比对；已通过负向测试（删必需方法即失败）
  - `README.md` / `package.json`（仅 `check:dts`，无依赖）
- 文档体系：`AGENTS.md`、`README.md`、`docs/README.md`、`docs/00-process/document-policy.md`
- `docs/01-product/design.md` v2.1：配置驱动的内容容器定位、底座分层、F01–F26 功能范围、引擎架构、内置服务架构、里程碑
- `docs/01-product/feature-registry.md` v0.4：F01–F26 功能登记（含类别、dropped 追溯）
- `docs/03-api/config-spec.md` v1.1：动态配置规范（含交换文件格式、编辑与同步约定）
- `docs/03-api/web-admin-api.md`：内置 Web 服务 API（三个命名空间、配置 CRUD、校验、导入导出、调试、WebDAV、安全边界）
- `docs/03-api/local-store.md`：**本地仓库规范**（数据分类与同步归属、统一进度模型、导出 bundle 与分层目录、导入/冲突规则、WebDAV 同步流程、保留策略、版本迁移）
- `docs/02-architecture/adr/ADR-0007-local-store-unified-sync.md`：本地仓库为唯一数据源
- `docs/02-architecture/adr/ADR-0008-http-proxy-two-channels.md`：HTTP 代理同时覆盖应用请求与无头 WebView
- `docs/02-architecture/adr/ADR-0009-proxy-whitelist-single-decision.md`：白名单为唯一代理判定点、转发代理进 v1、未配置即直连
- `docs/02-architecture/adr/ADR-0010-challenge-top-activity.md`：人机校验用独立顶层 Activity，校验后带 Cookie 优先 OkHttp 重试
- `docs/02-architecture/adr/ADR-0011-drop-remote-mode.md`：移除远程服务模式（部分取代 ADR-0002）
- `docs/02-architecture/adr/ADR-0012-html-sanitize-to-blocks.md`：正文接受任意 HTML，清洗后转结构块
- `docs/02-architecture/adr/ADR-0014-monaco-editor-intellisense.md`：Web 编辑器选用 Monaco，智能提示由注入的 `config-api.d.ts` 驱动
- `docs/02-architecture/web-console.md`：Web 管理界面实现（三栏布局、双模式编辑、JSON 调试台、同步面板）
- `docs/02-architecture/ui-implementation.md` v1.1：移动端 UI 实现规范
- `docs/03-api/rest-contract.md` v0.3：数据层契约
- ADR-0001 原生 Kotlin + Compose、ADR-0002 引擎内置与双数据源、ADR-0003 脚本运行时、ADR-0004 配置双段式、ADR-0005 Web 管理界面与调试、ADR-0006 WebDAV 同步
- 功能 **F23 内置 Web 管理服务**、**F24 配置编辑器（Web）**、**F25 实时调试台**、**F26 WebDAV 同步**
- 功能 **F27 文本阅读器**：`detailType = text`，默认加载第一章，后续按本地进度续读
- 功能 **F28 网络代理（HTTP）**：一份代理配置同时作用于 OkHttp 通道（取页/图片/视频/WebDAV）与无头 WebView 通道
- 功能 **F29 人机校验交互**：取页命中校验页时在顶层弹出独立窗口，完成后自动继续加载并解析
- 功能 F19 配置编辑器、F20 数据备份与恢复、F21 外观与显示、F22 应用更新检查（前期补齐）

- **宿主能力与列表页端到端**
  - `HttpScriptHost`（:core:script）：OkHttp 取页/请求 + 无头 WebView 执行页面脚本（加载→onPageFinished→求值→销毁，全程可诊断超时）
  - `ConfigEngine`（:core:engine）：把「配置 + HTML」映射为 `Item` / `Pagination` / `Tag`，丢弃缺 `jumpUrl` 的条目、保留占位标签、空 url 分页即禁用
  - instrumented test 增至 8 个：宿主能力 3 项 + 列表页端到端 1 项（本地 HTTP 服务，不访问外网）
- **详情页三条链路（图集 / 文本 / 视频）**
  - `ConfigEngine.detailInfo` / `contents` / `comicImages` / `textContent`：把 `async getDetailInfo` 等方法的返回值映射为 `DetailInfo` / `CContent` / `CComic` / `TextContent`
  - 文本正文：作者 `blocks` 优先，否则 `PlainTextToBlocks` 切分；`fullUrl` 优先、`isCurrent`/`quality`/`info` 全量保留
  - instrumented test 增至 13 个（新增详情 5 项）
- **本地仓库 `:core:data`（Room + KSP）**
  - 六张表按 `local-store.md` §3.2 落地：`app_setting` / `reading_progress` / `collect` / `viewed_history` / `search_history` / `config_unit`
  - `LocalRepository`：进度以 `itemUrl` 唯一且"旧时间戳不覆盖新进度"；设置按 `prefs`/`device` 隔离；收藏累加 `count`；历史 `trimHistory(keep)`；搜索历史按 `(configKey,value)` 去重
  - instrumented test 增至 22 个（新增仓库 9 项）
- **演示界面（列表 / 图集 / 文本 / 视频）**
  - 内置合成配置与样例页面（`assets/demo/`），解析链路与真实配置一致，完全离线
  - 列表两列卡片（封面占位/标题/标签/已读进度）、图集网格、文本块渲染、视频清晰度列表
  - 打开详情即写 `reading_progress` / `viewed_history`，返回列表显示"读到第 N / M 页"
  - 修复：主线程等待脚本结果会死锁（改为后台线程创建会话）；返回详情后的加载态卡死（改为回填缓存列表）；文本正文需取 `.html()` 才能保留换行与内嵌图片
- **阅读器内核**
  - 图集阅读器：横向翻页 + 页码指示 + 翻页回写 `chapterOffset`/`percent`，详情页提供"继续阅读 · 第 N 页"
  - 文本阅读器：块渲染 + 上一章/下一章（`prevUrl`/`nextUrl` 为空即禁用），切章回写 `chapterUrl`/`chapterIndex`
  - 阅读器整屏渲染，消除与列表共用外层 Scaffold 造成的双顶栏
- **图集目录与图片加载**
  - 图集阅读器新增目录（`getContents`）：底部弹层列出章节、当前页高亮、点击跳转
  - 图片改用 Coil 加载（图集页与文本图片块），加载中/失败均有占位，不出现破图
  - 演示配置补 `getContents` 与章节链接；在此之前目录恒为 0 项
- **收藏与历史**
  - 底部导航（首页/收藏/历史）；列表卡片心形按钮收藏/取消，状态来自 Room
  - 收藏页网格（可取消）、历史页单列（标题/类型/时间），均有空态提示
  - `ItemCodec`：条目 ↔ 仓库 `value` 列的 JSON 编解码
  - 修复：历史 payload 存成纯标题导致解码失败（恒 0 条）、切 tab 不重载、文本进度分母错误
- **搜索**
  - 顶栏搜索框 → `adapterSearchUrl(keyword)` → 取页 → `getItems` 解析 → 复用列表 UI
  - 结果页显示"「kw」的结果 · N 项"，可清除返回；不支持搜索时给出明确提示
  - `ConfigEngine.searchUrl()`：按 `adapterSearchUrl` 返回值判定，而非 `searchUrl` 字段
- **设置页**
  - 主题（跟随系统/浅色/深色）、字号（小/标准/大/特大）、阅读器默认模式、历史保留条数
  - `SettingsStore` 用 `StateFlow` 暴露状态并落到 `app_setting(prefs)`；主题与字号在 MaterialTheme 外层应用，全局立即生效
  - 字号缩放统一乘以整套 `Typography`，不逐个写死 sp
- **视频播放器（Media3 + HLS）**
  - ExoPlayer + PlayerView 承载在 Compose 中；清晰度行点击进入播放
  - 按进度续播，每 5 秒与退出时回写 `positionMs`/`durationMs`/`percent`
  - 播放失败显示错误码与地址（演示地址不可达时的预期表现）
- **HTTP 代理（F28）**
  - `ProxyRules` 单一判定点：启用→白名单直连、其余走代理；代理自身地址不自环；支持 `host:port` / `.example.com` / `*.example.com`
  - OkHttp 走 `RulesProxySelector`（逐请求判定），支持可选 Basic 认证；WebView 走 `ProxyController`（启用时按白名单 bypass，未启用显式直连）
  - 代理设置存 `app_setting(device)`（不随导出/同步），设置页新增"网络代理"分组；默认地址 `http://192.168.31.245:4000`
  - 新增 11 个 JVM 单测与 2 个 instrumented 测试（本地代理验证白名单直连/非白名单走代理）
- **Web 控制台 v0.1（F24）**
  - `web/console`：Vue 3 + Vite + Monaco 独立静态工程，可脱离 App 单独运行
  - 三栏界面：配置列表 / 源码编辑 / 校验面板；启用开关、新建、删除、Ctrl+S 保存
  - 智能提示来自注入的 `config-api.d.ts`（补全/hover/签名/诊断与规范同源）
  - 本地静态校验：缺必需方法、`key` 格式、体积上限、`net.request().on(...)` 旧写法
  - API 抽象为 `ConsoleApi`：当前 Mock（localStorage），接内置服务时替换为 HTTP 实现
  - Monaco 与 worker 全部按需 chunk：首屏 68.8kB，总量 9.35MB（见 `web-console.md` v1.5）
- **控制台断点（F24）**
  - 编辑器列改 `minmax(0, …)`，窄窗口下不再被两侧固定宽度挤成 0 宽
  - `<900px` 单栏堆叠，源码模式只读并提示改用桌面浏览器，与 `web-console.md` §2 一致
- **内置 Web 管理服务（F23）**
  - `/console` 提供控制台静态资源（SPA 回落），`/api` 提供配置 CRUD 与静态校验，`/healthz` 探活
  - 鉴权：`/api` 需 Bearer 或 Cookie，`/console/?t=` 换取 Cookie；无凭证 401
  - 配置存 `filesDir/configs/<key>.js` + `index.json`，首次运行播种内置示例
  - 设置页新增「Web 管理」（开关/端口/局域网访问/令牌重置）；这些参数不开放 API 修改
  - 控制台改由 `createApi()` 自动选择：`/console` 走 HTTP，独立开发仍用 Mock
- **App 读取配置目录（F23）**
  - 配置源码改由 `files/configs` 提供（`ReaderSession`），内置 assets 仅用于首次播种与兜底
  - 顶栏 ⋮ 可切换配置并记住选择（`prefs.currentConfig`）；删除后自动回退
  - `ReaderHost`：`demo.local` 走内置样例页面，其它域名走真实网络（含代理）
- **修复控制台保存/新建无效（F23）**
  - 根因：NanoHTTPD keep-alive 下未消费的请求体被当成下一个请求行，导致后续请求全部失败
  - `AdminServer` 改为每个请求先读完 body 再分发；401 分支同样消费
  - 控制台：保存/新建/删除失败时红字提示具体错误；删除增加二次确认弹窗
- **key 冲突的可操作处理（F24）**
  - 新增 `ApiError`（携带 status 与错误码），界面按 code 分支处理
  - 源码里改 key 后保存 → 弹窗提供「取消 / 改回当前 key / 另存为新 key」
  - PUT 404 回退 POST 改用状态码判断，不再依赖字符串匹配
- **配置热更新（F23）**
  - 服务端在配置增删改后通知 App，列表页立即重载；阅读中延迟到回到列表
  - ⋮ 菜单每次打开重新读取，新建/删除的配置即时可见
- **修复代理默认值被清空（F28）**
  - `ProxyStore.load` 不再用 `saved.isEmpty()` 判断首次使用，只认 `proxy_*` 键；此前 Web 管理的 `web_*` 键会把代理端点读成 null（实际变直连）
  - 解析失败页显示当前代理端点与白名单条数，并提示 `CONNECT` 失败的含义
- **真实配置接入（F28）**
  - 代理默认端口改为 `192.168.31.245:10808`（4000 是静态站，不是代理）
  - 修复 `item.type` 未回传导致 `getDetailInfo` 恒返回 null（详情永远转圈）
  - 详情失败不再被吞：显示错误原因与排查方向
  - 脚本 await 与 OkHttp 超时放宽（60s/90s）并开启重试
  - Coil 与 Media3 走同一代理规则（图片、视频与应用请求一致）
- **列表封面图（F02）**
  - `ItemCard` 用 Coil 加载 `coverImg`（3:4 Crop），为空或失败退回字母占位
  - 图片与视频均走同一代理链路；真实配置实测 24 项封面正常、视频可从进度续播
- **列表封面卡片（F02）**
  - 卡片改为封面 + 标题 + 星标 + 副标题；星标即收藏/取消
  - 单列（左图右文）/ 双列（上图下文）切换，选择对收藏、历史同样生效
  - 触底自动加载下一页（按 `pagination` 合并去重，到底显示"没有更多了"）
  - 收藏页、历史页统一使用同一卡片；历史副标题为浏览时间
- **标签页 / 分页条 / 视频直达播放**
  - 底栏新增"标签"：读取 `getTags` 渲染标签云，点击按该地址重载列表
  - 列表底部分页条：按 `pagination` 渲染页码、当前页高亮、点击跳转（与触底加载共存）
  - 卡片标题超长自动滚动（`basicMarquee`）
  - 视频：解析出地址后直接进播放器并续播；清晰度在播放器内切换（保留进度）；播放页整屏无底栏
- **站点与页码抽屉（F02/F03）**
  - 站点切换改为底部抽屉：搜索框 + 两列站点卡片，当前站点高亮打勾
  - 分页改为右上角页码按钮 + 选页抽屉，列表底部不再被分页条占位
  - 顶栏不再显示"列表 · N 项"；卡片去掉进度副标题，只留封面/标题/星标
- **卡片间距与站点图标**
  - 网格外边距 12→4dp、间距 12→6dp，封面明显变大；标题行压缩到最小
  - 站点抽屉图标读取配置 `favicon`，缺失/失败退回首字色块
- **图片阅读（F05/F12）**
  - 详情解析出 `image` 后直接进阅读器，按进度续看；单图显示 1/1，多图为 1/N
  - 取页失败自动重试一次；解析失败页提供「重试」按钮
  - 超时放宽：脚本 180s、OkHttp 读 120s / 调用 180s（代理下大页面可达 60s+）
- **图片清晰度切换（F05）**
  - 阅读器顶栏可切换「原图（fullUrl）/ 缩略图（url）」，仅当两者地址不同时显示
  - 默认原图；选择写入 `prefs.imageQuality` 并在下次进入时沿用
  - 原图加载失败自动回落展示图，避免整页空白
- **图片相邻页预加载（F05）**
  - 页码/清晰度变化时预取 current-1、+1、+2 三页，翻页不必等下载
  - 修复：单指横滑被缩放手势吞掉导致图片页无法翻页（改为双指或已放大才消费手势）
  - 原图失败自动回落展示图时不再弹提示
- **长按保存图片（F05）**
  - 看图长按保存当前页（按所选清晰度取地址），Toast 提示保存位置
  - API 29+ 走 MediaStore 写 `Pictures/GHS`（免权限）；26~28 退应用外部目录
  - 下载复用代理客户端，并带 Referer 避免图床 403
- **图集解码宽度上限（F05）**
  - `comicImgMaxWidth` 生效：支持 px / dp / vw / % / 纯数字(dp)，默认 1080px
  - 展示与预取请求都按上限解码，避免超长图整张解码
  - 新增扫描器单测覆盖字段抽取
- **剧集（F30）**
  - 新增三段式剧集流程：详情 → 分段（`analysis`）→ 集（`getAnalysisDetail`）→ 播放（`getAnalysisVideoDetail`）
  - 引擎兼容两个方法返回**对象或数组**（配置常见 `return [res]`）
  - 新增 `SeriesScreen`：分段列表 + 5 列集网格 + 「分段」返回
- **剧集播放打通（F30/F06）**
  - `text()` 可读取 `<script>` 内容（DataNode 回落），剧集从 ld+json 取播放地址成功
  - 播放器请求带 Referer 与浏览器 UA
  - 媒体 403 自动直连重试（视频 CDN 拦截代理出口 IP）
- **播放器与剧集续看（F06/F30）**
  - 控制条改用官方 `media3-ui` PlayerView（缓冲/拖动/倍速/字幕/自动隐藏），未引入第三方播放器
  - 播放器内可直接切换线路与选集，副标题显示「线路 · 第 N 集」
  - 剧集记录「线路 + 集 + 位置」，再次打开始终回到上次那一集，并提示「上次看到 mm:ss」（快进 / 从头）
  - 修复记历史时用空白进度覆盖已有记录的问题
- **播放器切换抽屉合并（F06/F30）**
  - 「线路」「选集」合并为一个抽屉，Tab 切换；线路为主 Tab，默认选中并标「当前」
  - 换线路后自动停在同一集；选集为 5 列网格，当前集高亮
- **线路 Tab 交互（F30）**
  - 每条线路一个 Tab（横向滚动），切 Tab 直接显示该线路剧集
  - 剧集详情页去掉「分段 → 集」两级跳转，与播放器抽屉共用 `LineEpisodeTabs`
  - 剧集按线路懒加载并缓存；当前播放的线路+集在网格中高亮
- **播放器修复与增强（F06）**
  - 修复切换剧集后画面冻住：`AndroidView.factory` 只执行一次，PlayerView 仍持有已释放的旧播放器；补 `update` 后恢复
  - 全屏（横屏 + 隐藏系统栏，Activity 补 `configChanges` 避免旋转重建丢状态）
  - 锁屏（隐藏顶栏与手势，只留解锁按钮）
  - 双击右半区快进 10s、左半区后退 10s
- **播放器控制布局（F06）**
  - 全屏移到底部右侧、锁屏移到左侧边缘居中，与主流播放器一致
  - 顶栏只保留返回、标题、「线路 · 第 N 集」与线路/选集入口
- **播放器控制区（F06）**
  - 全屏改为四角括号图标（自绘，不引图标库）
  - 清晰度移到右下角并显示当前档位，顺序：清晰度 → 全屏
- **播放器控制层重做（F06）**
  - 关闭 PlayerView 自带控制器，控制层自绘：顶栏 + 底栏（进度条、上一集/播放暂停/下一集/清晰度/全屏）
  - 单击显隐、3.5s 自动隐藏；双击左/右 40% 快退/快进 10s，中间 20% 播放暂停，900ms 内连击累加
  - 暂停与全屏图标自绘，不引入图标库
- **播放器手势与图标（F06）**
  - 锁图标区分锁定（闭合）与解锁（锁梁倾斜）
  - 左半边上下滑调亮度、右半边调音量
  - 长按 400ms 2x 倍速、松手恢复
  - 「线路 / 选集」抽屉加高
- **首页体验与导航（F02/F14）**
  - 卡片白底 + 阴影、标题字号下调；item 的 tag 悬浮在封面左上角
  - 首页悬浮刷新按钮（当前地址重新取数）；标签点击后回首页
  - 左侧菜单抽屉：设置、引擎自检移入；顶栏站点按钮带 favicon
  - 去掉收藏/历史/标签标题里的计数
  - 新增日志云：配置 `LogMsgUtil` 输出在应用内可见
- **抽屉直接放设置（F14）**
  - `SettingsContent` 抽出，设置页与左侧抽屉共用同一份内容
  - 抽屉改为标准左侧抽屉（88% 宽、遮罩、滑入动画），去掉二级菜单
- **Web 地址与标题（F23/F05/F06）**
  - Web 管理列出全部局域网 IPv4 地址，点击复制
  - 图集阅读器与播放器标题单行展示，超长自动滚动
- **详情解析弹窗（F04）**
  - 点条目不再切中间页，在列表上直接弹出解析框；完成才按类型跳转，取消则停在列表
  - 弹窗宽 320dp，含条目名、已用秒数与整行取消按钮
- **修复（F02/F08/F06）**
  - 退出播放后残留全屏椭圆遮罩：日志胶囊形状取值错误，改为抽屉入口
  - 历史为空：旧数据在 demo 名下，新增一次性迁移到当前站点
  - 播放器接管硬件返回键，锁定时先解锁
- **首页刷新与标题（F02）**
  - 首页顶栏不再显示标签名
  - 刷新按钮移入 Scaffold 槽位，刷新时显示遮罩与 loading
- **历史按站点隔离（F08）**
  - 修复浏览记录仍写入固定 demo key 的问题，改为当前站点
  - 抽屉新增「清空本站历史」
- **筛选/排序面板（F03）**
  - 引擎解码 `getUrlReplace`，`adapterLoadUrl` 参与最终地址生成
  - 顶栏「筛选」按 schema 分组单选，切换后重新取页
- **实时调试台（F25）**
  - `/api/state`、`/api/logs`、`/api/debug/run` 三个接口
  - 控制台右侧抽屉：状态轮询、日志列表、脚本执行
- **人机校验交互（F29）**
  - 校验窗口（可见 WebView）+ 同一 host 单窗口 + 5 分钟超时
  - OkHttp 与 WebView 共用 Cookie，校验后自动重试原请求
  - 403 等直接拒绝时在窗口内显示原因，不再是白屏
- **白名单与图集（F28/F05）**
  - 白名单裸域名覆盖子域，修复"页面能开、图片全裂"
  - 图集切话回到顶部；图片兜底改为 WebView 取字节（base64）
- **代理规则（F28）**
  - 人机校验窗口与普通请求共用代理规则：白名单内直连，非白名单必须走代理，不得绕过
### Fixed

- **人机校验：校验窗口与「显示 webview」不是同一个 WebView，校验过了页面照样打不开（F29）**：Cloudflare 一类站点的挑战页会比对 UA 与 JS 侧指纹（`navigator.userAgentData` / Client Hints），原先的校验窗口是**另开**的 WebView（设备 UA），通过后再用 OkHttp（桌面 UA）重放原请求——凭证 `cf_clearance` 绑定 IP / UA / 浏览器指纹，换实例换通道等于没校验，现场就是「校验明明过了，主页刷新还是打不开」；右上角「显示 webview」显示的又是第三个页面，用户看不到自己刚校验的那一页。现在**校验就在取页窗口里做**：取页被挡 → 同一个窗口切设备 UA 重载 → 托管挑战通常 0.8~2 秒自动通过 → 校验后**原地读 DOM**，不再重放请求；只有需要人点时才把**同一个窗口**挂到 `ChallengeActivity` 上（「显示 webview」看到的就是校验页）。每个取页任务开始重置回桌面 UA，避免上一个站点的身份串味；同时修掉一个复用时序坑——窗口里还留着上一个站点的大页面时，DOM 就绪判定会在导航提交前把旧文档当成就绪，于是「取 shasha 却解析出 bad.news 的 HTML、列表 0 条」，现在就绪判定会核对 `location.href`。另：Cloudflare 保护来源在设备 UA 下只会返回**移动版**，桌面选择器一条都命中不了，所以把 `bedNews` 配置的 `getItems` 补了一段移动版选择器（`div.twi.hasMedia.link` + `video.my-videos[data-source]`，第一个标签取 `data-type` 以便 `getDetailInfo` 直接走播放）。决策与取证见 [ADR-0019](docs/02-architecture/adr/ADR-0019-challenge-in-fetch-window.md)，设计文档 §5.22 / §5.23 / §8.14、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.1 / §4.1.1、功能登记表 F29 已同步。验证（真机 emulator-5554，APK 0.1.35~0.1.39，`bad.news` 经代理）：修复前 `13:14:56 fetchHtml 403` → 校验窗口（设备 UA）11 秒自动通过 → `13:15:08 人机校验后仍被挡（挑战页）`，界面「没有更多了」；改成桌面 UA 的校验窗口则点「验证」后 `13:18:45 / 13:19:46` 连续两次 403 放弃。修复后 `13:35:27 验证页已通过（830ms, title=成人短视频精选…, body=4121）` → `设备 UA 挑战结果 len=273094` → `page items=25`，列表 25 张卡片带封面与标题（[g4-list](tmp/g4-list.png)），点开首条直接起播 `00:10 / 1:11:07`（[g6-player](tmp/g6-player.png)）；回归 `shasha` 48 条、`18comic` 80 条。**未验证**：需要人手点「验证」再点「我已完成」的那条分支（本轮挑战都在 1 秒内自动通过，没能造出手动样本）；`ChallengeGate` 单飞合并与后台通知的验收仍未做。站点适配技能补一条坑（[pitfalls](.dsh/skills/ghs-site-to-config/references/pitfalls.md) 第 30 条）：Cloudflare 保护的来源只能拿到移动版，getItems 要同时写移动版选择器，且移动版列表块的第一个 tag 必须是播放类型。
- **真机验证抓到两个 bug（JVM 侧测不出来）**
  - `QuickJsScriptEngine.eval` 把参数写反：封装签名是 `executeScript(script, name)`，写反后脚本内容变成 `"<eval>"`，报 `SyntaxError: unexpected token '<'`
  - `ScriptProbe` 用 `$('.item .title')` 命中两个元素，`helpElText` 拼接成 `AB`；改用 `.eq(0)` 并顺带覆盖 `eq`
- **宿主能力与列表页端到端**
  - `HttpScriptHost`（:core:script）：OkHttp 取页/请求 + 无头 WebView 执行页面脚本（加载→onPageFinished→求值→销毁，全程可诊断超时）
  - `ConfigEngine`（:core:engine）：把「配置 + HTML」映射为 `Item` / `Pagination` / `Tag`，丢弃缺 `jumpUrl` 的条目、保留占位标签、空 url 分页即禁用
  - instrumented test 增至 8 个：宿主能力 3 项 + 列表页端到端 1 项（本地 HTTP 服务，不访问外网）
- **详情页三条链路（图集 / 文本 / 视频）**
  - `ConfigEngine.detailInfo` / `contents` / `comicImages` / `textContent`：把 `async getDetailInfo` 等方法的返回值映射为 `DetailInfo` / `CContent` / `CComic` / `TextContent`
  - 文本正文：作者 `blocks` 优先，否则 `PlainTextToBlocks` 切分；`fullUrl` 优先、`isCurrent`/`quality`/`info` 全量保留
  - instrumented test 增至 13 个（新增详情 5 项）
- **本地仓库 `:core:data`（Room + KSP）**
  - 六张表按 `local-store.md` §3.2 落地：`app_setting` / `reading_progress` / `collect` / `viewed_history` / `search_history` / `config_unit`
  - `LocalRepository`：进度以 `itemUrl` 唯一且"旧时间戳不覆盖新进度"；设置按 `prefs`/`device` 隔离；收藏累加 `count`；历史 `trimHistory(keep)`；搜索历史按 `(configKey,value)` 去重
  - instrumented test 增至 22 个（新增仓库 9 项）
- **演示界面（列表 / 图集 / 文本 / 视频）**
  - 内置合成配置与样例页面（`assets/demo/`），解析链路与真实配置一致，完全离线
  - 列表两列卡片（封面占位/标题/标签/已读进度）、图集网格、文本块渲染、视频清晰度列表
  - 打开详情即写 `reading_progress` / `viewed_history`，返回列表显示"读到第 N / M 页"
  - 修复：主线程等待脚本结果会死锁（改为后台线程创建会话）；返回详情后的加载态卡死（改为回填缓存列表）；文本正文需取 `.html()` 才能保留换行与内嵌图片
- **阅读器内核**
  - 图集阅读器：横向翻页 + 页码指示 + 翻页回写 `chapterOffset`/`percent`，详情页提供"继续阅读 · 第 N 页"
  - 文本阅读器：块渲染 + 上一章/下一章（`prevUrl`/`nextUrl` 为空即禁用），切章回写 `chapterUrl`/`chapterIndex`
  - 阅读器整屏渲染，消除与列表共用外层 Scaffold 造成的双顶栏
- **图集目录与图片加载**
  - 图集阅读器新增目录（`getContents`）：底部弹层列出章节、当前页高亮、点击跳转
  - 图片改用 Coil 加载（图集页与文本图片块），加载中/失败均有占位，不出现破图
  - 演示配置补 `getContents` 与章节链接；在此之前目录恒为 0 项
- **收藏与历史**
  - 底部导航（首页/收藏/历史）；列表卡片心形按钮收藏/取消，状态来自 Room
  - 收藏页网格（可取消）、历史页单列（标题/类型/时间），均有空态提示
  - `ItemCodec`：条目 ↔ 仓库 `value` 列的 JSON 编解码
  - 修复：历史 payload 存成纯标题导致解码失败（恒 0 条）、切 tab 不重载、文本进度分母错误
- **搜索**
  - 顶栏搜索框 → `adapterSearchUrl(keyword)` → 取页 → `getItems` 解析 → 复用列表 UI
  - 结果页显示"「kw」的结果 · N 项"，可清除返回；不支持搜索时给出明确提示
  - `ConfigEngine.searchUrl()`：按 `adapterSearchUrl` 返回值判定，而非 `searchUrl` 字段
- **设置页**
  - 主题（跟随系统/浅色/深色）、字号（小/标准/大/特大）、阅读器默认模式、历史保留条数
  - `SettingsStore` 用 `StateFlow` 暴露状态并落到 `app_setting(prefs)`；主题与字号在 MaterialTheme 外层应用，全局立即生效
  - 字号缩放统一乘以整套 `Typography`，不逐个写死 sp
- **视频播放器（Media3 + HLS）**
  - ExoPlayer + PlayerView 承载在 Compose 中；清晰度行点击进入播放
  - 按进度续播，每 5 秒与退出时回写 `positionMs`/`durationMs`/`percent`
  - 播放失败显示错误码与地址（演示地址不可达时的预期表现）
- **HTTP 代理（F28）**
  - `ProxyRules` 单一判定点：启用→白名单直连、其余走代理；代理自身地址不自环；支持 `host:port` / `.example.com` / `*.example.com`
  - OkHttp 走 `RulesProxySelector`（逐请求判定），支持可选 Basic 认证；WebView 走 `ProxyController`（启用时按白名单 bypass，未启用显式直连）
  - 代理设置存 `app_setting(device)`（不随导出/同步），设置页新增"网络代理"分组；默认地址 `http://192.168.31.245:4000`
  - 新增 11 个 JVM 单测与 2 个 instrumented 测试（本地代理验证白名单直连/非白名单走代理）
- **Web 控制台 v0.1（F24）**
  - `web/console`：Vue 3 + Vite + Monaco 独立静态工程，可脱离 App 单独运行
  - 三栏界面：配置列表 / 源码编辑 / 校验面板；启用开关、新建、删除、Ctrl+S 保存
  - 智能提示来自注入的 `config-api.d.ts`（补全/hover/签名/诊断与规范同源）
  - 本地静态校验：缺必需方法、`key` 格式、体积上限、`net.request().on(...)` 旧写法
  - API 抽象为 `ConsoleApi`：当前 Mock（localStorage），接内置服务时替换为 HTTP 实现
  - Monaco 与 worker 全部按需 chunk：首屏 68.8kB，总量 9.35MB（见 `web-console.md` v1.5）
- **控制台断点（F24）**
  - 编辑器列改 `minmax(0, …)`，窄窗口下不再被两侧固定宽度挤成 0 宽
  - `<900px` 单栏堆叠，源码模式只读并提示改用桌面浏览器，与 `web-console.md` §2 一致
- **内置 Web 管理服务（F23）**
  - `/console` 提供控制台静态资源（SPA 回落），`/api` 提供配置 CRUD 与静态校验，`/healthz` 探活
  - 鉴权：`/api` 需 Bearer 或 Cookie，`/console/?t=` 换取 Cookie；无凭证 401
  - 配置存 `filesDir/configs/<key>.js` + `index.json`，首次运行播种内置示例
  - 设置页新增「Web 管理」（开关/端口/局域网访问/令牌重置）；这些参数不开放 API 修改
  - 控制台改由 `createApi()` 自动选择：`/console` 走 HTTP，独立开发仍用 Mock
- **App 读取配置目录（F23）**
  - 配置源码改由 `files/configs` 提供（`ReaderSession`），内置 assets 仅用于首次播种与兜底
  - 顶栏 ⋮ 可切换配置并记住选择（`prefs.currentConfig`）；删除后自动回退
  - `ReaderHost`：`demo.local` 走内置样例页面，其它域名走真实网络（含代理）
- **修复控制台保存/新建无效（F23）**
  - 根因：NanoHTTPD keep-alive 下未消费的请求体被当成下一个请求行，导致后续请求全部失败
  - `AdminServer` 改为每个请求先读完 body 再分发；401 分支同样消费
  - 控制台：保存/新建/删除失败时红字提示具体错误；删除增加二次确认弹窗
- **key 冲突的可操作处理（F24）**
  - 新增 `ApiError`（携带 status 与错误码），界面按 code 分支处理
  - 源码里改 key 后保存 → 弹窗提供「取消 / 改回当前 key / 另存为新 key」
  - PUT 404 回退 POST 改用状态码判断，不再依赖字符串匹配
- **配置热更新（F23）**
  - 服务端在配置增删改后通知 App，列表页立即重载；阅读中延迟到回到列表
  - ⋮ 菜单每次打开重新读取，新建/删除的配置即时可见
- **修复代理默认值被清空（F28）**
  - `ProxyStore.load` 不再用 `saved.isEmpty()` 判断首次使用，只认 `proxy_*` 键；此前 Web 管理的 `web_*` 键会把代理端点读成 null（实际变直连）
  - 解析失败页显示当前代理端点与白名单条数，并提示 `CONNECT` 失败的含义
- **真实配置接入（F28）**
  - 代理默认端口改为 `192.168.31.245:10808`（4000 是静态站，不是代理）
  - 修复 `item.type` 未回传导致 `getDetailInfo` 恒返回 null（详情永远转圈）
  - 详情失败不再被吞：显示错误原因与排查方向
  - 脚本 await 与 OkHttp 超时放宽（60s/90s）并开启重试
  - Coil 与 Media3 走同一代理规则（图片、视频与应用请求一致）
- **列表封面图（F02）**
  - `ItemCard` 用 Coil 加载 `coverImg`（3:4 Crop），为空或失败退回字母占位
  - 图片与视频均走同一代理链路；真实配置实测 24 项封面正常、视频可从进度续播
- **列表封面卡片（F02）**
  - 卡片改为封面 + 标题 + 星标 + 副标题；星标即收藏/取消
  - 单列（左图右文）/ 双列（上图下文）切换，选择对收藏、历史同样生效
  - 触底自动加载下一页（按 `pagination` 合并去重，到底显示"没有更多了"）
  - 收藏页、历史页统一使用同一卡片；历史副标题为浏览时间
- **标签页 / 分页条 / 视频直达播放**
  - 底栏新增"标签"：读取 `getTags` 渲染标签云，点击按该地址重载列表
  - 列表底部分页条：按 `pagination` 渲染页码、当前页高亮、点击跳转（与触底加载共存）
  - 卡片标题超长自动滚动（`basicMarquee`）
  - 视频：解析出地址后直接进播放器并续播；清晰度在播放器内切换（保留进度）；播放页整屏无底栏
- **站点与页码抽屉（F02/F03）**
  - 站点切换改为底部抽屉：搜索框 + 两列站点卡片，当前站点高亮打勾
  - 分页改为右上角页码按钮 + 选页抽屉，列表底部不再被分页条占位
  - 顶栏不再显示"列表 · N 项"；卡片去掉进度副标题，只留封面/标题/星标
- **卡片间距与站点图标**
  - 网格外边距 12→4dp、间距 12→6dp，封面明显变大；标题行压缩到最小
  - 站点抽屉图标读取配置 `favicon`，缺失/失败退回首字色块
- **图片阅读（F05/F12）**
  - 详情解析出 `image` 后直接进阅读器，按进度续看；单图显示 1/1，多图为 1/N
  - 取页失败自动重试一次；解析失败页提供「重试」按钮
  - 超时放宽：脚本 180s、OkHttp 读 120s / 调用 180s（代理下大页面可达 60s+）
- **图片清晰度切换（F05）**
  - 阅读器顶栏可切换「原图（fullUrl）/ 缩略图（url）」，仅当两者地址不同时显示
  - 默认原图；选择写入 `prefs.imageQuality` 并在下次进入时沿用
  - 原图加载失败自动回落展示图，避免整页空白
- **图片相邻页预加载（F05）**
  - 页码/清晰度变化时预取 current-1、+1、+2 三页，翻页不必等下载
  - 修复：单指横滑被缩放手势吞掉导致图片页无法翻页（改为双指或已放大才消费手势）
  - 原图失败自动回落展示图时不再弹提示
- **长按保存图片（F05）**
  - 看图长按保存当前页（按所选清晰度取地址），Toast 提示保存位置
  - API 29+ 走 MediaStore 写 `Pictures/GHS`（免权限）；26~28 退应用外部目录
  - 下载复用代理客户端，并带 Referer 避免图床 403
- **图集解码宽度上限（F05）**
  - `comicImgMaxWidth` 生效：支持 px / dp / vw / % / 纯数字(dp)，默认 1080px
  - 展示与预取请求都按上限解码，避免超长图整张解码
  - 新增扫描器单测覆盖字段抽取
- **剧集（F30）**
  - 新增三段式剧集流程：详情 → 分段（`analysis`）→ 集（`getAnalysisDetail`）→ 播放（`getAnalysisVideoDetail`）
  - 引擎兼容两个方法返回**对象或数组**（配置常见 `return [res]`）
  - 新增 `SeriesScreen`：分段列表 + 5 列集网格 + 「分段」返回
- **剧集播放打通（F30/F06）**
  - `text()` 可读取 `<script>` 内容（DataNode 回落），剧集从 ld+json 取播放地址成功
  - 播放器请求带 Referer 与浏览器 UA
  - 媒体 403 自动直连重试（视频 CDN 拦截代理出口 IP）
- **播放器与剧集续看（F06/F30）**
  - 控制条改用官方 `media3-ui` PlayerView（缓冲/拖动/倍速/字幕/自动隐藏），未引入第三方播放器
  - 播放器内可直接切换线路与选集，副标题显示「线路 · 第 N 集」
  - 剧集记录「线路 + 集 + 位置」，再次打开始终回到上次那一集，并提示「上次看到 mm:ss」（快进 / 从头）
  - 修复记历史时用空白进度覆盖已有记录的问题
- **播放器切换抽屉合并（F06/F30）**
  - 「线路」「选集」合并为一个抽屉，Tab 切换；线路为主 Tab，默认选中并标「当前」
  - 换线路后自动停在同一集；选集为 5 列网格，当前集高亮
- **线路 Tab 交互（F30）**
  - 每条线路一个 Tab（横向滚动），切 Tab 直接显示该线路剧集
  - 剧集详情页去掉「分段 → 集」两级跳转，与播放器抽屉共用 `LineEpisodeTabs`
  - 剧集按线路懒加载并缓存；当前播放的线路+集在网格中高亮
- **播放器修复与增强（F06）**
  - 修复切换剧集后画面冻住：`AndroidView.factory` 只执行一次，PlayerView 仍持有已释放的旧播放器；补 `update` 后恢复
  - 全屏（横屏 + 隐藏系统栏，Activity 补 `configChanges` 避免旋转重建丢状态）
  - 锁屏（隐藏顶栏与手势，只留解锁按钮）
  - 双击右半区快进 10s、左半区后退 10s
- **播放器控制布局（F06）**
  - 全屏移到底部右侧、锁屏移到左侧边缘居中，与主流播放器一致
  - 顶栏只保留返回、标题、「线路 · 第 N 集」与线路/选集入口
- **播放器控制区（F06）**
  - 全屏改为四角括号图标（自绘，不引图标库）
  - 清晰度移到右下角并显示当前档位，顺序：清晰度 → 全屏
- **播放器控制层重做（F06）**
  - 关闭 PlayerView 自带控制器，控制层自绘：顶栏 + 底栏（进度条、上一集/播放暂停/下一集/清晰度/全屏）
  - 单击显隐、3.5s 自动隐藏；双击左/右 40% 快退/快进 10s，中间 20% 播放暂停，900ms 内连击累加
  - 暂停与全屏图标自绘，不引入图标库
- **播放器手势与图标（F06）**
  - 锁图标区分锁定（闭合）与解锁（锁梁倾斜）
  - 左半边上下滑调亮度、右半边调音量
  - 长按 400ms 2x 倍速、松手恢复
  - 「线路 / 选集」抽屉加高
- **首页体验与导航（F02/F14）**
  - 卡片白底 + 阴影、标题字号下调；item 的 tag 悬浮在封面左上角
  - 首页悬浮刷新按钮（当前地址重新取数）；标签点击后回首页
  - 左侧菜单抽屉：设置、引擎自检移入；顶栏站点按钮带 favicon
  - 去掉收藏/历史/标签标题里的计数
  - 新增日志云：配置 `LogMsgUtil` 输出在应用内可见
- **抽屉直接放设置（F14）**
  - `SettingsContent` 抽出，设置页与左侧抽屉共用同一份内容
  - 抽屉改为标准左侧抽屉（88% 宽、遮罩、滑入动画），去掉二级菜单
- **Web 地址与标题（F23/F05/F06）**
  - Web 管理列出全部局域网 IPv4 地址，点击复制
  - 图集阅读器与播放器标题单行展示，超长自动滚动
- **详情解析弹窗（F04）**
  - 点条目不再切中间页，在列表上直接弹出解析框；完成才按类型跳转，取消则停在列表
  - 弹窗宽 320dp，含条目名、已用秒数与整行取消按钮
- **修复（F02/F08/F06）**
  - 退出播放后残留全屏椭圆遮罩：日志胶囊形状取值错误，改为抽屉入口
  - 历史为空：旧数据在 demo 名下，新增一次性迁移到当前站点
  - 播放器接管硬件返回键，锁定时先解锁
- **首页刷新与标题（F02）**
  - 首页顶栏不再显示标签名
  - 刷新按钮移入 Scaffold 槽位，刷新时显示遮罩与 loading
- **历史按站点隔离（F08）**
  - 修复浏览记录仍写入固定 demo key 的问题，改为当前站点
  - 抽屉新增「清空本站历史」
- **筛选/排序面板（F03）**
  - 引擎解码 `getUrlReplace`，`adapterLoadUrl` 参与最终地址生成
  - 顶栏「筛选」按 schema 分组单选，切换后重新取页
- **实时调试台（F25）**
  - `/api/state`、`/api/logs`、`/api/debug/run` 三个接口
  - 控制台右侧抽屉：状态轮询、日志列表、脚本执行
- **人机校验交互（F29）**
  - 校验窗口（可见 WebView）+ 同一 host 单窗口 + 5 分钟超时
  - OkHttp 与 WebView 共用 Cookie，校验后自动重试原请求
  - 403 等直接拒绝时在窗口内显示原因，不再是白屏
- **白名单与图集（F28/F05）**
  - 白名单裸域名覆盖子域，修复"页面能开、图片全裂"
  - 图集切话回到顶部；图片兜底改为 WebView 取字节（base64）
- **代理规则（F28）**
  - 人机校验窗口与普通请求共用代理规则：白名单内直连，非白名单必须走代理，不得绕过
### Fixed

- **人机校验：校验窗口与「显示 webview」不是同一个 WebView，校验过了页面照样打不开（F29）**：Cloudflare 一类站点的挑战页会比对 UA 与 JS 侧指纹（`navigator.userAgentData` / Client Hints），原先的校验窗口是**另开**的 WebView（设备 UA），通过后再用 OkHttp（桌面 UA）重放原请求——凭证 `cf_clearance` 绑定 IP / UA / 浏览器指纹，换实例换通道等于没校验，现场就是「校验明明过了，主页刷新还是打不开」；右上角「显示 webview」显示的又是第三个页面，用户看不到自己刚校验的那一页。现在**校验就在取页窗口里做**：取页被挡 → 同一个窗口切设备 UA 重载 → 托管挑战通常 0.8~2 秒自动通过 → 校验后**原地读 DOM**，不再重放请求；只有需要人点时才把**同一个窗口**挂到 `ChallengeActivity` 上（「显示 webview」看到的就是校验页）。每个取页任务开始重置回桌面 UA，避免上一个站点的身份串味；同时修掉一个复用时序坑——窗口里还留着上一个站点的大页面时，DOM 就绪判定会在导航提交前把旧文档当成就绪，于是「取 shasha 却解析出 bad.news 的 HTML、列表 0 条」，现在就绪判定会核对 `location.href`。另：Cloudflare 保护来源在设备 UA 下只会返回**移动版**，桌面选择器一条都命中不了，所以把 `bedNews` 配置的 `getItems` 补了一段移动版选择器（`div.twi.hasMedia.link` + `video.my-videos[data-source]`，第一个标签取 `data-type` 以便 `getDetailInfo` 直接走播放）。决策与取证见 [ADR-0019](docs/02-architecture/adr/ADR-0019-challenge-in-fetch-window.md)，设计文档 §5.22 / §5.23 / §8.14、[ui-implementation](docs/02-architecture/ui-implementation.md) §4.1 / §4.1.1、功能登记表 F29 已同步。验证（真机 emulator-5554，APK 0.1.35~0.1.39，`bad.news` 经代理）：修复前 `13:14:56 fetchHtml 403` → 校验窗口（设备 UA）11 秒自动通过 → `13:15:08 人机校验后仍被挡（挑战页）`，界面「没有更多了」；改成桌面 UA 的校验窗口则点「验证」后 `13:18:45 / 13:19:46` 连续两次 403 放弃。修复后 `13:35:27 验证页已通过（830ms, title=成人短视频精选…, body=4121）` → `设备 UA 挑战结果 len=273094` → `page items=25`，列表 25 张卡片带封面与标题（[g4-list](tmp/g4-list.png)），点开首条直接起播 `00:10 / 1:11:07`（[g6-player](tmp/g6-player.png)）；回归 `shasha` 48 条、`18comic` 80 条。**未验证**：需要人手点「验证」再点「我已完成」的那条分支（本轮挑战都在 1 秒内自动通过，没能造出手动样本）；`ChallengeGate` 单飞合并与后台通知的验收仍未做。站点适配技能补一条坑（[pitfalls](.dsh/skills/ghs-site-to-config/references/pitfalls.md) 第 30 条）：Cloudflare 保护的来源只能拿到移动版，getItems 要同时写移动版选择器，且移动版列表块的第一个 tag 必须是播放类型。
- **`config-spec` 的 `key` 正则过严**：原 `^[a-z0-9][a-z0-9_-]{1,31}$` 只允许小写，导致 3/5 份真实配置（`EHentai`、`91P`、`hentaiWord`）被判非法。已放宽为 `^[A-Za-z0-9][A-Za-z0-9_-]{1,31}$`，并在 `config-spec` §9.2 记为第 32 条核对记录。这是"实现回流文档"发现的**第一处规范缺陷**

### Changed

- **设计阶段收口：`design.md` 置为 `approved`（v3.0）**，开工闸门打开
- `AGENTS.md` §0 由「设计定稿期红线」改为「实施期规则」：允许写代码，但实现与设计冲突时**先改文档并记录**；新增 DoD 约束"不得提交无法构建/测试的代码"
- `AGENTS.md` §1 代码目录新增 `web/console/`
- `.gitignore` 新增 `.toolchain/`（便携工具链，不入库）
- 产品重定位为「配置驱动的内容容器」：配置决定内容来源、卡片形态、入口显隐、阅读器默认模式
- **配置编写能力进入 v1**：应用内置 HTTP 服务 + 浏览器编辑 + JSON 调试台（此前设想为应用内编辑器）
- 数据模型改为 `config_unit`（`config_json` + `script` 双段式）
- 术语统一：`WebConfig` → `ConfigUnit`、`webKey` → `configKey`、`站点规则` → `配置单元/来源`
- 内置服务统一承载三个出口：`/console`（管理界面）、`/api`（管理与调试）、`/engine`（引擎代理）
- 里程碑 M5 改为「配置与 Web 管理」、M6 改为「同步与打磨」
- 设计文档新增原则 P5「编辑与运行分离」与 D7/D8
- **明确配置面归属（设计文档 §2.6）**：需要键盘与大屏的放 Web 端，其余一律放应用端
- Web 服务端口 / 绑定地址 / 令牌重置改为**仅应用端**配置，API 不提供写接口
- WebDAV 地址 / 账号 / 密码 / 远端目录 / 冲突策略 / 自动同步改为**仅应用端**配置；移除 `PUT /api/webdav`，新增 `POST /api/webdav/resolve`；网页端只保留状态与动作
- 应用设置页新增「Web 管理」「同步」两个分组
- **新增文本内容类型**：`detailType = text`、可选方法 `getTextContent`、`TextContent`/`TextBlock` 模型、`render.textMode`
- **进度统一**：`comic_history` + `video_progress` 合并为 `reading_progress`（`kind` 区分 text/image/video）；接口 `/getCurrentContentUrl`、`/getSeriesCurrentContent`、`/updateCurrentComic` 收敛为 `/getReadingProgress`、`/updateReadingProgress`
- **本地仓库**成为唯一数据源：配置、偏好、进度、收藏、历史统一导出/导入/同步；设置以 `app_setting` 镜像双写
- F20 与 F26 的范围由「配置」扩展为「整个本地仓库」
- 设计文档新增原则 P6「本地仓库权威」与决策 D9
- **新增 HTTP 代理**：新增原则 D10 与 §8.13 通道设计；代理配置属 `device` 作用域不参与同步；代理变更后清空 HTML/图片缓存
- **代理能力全部进 v1**（ADR-0009）：内置转发代理提前，使「认证代理 + 无头 WebView」在 v1 可用；新增**白名单**作为唯一代理判定点（命中即直连，支持域名/子域/通配/CIDR/端口）；**未配置代理即直连**，代理为纯增量能力
- 设置页网络分组明确为 HTTP 代理（开关/地址/端口/认证/白名单/两通道状态/连通性检测），移除 SOCKS
- **新增人机校验通道**：`ChallengeDetector`（状态码 + 响应头 + HTML 特征 + `behavior.challengeMarkers`）、顶层 `ChallengeActivity`、同 host 单飞合并、Cookie 双向同步、优先 OkHttp 重试；挑战页不写缓存
- 新增运行时中断错误码 `E-CHALLENGE-001..004`（与配置校验错误区分：前者可重试）
- 调试 API 增加 `waitForChallenge` / `challengeTimeoutMs` 与事件 `challenge` / `challengeResolved`；Web 调试台新增等待态
- 本地仓库新增「凭据与 Cookie」类别：不导出、不同步、不可明文查看
- **移除远程服务模式**（Q8）：删除 `RemoteRepository`、WS 日志客户端、远程地址设置与 **F18 多服务端**（置 `dropped`）；"数据源模式"设置项消失
- **配置面归属按「阅读是 App 唯一主业」重划**（Q12）：日志（F15）、缓存治理（F16）、备份恢复（F20）、批量管理与同步动作全部移到 Web 端；App 设置页收敛为阅读显示、网络、来源、Web 管理、同步、更多引导、关于
- **正文接受任意 HTML**（Q13）：`getTextContent` 支持 `{ html }`，引擎白名单清洗（标签/属性/URL scheme）后统一转结构块，新增设计文档 §8.15
- **WebDAV 不走代理**（Q14）：独立 `OkHttpClient` + `Proxy.NO_PROXY`，不参与代理白名单判定
- Web 管理界面新增「诊断（日志与缓存）」与「备份与恢复」两块；§6.4 改为职责对照表
- **配置规范按 3 份既有配置查漏补缺（v1.5）**：新增 `inputWidth`、`ifWinExecCode`、§3.5 兼容字段；必需方法 6→7（补 `getUrlReplace`）；明确 `this` 绑定、第二参为 `cheerio`（含 `.load`）、`net.request` 仅 Promise 形态（旧事件式给 `E-CFG-030`）、`getHtml` 以 `hashString(url)` 广播取页进度、`Tag.url` 空值占位、`url`/`fullUrl` 语义、引擎不去重不排序、`adapterGetHtml` 完全接管取页
- GHS Select 补齐 `hasClass`、`toString`、属性等值选择器，并规定取值返回 `''` 而非 `undefined`
- UI 规范同步：标签空 url 占位与固定列网格、分页项按返回项渲染、图片条目 `fullUrl` 优先
- 内核 API 契约同步：`Tag.url` 空值语义、`Detail.url`/`fullUrl` 说明
- M0 出口标准新增「至少 2 份既有配置零改动跑通列表 + 详情」
- **补充事实说明（不新增范围）**：文本正文的实际形态是「纯文本 + 内嵌 `<img src>`」，除图片外没有别的 HTML 结构；因此正文解析的实现重点只有实体解码、换行分段、`<img>` 提取与 URL 校验，ADR-0012 的白名单作为防御性上限保留。仅更新 `design` §5.21/§8.15 与 `config-spec` §5 的表述，**未新增字段、解析器、渲染器或 ADR**
- **配置规范第二轮补齐（v1.6，图集类）**：新增 §4.2.1 `adapterImageCode` 完整契约（5 参 `imgSrc`/`extra`/`Md5`/`url`/`canvas`、异步回写、50ms 轮询、10s 超时）、页面上下文注入 `Md5` 与离屏 canvas；尺寸支持 `vw`/`%`；允许自定义成员方法（`this.xxx()`）；`ElementAttr` 键为 camelCase 值为真实属性名；`Item.author`、`CComic.info`（解图参数，区别于 `extra` 评论）、`CContent.time`、`Selection.toString()` 空集返回 `''`、日志单条 4KB 截断、分页项空 url 禁用；**修正搜索判定为看 `adapterSearchUrl` 返回值**（`searchUrl: ''` 不再等于不支持搜索）
- 图片管线接口变更：`imageUrl(url)` → 增加 `imageData(url, info)`，以 `EngineImage(url, info)` 作为 Coil 的 data，避免解图参数在 URL 传递中丢失
- M0 出口标准提高：至少 2 份既有配置零改动跑通，**其中 1 份必须含图集与解图**
- **Web 编辑器由 CodeMirror 换为 Monaco，并接入类型驱动的智能提示**（ADR-0014）：源码模式使用 Monaco + TypeScript 语言服务；注入 `config-api.d.ts` 后获得补全（19 个注入 API、7 必需/7 可选方法、`ElementAttr`/`ElementTypes` 枚举、配置字段、返回模型）、hover 文档、参数签名与诊断（含旧式 `net.request(...).on` 的 `@deprecated` 提示）；d.ts 是配置规范的派生物、不得反向修改；Monaco 本地打包禁止 CDN、仅源码模式按需加载、控制台产物上限 8MB；窄屏（<900px）源码模式降级为只读
- 新增 `config-spec` §8.1：编辑器智能提示的数据源与一致性约束

### Removed

- **F19 应用内配置编辑器**：编辑统一收敛到 Web 管理界面，编号作废不复用（`feature-registry.md` 保留 `dropped` 记录）
- 移除全部外部项目引用（名称、路径、包名、源码文件名、行数）
- 移除文档中与特定内容类型相关的表述

### Docs

- 新增 `docs/04-engineering/build.md`：便携工具链形态（JDK 21 / Gradle 8.9 解压在工作区）、必需环境变量（`GRADLE_USER_HOME` 必须指到工作区）、踩过的坑（native-platform.dll、截断 zip、执行策略、Truffle 的 AppData/user.home）与当前验证基线
- 新增 `docs/04-engineering/spike-script-runtime.md`：脚本运行时 spike 报告（6 项假设的验证结论、句柄式桥接协议、`user.home` 环境坑、未验证项）

- `AGENTS.md` §2.5「文档独立性」：禁止外部引用，提取的需求必须重写为本项目功能条目
- `AGENTS.md` §2.1 SSOT 清单新增四项：配置规范、Web 服务 API、Web 管理界面、UI 实现规范
- `AGENTS.md` §7 新增红线：禁止在应用内新增「配置编辑」能力
- `AGENTS.md` §7 新增红线：禁止把应用级设置（端口/绑定/令牌、WebDAV 凭证、开关类设置）暴露到 Web 端
- `AGENTS.md` §3 功能增删必改清单保持三处强制（design / registry / CHANGELOG）
- 编号说明：**ADR-0013 为废弃空号**（曾草拟后撤销、从未入库），按「编号永不复用」原则不再分配
