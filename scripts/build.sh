#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# 锤子阅读 · RSS 版 一键构建脚本
#
# 依赖（请先准备好，见 README「构建指南」）：
#   - 一份你自己合法持有的原版锤子阅读 APK（通过环境变量 ORIG_APK 指定）
#   - JDK 8+（javac / keytool）
#   - Android SDK：platforms/android-35（编译引用）、platforms/android-28 或 35、
#     build-tools（d8 / zipalign / apksigner）
#   - apktool 2.9+（本工程使用 apktool 3.0.3 反编译生成补丁，建议一致）
#   - dex2jar（d2j-dex2jar.sh，dex-tools v2.4）
#
# 用法：
#   ORIG_APK=/path/to/原版锤子阅读.apk \
#   DEX2JAR_BIN=/path/to/d2j-dex2jar.sh \
#   bash scripts/build.sh
# ---------------------------------------------------------------------------
set -euo pipefail

REPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO"

if [ -z "${ORIG_APK:-}" ] || [ ! -f "$ORIG_APK" ]; then
    echo "错误：请通过环境变量 ORIG_APK 指定原版锤子阅读 APK 的路径。" >&2
    echo "例如：ORIG_APK=~/Downloads/锤子阅读.apk bash scripts/build.sh" >&2
    exit 1
fi

ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
ANDROID_35_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
ANDROID_28_JAR="$ANDROID_HOME/platforms/android-28/android.jar"
[ -f "$ANDROID_35_JAR" ] || { echo "缺少 $ANDROID_35_JAR（请安装 platforms;android-35）" >&2; exit 1; }
[ -f "$ANDROID_28_JAR" ] || ANDROID_28_JAR="$ANDROID_35_JAR"

# 把 build-tools / platform-tools 加进 PATH（d8 / zipalign / apksigner）
BUILD_TOOLS="$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -1 || true)"
[ -n "$BUILD_TOOLS" ] && export PATH="$BUILD_TOOLS:$PATH"

for tool in javac keytool apktool d8 zipalign apksigner zip unzip; do
    command -v "$tool" >/dev/null 2>&1 || { echo "缺少命令 $tool，请检查环境。" >&2; exit 1; }
done

DEX2JAR_BIN="${DEX2JAR_BIN:-d2j-dex2jar.sh}"
if ! command -v "$DEX2JAR_BIN" >/dev/null 2>&1 && [ ! -x "$DEX2JAR_BIN" ]; then
    echo "找不到 dex2jar（$DEX2JAR_BIN）。请下载 dex-tools v2.4：" >&2
    echo "  https://github.com/pxb1988/dex2jar/releases" >&2
    echo "解压后把 DEX2JAR_BIN 指向其中的 d2j-dex2jar.sh 再运行。" >&2
    exit 1
fi

BUILD="$REPO/build"
DEC="$BUILD/dec"          # 反编译 + 打补丁后的工程（等价于原 work/apktool_full）
REF="$BUILD/refjar"       # 原版 dex 转出的引用 jar（编译所需）
WORK="$BUILD/work"        # 编译中间产物
OUT="$BUILD/out"          # 打包产物
KEYSTORE="${KEYSTORE:-$REPO/keystore/rss.keystore}"
KEY_ALIAS="${KEY_ALIAS:-rss}"
KEY_PASS="${KEY_PASS:-android}"
mkdir -p "$BUILD" "$WORK" "$OUT"

# ---------------------------------------------------------------------------
# 1. 反编译原版 APK 并应用补丁（只做一次，已存在则跳过）
# ---------------------------------------------------------------------------
if [ ! -f "$DEC/apktool.yml" ]; then
    echo "[1/6] 反编译原版 APK -> build/dec"
    rm -rf "$DEC"
    apktool d -f -o "$DEC" "$ORIG_APK"
    python3 "$REPO/scripts/apply_patches.py" "$DEC"
