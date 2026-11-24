> **状态**：approved
> **版本**：v1.0
> **最后更新**：2026-11-24
> **取代/被取代**：无（部分取代 [ADR-0010](ADR-0010-challenge-top-activity.md) 决策 3、[ADR-0017](ADR-0017-webview-window-model.md) 的 `challenge` 窗口行）

# ADR-0019：人机校验在取页窗口内完成，校验后原地读页

## 状态

`approved`

## 背景

人机校验（F29）原先有三个环节：取页失败 → 弹**独立**校验窗口（`challenge` 窗口，设备 UA）→ 校验通过后**用 OkHttp 带 Cookie 重放**原请求。现场三处都不成立：

| 现象 | 原因 |
|---|---|
| 校验窗口里点完验证又刷新回验证页，一直不过 | 托管挑战会比对 UA 与 JS 侧指纹（`navigator.userAgentData` / Client Hints）。窗口若套桌面 UA，指纹是 Android 而 UA 声称 Windows，被判伪造 |
| 校验明明通过了，内容页还是 403 / 列表「没有更多了」 | 通行凭证（`cf_clearance` 一类）绑定 IP、UA 与浏览器指纹。校验在 A 窗口（设备 UA）完成，重放却在 OkHttp（桌面 UA）上，凭证对不上，等于没校验 |
| 右上角「显示 webview」看到的不是校验的那一页 | 校验窗口与取页窗口是两个实例，文档状态（挑战进度、跳转、表单）互不相通 |

取证（2026-11-24，来源 `bad.news`）：

```
# 旧路径：校验窗口（设备 UA）过了，OkHttp 重放仍被挡
13:15:08  人机校验完成，重试 https://bad.news/tag/porn
13:15:08  人机校验后仍被挡（挑战页） https://bad.news/tag/porn
13:15:08  fetchHtml done 12240ms

# 旧路径：改用桌面 UA 的校验窗口，点「验证」后 403 循环
13:18:45  challenge http 403 https://bad.news/tag/porn
13:19:46  challenge 连续 2 次 403，放弃本次校验

# 新路径：同一个取页窗口切设备 UA，830ms 自动通过，同窗口读回正文
13:35:27  验证页已通过（830ms, title=成人短视频精选…, body=4121）
13:35:27  设备 UA 挑战结果 len=273094
13:35:27  page items=25
```

## 备选方案

| 方案 | 可行性 | 问题 |
|---|---|---|
| A. 保持两个窗口，校验后仍用 OkHttp 重放 | ❌ | 凭证绑定 UA / 指纹，跨通道必废；「显示 webview」与校验页仍不一致 |
| B. 校验窗口与取页窗口共用一个实例，UA 全用桌面 | ❌ | Turnstile 判伪造，挑战永远不过（上方第三段取证） |
| C. **同一个取页窗口：挑战阶段切设备 UA，通过后原地读 DOM** | ✅ | 校验与显示天然同页；代价是 Cloudflare 保护来源只能拿到移动版页面 |
| D. 让用户去系统浏览器过校验再导入 Cookie | ❌ | 凭证绑定浏览器指纹，导入也不生效；交互成本高 |

## 决策

采用 **方案 C**：

1. **校验就在取页窗口里做**：`ChallengeActivity` 优先挂载 `WebWindows.FETCH` 那个实例（`reuseFetch=true`），只有拿不到取页窗口时（如图片兜底触发的校验）才临时新建 `challenge` 窗口。
2. **挑战阶段切设备 UA**：`WebWindow.setDesktopUserAgent(false)` 后重载同一个地址，让 UA、`userAgentData`、Client Hints 三者一致；普通取页仍是桌面 UA，**每个取页任务开始重置回桌面 UA**，避免上一个站点的身份污染下一个站点。
3. **校验后原地读页**：不再重放请求，直接 `document.documentElement.outerHTML`；`OkHttp` 重放只在取页窗口已失效时兜底。
4. **记住 host**：挑战过一次的 host 记在会话内，后续取页直接用设备 UA 加载，省掉一次注定失败的桌面身份加载。

## 理由

1. **凭证绑身份**：`cf_clearance` 与 IP / UA / 浏览器指纹绑定，跨实例、跨通道都无效——校验与取页必须是同一个实例、同一套标识。
2. **Cloudflare 的官方要求**：Turnstile 的 WebView 接入文档明确要求 UA 在整个挑战过程中保持一致，中途改变 UA 会让挑战失败。
3. **同一页面对用户也更好**：用户在看得到的那个页面上完成验证，验证完页面就在那里，不需要理解"为什么弹了第二个浏览器"。

## 后果

**正面**

- 校验与「显示 webview」是同一个 WebView，挑战进度、跳转、表单状态都在同一份文档里
- 托管挑战多数情况自动通过（实测 0.8~2 秒），用户不用点
- 校验后不再有"第二次请求"，少一次可能失败的往返

**负面 / 风险**

- **拿不到桌面版页面**：Cloudflare 保护来源在设备 UA 下返回移动版，配置若只写桌面选择器就会 0 条。这是站点侧指纹策略，应用无法绕过；配置需同时包含移动版结构（`getItems` 里加一段移动版选择器）
- 取页窗口的 UA 会在任务间切换，必须靠"每个任务重置"保证不串味
- 挑战期间窗口被校验窗口占用，别的任务取页会排队（`fetchLock`，最多等 15 秒）

## 相关

- 设计文档 §5.22（代理与 UA）、§5.23（F29）、§8.14（校验通道）
- [ADR-0010](ADR-0010-challenge-top-activity.md)（独立顶层 Activity 仍保留；「校验后优先 OkHttp 重试」被本 ADR 取代）
- [ADR-0017](ADR-0017-webview-window-model.md)（窗口模型不变；`challenge` 窗口改为兜底）
- [Cloudflare Turnstile：Mobile implementation](https://developers.cloudflare.com/turnstile/get-started/mobile-implementation/)（WebView 内 UA 必须保持一致）
