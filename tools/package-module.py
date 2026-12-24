"""打包系统应用模块 zip。

用法（在仓库根目录）：
    python tools/package-module.py

做的事：
直接将正式 APK 和模块文件写入 release/XposedSmsCode-System-<version>.zip，
不在 magisk-module 源码目录留下 APK 副本。
"""

import os
import re
import shutil
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODULE_DIR = os.path.join(ROOT, "magisk-module")
APK_SRC = os.path.join(ROOT, "app", "build", "outputs", "apk", "release", "XposedSmsCode.apk")
APK_ENTRY = "system/app/XposedSmsCode/XposedSmsCode.apk"
MODULE_FILES = (
    "META-INF/com/google/android/update-binary",
    "META-INF/com/google/android/updater-script",
    "customize.sh", "service.sh", "module.prop", "icon.png",
)
RELEASE_DIR = os.path.join(ROOT, "release")


def read_version():
    prop = os.path.join(MODULE_DIR, "module.prop")
    with open(prop, encoding="utf-8") as f:
        match = re.search(r"^version=(.+)$", f.read(), re.MULTILINE)
    if not match:
        raise SystemExit("module.prop 里找不到 version=")
    version = match.group(1).strip()
    if not re.fullmatch(r"[0-9][0-9A-Za-z._-]*", version):
        raise SystemExit("module.prop 里的版本号无效")
    return version


def check_service_sh():
    """模块里的 service.sh 与 APK 内置的那份必须一致（应用内固化会用到后者）。"""
    a = os.path.join(MODULE_DIR, "service.sh")
    b = os.path.join(ROOT, "app", "src", "main", "assets", "systemapp", "service.sh")
    if not os.path.isfile(b):
        return
    with open(a, "rb") as f1, open(b, "rb") as f2:
        if f1.read() != f2.read():
            raise SystemExit(
                "service.sh 两份不一致：\n  %s\n  %s\n请先把其中一份同步过去再打包。"
                % (a, b)
            )


def check_icon():
    """模块图标与 APK 内置的那份必须一致（应用内固化会用到后者）。"""
    a = os.path.join(MODULE_DIR, "icon.png")
    b = os.path.join(ROOT, "app", "src", "main", "assets", "systemapp", "icon.png")
    if not os.path.isfile(a) or not os.path.isfile(b):
        return
    with open(a, "rb") as f1, open(b, "rb") as f2:
        if f1.read() != f2.read():
            raise SystemExit(
                "icon.png 两份不一致:\n  %s\n  %s\n请先把其中一份同步过去再打包。"
                % (a, b)
            )


def check_line_endings():
    """模块脚本必须是 LF；CRLF 会让设备上的 sh 直接语法错误。"""
    for name in MODULE_FILES:
        if name.endswith(".png"):
            continue
        path = os.path.join(MODULE_DIR, name)
        with open(path, "rb") as f:
            if b"\r\n" in f.read():
                raise SystemExit("发现 CRLF 行尾，请改成 LF 后再打包：%s" % path)


def main():
    if not os.path.isfile(APK_SRC):
        raise SystemExit("先构建 APK：gradlew assembleRelease")
    check_line_endings()
    check_service_sh()
    check_icon()

    version = read_version()
    os.makedirs(RELEASE_DIR, exist_ok=True)
    out = os.path.join(RELEASE_DIR, "XposedSmsCode-System-%s.zip" % version)
    entries = {name: os.path.join(MODULE_DIR, name) for name in MODULE_FILES}
    entries[APK_ENTRY] = APK_SRC
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zf:
        for name, path in entries.items():
            info = zipfile.ZipInfo.from_file(path, name)
            info.create_system = 3  # Unix, including archives built on Windows
            info.compress_type = zipfile.ZIP_DEFLATED
            mode = 0o755 if name.endswith((".sh", "/update-binary")) else 0o644
            info.external_attr = (0o100000 | mode) << 16
            with open(path, "rb") as src, zf.open(info, "w") as dst:
                shutil.copyfileobj(src, dst)

    print("module zip: %s" % out)
    print("entries: %d, size: %d bytes" % (len(entries), os.path.getsize(out)))


if __name__ == "__main__":
    main()
