<p align="center">
  <img src="docs/images/hero_banner.jpg" alt="MediaSieve Banner" width="100%" />
</p>

<h1 align="center">媒筛 MediaSieve</h1>

<p align="center">
  <strong>专为大批量混杂图片与视频目录打造的离线智能整理 Android App</strong>
</p>

<p align="center">
  <a href="https://github.com/UID000000001/MediaSieve/releases">
    <img src="https://img.shields.io/github/v/release/UID000000001/MediaSieve?style=flat-square&color=3B82F6" alt="Latest Release" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-10B981?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7C3AED?style=flat-square" alt="Kotlin Compose" />
  <img src="https://img.shields.io/badge/AI-ML%20Kit%20Offline-F59E0B?style=flat-square" alt="Offline ML Kit" />
</p>

---

## 解决什么痛点？

当手机里的 `Download`、`Pictures`、`微信图片`、`QQ图片`、`Telegram` 等文件夹混杂着成千上万张**实拍照片、壁纸、截图、表情包、二次元插画、私密收藏、拍摄视频、下载短视频和动漫剧集**——名称不一、来源不一、体积与时长各异时，系统相册逐张翻找效率极低。

**媒筛（MediaSieve）** 结合**毫秒级元数据智能分桶 + 端侧离线 AI 识别 + 跨文件夹高速移/复 + 全屏极速精分流水线**，让你在几分钟内把数千个混杂媒体整理得井井有条。

## 界面与功能预览

<p align="center">
  <img src="docs/images/ui_showcase.jpg" alt="MediaSieve UI Showcase" width="100%" />
</p>

---

## 核心功能亮点

### 1. 常用目录固定 & 跨文件夹直接移动/复制
- **首页目录固定（Pinned Folders）**：在「浏览手机存储选择任意文件夹」时可直接勾选**同时固定到首页**，也可在最近整理、常见目录或整理页顶栏一键固定，常驻首页不被最近记录顶走。
- **任意跨文件夹移动与复制**：支持在批量网格和全屏精分模式下，直接把图片或视频**移动或复制**到任意相册/存储目录（例如从 `微信图片` 直接移动或复制到 `QQ图片`），自动保留文件修改时间并同步通知系统相册，且完整支持一键撤销。

### 2. 双模式极速整理工作流
- **智能预筛 + 批量网格（Mode A）**：
  - 自动读取分辨率、长宽比、EXIF 相机型号、GIF / 动图 WebP 头与视频时长，智能分桶为 9 大类：**实拍照片 / 屏幕截图 / 高清壁纸 / 表情包动图 / 二次元插画 / 拍摄视频 / 动漫长剧集 / 下载短视频 / 其他下载图**。
  - 支持按媒体类型、方向比例、画质档位、文件体积、视频时长（含 15–35 分钟番剧档）、EXIF、AI 特征及多关键词/正则（如 `pixiv|twitter`、`/regex/`）多维组合筛选，一键**全选当前结果 → 批量归类或跨目录转移**。
- **极速全屏精分（Mode B）**：
  - 提前预加载后 3 张图片，支持双指缩放与动图播放；视频内置 **Media3 ExoPlayer** 静音循环播放与 `-10s / +10s / +30s` 极速跳帧预览。
  - 底部双排自定义快捷分类槽一键秒分，并支持切换**四向快划手势模式**与随时**单步/整批撤销**。

### 3. 本地端侧 AI 辅助识别（100% 离线）
- 内置离线打包的 Google ML Kit 模型，所有推理均在本机离线完成，结果持久化缓存于本地 Room 数据库：
  - **图像标签识别**：辅助识别绘画/二次元风、风景壁纸感、疑似敏感提示。
  - **人脸检测**：辅助区分实拍人像与非人像图。
  - **中英文 OCR 文字识别**：精准筛出多文字聊天记录截图与带字表情包。

### 4. 外观、浅/深色模式与自定义背景智能取色
- 完整支持**浅色模式 / 深色模式 / 跟随系统 / 按背景自动适配**，首页顶栏一键日夜切换。
- 内置 8 套精选莫奈和谐配色；支持导入任意自定义背景图（安全拷贝至应用私有目录，移动原图不失效），使用 **AndroidX Palette** 自动提取最多 6 组主题色，并根据背景明暗度自动优化浅深色模式与防反差保护遮罩，支持微调**遮罩强度、模糊度与卡片毛玻璃不透明度**。

### 5. 隐私保护、防社死与双重忘记密码找回
- **自动 `.nomedia` 管理**：按分类目录独立一键写入/移除 `.nomedia`（默认给表情包、私密收藏及回收站开启，防止污染系统相册）。
- **一键防社死模糊**：顶部随时遮罩模糊，全屏模式下**按住画面临时预览，松手立刻隐藏**；支持敏感分类名称伪装与 `FLAG_SECURE` 防截屏/后台防偷窥。
- **双重忘记密码找回（可同时配置，完成任一均可找回）**：
  - **方式一**：调用手机原生系统锁屏凭证（锁屏密码 / 图案 / 指纹 / 面部）验证重置。
  - **方式二**：自定义密保问题 + 12 位备用恢复码（加盐 SHA-256 哈希存储）。
  - 找回重置密码**无需清除应用数据**，所有分类、固定目录、回收站与 AI 缓存完整保留。

### 6. 安全防误删、应用内更新检测与法律合规
- **待删除回收站**：标记删除的文件先移入隐藏目录 `.MediaSieve_Trash`，随时单张/全部原路还原或确认清空。
- **应用内更新检测**：在「关于媒筛」页支持一键检测 GitHub Releases 新版本并直达 APK 下载，同时内置项目地址、作者首页以及完整的《用户服务协议》《隐私政策》与《重要免责声明》。

---

## 下载与编译

### 直接安装 APK
前往 [GitHub Releases](https://github.com/UID000000001/MediaSieve/releases) 下载最新版本的 `MediaSieve-vX.Y.Z-debug.apk`（支持 Android 8.0+ / API 26+）。

### 本地从源码构建
```bash
# 运行全部单元测试
./gradlew testDebugUnitTest

# 编译 Debug APK
./gradlew assembleDebug
```
编译产物路径：`app/build/outputs/apk/debug/app-debug.apk`

---

## 作者与免责提示

- **作者主页**：[UID000000001](https://github.com/UID000000001)
- **项目仓库**：[UID000000001/MediaSieve](https://github.com/UID000000001/MediaSieve)
- **免责声明**：本软件为纯本地离线中立文件整理工具，按「现状（AS-IS）」提供；请务必在整理或删除重要文件前自行做好备份。`.nomedia` 与应用锁仅用于日常防误看，不对原文件进行磁盘级加密。完整《用户服务协议》《隐私政策》与《重要免责声明》请见应用内「关于媒筛」页面。
