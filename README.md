<p align="left">
  <img src="docs/icon-rayline.svg" width="76" height="76" alt="折光归序 Rayline 图标" />
</p>

# 折光归序 · Rayline

<p>
  <a href="https://github.com/UID000000001/Rayline/releases">
    <img src="https://img.shields.io/github/v/release/UID000000001/Rayline?style=flat-square&color=0EA5E9" alt="Latest Release" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-10B981?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Windows-10%2F11%20(x64%20Tauri%202)-0284C7?style=flat-square" alt="Windows Desktop" />
  <img src="https://img.shields.io/badge/Kotlin%20%2B%20Rust-Offline%20First-6366F1?style=flat-square" alt="Kotlin and Rust" />
</p>

**折光归序（Rayline）**（原名 *媒筛 MediaSieve*）是一款专为「成千上万张照片、壁纸、截图、表情包、二次元插画、私密收藏、拍摄视频、下载短视频和动漫剧集全部混杂在同一个文件夹」的高痛点场景打造的**纯本地离线媒体分类整理工具**，现已同时提供 **Android 手机版** 与 **Windows 电脑版**。

---

## 核心功能（Android + Windows 同步支持）

### 1. 常用目录固定、已有文件夹一键绑定 & 跨文件夹移动/复制
- **已有文件夹直接设为分类目标（双端同步）**：
  - **批量导入已有目录**：自动发现设备已有媒体文件夹，或选择一个父目录批量勾选导入所有一级子文件夹，自动命名、识别 `.nomedia` 并分配桌面快捷键。
  - **卡片快速「换目录」与迁移提示**：每张分类卡片均可一键换绑到已有文件夹；若旧目录已有文件，自动弹出「仅更换后续目标」或「一并迁移 (N 项)」且支持整批撤销。
  - **随处一键「设为分类目标」**：首页已固定/最近/系统目录卡片、文件夹选择器以及工作区顶栏均可一键把当前目录设为分类目标。
  - **目录状态徽章 + 一键清理空默认分类**：实时展示 `已有 · N 项` / `空目录` / `未创建`，支持安全移除未使用的空默认预设分类（绝不删除磁盘文件），并可自定义「新建分类默认总目录」。
- **常用目录固定（Pinned Folders）**：任意浏览本地磁盘/手机存储目录并一键固定至首页/侧边栏，常驻不被最近记录顶走。
- **任意跨文件夹移动与复制**：支持在批量网格和全屏精分模式下，直接把图片或视频**移动或复制**到任意目标目录（例如从 `微信图片` 直接移动或复制到 `QQ图片`），完整保留文件原始修改时间（mtime），支持同名自动重命名与整批一键撤销。

### 2. 双引擎离线识别（像素视觉特征 + 本地 AI 模型，双端全覆盖）
- **本地像素视觉特征分析（Android + Windows 同步支持）**：零模型依赖、毫秒级离线计算色彩饱和度、色块平坦度、边缘线条密度、水平文字行峰值与肤色占比，快速辅助分辨二次元插画、聊天截图与实拍照片。
- **Android 手机端本地 AI**：内置 **Google ML Kit 离线模型**（图像标签、人脸检测、中英文 OCR），与像素视觉特征双引擎融合，支持单独触发「仅视觉特征分析」或「AI 模型 + 视觉特征融合分析」。
- **Windows 电脑端四层本地离线 AI 套件（零外网、零额外 C++ DLL）**：
  - **Layer 0 · 离线视觉特征**：完整保留原有纯 Rust 毫秒级视觉特征分析；
  - **Layer 1 · Windows 原生离线 OCR**：调用 Windows 10/11 系统内置 WinRT OCR 引擎精准识别中英文截图文字；
  - **Layer 2 · 内置纯 Rust ONNX 神经网络**：随包内置 `YuNet` 离线人脸检测（228 KB）与 `MobileNetV2` 1000 类图像语义标签（13.5 MB）；
  - **Layer 3 · 可选扩展与自定义 ONNX**：支持在「AI 与视觉引擎」内一键下载并校验 SHA-256 的二次元/实拍辨别、敏感度分级扩展包（支持国内镜像 `hf-mirror.com`），也可导入用户自己的 `.onnx` + 标签文件；
  - **Layer 4 · 本机视觉大模型 API**：可选对接本机 Ollama / LM Studio / OpenAI 兼容视觉大模型（如 Qwen2.5-VL、MiniCPM-V），按现有分类列表直接给出精准归类建议与摘要。

