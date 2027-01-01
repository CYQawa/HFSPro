<p align="center">
  <img src = "app/src/main/res/drawable/icon.jpg" alt="ic_app_logo" width="128" height="128">
</p>

<h1 align="center">HFSPro</h1>

<p align="center">
  <strong>🎨 一个使用 Kotlin 与 Mochi Compose 重写的第三方好分数客户端</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License">
  <img src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/Mochi%20Compose-0.8.8-FF6B6B?style=flat-square" alt="Mochi Compose">
  <img src="https://img.shields.io/badge/Android-6.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android">
</p>

---

HFSPro 是一个为「好分数」平台开发的第三方、现代化、功能增强的 Android 客户端。它旨在提供比官方应用更清爽、更高效、更专注的体验。本项目是原 Java 版本 HFSPro 的 Kotlin 重写版本，使用 Mochi Compose 设计语言完全独立重写了整套界面，接口请求与原项目保持一致。

### 喵？

> **⚠️ 重要声明**
> 1. HFSPro 是一个非官方、第三方的客户端。
> 2. 开发目的： 方便,快捷,优雅的看成绩，不再用囊肿的好分数客户端
> 3. 数据安全： 所有登录、数据请求均直接与好分数官方服务器通信，仅存储本地 token 用于请求
> 4. 本项目的 Kotlin 版本使用 Mochi Compose 重新设计界面，与原 Java 版本保持相同的接口行为
> 5. 写的不好请见谅

## ✨ 主要特性

*   **😏 下面所有功能不需要好分数 VIP**

*   **🌙 纯净无广告**：移除官方应用中的广告和冗余内容
*   **🎨 现代化界面**：采用 Mochi Compose 设计语言，支持 Monet 动态取色与深浅色主题
*   **😏 查看排名**：好分数没删干净的排名接口😋查看排名消息，支持本地保存、下拉刷新与删除
*   **✍️ 查看所有考试**：可以查看所有过去的考试，支持输入考试 ID 与本地缓存
*   **🖊️ 答题卡绘制**：在答题卡上绘制出信息，支持全屏缩放预览、多选保存原图或标注图到相册
*   **📄 日志导出**：通过系统文件选择器（SAF）导出 logcat 与崩溃日志
*   **📦 应用更新**：检测 GitHub Releases 新版本并展示更新说明

## 🧱 技术栈

*   **语言**：Kotlin
*   **UI**：Jetpack Compose + Mochi Compose 0.8.8（Mochi Icons、Mochi Markdown）
*   **网络**：Retrofit 2 + OkHttp 4 + Gson
*   **本地存储**：SQLite（`HFSPro.db`，与原项目表结构一致）
*   **构建**：AGP 9.0.1、Kotlin 2.3.21、Gradle 9.1.0，compileSdk 36 / minSdk 23 / targetSdk 35

## 📥 下载与安装

下载 APK 文件

1. 前往本项目的 "Release" (https://github.com/CYQawa/HFSPro/releases) 页面。
2. 下载最新版本的 "HFSPro_xxx.apk" 文件。
3. 在 Android 设备上找到并点击该文件进行安装。
4. （如遇阻止）根据系统提示，开启“允许来自此来源的应用”安装权限。

## 🔨 构建

```bash
./gradlew :app:assembleRelease
```

Release 构建输出未签名的 APK（`app/build/outputs/apk/release/app-release-unsigned.apk`），可使用自己的 keystore 签名后安装：

```bash
apksigner sign --ks your-release.jks --out HFSPro-release.apk \
  app/build/outputs/apk/release/app-release-unsigned.apk
```

## 🚀 使用方法

1. 安装 HFSPro。
2. 打开应用，使用你的好分数账号登录（也支持手动输入 Token）。
3. 用吧

## ⚠️ 隐私声明

需要使用你的好分数账号密码登录获取 token，不存储账号密码，会在本地存储你的 token 用于请求。所有网络请求均与好分数官方 api 交互。

## 📄 License

本项目基于 [MIT License](LICENSE) 开源，版权归 CYQawa 所有。
