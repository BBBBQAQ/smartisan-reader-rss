#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
把「锤子阅读 · RSS 版」的 overlay 与补丁应用到 apktool 反编译目录。

用法:
    python3 scripts/apply_patches.py <apktool_decoded_dir>

做的事:
    1. 拷贝 overlay/ 下所有文件（新增资源、替换图标、AndroidManifest.xml、apktool.yml 等）
    2. 应用 patches/*.patch（网页排版 CSS、分类标签 selector、10 个 smali 挂钩点）
    3. 删除原版 lib/ 下的 native 库（RSS 版不使用原版的播放器 / 推送 / 统计 SDK）
"""
import os
import shutil
import subprocess
import sys


def copy_overlay(repo_root, target):
    overlay = os.path.join(repo_root, "overlay")
    count = 0
    for dirpath, _dirnames, filenames in os.walk(overlay):
        rel = os.path.relpath(dirpath, overlay)
        dest_dir = target if rel == "." else os.path.join(target, rel)
        os.makedirs(dest_dir, exist_ok=True)
        for name in filenames:
            shutil.copy2(os.path.join(dirpath, name), os.path.join(dest_dir, name))
            count += 1
    return count


def drop_legacy_resources(repo_root, target):
    """Remove resources superseded by the overlay.

    The original APK ships a low-resolution stripes_background.png in
    res/drawable-xxhdpi/. The overlay replaces it with 1:1 pixel tiles in
    res/drawable-nodpi/ and res/drawable-night-nodpi/; drop any density-bucketed
    copies left over from the original decode so the nodpi tile is always used.
    """
    overlay = os.path.join(repo_root, "overlay")
    if not os.path.isfile(os.path.join(overlay, "res/drawable-nodpi/stripes_background.png")):
        return 0
    removed = 0
    res_dir = os.path.join(target, "res")
    if os.path.isdir(res_dir):
        for name in sorted(os.listdir(res_dir)):
            if not name.startswith("drawable") or name in ("drawable-nodpi", "drawable-night-nodpi"):
                continue
            stale = os.path.join(res_dir, name, "stripes_background.png")
            if os.path.isfile(stale):
                os.remove(stale)
                removed += 1
    return removed


def apply_patches(repo_root, target):
    patch_dir = os.path.join(repo_root, "patches")
    patches = sorted(f for f in os.listdir(patch_dir) if f.endswith(".patch"))
    for name in patches:
        path = os.path.join(patch_dir, name)
        print("  apply %s" % name)
        subprocess.run(
            ["patch", "-p1", "--no-backup-if-mismatch", "-i", path],
            cwd=target, check=True,
        )
    return patches


def main():
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    target = os.path.abspath(sys.argv[1])
    repo_root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    if not os.path.isfile(os.path.join(target, "apktool.yml")):
        print("error: %s 不像 apktool 反编译目录（缺少 apktool.yml）" % target)
        return 1

    n = copy_overlay(repo_root, target)
    print("  overlay: %d files copied" % n)
    stale = drop_legacy_resources(repo_root, target)
    if stale:
        print("  removed legacy density-bucket resources: %d" % stale)
    patches = apply_patches(repo_root, target)
    print("  patches: %d applied" % len(patches))

    lib_dir = os.path.join(target, "lib")
    if os.path.isdir(lib_dir):
        shutil.rmtree(lib_dir)
        print("  removed original native libs: lib/")

    print("done: %s" % target)
    return 0


if __name__ == "__main__":
    sys.exit(main())
