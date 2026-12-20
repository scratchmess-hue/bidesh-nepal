"""Build, JUnit Test, DEX (Google D8), 4-Byte Aligned Package (aapt2 + AndroidX Compose + META-INF/services), & Sign BIDESH APK v1.0.1."""
from __future__ import annotations

import math
import os
import shutil
import struct
import subprocess
import zipfile
import zlib
from pathlib import Path
from xml.sax.saxutils import escape

ANDROID_ROOT = Path(__file__).resolve().parent.parent
REPO_ROOT = ANDROID_ROOT.parent.parent
WORKSPACE = REPO_ROOT.parent
TOOLCHAIN = WORKSPACE / ".android_toolchain"
TC_KOTLIN = TOOLCHAIN / "kotlin"
TC_DEPS = TOOLCHAIN / "omni_deps"
EXTRA_DEPS = REPO_ROOT / ".extra_deps"
AAPT2_BIN = "/data/data/com.vscodroid/pc/usr/bin/aapt2"
BUILD_DIR = REPO_ROOT / ".local_build"
DIST_DIR = REPO_ROOT / "dist"
VERSION_CODE = "2"
VERSION_NAME = "1.0.1"


def _png_chunk(ctype: bytes, payload: bytes) -> bytes:
    crc = zlib.crc32(ctype + payload) & 0xFFFFFFFF
    return struct.pack(">I", len(payload)) + ctype + payload + struct.pack(">I", crc)


def generate_bidesh_icon(out_path: Path, size: int = 192) -> None:
    """Render Passport Maroon (#6E1423) & Brushed Gold (#D4AF37) globe-passport icon."""
    rows = bytearray()
    cx = cy = (size - 1) / 2.0
    r_corner = size * 0.22
    pad = size * 0.04
    inner_half = size / 2.0 - pad

    for y in range(size):
        rows.append(0)
        dy = y - cy
        for x in range(size):
            dx = x - cx
            qx = abs(dx) - (inner_half - r_corner)
            qy = abs(dy) - (inner_half - r_corner)
            dist = math.hypot(max(qx, 0.0), max(qy, 0.0)) + min(max(qx, qy), 0.0) - r_corner
            if dist > 1.2:
                rows.extend((0, 0, 0, 0))
                continue
            alpha = 255 if dist <= 0 else int(max(0.0, min(1.0, 1.2 - dist)) * 255)

            r, g, b = 110, 20, 35
            d_center = math.hypot(dx, dy)
            if abs(d_center - size * 0.28) < size * 0.032 or abs(d_center - size * 0.38) < size * 0.015:
                r, g, b = 212, 175, 55
            elif d_center < size * 0.28 and (abs(dx) < size * 0.018 or abs(dy) < size * 0.018):
                r, g, b = 212, 175, 55

            rows.extend((r, g, b, alpha))

    ihdr = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(rows), 9)
    png = b"\x89PNG\r\n\x1a\n" + _png_chunk(b"IHDR", ihdr) + _png_chunk(b"IDAT", idat) + _png_chunk(b"IEND", b"")
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_bytes(png)


def _parse_cp_r_fields(data: bytes) -> list[tuple[str, str]]:
    """Extract (R$kind_class, field_name) referenced in a JVM .class constant pool."""
    if len(data) < 10 or data[:4] != b"\xca\xfe\xba\xbe":
        return []
    cp_count = struct.unpack(">H", data[8:10])[0]
    pos = 10
    cp: list[tuple | None] = [None] * cp_count
    i = 1
    while i < cp_count:
        tag = data[pos]
        pos += 1
        if tag == 1:
            ln = struct.unpack(">H", data[pos:pos + 2])[0]
            pos += 2
            cp[i] = ("Utf8", data[pos:pos + ln].decode("utf-8", "replace"))
            pos += ln
        elif tag in (3, 4):
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1
        elif tag in (7, 8, 16, 19, 20):
            idx = struct.unpack(">H", data[pos:pos + 2])[0]
            pos += 2
            cp[i] = (tag, idx)
        elif tag in (9, 10, 11, 12, 17, 18):
            a, b = struct.unpack(">HH", data[pos:pos + 4])
            pos += 4
            cp[i] = (tag, a, b)
        elif tag == 15:
            pos += 3
        else:
            break
        i += 1
    out: list[tuple[str, str]] = []
    for item in cp:
        if item and item[0] == 9:
            cls_e = cp[item[1]]
            nat_e = cp[item[2]]
            if cls_e and nat_e and cls_e[0] == 7 and nat_e[0] == 12:
                cls_utf = cp[cls_e[1]]
                fld_utf = cp[nat_e[1]]
                if cls_utf and fld_utf:
                    cls_name = cls_utf[1]
                    if "/R$" in cls_name:
                        out.append((cls_name, fld_utf[1]))
    return out


