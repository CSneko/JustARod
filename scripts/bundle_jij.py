#!/usr/bin/env python3
"""
Build Jar-in-Jar (JiJ) bundled Fabric & NeoForge release JARs using the latest
Minecraft-compatible versions published on Modrinth.

Fabric bundled JAR JiJs:
  - toNeko (Modrinth slug: tonekomod, loader: fabric)
  - Fabric Language Kotlin (fabric-language-kotlin, loader: fabric)
  - GeckoLib (geckolib, loader: fabric)
  (preserving any existing META-INF/jars/* already inside the Fabric JAR, e.g. teamreborn:energy)

NeoForge bundled JAR JiJs (via META-INF/jarjar/metadata.json):
  - Forgified Fabric API (forgified-fabric-api, loader: neoforge)
  - Kotlin for Forge (kotlin-for-forge, loader: neoforge)
  - toNeko (tonekomod, loader: neoforge)
  - GeckoLib (geckolib, loader: neoforge)
"""
import argparse
import json
import os
import re
import shutil
import sys
import tempfile
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

USER_AGENT = "CSneko/JustARod-Release-Bundler (https://github.com/CSneko/JustARod)"

FABRIC_BUNDLES = [
    ("tonekomod", "toNeko (Fabric)"),
    ("fabric-language-kotlin", "Fabric Language Kotlin"),
    ("geckolib", "GeckoLib (Fabric)"),
]

NEOFORGE_BUNDLES = [
    ("forgified-fabric-api", "Forgified Fabric API", "org.sinytra.forgified-fabric-api", "forgified-fabric-api"),
    ("kotlin-for-forge", "Kotlin for Forge", "thedarkcolour", "kotlinforforge-neoforge"),
    ("tonekomod", "toNeko (NeoForge)", "org.cneko.toneko", "toneko-neoforge"),
    ("geckolib", "GeckoLib (NeoForge)", "com.geckolib", "geckolib-neoforge"),
]


def http_get_json(url: str):
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read().decode("utf-8"))


def download_file(url: str, dest: Path) -> None:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=90) as resp, open(dest, "wb") as out:
        shutil.copyfileobj(resp, out)


def resolve_modrinth_latest(slug: str, loader: str, mc_version: str) -> dict:
    qs = urllib.parse.urlencode({
        "loaders": json.dumps([loader]),
        "game_versions": json.dumps([mc_version]),
    })
    url = f"https://api.modrinth.com/v2/project/{slug}/version?{qs}"
    versions = http_get_json(url)
    if not versions:
        raise RuntimeError(
            f"No Modrinth version found for project '{slug}' (loader={loader}, mc={mc_version})"
        )
    # Prefer latest release; fall back to latest beta/alpha if no release exists yet
    chosen = next((v for v in versions if v.get("version_type") == "release"), versions[0])
    primary = next((f for f in chosen["files"] if f.get("primary")), chosen["files"][0])
    return {
        "slug": slug,
        "loader": loader,
        "version_number": chosen["version_number"],
        "version_id": chosen["id"],
        "filename": primary["filename"],
        "url": primary["url"],
    }


def sanitize_artifact_version(raw_ver: str) -> str:
    """Keep a valid Maven/NeoForge JarJar artifactVersion string."""
    cleaned = raw_ver.strip()
    # Strip any leading 'v'/'V' if present
    cleaned = re.sub(r"^[vV](?=\d)", "", cleaned)
    return cleaned or "1.0.0"


def build_fabric_bundled(base_jar: Path, out_jar: Path, mc_version: str, cache_dir: Path) -> list[dict]:
    resolved = []
    downloaded: list[tuple[dict, Path]] = []
    for slug, label in FABRIC_BUNDLES:
        info = resolve_modrinth_latest(slug, "fabric", mc_version)
        info["label"] = label
        dst = cache_dir / info["filename"]
        if not dst.exists():
            print(f"[Fabric JiJ] Downloading {label}: {info['filename']} ({info['version_number']})")
            download_file(info["url"], dst)
        resolved.append(info)
        downloaded.append((info, dst))

    out_jar.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(base_jar, "r") as zin, zipfile.ZipFile(out_jar, "w", compression=zipfile.ZIP_DEFLATED) as zout:
        fmj_raw = zin.read("fabric.mod.json").decode("utf-8")
        fmj = json.loads(fmj_raw)
        jars_list = list(fmj.get("jars", []))
        existing_paths = {entry.get("file") for entry in jars_list if isinstance(entry, dict)}

        # Copy everything from base JAR except fabric.mod.json (which we rewrite with added JiJ entries)
        for item in zin.infolist():
            if item.filename == "fabric.mod.json":
                continue
            data = zin.read(item.filename)
            zout.writestr(item, data)

        # Add each Modrinth dependency JAR into META-INF/jars/
        for info, jar_path in downloaded:
            entry_path = f"META-INF/jars/{info['filename']}"
            if entry_path not in existing_paths:
                jars_list.append({"file": entry_path})
                existing_paths.add(entry_path)
            # Store nested JARs with ZIP_STORED so Fabric Loader can mount them cleanly & fast
            zi = zipfile.ZipInfo(entry_path)
            zi.compress_type = zipfile.ZIP_STORED
            zout.writestr(zi, jar_path.read_bytes())

        fmj["jars"] = jars_list
        zout.writestr("fabric.mod.json", json.dumps(fmj, ensure_ascii=False, indent=2) + "\n")

    print(f"[Fabric JiJ] Wrote {out_jar} ({out_jar.stat().st_size / (1024 * 1024):.2f} MiB)")
    return resolved


