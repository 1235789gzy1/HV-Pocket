# HentaiverseApp

[English](README.md) | 简体中文

[HentaiVerse](https://hentaiverse.org) 的非官方原生 Android 客户端，使用 Kotlin、Jetpack Compose 和 Material 3 开发。客户端将游戏网页解析为原生界面，登录与交互验证通过内置 WebView 完成。

**当前版本：0.3.0-beta4** · **Android 15+（API 35）** · **arm64-v8a**

> **0.3.0-beta4 以修复为主。** 集中修复了一批严重缺陷：战斗规则的多动作无法串联、积木长按拖动排序失效、删除规则没有二次确认、军械库返回直接退出到大墟市之外、「全部」类别会弹回其他标签、比价只在单一类别下可见、切换装备套装后装备缓存不更新、结算表把战斗日志当成物品列出，以及多处消息未本地化。

[下载版本](https://github.com/1235789gzy1/HentaiverseAPP/releases) · [问题反馈](https://github.com/1235789gzy1/HentaiverseAPP/issues)

## 功能概览

### 角色
- 角色主页、装备与物品管理、能力、训练及 Hath Perks。
- 装备品质配色、词缀说明、筛选与属性比较，以及战斗物品槽位管理。
- 连续训练计划与完成通知，体力恢复和难度快捷操作。
- 主世界与异世界切换，异世界专属主题。
- 能力图标共享内存及磁盘缓存，减少页面切换时的重复下载。

### 战斗
- 原生战斗操作、敌人状态效果、技能书与物品面板、战斗日志及结算统计。
- 可视化条件判断引擎：组合条件、装备判断、状态与资源判断、目标过滤，并执行技能、物品、顺序动作及提醒。
- 快捷宏步骤编辑、长按排序、可选的已有增益跳过条件；默认“三长效饮剂”会在效果仍存在时刷新饮剂。
- 物品选择器与执行动作统一显示图标和名称；支持状态效果显示方式、全屏行为及界面布局设置。
- 战前检查、随机遭遇战监控与通知。

### 集市
- 物品商店、市场与参考价格、货币兑换、彩票追踪、莫古力邮件、雪花祭坛及怪物实验室。
- 军械库修理、强化、魔符和属性融合，并提供融合自动搭配规划。
- 邮件物品与装备附件、祭坛奖励汇总，以及结合库存的操作提示。

### 应用
- 英语与简体中文界面及游戏术语翻译。
- Material 3、浅色/深色主题和可选动态配色。
- WebView 登录与会话 Cookie 同步，游戏请求支持 HTTP/SOCKS 代理。
- 后台监控、版本更新检查及界面布局配置。

## Beta 3 主要更新

本版加入条件判断引擎与快捷宏、可配置战斗布局、更丰富的结算信息、货币兑换和 Hath Perks 页面；改进主页缓存、邮件及装备交互。新增 28 个矢量物品图标和统一名称模板，持久缓存能力图标，修复物品面板系统栏适配及饮剂刷新行为。

当前为测试版。使用前请核对规则与宏步骤；游戏网页变动和服务端状态可能影响解析及操作。反馈问题时请附复现步骤和脱敏日志，请勿上传账户 Cookie 或登录凭证。

## 安装与登录

1. 打开 [Releases](https://github.com/1235789gzy1/HentaiverseAPP/releases)，选择所需测试版。
2. Android 15+、ARM64 设备可直接安装 `app-debug.apk`，调试版包名为 `com.hentaiverse.app.debug`。
3. `app-release-unsigned.apk` 是经过优化的**未签名**发布包，安装前请自行签名，包名为 `com.hentaiverse.app`。
4. 覆盖升级要求包名与签名一致。本地和 GitHub CI 的调试签名可能不同，更换构建来源前请保留重要数据。

在内置 WebView 中完成登录和交互验证，客户端会自动同步会话 Cookie。应用中的代理设置作用于 OkHttp 游戏请求；登录 WebView 依照设备/WebView 网络配置，不会自动继承该代理。

## 构建与测试

准备 JDK 21（与 CI 一致）、Android SDK Platform 35，并使用仓库内 Gradle Wrapper。JVM 字节码目标为 Java 17。在本地 `local.properties` 配置 `sdk.dir`，或设置 Android SDK 环境变量。

```bash
# Linux / macOS
./gradlew testDebugUnitTest assembleDebug assembleRelease

# Windows PowerShell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

产物位置：
- 调试安装包：`app/build/outputs/apk/debug/app-debug.apk`
- 未签名发布包：`app/build/outputs/apk/release/app-release-unsigned.apk`
- 单元测试报告：`app/build/reports/tests/testDebugUnitTest/index.html`

发布构建启用代码与资源压缩。仓库不包含私有发布签名密钥。

## 项目结构

```text
app/src/main/java/com/hentaiverse/app/
├── core/          # 网络、持久化、词典与公共界面组件
├── di/            # Hilt 依赖注入
├── feature/
│   ├── auth/      # 登录与会话导入
│   ├── character/ # 主页、物品、装备、能力与训练
│   ├── battle/    # 解析、规则、快捷宏、战斗界面与统计
│   ├── bazaar/    # 商店、市场、军械库、邮件及其他设施
│   ├── news/      # 后台监控与通知
│   └── settings/  # 偏好与布局配置
└── navigation/    # 路由与导航
```

项目采用单一 `:app` 模块、按功能组织的 MVVM 风格，使用 Hilt、Coroutines/StateFlow、OkHttp、Jsoup、Kotlinx Serialization、Room、DataStore 和 Coil 3。参考网页、抓包数据及本地工具不纳入版本控制。

## 持续集成与发布

推送至 `main`/`master` 分支及目标为这些分支的拉取请求会触发 GitHub Actions，执行单元测试并构建调试 APK、未签名发布 APK。推送 `v*` 标签还会自动创建 GitHub Release 并上传安装包。包含 `beta`、`alpha` 或 `rc` 的标签自动标记为预发布。

HentaiverseApp 为社区项目，与 HentaiVerse 或 E-Hentai 无隶属关系。