else
    echo "[1/6] 复用已打补丁的 build/dec（删除后重建可重新反编译）"
fi

# ---------------------------------------------------------------------------
# 2. 从原版 APK 的 classes*.dex 生成引用 jar（dex2jar）
# ---------------------------------------------------------------------------
if [ ! -f "$REF/classes.jar" ] || [ ! -f "$REF/classes2.jar" ]; then
    echo "[2/6] 生成编译引用 jar（dex2jar）"
    rm -rf "$WORK/dex" && mkdir -p "$WORK/dex" "$REF"
    unzip -o -q "$ORIG_APK" 'classes*.dex' -d "$WORK/dex"
    for dex in "$WORK/dex"/classes*.dex; do
        base="$(basename "$dex" .dex)"
        "$DEX2JAR_BIN" "$dex" -o "$REF/$base.jar" >/dev/null
    done
else
    echo "[2/6] 复用 build/refjar"
fi
[ -f "$REF/classes2.jar" ] || cp "$REF/classes.jar" "$REF/classes2.jar"

# ---------------------------------------------------------------------------
# 3. 编译 rss_src 并转为 classes3.dex
# ---------------------------------------------------------------------------
echo "[3/6] 编译 rss_src -> classes3.dex"
rm -rf "$WORK/classes" "$WORK/d8"
mkdir -p "$WORK/classes" "$WORK/d8"
javac --release 8 -parameters -encoding UTF-8 \
    -cp "$ANDROID_35_JAR:$REF/classes.jar:$REF/classes2.jar" \
    -d "$WORK/classes" rss_src/com/smartisan/reader/rss/*.java
d8 --min-api 17 --lib "$ANDROID_28_JAR" \
    --classpath "$REF/classes.jar" --classpath "$REF/classes2.jar" \
    --output "$WORK/d8" $(find "$WORK/classes" -name "*.class")

# ---------------------------------------------------------------------------
# 4. apktool 重新打包并注入 classes3.dex
# ---------------------------------------------------------------------------
echo "[4/6] apktool b + 注入 classes3.dex"
rm -rf "$DEC/build"
apktool b "$DEC" -o "$OUT/unsigned.apk"
cp "$OUT/unsigned.apk" "$OUT/with_dex.apk"
cp "$WORK/d8/classes.dex" "$OUT/classes3.dex"
(cd "$OUT" && zip -q -X with_dex.apk classes3.dex)
rm -f "$OUT/classes3.dex"

# ---------------------------------------------------------------------------
# 5. zipalign + 签名（首次构建自动生成签名密钥，密钥不入库）
# ---------------------------------------------------------------------------
echo "[5/6] zipalign + 签名"
zipalign -f -p 4 "$OUT/with_dex.apk" "$OUT/aligned.apk"
if [ ! -f "$KEYSTORE" ]; then
    mkdir -p "$(dirname "$KEYSTORE")"
    keytool -genkeypair -keystore "$KEYSTORE" -alias "$KEY_ALIAS" \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "$KEY_PASS" -keypass "$KEY_PASS" \
        -dname "CN=SmartisanReaderRSS, OU=Dev, O=Dev, L=CN, ST=CN, C=CN" >/dev/null 2>&1
    echo "  已生成签名密钥：$KEYSTORE"
fi
apksigner sign --ks "$KEYSTORE" --ks-pass "pass:$KEY_PASS" --key-pass "pass:$KEY_PASS" \
    --ks-key-alias "$KEY_ALIAS" --out "$OUT/signed.apk" "$OUT/aligned.apk"

# ---------------------------------------------------------------------------
# 6. 输出带版本号的产物
# ---------------------------------------------------------------------------
VERSION="$(awk '/^[[:space:]]*versionName:/{print $2}' overlay/apktool.yml)"
DIST="$OUT/锤子阅读-RSS版-$VERSION.apk"
cp "$OUT/signed.apk" "$DIST"
echo "[6/6] 完成：$DIST"
ls -l "$DIST"