### 3. 双模式极速整理工作流
- **智能预筛 + 批量网格（Mode A）**：
  - 自动解析分辨率、长宽比、EXIF 相机型号、GIF / 动图 WebP 与视频时长，智能分桶为 9 大类：**实拍照片 / 屏幕截图 / 高清壁纸 / 表情包动图 / 二次元插画 / 拍摄视频 / 动漫长剧集 / 下载短视频 / 其他下载图**。
  - 支持按媒体类型、方向比例、分辨率、视频时长（含 15–40 分钟番剧档）、EXIF、AI/视觉特征及多关键词/正则（如 `pixiv|twitter`、`/regex/`）多维组合筛选，一键**全选 / 取消全选 / 反选 → 批量归类或跨目录转移**。
- **极速全屏精分（Mode B）**：
  - 提前预加载后 3 张图片，支持 1:1 跟手缩放拖拽与视频循环快进预览（`-10s / +10s / +30s`）。
  - **安卓端**：底部双排自定义快捷分类槽 + 四向快划手势分类。
  - **Windows 电脑端键盘极速分拣**：
    - `1`–`9` / `0`：一键移至对应分类
    - `←` / `→`：切换上/下一张（开启「四向键分类」后支持方向键 / `WASD` 四向直分）
    - `滚轮` / `F`：平滑缩放，双击还原
    - `B`：老板键一键防社死模糊（精分模式按住 `Space` 或鼠标临时偷看）
    - `M`：跨目录移动/复制 · `Delete`：安全回收站 · `Ctrl+Z`：整批撤销

### 4. 隐私保护、防社死与双重忘记密码找回
- **独立 `.nomedia` 管理 & 一键防社死模糊**：支持敏感分类名称伪装、安全回收站（随时原路还原或清空）及 4 位加盐 SHA-256 隐私密码锁。
- **双重忘记密码找回（可同时配置，完成任一均可无损重置密码）**：
  - 安卓端支持「系统锁屏凭证」+「密保问题 / 12 位备用恢复码」；
  - 电脑端支持「密保问题」+「12 位备用恢复码」。

### 5. 外观、浅/深色模式与自定义背景智能取色
- 完整支持**浅色模式 / 深色模式 / 跟随系统 / 按背景自动适配**；导入任意背景图后自动提取多组和谐主题色，并支持实时调节遮罩强度、背景模糊度与卡片毛玻璃不透明度。

---

## 下载安装

前往 [GitHub Releases](https://github.com/UID000000001/Rayline/releases) 下载对应平台安装包：

- **Android 手机版**：`Rayline-vX.Y.Z.apk`（Android 8.0+ / API 26+；固定正式签名，从 `v1.2.1` 起均支持直接覆盖升级）
- **Windows 安装版**：`Rayline-vX.Y.Z-windows-x64-setup.exe`（Windows 10/11 64 位，内置中文安装向导与内置离线 ONNX 模型）
- **Windows 免安装便携版**：`Rayline-vX.Y.Z-windows-x64-portable.zip`（解压后双击 `Rayline.exe` 即可运行，内置 `portable.flag` 与 `models/` 离线模型，所有数据与配置随身保存在同级 `rayline-data` 目录中）

---

## 本地从源码构建

### Android 版（根目录）
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

### Windows / 桌面版（`desktop/` 目录）
```bash
cd desktop
npm ci
npm run build
cargo test --manifest-path src-tauri/Cargo.toml
npx tauri build --bundles nsis
```

---

## 作者与免责提示

- **作者主页**：[UID000000001](https://github.com/UID000000001)
- **项目仓库**：[UID000000001/Rayline](https://github.com/UID000000001/Rayline)
- **免责声明**：本软件为纯本地离线中立文件整理工具，按「现状（AS-IS）」提供；请务必在整理或删除重要文件前自行做好备份。模糊遮罩与密码锁仅用于日常防误看，不对原文件进行磁盘级加密。完整《用户服务协议》《隐私政策》与《重要免责声明》请见应用内「关于折光归序」页面。