def collect_androidx_r_refs(jars: list[Path]) -> dict[str, dict[str, set[str]]]:
    by_pkg: dict[str, dict[str, set[str]]] = {}
    for j in jars:
        if not j.exists():
            continue
        with zipfile.ZipFile(j) as z:
            for n in z.namelist():
                if not n.endswith(".class"):
                    continue
                for cls, fld in _parse_cp_r_fields(z.read(n)):
                    pkg_path, r_inner = cls.split("/R$", 1)
                    pkg = pkg_path.replace("/", ".")
                    by_pkg.setdefault(pkg, {}).setdefault(r_inner, set()).add(fld)
    return by_pkg


def emit_androidx_xml_resources(by_pkg: dict[str, dict[str, set[str]]], res_values_dir: Path) -> None:
    """Emit real Android XML resources for all string/id/bool/integer/dimen/color/style refs so resources.arsc has real entries."""
    strings: set[str] = set()
    ids: set[str] = set()
    bools: set[str] = set()
    integers: set[str] = set()
    dimens: set[str] = set()
    colors: set[str] = set()
    styles: set[str] = set()

    for kinds in by_pkg.values():
        strings.update(kinds.get("string", ()))
        ids.update(kinds.get("id", ()))
        bools.update(kinds.get("bool", ()))
        integers.update(kinds.get("integer", ()))
        dimens.update(kinds.get("dimen", ()))
        colors.update(kinds.get("color", ()))
        styles.update(kinds.get("style", ()))

    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
    for s in sorted(strings):
        label = s.replace("m3c_", "").replace("_", " ")
        lines.append(f'    <string name="{escape(s)}" formatted="false">{escape(label)}</string>')
    for i in sorted(ids):
        lines.append(f'    <item type="id" name="{escape(i)}" />')
    for b in sorted(bools):
        lines.append(f'    <bool name="{escape(b)}">false</bool>')
    for it in sorted(integers):
        lines.append(f'    <integer name="{escape(it)}">0</integer>')
    for d in sorted(dimens):
        lines.append(f'    <dimen name="{escape(d)}">0dp</dimen>')
    for c in sorted(colors):
        lines.append(f'    <color name="{escape(c)}">#FF111827</color>')
    for st in sorted(styles):
        lines.append(f'    <style name="{escape(st)}" />')
    lines.append("</resources>")

    res_values_dir.mkdir(parents=True, exist_ok=True)
    (res_values_dir / "androidx_deps.xml").write_text("\n".join(lines), encoding="utf-8")


def fill_missing_r_java_stubs(by_pkg: dict[str, dict[str, set[str]]], gen_dir: Path) -> None:
    for pkg, kinds in by_pkg.items():
        r_java = gen_dir / pkg.replace(".", "/") / "R.java"
        if r_java.exists():
            existing = r_java.read_text(encoding="utf-8")
            extra_blocks: list[str] = []
            for kind, fields in sorted(kinds.items()):
                if f"class {kind}" in existing:
                    continue
                block = [f"    public static final class {kind} {{"]
                for fld in sorted(fields):
                    if kind == "styleable" and "_" not in fld and fld[0].isupper():
                        block.append(f"        public static final int[] {fld} = new int[] {{ 0x01010000 }};")
                    else:
                        block.append(f"        public static final int {fld} = 0;")
                block.append("    }")
                extra_blocks.extend(block)
            if extra_blocks:
                idx = existing.rfind("}")
                r_java.write_text(existing[:idx] + "\n" + "\n".join(extra_blocks) + "\n}\n", encoding="utf-8")


