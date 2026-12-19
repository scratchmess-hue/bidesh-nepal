"""Build, JUnit Test, DEX (Google D8), Package (aapt2 + AndroidX Compose), & Sign BIDESH APK on Android ARM64."""
from __future__ import annotations

import math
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
EXTRA_DEPS = WORKSPACE / "chyau-rakshak-nepal" / ".extra_deps"
AAPT2_BIN = "/data/data/com.vscodroid/pc/usr/bin/aapt2"
BUILD_DIR = REPO_ROOT / ".local_build"
DIST_DIR = REPO_ROOT / "dist"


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

            # Maroon base
            r, g, b = 110, 20, 35
            d_center = math.hypot(dx, dy)
            # Gold passport emblem ring + meridian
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


def run_aapt2(args: list[str]) -> None:
    res = subprocess.run(["pc-run", AAPT2_BIN, "--", *args], capture_output=True, text=True)
    if res.returncode != 0:
        raise RuntimeError(f"aapt2 failed: {res.stdout}\n{res.stderr}")
    if '"exitCode": 0' not in res.stdout and '"exitCode":0' not in res.stdout:
        raise RuntimeError(f"aapt2 pc-run error:\n{res.stdout}\n{res.stderr}")


def collect_dep_jars() -> list[Path]:
    jars: list[Path] = []
    for d in (TC_DEPS, EXTRA_DEPS):
        if d.exists():
            jars.extend(sorted(d.glob("*.jar")))
    return jars