def build_neoforge_bundled(base_jar: Path, out_jar: Path, mc_version: str, cache_dir: Path) -> list[dict]:
    resolved = []
    downloaded: list[tuple[dict, Path, str, str]] = []
    for slug, label, group, artifact in NEOFORGE_BUNDLES:
        info = resolve_modrinth_latest(slug, "neoforge", mc_version)
        info["label"] = label
        dst = cache_dir / info["filename"]
        if not dst.exists():
            print(f"[NeoForge JiJ] Downloading {label}: {info['filename']} ({info['version_number']})")
            download_file(info["url"], dst)
        resolved.append(info)
        downloaded.append((info, dst, group, artifact))

    out_jar.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(base_jar, "r") as zin, zipfile.ZipFile(out_jar, "w", compression=zipfile.ZIP_DEFLATED) as zout:
        existing_meta = {"jars": []}
        if "META-INF/jarjar/metadata.json" in zin.namelist():
            existing_meta = json.loads(zin.read("META-INF/jarjar/metadata.json").decode("utf-8"))
        jar_entries = list(existing_meta.get("jars", []))
        existing_paths = {e.get("path") for e in jar_entries if isinstance(e, dict)}

        for item in zin.infolist():
            if item.filename == "META-INF/jarjar/metadata.json":
                continue
            zout.writestr(item, zin.read(item.filename))

        for info, jar_path, group, artifact in downloaded:
            entry_path = f"META-INF/jarjar/{info['filename']}"
            ver = sanitize_artifact_version(info["version_number"])
            if entry_path not in existing_paths:
                jar_entries.append({
                    "identifier": {
                        "group": group,
                        "artifact": artifact,
                    },
                    "version": {
                        "range": f"[{ver},)",
                        "artifactVersion": ver,
                    },
                    "path": entry_path,
                    "isObfuscated": False,
                })
                existing_paths.add(entry_path)
            zi = zipfile.ZipInfo(entry_path)
            zi.compress_type = zipfile.ZIP_STORED
            zout.writestr(zi, jar_path.read_bytes())

        zout.writestr(
            "META-INF/jarjar/metadata.json",
            json.dumps({"jars": jar_entries}, ensure_ascii=False, indent=2) + "\n",
        )

    print(f"[NeoForge JiJ] Wrote {out_jar} ({out_jar.stat().st_size / (1024 * 1024):.2f} MiB)")
    return resolved


def read_gradle_prop(props_path: Path, key: str) -> str:
    for line in props_path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith(f"{key}="):
            return line.split("=", 1)[1].strip()
    raise KeyError(f"Property '{key}' not found in {props_path}")


def main() -> int:
    parser = argparse.ArgumentParser(description="Build Fabric & NeoForge Modrinth JiJ bundled release JARs.")
    parser.add_argument("--mc", help="Minecraft version (defaults to gradle.properties minecraft_version)")
    parser.add_argument("--version", help="Mod version (defaults to gradle.properties mod_version)")
    parser.add_argument("--fabric-jar", type=Path, help="Path to built standard Fabric JAR")
    parser.add_argument("--neoforge-jar", type=Path, help="Path to built standard NeoForge JAR")
    parser.add_argument("--out-dir", type=Path, default=Path("build/release-bundles"), help="Output directory")
    parser.add_argument("--manifest-md", type=Path, help="Optional path to write bundled versions Markdown summary")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent
    gradle_props = repo_root / "gradle.properties"
    mc_version = args.mc or read_gradle_prop(gradle_props, "minecraft_version")
    mod_version = args.version or read_gradle_prop(gradle_props, "mod_version")

    fabric_jar = args.fabric_jar or (repo_root / f"fabric/build/libs/JustARod-fabric-{mod_version}.jar")
    neoforge_jar = args.neoforge_jar or (repo_root / f"neoforge/build/libs/JustARod-neoforge-{mod_version}.jar")

    if not fabric_jar.is_file():
        print(f"ERROR: Fabric base JAR not found: {fabric_jar}", file=sys.stderr)
        return 1
    if not neoforge_jar.is_file():
        print(f"ERROR: NeoForge base JAR not found: {neoforge_jar}", file=sys.stderr)
        return 1

    out_dir = args.out_dir if args.out_dir.is_absolute() else (repo_root / args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    fabric_out = out_dir / f"JustARod-fabric-{mod_version}-bundled.jar"
    neoforge_out = out_dir / f"JustARod-neoforge-{mod_version}-bundled.jar"

    with tempfile.TemporaryDirectory(prefix="justarod-jij-") as td:
        cache_dir = Path(td)
        fabric_resolved = build_fabric_bundled(fabric_jar, fabric_out, mc_version, cache_dir)
        neoforge_resolved = build_neoforge_bundled(neoforge_jar, neoforge_out, mc_version, cache_dir)

    if args.manifest_md:
        lines = [
            f"### 整合依赖包（JiJ）内置版本（Minecraft `{mc_version}`）",
            "",
            f"- **`JustARod-fabric-{mod_version}-bundled.jar`**（仅需额外安装 Fabric API）：",
        ]
        for info in fabric_resolved:
            lines.append(f"  - {info['label']}: `{info['version_number']}` (`{info['filename']}`)")
        lines.append(f"- **`JustARod-neoforge-{mod_version}-bundled.jar`**（开箱即玩，已内置全部必选前置）：")
        for info in neoforge_resolved:
            lines.append(f"  - {info['label']}: `{info['version_number']}` (`{info['filename']}`)")
        args.manifest_md.parent.mkdir(parents=True, exist_ok=True)
        args.manifest_md.write_text("\n".join(lines) + "\n", encoding="utf-8")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
