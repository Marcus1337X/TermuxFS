# TermuxFS

Android 12 及以上的 Termux 文件管理器与文本编辑器。文件、项目和编辑列表采用 Windows 11 资源管理器风格，明暗模式跟随系统。文本编辑器固定使用 Tokyo Night 暗色主题。文件浏览、分组和编辑器源自 [Termux-X-Dev](https://github.com/Marcus1337X/Termux-X-Dev/tree/6205638f6dc7ba3f746ee26d14e8457d42d9bf04)。

## 首次使用

先打开 Termux，完成 HOME 初始化。启动 TermuxFS，点击「授权 Termux 主目录」，从系统文件选择器侧栏选择 Termux，停留在根目录并允许读写。应用会在 HOME 下创建缺失的 project-storage 和 editor-storage。需要安装提供 com.termux.documents 接口的 Termux。

- **文件** 默认进入 HOME。点击列表右下角的箭头或向左滑动展开快捷操作，向右滑动收起，长按图标查看用途。根目录左侧的房屋或手机图标用于切换存储。进入子目录后，带上箭头的文件夹返回根目录，普通上箭头返回上一级。首次切换需在系统设置中授予所有文件访问权限，Android 对部分目录仍有限制。长按可多选并执行文件操作。
- **项目** 根页面只展示项目文件夹。打开具体项目即可浏览和编辑其中的文件。单选项目目录后，点击「在终端中打开」可在该目录启动新的 Termux 会话。
- **编辑** 默认显示「未分组」。展开快捷操作后，点击文件夹管理分组，点击加号创建文件。省略后缀会补全 .txt。分组按文件名记录在应用本地，删除分组保留文件。外部改名不会同步分组。

| 显示路径 | 实际位置 |
| --- | --- |
| /home | Termux 的 $HOME |
| /sdcard | 手机主共享存储 |
| /project-storage | $HOME/project-storage |
| /editor-storage | $HOME/editor-storage |

编辑器支持不超过 4 MiB 的 UTF-8 文本，默认停止输入 2 秒后自动保存。保存会直接写入原文件。文件访问通过 Android 存储访问框架完成，无需 Root。符号链接不支持跟随。Termux 的目录提供器无法直接重命名，涉及 HOME 的移动和重命名会复制后删除原件，Unix 权限和时间戳可能改变。

## 在终端中打开

此功能使用 [Termux RUN_COMMAND](https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent)。在 Termux 的 `~/.termux/termux.properties` 中设置 `allow-external-apps=true`，首次点击时授予 TermuxFS 运行命令权限。此权限允许应用以 Termux 身份执行命令，请仅授予可信应用。TermuxFS 启动默认登录程序，将项目的真实路径作为工作目录传入。

界面图标采用 [Fluent System Icons](https://github.com/microsoft/fluentui-system-icons)，遵循 [MIT 许可](app/src/main/assets/licenses/fluent-system-icons.txt)。

## 云端构建

在 GitHub Actions 的 Android 工作流中运行单元测试、构建并校验签名。下载 TermuxFS 构件并解压得到 TermuxFS.apk。签名使用仓库密钥 SIGNING_DATA 和 APK_PASSWORD。后续版本沿用相同签名，版本号由工作流运行编号生成。

手动运行 Android 12 device 工作流，输入成功的 Android 构建运行 ID，在模拟器上检查 Termux 授权、网格属性、目录导航、文本保存和深色模式。