def generate_androidx_stub_resources(jars: list[Path], res_values_dir: Path) -> dict[str, dict[str, set[str]]]:
    import re
    by_pkg: dict[str, dict[str, set[str]]] = {}
    strings, ids, bools, integers, dimens, colors, styles = set(), set(), set(), set(), set(), set(), set()

    for jar in jars:
        with zipfile.ZipFile(jar, "r") as zf:
            for name in zf.namelist():
                if not (name.endswith(".class") and "/R$" in name):
                    continue
                pkg = name.rsplit("/R$", 1)[0].replace("/", ".")
                kind = name.rsplit("/R$", 1)[1].removesuffix(".class")
                data = zf.read(name)
                tokens = set(re.findall(rb"[A-Za-z_][A-Za-z0-9_]{2,}", data))
                pkg_map = by_pkg.setdefault(pkg, {})
                fld_set = pkg_map.setdefault(kind, set())
                for t_bytes in tokens:
                    t = t_bytes.decode("ascii", errors="ignore")
                    if t in ("java", "lang", "Object", "ConstantValue", "Code", "LineNumberTable", "SourceFile", "R", kind):
                        continue
                    fld_set.add(t)
                    if kind == "string":
                        strings.add(t)
                    elif kind == "id":
                        ids.add(t)
                    elif kind == "bool":
                        bools.add(t)
                    elif kind == "integer":
                        integers.add(t)
                    elif kind == "dimen":
                        dimens.add(t)
                    elif kind == "color":
                        colors.add(t)
                    elif kind == "style":
                        styles.add(t)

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
    return by_pkg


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

    res_stage = build_apk_dir / "res_stage"
    shutil.copytree(ANDROID_ROOT / "app/src/main/res", res_stage)
    generate_bidesh_icon(res_stage / "mipmap-xxxhdpi/ic_launcher.png", 192)
    generate_bidesh_icon(res_stage / "mipmap-xhdpi/ic_launcher.png", 96)

    dep_jars = collect_dep_jars()
    print(f"[2/6] Linking resources with aapt2 ({len(dep_jars)} AndroidX/Compose jars)...", flush=True)
    by_pkg = generate_androidx_stub_resources(dep_jars, res_stage / "values")

    compiled_res = build_apk_dir / "compiled_res"
    compiled_res.mkdir()
    res_files = [str(p) for p in res_stage.rglob("*") if p.is_file()]
    run_aapt2(["compile", "-o", str(compiled_res), *res_files])

    gen_java = build_apk_dir / "gen_java"
    gen_java.mkdir()
    res_apk = build_apk_dir / "resources.ap_"
    flat_files = [str(p) for p in compiled_res.glob("*.flat")]
    pkg_args = []
    for pkg in sorted(by_pkg.keys()):
        if pkg != "np.org.bidesh":
            pkg_args.extend(["--extra-packages", pkg])

    run_aapt2([
        "link",
        "-I", str(TOOLCHAIN / "android-35.jar"),
        "--manifest", str(ANDROID_ROOT / "app/src/main/AndroidManifest.xml"),
        "-A", str(ANDROID_ROOT / "app/src/main/assets"),
        "--min-sdk-version", "26",
        "--target-sdk-version", "35",
        "--version-code", "1",
        "--version-name", "1.0.0",
        "--java", str(gen_java),
        *pkg_args,
        "--auto-add-overlay",
        "-o", str(res_apk),
        *flat_files,
    ])
    fill_missing_r_java_stubs(by_pkg, gen_java)

    print("[3/6] Compiling R.java + Kotlin/Compose sources...", flush=True)
    r_classes = build_apk_dir / "r_classes"
    r_classes.mkdir()
    r_java_files = [str(p) for p in gen_java.rglob("*.java")]
    subprocess.run(
        ["javac", "--release", "17", "-d", str(r_classes), *r_java_files],
        check=True,
    )

    kt_classes = build_apk_dir / "kt_classes"
    kt_classes.mkdir()
    compiler_cp = ":".join(
        str(TC_KOTLIN / j)
        for j in ("kotlin-compiler-embeddable.jar", "kotlin-stdlib.jar", "kotlin-reflect.jar", "kotlinx-coroutines-core.jar", "annotations.jar")
    )
    app_cp = ":".join([
        str(TOOLCHAIN / "android-35.jar"),
        str(r_classes),
        str(TC_KOTLIN / "kotlin-stdlib.jar"),
        str(TC_KOTLIN / "kotlinx-coroutines-core.jar"),
        *[str(j) for j in dep_jars],
    ])
    kt_files = [str(p) for p in (ANDROID_ROOT / "app/src/main/kotlin").rglob("*.kt")]
    subprocess.run(
        [
            "java", "-Xmx1536m", "-cp", compiler_cp,
            "org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
            "-no-stdlib", "-no-reflect", "-jvm-target", "17",
            f"-Xplugin={TC_KOTLIN / 'kotlin-compose-plugin.jar'}",
            "-classpath", app_cp,
            "-d", str(kt_classes),
            *kt_files,
        ],
        check=True,
    )

    print("[4/6] Dexing classes with Google D8...", flush=True)
    dex_out = build_apk_dir / "dex"
    dex_out.mkdir()
    r_jar = build_apk_dir / "r_classes.jar"
    kt_jar = build_apk_dir / "kt_classes.jar"
    subprocess.run(["jar", "cf", str(r_jar), "-C", str(r_classes), "."], check=True)
    subprocess.run(["jar", "cf", str(kt_jar), "-C", str(kt_classes), "."], check=True)

    d8_inputs = [
        str(kt_jar),
        str(r_jar),
        str(TC_KOTLIN / "kotlin-stdlib.jar"),
        str(TC_KOTLIN / "kotlinx-coroutines-core.jar"),
        *[str(j) for j in dep_jars],
    ]
    subprocess.run(
        [
            "java", "-Xmx1536m", "-cp", str(TOOLCHAIN / "r8.jar"),
            "com.android.tools.r8.D8",
            "--min-api", "26",
            "--lib", str(TOOLCHAIN / "android-35.jar"),
            "--output", str(dex_out),
            *d8_inputs,
        ],
        check=True,
    )

    print("[5/6] Packaging & signing Bidesh-v1.0.0.apk...", flush=True)
    unsigned_apk = build_apk_dir / "bidesh-unsigned.apk"
    shutil.copy2(res_apk, unsigned_apk)
    with zipfile.ZipFile(unsigned_apk, "a", compression=zipfile.ZIP_DEFLATED) as zf:
        for dex_file in sorted(dex_out.glob("classes*.dex")):
            zf.write(dex_file, dex_file.name)

    keystore = ANDROID_ROOT / "bidesh-release.keystore"
    if not keystore.exists():
        subprocess.run(
            [
                "keytool", "-genkeypair", "-v",
                "-keystore", str(keystore),
                "-alias", "bidesh",
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
                "-storepass", "bidesh2026", "-keypass", "bidesh2026",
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
    signed_apk = DIST_DIR / "Bidesh-v1.0.0.apk"
    res = subprocess.run(
        [
            "java", "-cp", f"{signer_dir}:{TOOLCHAIN / 'apksig.jar'}",
            "ApkSignAndVerify",
            str(unsigned_apk), str(signed_apk), str(keystore), "bidesh2026", "bidesh",
        ],
        check=True,
        capture_output=True,
        text=True,
    )
    print("     ", res.stdout.strip(), flush=True)
    dl_apk = Path("/sdcard/Download/Bidesh-v1.0.0.apk")
    if dl_apk.parent.exists():
        shutil.copy2(signed_apk, dl_apk)
    print(f"[6/6] SUCCESS: Signed APK ready at {signed_apk} ({signed_apk.stat().st_size // 1024} KB)", flush=True)
    return signed_apk


if __name__ == "__main__":
    run_unit_tests()
    build_apk()
