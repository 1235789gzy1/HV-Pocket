# HV Pocket

[English](README.md) | 简体中文

[HentaiVerse](https://hentaiverse.org) 的非官方原生 Android 客户端，基于 Kotlin、Jetpack Compose 与 Material 3 开发。客户端将游戏网页直接解析为原生界面，登录与交互验证通过内置 WebView 完成。

**Android 8.0+（API 26）** · **arm64-v8a** · **Kotlin + Jetpack Compose** · **[GPL-3.0 开源协议](LICENSE)**

[官方网站与教程](https://1235789gzy1.github.io/HV-Pocket/) · [下载发行版](https://github.com/1235789gzy1/HV-Pocket/releases) · [Telegram 频道](https://t.me/HV_Pocket) · [问题反馈](https://github.com/1235789gzy1/HV-Pocket/issues)

> 完整功能介绍、实机截图与动图、HV 教程以及版本更新日志请前往 [官方网站](https://1235789gzy1.github.io/HV-Pocket/) 或 [GitHub Releases](https://github.com/1235789gzy1/HV-Pocket/releases) 查看。

## 基础功能概览

- **战斗与自动化辅助**：原生战斗操控与长按连击、实时刷速与通讯延迟（ms）监测、伤害跳字、可视化积木式条件判断引擎、自定义快捷宏（支持防误触二次确认与分级振动）以及战斗结算收益统计。
- **角色与装备**：角色总览、人格切换、装备套装（品质与词缀语义分色、优秀度评分、属性比价）、物品库存与战斗快捷栏、能力、训练计划与 Hath 能力。
- **市场与设施**：道具店、交易市场与参考价、军械库（整理/修理/强化/魔符/属性融合规划）、雪花祭坛（原版 19 部位平铺选择 + 无双/传奇出货振动）、怪物实验室（每日礼物统计与批量加点）、莫古力邮局、彩票与货币交易。
- **多世界、网络与同步**：主世界与异世界无缝切换、后台遭遇战与训练提醒、原生双列横屏与相机式旋转、分流代理（仅 HV / 仅 EH / 全部）与自定义通讯地址、完整配置与历史记录的本地 / WebDAV 同步。

## 架构与目录结构

```text
app/src/main/java/com/hentaiverse/app/
├── core/          # 网络层（OkHttp / 分流代理 / Cookie）、持久化、汉化词典、公共 UI 与旋转适配
├── di/            # Hilt 依赖注入模块
├── feature/
│   ├── auth/      # 内置 WebView 登录与会话 Cookie 同步
│   ├── character/ # 角色总览、装备评分、物品库、能力、训练与 Hath 能力
│   ├── battle/    # 战斗解析、积木规则引擎、快捷宏、实时监测与结算统计
│   ├── bazaar/    # 道具店、市场、军械库、雪花祭坛、怪物实验室、邮局、彩票与货币交易
│   ├── news/      # 后台遭遇战 / 训练 / 公告监测与推送通知
│   └── settings/  # 偏好设置、代理与通讯地址、界面布局自定义、WebDAV 备份同步
└── navigation/    # Compose Navigation 路由与横竖屏自适应导航栏
docs/              # 官网静态站点（GitHub Pages + WebP 截图与动图）
```

客户端采用单一 `:app` 模块、按功能域划分的 MVVM 架构，核心技术栈包括 Hilt、Coroutines/StateFlow、OkHttp、Jsoup、Kotlinx Serialization、Room、DataStore 与 Coil 3。

## 本地构建与测试

环境要求：**JDK 21**、**Android SDK Platform 35**（`minSdk = 26`，`targetSdk = 35`）与仓库自带 Gradle Wrapper。

```bash
# Linux / macOS
./gradlew testDebugUnitTest assembleDebug assembleRelease

# Windows PowerShell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

Release 构建默认开启 R8 代码与资源压缩，目标架构为 `arm64-v8a`。仓库不包含私有签名证书；推送 `v*` 标签后由 GitHub Actions 自动完成构建、发布 GitHub Release 及可选 Telegram 推送。

## 免责声明

- **非官方与版权归属**：HV Pocket 为开源社区非官方第三方客户端，与 HentaiVerse 及 E-Hentai 官方无隶属、合作或背书关系；游戏名称、图标及网页内容版权均归原权利人所有。
- **游戏规则与合规边界**：客户端仅用于移动端界面适配与交互辅助，**不提供无人值守全自动挂机或自动破解/绕过谜语人（RiddleMaster）验证**。请遵守游戏官方服务条款，使用第三方客户端或自定义战斗规则产生的账号风险均由使用者自行承担。
- **本地数据与隐私**：登录会话（Cookie）、规则配置与战斗记录仅保存在用户设备本地（或用户自行配置的 WebDAV），项目不架设任何第三方账号收集或中转服务器。
- **按现状提供（AS-IS）**：本项目按「现状」免费开源提供，不对游戏网页改版引发的解析异常、规则误配或游戏内物品/货币损失承担责任。

---

HV Pocket · 与 Antigravity 共同打造。
