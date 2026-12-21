from pathlib import Path
from os import getenv
from subprocess import run
from subprocess import check_output
from time import sleep
import re
import xml.etree.ElementTree as ET

out = Path("results")
out.mkdir()


def adb(*args):
    return check_output(["adb", *args])


def shell(*args):
    return adb("shell", *args).decode().strip()


def snapshot(name):
    (out / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))


def find(*labels, tap=False, hold=False):
    for _ in range(6):
        sleep(0.7)
        raw = shell("uiautomator", "dump", "/sdcard/view.xml")
        if "dumped" not in raw:
            continue
        xml = shell("cat", "/sdcard/view.xml")
        (out / "view.xml").write_text(xml)
        nodes = ET.fromstring(xml).iter("node")
        for node in nodes:
            attrs = node.attrib
            if any(attrs[key].casefold() in labels for key in ("text", "content-desc", "resource-id")):
                if tap or hold:
                    x, y, right, bottom = map(int, re.findall(r"\d+", attrs["bounds"]))
                    point = str((x + right) // 2), str((y + bottom) // 2)
                    if hold:
                        shell("input", "swipe", *point, *point, "850")
                    else:
                        shell("input", "tap", *point)
                print("Found", labels, flush=True)
                return
    raise AssertionError(labels)


def check_dock(left=None, middle=None):
    keys = (left, middle, "新建", "文件", "项目", "编辑")
    positions = {}
    nodes = list(ET.parse(out / "view.xml").iter("node"))
    width = max(int(re.findall(r"\d+", node.get("bounds"))[2]) for node in nodes)
    for node in nodes:
        name = node.get("text") or node.get("content-desc")
        if name in keys and name:
            if name in keys[:3]:
                assert not node.get("text"), name
            x, y, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
            positions[name] = max(positions.get(name, (0, 0)), ((y + bottom) // 2, (x + right) // 2))
    actions = [key for key in keys[:3] if key]
    for index, key in enumerate(actions):
        y, x = positions[key]
        expected_x = width * (index + 0.5) / len(actions)
        assert y < positions["项目"][0] and abs(x - expected_x) < 8, positions
    centers = [positions[key][1] for key in keys[3:]]
    assert abs(centers[1] - width / 2) < 8, centers
    assert abs(centers[0] + centers[2] - width) < 8, centers
    assert abs(centers[2] - centers[0] - 2 * width / 3) < 8, centers
    return positions["项目"]


def click(*labels):
    find(*labels, tap=True)


def termux(*args):
    return shell("run-as", "com.termux", *args)


def preview_button():
    buttons = []
    for node in ET.parse(out / "view.xml").iter("node"):
        if node.get("clickable") == "true":
            x, y, r, b = map(int, re.findall(r"\d+", node.get("bounds")))
            buttons.append(((y + b) // 2, (x + r) // 2))
    y = max(row for row, col in buttons)
    x = sorted(col for row, col in buttons if row == y)[1]
    return x, y


def large_html():
    import base64
    import json
    import random
    import struct
    import zlib

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    rng = random.Random(42)
    images = []
    for _ in range(8):
        pixels = b"".join(b"\x00" + rng.randbytes(720) for _ in range(240))
        png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 240, 240, 8, 2, 0, 0, 0))
        png += chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b"")
        images.append("data:image/png;base64," + base64.b64encode(png).decode())
    start = """<!doctype html><html lang="zh-CN"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<style>
:root{background:#f7f8fa}
html,body{margin:0;height:100%;overflow:hidden}
#deck{height:100%;height:100dvh}
main{display:flex;height:100%;justify-content:center}
section{display:flex;flex:1;flex-direction:column;overflow:hidden;isolation:isolate}
#items{overflow:auto;min-height:0}
button{display:flex;align-items:center;width:100%;gap:16px;height:70px}
img{width:48px;height:48px;object-fit:cover}
</style></head><body>
<svg style="position:absolute;width:0;height:0"><defs><symbol id="icon" viewBox="0 0 20 20"><circle cx="10" cy="10" r="9"/></symbol></defs></svg>
<div id="deck"><main><section>
<h2 id="status">文件</h2><div id="items"></div>
</section><section style="display:none"><video preload="metadata"></video></section></main></div>
<script>const images=""" + json.dumps(images) + ";const media='data:video/mp4;base64,"
    end = """';
const list = document.getElementById('items')
list.innerHTML = images.map((src,i) => '<button><img src="' + src + '">图片 ' + i + '<svg width="20" height="20"><use href="#icon"/></svg></button>').join('')
window.onload = () => requestAnimationFrame(() => requestAnimationFrame(() => {
    if (list.clientHeight > 0 && document.images.length === 8 &&
        [...document.images].every(i => i.naturalWidth === 240) && media.length > 1400000)
        document.getElementById('status').textContent = 'Ready ' + Date.now();
}));
</script></body></html>"""
    size = len((start + end).encode())
    return (start + "A" * (3370240 - size) + end).encode()


def html_preview():
    click("preview.html")
    sleep(2)
    find("preview.html")
    x, y = preview_button()
    for name in ("open", "refresh"):
        start = shell(f"date +%s%N; input tap {x} {y}").splitlines()[0]
        print("Started", name, start, flush=True)
        for _ in range(6):
            sleep(1)
            shell("uiautomator", "dump", "/sdcard/view.xml")
            xml = shell("cat", "/sdcard/view.xml")
            match = re.search(r"Ready (\d+)", xml)
            if match:
                break
        snapshot(name)
        assert match, name
        if start.isdigit() and len(start) == 19:
            print(name, "ready ms", int(match[1]) - int(start) // 1000000, flush=True)
        for node in ET.fromstring(xml).iter("node"):
            if node.get("text") == "刷新":
                left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                x, y = (left + right) // 2, (top + bottom) // 2
                break
        else:
            raise AssertionError("刷新")
    click("取消")
    find("preview.html")
    snapshot("returned")


def media_pixels():
    import struct
    raw = adb("exec-out", "screencap")
    width, height, fmt = struct.unpack_from("<III", raw)
    assert fmt in (1, 2)
    offset = len(raw) - width * height * 4
    assert offset in (12, 16)
    pixels = memoryview(raw)[offset:].cast("I")
    return [pixels[y * width + x] for y in range(height * 3 // 8, height // 2, 8)
            for x in range(width // 5, width * 4 // 5, 8)]


def measure_colors(prefix=""):
    for ext in ("txt", "html"):
        file = "colors." + ext
        name = prefix + ext
        click(file)
        find(file)
        sleep(1)
        snapshot(name + "-start")
        shell("dumpsys", "gfxinfo", package, "reset")
        for start, end in ((1680, 690), (690, 1680)):
            shell(f"for i in $(seq 1 7); do input swipe 540 {start} 540 {end} 300; sleep 0.3; done")
            if start > end:
                snapshot(name + "-middle")
        sleep(1)
        stats = shell("dumpsys", "gfxinfo", package)
        (out / (name + ".txt")).write_text(stats)
        print(name, stats.split("HISTOGRAM:")[0][-850:], flush=True)
        frames = shell("dumpsys", "gfxinfo", package, "framestats")
        (out / (name + "-frames.txt")).write_text(frames)
        snapshot(name + "-end")
        shell("input", "keyevent", "KEYCODE_BACK")
        find("/home")


def measure_scroll(prefix=""):
    click("媒体浏览与查看.html")
    sleep(3)
    find("媒体浏览与查看.html")
    snapshot(prefix + "start")
    steps = [("forward", 18, 1810, 420), ("long-line", 24, 1810, 420)]
    if not prefix:
        steps.append(("reverse", 10, 420, 1810))
    for phase, count, start, end in steps:
        name = prefix + phase
        shell("dumpsys", "gfxinfo", package, "reset")
        shell(f"for i in $(seq 1 {count}); do input swipe 540 {start} 540 {end} 190; sleep 0.3; done")
        sleep(1)
        stats = shell("dumpsys", "gfxinfo", package)
        (out / (name + ".txt")).write_text(stats)
        print(name, stats.split("HISTOGRAM:")[0][-850:], flush=True)
        snapshot(name)
        if prefix or phase == "forward":
            continue
        shell("input", "tap", "534", "900")
        sleep(1)
        snapshot(name + "-caret")
        shell("input", "keyevent", "KEYCODE_BACK")
        sleep(1)
    find("媒体浏览与查看.html")


def media_preview():
    print(shell("dumpsys", "webviewupdate"), flush=True)
    click("媒体浏览与查看.html")
    sleep(2)
    find("媒体浏览与查看.html")
    snapshot("editor")
    x, y = preview_button()
    shell("input", "tap", str(x), str(y))
    sleep(3)
    snapshot("gallery")
    for name in ("gallery", "refreshed"):
        if name == "refreshed":
            click("刷新")
            sleep(3)
            snapshot(name)
        find("湖畔木屋.jpg 属性")
        xml = (out / "view.xml").read_text()
        (out / (name + ".xml")).write_text(xml)
    row = next(node for node in ET.fromstring(xml).iter("node")
               if "湖畔木屋.jpg" in node.get("text") and "属性" not in node.get("text"))
    left, top, right, bottom = map(int, re.findall(r"\d+", row.get("bounds")))
    shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))
    sleep(2)
    snapshot("photo")
    photo = media_pixels()
    shell("input", "swipe", "810", "960", "240", "960", "400")
    sleep(3)
    snapshot("movie")
    movie = media_pixels()
    assert len(set(photo)) > 256 and len(set(movie)) > 256
    assert sum(a != b for a, b in zip(photo, movie)) > len(photo) * 0.8
    click("取消")
    snapshot("closed")


def preview():
    click("preview.md")
    sleep(2)
    find("preview.md")
    snapshot("editor")
    shell("input", "tap", "360", "712")
    sleep(1)
    shell("input", "keyevent", "KEYCODE_BACK")
    sleep(1)
    shell("input", "swipe", "650", "1500", "650", "1130", "700")
    sleep(2)
    snapshot("before-preview")
    x, y = preview_button()
    shell("input", "tap", str(x), str(y))
    find("取消")
    print(shell("dumpsys", "webviewupdate"), flush=True)
    for i in range(6):
        sleep(4)
        name = f"preview-{i}"
        snapshot(name)
        shell("uiautomator", "dump", "/sdcard/view.xml")
        xml = shell("cat", "/sdcard/view.xml")
        (out / (name + ".xml")).write_text(xml)
        if "预览结束" in xml:
            break
        shell("input", "swipe", "24", "1550", "24", "690", "650")
    assert "预览结束" in xml
    pages = [item.read_text() for item in out.glob("preview-*.xml")]
    assert not any("net::ERR_" in page for page in pages)
    assert not any(int(h) < 40 for page in pages for h in re.findall(r'height=(\d+)', page))
    errors = [line for line in shell("logcat", "-d", "-s", "chromium").splitlines()
              if "Uncaught" in line and "preview.termuxfs.invalid" in line]
    assert not errors, errors
    click("取消")
    sleep(2)
    snapshot("after-preview")
    shell("input", "keyevent", "KEYCODE_BACK")
    find("/home")
    click("搜索文件或目录")
    shell("input", "text", "p")
    find("取消")
    shell("input", "keyevent", "KEYCODE_DEL")
    find("取消")
    snapshot("empty-search")
    shell("input", "keyevent", "KEYCODE_DEL")
    find("preview.md")
    assert 'text="取消"' not in (out / "view.xml").read_text()
    snapshot("after-backspace")
    click("搜索文件或目录")
    shell("input", "text", "preview")
    find("preview.md")
    shell("input", "tap", "500", "960")
    find("取消")
    click("preview.md")
    sleep(2)
    snapshot("one-tap-result")
    find("preview.md")


try:
    adb("install", "termux.apk")
    baseline = Path("baseline/TermuxFS.apk")
    adb("install", str(baseline) if baseline.exists() else "TermuxFS.apk")
    termux("mkdir", "-p", "files/home/storage", "files/home/work")
    test_media = getenv("TEST_MEDIA") == "true"
    test_scroll = getenv("TEST_SCROLL") == "true"
    test_colors = getenv("TEST_COLORS") == "true"
    if test_colors:
        source = Path(".github/scripts/colors.html").read_bytes()
        for ext in ("txt", "html"):
            run(["adb", "shell", f"run-as com.termux sh -c 'cat > files/home/colors.{ext}'"],
                input=source, check=True)
    if test_media or test_scroll:
        source = Path(".github/scripts/media-preview.html").read_bytes()
        run(["adb", "shell", "run-as com.termux sh -c 'cat > files/home/媒体浏览与查看.html'"],
            input=source, check=True)
        assert adb("exec-out", "run-as", "com.termux", "cat", "files/home/媒体浏览与查看.html") == source
    test_html = getenv("TEST_HTML") == "true"
    if test_html:
        run(["adb", "shell", "run-as com.termux sh -c 'cat > files/home/preview.html'"],
            input=large_html(), check=True)
    test_preview = getenv("TEST_PREVIEW") == "true"
    if test_preview:
        run(["adb", "shell", "run-as com.termux sh -c 'cat > files/home/preview.md'"],
            input=Path(".github/scripts/preview.md").read_bytes(), check=True)
    package = "com.marcus1337x.termuxfs"
    shell("appops", "set", "--uid", package, "MANAGE_EXTERNAL_STORAGE", "allow")
    shell("am", "start", "-W", "-n", package + "/com.termux.x.MainActivity")
    click("授权 termux 主目录")
    click("show roots", "show navigation drawer", "open navigation drawer")
    click("termux")
    click("use this folder")
    click("allow", "android:id/button1")
    find("/home")
    assert "editor-storage" in termux("ls", "files/home")
    assert "project-storage" in termux("ls", "files/home")
    if getenv("TEST_APK") == "true":
        project = "files/home/project-storage/Example"
        termux("mkdir", "-p", project + "/build")
        path = project + "/build/demo.APK"
        apk = Path("TermuxFS.apk").read_bytes()
        run(["adb", "shell", f"run-as com.termux sh -c 'cat > {path}'"], input=apk, check=True)
        shell("appops", "set", package, "REQUEST_INSTALL_PACKAGES", "allow")
        click("项目")
        click("example")
        click("build")
        click("demo.apk")
        find("update", "install")
        snapshot("installer")
        click("cancel")
        find("demo.apk")
        assert adb("exec-out", "run-as", "com.termux", "cat", path) == apk
        raise SystemExit(0)
    if test_scroll or test_colors:
        measure = measure_colors if test_colors else measure_scroll
        if baseline.exists():
            measure("baseline-")
            adb("install", "-r", "TermuxFS.apk")
            shell("am", "start", "-W", "-n", package + "/com.termux.x.MainActivity")
            find("/home")
        measure()
        raise SystemExit(0)
    if test_media:
        media_preview()
        raise SystemExit(0)
    if test_html:
        html_preview()
        raise SystemExit(0)
    if test_preview:
        preview()
        raise SystemExit(0)
    find("work")
    labels = {node.get("text") for node in ET.parse(out / "view.xml").iter("node")}
    assert labels.isdisjoint({"storage", "editor-storage", "project-storage"})
    find("新建")
    nav_position = check_dock("切换至系统存储")
    snapshot("files")
    click("网格视图")
    find("列表视图")
    snapshot("grid")
    click("work 属性")
    find("属性")
    snapshot("grid-properties")
    click("关闭")
    click("列表视图")
    find("网格视图")
    click("work")
    find("上一级")
    assert check_dock("根目录", "上一级") == nav_position
    snapshot("file-navigation")
    (out / "file-navigation.xml").write_bytes((out / "view.xml").read_bytes())
    click("根目录")
    find("/home")
    click("切换至系统存储")
    find("/sdcard")
    assert check_dock("切换至应用存储") == nav_position
    snapshot("shared")
    click("切换至应用存储")
    find("/home")
    termux("touch", "files/home/project-storage/hidden.txt")
    termux("mkdir", "files/home/editor-storage/hidden-folder")
    click("项目")
    find("/project-storage")
    assert check_dock(None) == nav_position
    click("新建")
    find("添加")
    click("新建")
    find("创建")
    shell("input", "text", "Example")
    click("创建")
    find("example")
    assert "hidden.txt" not in (out / "view.xml").read_text()
    snapshot("projects")
    termux("mkdir", "files/home/project-storage/Example/src")
    click("example")
    click("src")
    find("/project-storage/example/src")
    assert check_dock("根目录", "上一级") == nav_position
    snapshot("subdirectory")
    click("上一级")
    find("/project-storage/example")
    click("src")
    click("根目录")
    find("/project-storage")
    click("文件")
    click("新建")
    find("添加")
    click("新建")
    find("创建")
    snapshot("default-file")
    shell("input", "text", "probe.txt")
    click("创建")
    find("probe.txt")
    termux("test", "-f", "files/home/probe.txt")
    find("probe.txt", hold=True)
    click("复制")
    click("项目存储")
    find("example")
    snapshot("picker-projects")
    click("example")
    find("src")
    snapshot("picker-example")
    click("src")
    find("无下级目录")
    snapshot("picker-src")
    (out / "picker.xml").write_bytes((out / "view.xml").read_bytes())
    click("新建")
    find("创建")
    shell("input", "text", "child")
    click("创建")
    find("/project-storage/example/src/child")
    assert termux("ls", "files/home/project-storage/Example/src") == "child"
    click("上一级")
    find("child")
    click("上一级")
    find("src")
    click("根目录")
    find("example")
    click("取消")
    shell("input", "keyevent", "KEYCODE_BACK")
    click("编辑")
    find("分组")
    assert "hidden-folder" not in (out / "view.xml").read_text()
    click("分组")
    click("新建分组")
    find("创建")
    shell("input", "text", "Work")
    click("创建")
    find("work")
    snapshot("groups")
    click("work")
    find("新建")
    assert check_dock("分组") == nav_position
    snapshot("notes")
    click("新建")
    find("添加")
    click("新建")
    find("创建")
    shell("input", "text", "sample.txt")
    click("创建")
    find("sample.txt")
    shell("input", "tap", "220", "330")
    sleep(1)
    shell("input", "text", "hello")
    sleep(4)
    snapshot("editor")
    assert termux("cat", "files/home/editor-storage/sample.txt") == "hello"
    shell("cmd", "uimode", "night", "yes")
    shell("am", "force-stop", package)
    shell("am", "start", "-W", "-n", package + "/com.termux.x.MainActivity")
    find("/home")
    find("probe.txt")
    snapshot("files-dark")
    click("probe.txt")
    find("probe.txt")
    snapshot("editor-dark")
finally:
    snapshot("last")
    (out / "logcat.txt").write_bytes(adb("logcat", "-d", "-t", "1200"))