def run_aapt2(args: list[str]) -> None:
    res = subprocess.run(["pc-run", AAPT2_BIN, "--", *args], capture_output=True, text=True)
    if res.returncode != 0:
        raise RuntimeError(f"aapt2 failed: {res.stdout}\n{res.stderr}")
    if '"exitCode": 0' not in res.stdout and '"exitCode":0' not in res.stdout:
        raise RuntimeError(f"aapt2 pc-run error:\n{res.stdout}\n{res.stderr}")


def run_unit_tests() -> None:
    print("[1/6] Compiling & running JUnit unit tests...", flush=True)
    test_dir = BUILD_DIR / "test_out"
    test_dir.mkdir(parents=True, exist_ok=True)
    compiler_cp = ":".join(
        str(TC_KOTLIN / j)
        for j in ("kotlin-compiler-embeddable.jar", "kotlin-stdlib.jar", "kotlin-reflect.jar", "kotlinx-coroutines-core.jar", "annotations.jar")
    )
    domain_files = [str(p) for p in (ANDROID_ROOT / "app/src/main/kotlin/np/org/bidesh/domain").glob("*.kt")]
    test_files = [str(p) for p in (ANDROID_ROOT / "app/src/test/kotlin/np/org/bidesh").glob("*.kt")]

    test_jar = test_dir / "bidesh-tests.jar"
    cp = f"{TOOLCHAIN / 'android-35.jar'}:{TOOLCHAIN / 'org-json-test.jar'}:{TC_KOTLIN / 'kotlin-stdlib.jar'}:{TC_KOTLIN / 'junit-console.jar'}"
    subprocess.run(
        [
            "java", "-Xmx1024m", "-cp", compiler_cp,
            "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
            "-no-stdlib", "-no-reflect", "-jvm-target", "17",
            "-classpath", cp,
            "-d", str(test_jar),
            *domain_files,
            *test_files,
        ],
        check=True,
    )
    subprocess.run(
        [
            "java", "-jar", str(TC_KOTLIN / "junit-console.jar"),
            "execute",
            "--class-path", f"{test_jar}:{TOOLCHAIN / 'org-json-test.jar'}:{TC_KOTLIN / 'kotlin-stdlib.jar'}",
            "--scan-class-path", str(test_jar),
        ],
        check=True,
    )


