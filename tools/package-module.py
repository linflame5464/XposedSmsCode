"""打包系统应用模块 zip。

用法（在仓库根目录）：
    python tools/package-module.py

做的事：
1. 把 app/build/outputs/apk/release/XposedSmsCode.apk 复制进 magisk-module；
2. 读取 magisk-module/module.prop 里的 version；
3. 按 Unix 权限打包到 release/XposedSmsCode-System-<version>.zip
   （.sh 为 0755，其余 0644，和手动打包结果一致）。
"""

import os
import re
import shutil
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODULE_DIR = os.path.join(ROOT, "magisk-module")
APK_SRC = os.path.join(ROOT, "app", "build", "outputs", "apk", "release", "XposedSmsCode.apk")
APK_DST = os.path.join(MODULE_DIR, "system", "app", "XposedSmsCode", "XposedSmsCode.apk")
RELEASE_DIR = os.path.join(ROOT, "release")


def read_version():
    prop = os.path.join(MODULE_DIR, "module.prop")
    with open(prop, encoding="utf-8") as f:
        match = re.search(r"^version=(.+)$", f.read(), re.MULTILINE)
    if not match:
        raise SystemExit("module.prop 里找不到 version=")
    return match.group(1).strip()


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


def main():
    if not os.path.isfile(APK_SRC):
        raise SystemExit("先构建 APK：gradlew assembleRelease")
    check_service_sh()
    os.makedirs(os.path.dirname(APK_DST), exist_ok=True)
    shutil.copyfile(APK_SRC, APK_DST)

    version = read_version()
    os.makedirs(RELEASE_DIR, exist_ok=True)
    out = os.path.join(RELEASE_DIR, "XposedSmsCode-System-%s.zip" % version)
    if os.path.exists(out):
        os.remove(out)

    count = 0
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as zf:
        for base, _dirs, files in os.walk(MODULE_DIR):
            for name in files:
                full = os.path.join(base, name)
                rel = os.path.relpath(full, MODULE_DIR).replace("\\", "/")
                info = zipfile.ZipInfo.from_file(full, rel)
                info.compress_type = zipfile.ZIP_DEFLATED
                mode = 0o755 if name.endswith(".sh") else 0o644
                info.external_attr = (0o100000 | mode) << 16
                with open(full, "rb") as src, zf.open(info, "w") as dst:
                    shutil.copyfileobj(src, dst)
                count += 1

    print("module zip: %s" % out)
    print("entries: %d, size: %d bytes" % (count, os.path.getsize(out)))


if __name__ == "__main__":
    main()
