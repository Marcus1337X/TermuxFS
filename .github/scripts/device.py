from pathlib import Path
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


def check_dock(left=None, middle=None, *, collapsed=False):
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
    if collapsed:
        assert "新建" not in positions, positions
        return positions["项目"]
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


def swipe_drawer(label, delta, dx=0, duration=250):
    find(label)
    handle = next(node for node in ET.parse(out / "view.xml").iter("node")
                  if node.get("content-desc") == label)
    left, top, right, bottom = map(int, re.findall(r"\d+", handle.get("bounds")))
    x, y = (left + right) // 2, (top + bottom) // 2
    shell("input", "swipe", str(x), str(y), str(x + dx), str(y + delta), str(duration))


def click(*labels):
    find(*labels, tap=True)


def termux(*args):
    return shell("run-as", "com.termux", *args)


try:
    adb("install", "termux.apk")
    adb("install", "TermuxFS.apk")
    termux("mkdir", "-p", "files/home/storage", "files/home/work")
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
    find("work")
    labels = {node.get("text") for node in ET.parse(out / "view.xml").iter("node")}
    assert labels.isdisjoint({"storage", "editor-storage", "project-storage"})
    nav_position = check_dock(collapsed=True)
    snapshot("files")
    swipe_drawer("展开抽屉", -28)
    swipe_drawer("展开抽屉", -120, dx=160)
    swipe_drawer("展开抽屉", 120)
    swipe_drawer("展开抽屉", 0, duration=850)
    swipe_drawer("展开抽屉", -180)
    find("收起抽屉")
    assert check_dock("切换至系统存储") == nav_position
    snapshot("drawer-open")
    swipe_drawer("收起抽屉", 28)
    swipe_drawer("收起抽屉", 120, dx=160)
    swipe_drawer("收起抽屉", -120)
    swipe_drawer("收起抽屉", 180)
    find("展开抽屉")
    assert check_dock(collapsed=True) == nav_position
    y, x = nav_position
    shell("input", "swipe", str(x), str(y), str(x), str(y - 50), "180")
    find("收起抽屉")
    assert check_dock("切换至系统存储") == nav_position
    swipe_drawer("新建", 50)
    find("展开抽屉")
    assert check_dock(collapsed=True) == nav_position
    click("展开抽屉")
    find("新建")
    assert check_dock("切换至系统存储") == nav_position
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