def build_apk() -> Path:
    build_apk_dir = BUILD_DIR / "apk_build"
    if build_apk_dir.exists():
        shutil.rmtree(build_apk_dir)
    build_apk_dir.mkdir(parents=True)

    required_dep_names = [
        "activity-compose.jar",
        "androidx-activity.jar",
        "androidx-biometric.jar",
        "androidx-core.jar",
        "androidx-fragment.jar",
        "annotation.jar",
        "compose-animation-core.jar",
        "compose-animation.jar",
        "compose-foundation-layout.jar",
        "compose-foundation.jar",
        "compose-material3.jar",
        "compose-runtime-saveable.jar",
        "compose-runtime.jar",
        "compose-ui-geometry.jar",
        "compose-ui-graphics.jar",
        "compose-ui-text.jar",
        "compose-ui-unit.jar",
        "compose-ui.jar",
        "lifecycle-common.jar",
        "lifecycle-runtime.jar",
        "lifecycle-viewmodel.jar",
        "listenablefuture.jar",
        "savedstate.jar",
    ]
    omni_jars = [TC_DEPS / n for n in required_dep_names if (TC_DEPS / n).exists()]
    extra_jars = sorted(EXTRA_DEPS.glob("*.jar")) if EXTRA_DEPS.exists() else []
    by_pkg = collect_androidx_r_refs(omni_jars + extra_jars)

    print(f"[2/6] Linking resources with aapt2 ({len(by_pkg)} AndroidX R packages)...", flush=True)
    res_stage = build_apk_dir / "res_stage"
    shutil.copytree(ANDROID_ROOT / "app/src/main/res", res_stage)
    generate_bidesh_icon(res_stage / "mipmap-xxxhdpi/ic_launcher.png", 192)
    generate_bidesh_icon(res_stage / "mipmap-xhdpi/ic_launcher.png", 96)
    emit_androidx_xml_resources(by_pkg, res_stage / "values")

    res_flat = build_apk_dir / "res.zip"
    gen_java = build_apk_dir / "gen_java"
    gen_java.mkdir()
    res_ap = build_apk_dir / "resources.ap_"
    run_aapt2(["compile", "--dir", str(res_stage), "-o", str(res_flat)])

    extra_pkgs_arg = ":".join(sorted(by_pkg.keys()))
    run_aapt2([
        "link",
        "-I", str(TOOLCHAIN / "android-35.jar"),
        "--manifest", str(ANDROID_ROOT / "app/src/main/AndroidManifest.xml"),
        "-A", str(ANDROID_ROOT / "app/src/main/assets"),
        "--java", str(gen_java),
        "--extra-packages", extra_pkgs_arg,
        "--min-sdk-version", "26",
        "--target-sdk-version", "35",
        "--version-code", VERSION_CODE,
        "--version-name", VERSION_NAME,
        "-o", str(res_ap),
        str(res_flat),
    ])
    fill_missing_r_java_stubs(by_pkg, gen_java)

    print("[3/6] Compiling R.java + Kotlin/Compose sources...", flush=True)
    r_classes = build_apk_dir / "r_classes"
    r_classes.mkdir()
    r_java_files = [str(p) for p in gen_java.rglob("*.java")]
    subprocess.run(["javac", "--release", "17", "-d", str(r_classes), *r_java_files], check=True)
    r_jar = build_apk_dir / "r_classes.jar"
    subprocess.run(["jar", "cf", str(r_jar), "-C", str(r_classes), "."], check=True)

    app_jar = build_apk_dir / "bidesh-app.jar"
    compiler_cp = ":".join(
        str(TC_KOTLIN / j)
        for j in ("kotlin-compiler-embeddable.jar", "kotlin-stdlib.jar", "kotlin-reflect.jar", "kotlinx-coroutines-core.jar", "annotations.jar")
    )
    app_cp = ":".join([
        str(TOOLCHAIN / "android-35.jar"),
        str(r_jar),
        str(TC_KOTLIN / "kotlin-stdlib.jar"),
        str(TC_KOTLIN / "kotlinx-coroutines-core.jar"),
        str(TC_KOTLIN / "annotations.jar"),
        *[str(j) for j in omni_jars],
        *[str(j) for j in extra_jars],
    ])
    kt_files = [str(p) for p in (ANDROID_ROOT / "app/src/main/kotlin").rglob("*.kt")]
    subprocess.run(
        [
            "java", "-Xmx1536m", "-cp", compiler_cp,
            "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
            "-no-stdlib", "-no-reflect", "-jvm-target", "17",
            f"-Xplugin={TC_KOTLIN / 'kotlin-compose-plugin.jar'}",
            "-classpath", app_cp,
            "-d", str(app_jar),
            *kt_files,
        ],
        check=True,
    )

    print("[4/6] Dexing classes with Google D8 (--release)...", flush=True)
    dex_out = build_apk_dir / "dex"
    dex_out.mkdir()
    d8_inputs = [
        str(app_jar),
        str(r_jar),
        str(TC_KOTLIN / "kotlin-stdlib.jar"),
        str(TC_KOTLIN / "kotlinx-coroutines-core.jar"),
        *[str(j) for j in omni_jars],
        *[str(j) for j in extra_jars],
    ]
    subprocess.run(
        [
            "java", "-Xmx1536m", "-cp", str(TOOLCHAIN / "r8.jar"),
            "com.android.tools.r8.D8",
            "--release", "--min-api", "26",
            "--lib", str(TOOLCHAIN / "android-35.jar"),
            "--output", str(dex_out),
            *d8_inputs,
        ],
        check=True,
    )
    dex_files = sorted(dex_out.glob("classes*.dex"))
    assert dex_files, "D8 produced no DEX files!"
    print(f"      Generated {len(dex_files)} DEX file(s)", flush=True)

    print("[5/6] Packaging 4-byte aligned unsigned APK with META-INF/services...", flush=True)
    unsigned_apk = build_apk_dir / "bidesh-unsigned.apk"
    entries: list[tuple[str, bytes, bool]] = []
    with zipfile.ZipFile(res_ap, "r") as zin:
        for info in zin.infolist():
            data = zin.read(info.filename)
            store = info.filename == "resources.arsc" or info.filename.endswith(".png")
            entries.append((info.filename, data, store))
    for df in dex_files:
        entries.append((df.name, df.read_bytes(), False))
    for ej in extra_jars:
        with zipfile.ZipFile(ej, "r") as zj:
            for name in zj.namelist():
                if name.startswith("META-INF/services/") and not name.endswith("/"):
                    entries.append((name, zj.read(name), False))

    buf = bytearray()
    central = bytearray()
    for name, data, store in entries:
        name_b = name.encode("utf-8")
        crc = zlib.crc32(data) & 0xFFFFFFFF
        if store:
            method, comp = 0, data
            pad_len = (-(len(buf) + 30 + len(name_b))) % 4
            extra = b"\x00" * pad_len
        else:
            method = 8
            co = zlib.compressobj(9, zlib.DEFLATED, -15)
            comp = co.compress(data) + co.flush()
            extra = b""
        local_off = len(buf)
        buf += struct.pack("<IHHHHHIIIHH", 0x04034B50, 20, 0, method, 0, 0, crc, len(comp), len(data), len(name_b), len(extra))
        buf += name_b + extra + comp
        central += struct.pack("<IHHHHHHIIIHHHHHII", 0x02014B50, 20, 20, 0, method, 0, 0, crc, len(comp), len(data), len(name_b), 0, 0, 0, 0, 0, local_off)
        central += name_b
    cd_off = len(buf)
    buf += central
    buf += struct.pack("<IHHHHIIH", 0x06054B50, 0, 0, len(entries), len(entries), len(central), cd_off, 0)
    unsigned_apk.write_bytes(bytes(buf))

    print("[6/6] Signing & verifying Bidesh-v1.0.1.apk (v2+v3)...", flush=True)
    keystore_pass = os.environ.get("BIDESH_KEYSTORE_PASS")
    if not keystore_pass:
        raise SystemExit(
            "Error: BIDESH_KEYSTORE_PASS environment variable is not set. "
            "Export it before running this build script."
        )
    keystore = ANDROID_ROOT / "bidesh-release.keystore"
    if not keystore.exists():
        subprocess.run(
            [
                "keytool", "-genkeypair", "-v",
                "-keystore", str(keystore),
                "-alias", "bidesh",
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
                "-storepass", keystore_pass, "-keypass", keystore_pass,
                "-dname", "CN=Bidesh Nepal, OU=Mobile, O=Bidesh, L=Kathmandu, C=NP",
            ],
            check=True,
        )

    signer_dir = build_apk_dir / "signer"
    signer_dir.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["javac", "-cp", str(TOOLCHAIN / "apksig.jar"), "-d", str(signer_dir), str(WORKSPACE / "tools/ApkSignAndVerify.java")],
        check=True,
    )

    DIST_DIR.mkdir(parents=True, exist_ok=True)
    signed_apk = DIST_DIR / f"Bidesh-v{VERSION_NAME}.apk"
    res = subprocess.run(
        [
            "java", "-cp", f"{signer_dir}:{TOOLCHAIN / 'apksig.jar'}",
            "ApkSignAndVerify",
            str(unsigned_apk), str(signed_apk), str(keystore), keystore_pass, "bidesh",
        ],
        check=True,
        capture_output=True,
        text=True,
    )
    print("     ", res.stdout.strip(), flush=True)

    dl_apk = Path(f"/sdcard/Download/Bidesh-v{VERSION_NAME}.apk")
    if dl_apk.parent.exists():
        shutil.copy2(signed_apk, dl_apk)
    print(f"SUCCESS: Signed APK ready at {signed_apk} ({signed_apk.stat().st_size // 1024} KB)", flush=True)
    return signed_apk


if __name__ == "__main__":
    run_unit_tests()
    build_apk()
