# TermuxFS

Android 12 及以上的 Termux 文件管理器与文本编辑器。文件、项目和编辑列表采用 Windows 11 资源管理器风格，明暗模式跟随系统。文本编辑器使用 Tokyo Night 暗色背景和 Obsidian Vivid 语法配色。文件浏览、分组和编辑器源自 [Termux-X-Dev](https://github.com/Marcus1337X/Termux-X-Dev/tree/6205638f6dc7ba3f746ee26d14e8457d42d9bf04)。

## 首次使用

先打开 Termux，完成 HOME 初始化。启动 TermuxFS，点击「授权 Termux 主目录」，从系统文件选择器侧栏选择 Termux，停留在根目录并允许读写。应用会在 HOME 下创建缺失的 project-storage 和 editor-storage。需要安装提供 com.termux.documents 接口的 Termux。

- **文件** 默认进入 HOME。底栏上层固定显示快捷操作，下层用于切换页面。长按快捷操作图标可查看用途。根目录左侧的房屋或手机图标用于切换存储。进入子目录后，房屋图标返回根目录，回转箭头返回上一级。首次切换需在系统设置中授予所有文件访问权限，Android 对部分目录仍有限制。长按可多选并执行文件操作。
- **项目** 根页面只展示项目文件夹。打开具体项目即可浏览和编辑其中的文件。单选项目目录后，点击「在终端中打开」可在该目录启动新的 Termux 会话。
- **编辑** 默认显示「全部」，在属性图标左侧显示所属分组，未归组时显示「未分组」。选择自定义分组可单独查看组内文件。点击底栏上层的文件夹管理分组，点击加号选择「添加」或「新建」。省略后缀会补全 .txt。分组按相对路径记录在应用本地。不同分组和未分组之间允许同名，重名副本存放在 editor-storage 下的隐藏目录中。同组重名才自动编号。取消分组或删除分组时，文件归入未分组，已有同名文件时自动编号。外部改名不会同步分组。

三个页面的加号均可选择「添加」或「新建」。添加时，点目录进入，点右侧圆圈勾选，跨目录和存储位置保留选择。目录选择器首页将「项目存储」排在首位。项目页和编辑页将文件页当前使用的存储排在最后。点击「项目存储」后才显示具体项目，进入项目后可选择子目录或文件。在项目根目录添加时只接受目录。编辑页仅允许勾选已识别的文本文件，确认时校验 UTF-8 内容和 4 MiB 大小限制，添加后归入当前分组。目录选择器内的加号仍直接新建目录。

默认复制并保留原件。双击确认按钮下方的红字切换为移动，再次双击取消。点击「确认」后，整批复制成功才开始删除原件。同时选中父目录与子项或复制到自身子目录时不会执行。项目工作目录本身只能复制。

新建、命名、复制、移动、添加、压缩和解压遇到同名项时自动编号，保留原件。编号写入实际名称，例如 X（1）.txt、X（2）.txt 和目录 X（1）。

单击 .apk 文件可直接打开系统安装程序，首次安装按系统提示允许 TermuxFS 安装未知应用。安装包临时存放在应用私有缓存，原文件保留在原目录。

单击 ZIP、JAR、TAR、TAR.GZ、TGZ 或 GZ 文件，确认压缩包名称，选择保存位置后解压。长按选中后，操作栏中的「压缩」始终用于创建 ZIP 文件。

单击 PDF 文件可只读预览。通过 [PdfiumAndroidKt](https://github.com/johngray1965/PdfiumAndroidKt) 绘制页面、印章批注和表单外观，不验证数字签名。上下滑动连续浏览，双指缩放，双击放大或复位。返回后再次打开同一路径的文件，会恢复上次阅读的页码。

停止输入 350 毫秒后自动搜索。搜索期间隐藏原目录内容。单击结果打开文件或目录。点空白处保留搜索，点「取消」或在空搜索框中再按一次退格退出搜索。点击悬浮栏或键盘上的搜索按钮可立即执行。文件和项目页按名称搜索当前目录及其下级目录，文件优先显示。编辑页可在当前分组或全部分组内搜索文件名和正文。

切到后台后，应用会在本机记录当前页面、目录、分组、视图和滚动位置。系统回收进程后，重新打开应用会尝试恢复这些位置。原目录不可用时逐级返回上级目录。搜索、勾选和操作弹窗不恢复。

正在编辑文本时，重新打开已保存的文件并恢复阅读位置和光标。预览会回到源文件。位置记录不保存正文，未保存的修改可能随进程回收而丢失。查看图片或视频时，恢复到当前文件，视频停在上次播放位置。

| 显示路径 | 实际位置 |
| --- | --- |
| /home | Termux 的 $HOME |
| /sdcard | 手机主共享存储 |
| /project-storage | $HOME/project-storage |
| /editor-storage | $HOME/editor-storage |

编辑器支持不超过 4 MiB 的 UTF-8 文本，自动保存默认关闭。保存会直接写入原文件。文件访问通过 Android 存储访问框架完成，无需 Root。符号链接不支持跟随。Termux 的目录提供器无法直接重命名，涉及 HOME 的移动和重命名会复制后删除原件，Unix 权限和时间戳可能改变。

## 图片与视频

列表和网格显示方形缩略图，视频封面标注时长。点按进入浅色查看页。左右滑动或点下方缩略图切换当前列表中的媒体，使用系统返回退出。图片放大后，滑动只移动画面。图片支持双击、双指缩放、拖动、旋转和复位，SVG 可进入源码编辑。视频可拖动进度条，按 10 秒前进或后退，离开前台自动暂停。旋转和缩放仅影响查看，不修改原文件。支持的格式和编解码器取决于设备，SVG 由 [AndroidSVG](https://github.com/BigBadaboom/androidsvg) 解析。

## Markdown 预览

在编辑器中打开 .md 或 .markdown 文件，点预览即可阅读当前内容，包括尚未保存的改动。点击底部「取消」返回编辑器。阅读进度按可见内容估算。

- 支持表格、任务列表、脚注、提示块、折叠内容、标题锚点和相对文档链接。单独一行写 `[TOC]` 可生成标题目录。点代码块右上角的「复制」可复制完整代码。
- 通过 `mermaid` 围栏绘制图表。通过 `math`、`tex`、`latex` 围栏或 `$$` 独立公式块渲染数学公式。使用内置 Mermaid Tiny 和 KaTeX 离线渲染，支持范围由这两个引擎决定。
- 本地图片按文档所在目录解析。仅点击「加载图片」后访问相应 HTTPS 图片地址，不跟随重定向。图片最大 8 MiB。点击网页或邮件链接会调用外部应用。
- Markdown 由 [commonmark-java](https://github.com/commonmark/commonmark-java) 和 [jsoup](https://jsoup.org/) 解析。预览采用原生排版，仅处理支持的 HTML 元素，不运行文档中的脚本。表情别名来自 [gemoji](https://github.com/github/gemoji)。

## 在终端中打开

此功能使用 [Termux RUN_COMMAND](https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent)。在 Termux 的 `~/.termux/termux.properties` 中设置 `allow-external-apps=true`，首次点击时授予 TermuxFS 运行命令权限。此权限允许应用以 Termux 身份执行命令，请仅授予可信应用。TermuxFS 启动默认登录程序，将项目的真实路径作为工作目录传入。

界面图标采用 [Fluent System Icons](https://github.com/microsoft/fluentui-system-icons)，遵循 [MIT 许可](app/src/main/assets/licenses/fluent-system-icons.txt)。

编辑器内置 [Maple Mono NF CN SemiBold](https://github.com/subframe7536/maple-font) 7.900 完整字体，遵循 [SIL Open Font License 1.1](app/src/main/assets/licenses/maple-mono.txt)。首次打开编辑器时解压到应用缓存，约占 19.7 MiB。

## 云端构建

在 GitHub Actions 的 Android 工作流中运行单元测试、构建并校验签名。下载 TermuxFS 构件并解压得到 TermuxFS.apk。签名使用仓库密钥 SIGNING_DATA 和 APK_PASSWORD。后续版本沿用相同签名，版本号由工作流运行编号生成。

手动运行 Android 12 device 工作流，输入成功的 Android 构建运行 ID，在模拟器上检查 Termux 授权、网格属性、目录导航、文本保存和深色模式。
