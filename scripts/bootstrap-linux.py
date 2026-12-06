#!/usr/bin/env python3
"""Provision the pinned Ubuntu 24.04 x86_64 build and Android fixture tools.

This installs only under ../toolchains. It does not build the app, start an
emulator, call the app's service, or modify system packages. SDK license acceptance
is part of the previously authorized development environment setup.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
from urllib.parse import urlparse
import zipfile

SNAPSHOT = "https://snapshot.ubuntu.com/ubuntu/20260828T000000Z/"
INPUTS = {
    "openjdk-17-jre-headless_17.0.20+8-1~24.04_amd64.deb": (
        SNAPSHOT + "pool/main/o/openjdk-17/openjdk-17-jre-headless_17.0.20+8-1~24.04_amd64.deb",
        "2d5da465ef18c4db26e1d231262d7715e77824aa1f5e1af00883abe8a9369944"),
    "openjdk-17-jdk-headless_17.0.20+8-1~24.04_amd64.deb": (
        SNAPSHOT + "pool/main/o/openjdk-17/openjdk-17-jdk-headless_17.0.20+8-1~24.04_amd64.deb",
        "24a6fc05d51f205b4de06f78621c37f27d1e87673aa55507cf38d20f7eb38968"),
    "commandlinetools-linux-15859902_latest.zip": (
        "https://dl.google.com/android/repository/commandlinetools-linux-15859902_latest.zip",
        "4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583"),
    "libxkbfile1_1.1.0-1build4_amd64.deb": (
        SNAPSHOT + "pool/main/libx/libxkbfile/libxkbfile1_1.1.0-1build4_amd64.deb",
        "22ac5b7dca740e606261cebdfaf1a07738e92ad3d123570694374ddb4d5afea2"),
}
PACKAGES = ["platforms;android-36", "build-tools;35.0.0", "platform-tools",
            "emulator", "system-images;android-30;aosp_atd;x86_64"]


def sha256(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def fetch(downloads, name):
    url, expected = INPUTS[name]
    target = downloads / name
    if target.is_file() and sha256(target) == expected:
        return target
    partial = target.with_suffix(target.suffix + ".part")
    subprocess.run(["curl", "--location", "--fail", "--retry", "2",
                    "--connect-timeout", "30", "--output", str(partial), url], check=True)
    if sha256(partial) != expected:
        raise RuntimeError("Checksum mismatch: " + name)
    partial.replace(target)
    return target


def extract_zip(archive, destination):
    with zipfile.ZipFile(archive) as z:
        for item in z.infolist():
            target = destination / item.filename
            if not target.resolve().is_relative_to(destination.resolve()):
                raise RuntimeError("Unsafe ZIP member")
            z.extract(item, destination)
            mode = item.external_attr >> 16
            if mode:
                target.chmod(mode)


def normalize_sdk(sdk):
    # Current repository packages can contain one extra top-level directory.
    # Keep sdkmanager's package.xml in the install root.
    for root, marker in [(sdk / "platforms/android-36", "android.jar"),
                         (sdk / "build-tools/35.0.0", "aapt2"),
                         (sdk / "platform-tools", "adb"),
                         (sdk / "system-images/android-30/aosp_atd/x86_64", "system.img")]:
        if not root.is_dir():
            raise RuntimeError("Missing installed SDK package: " + str(root))
        if (root / marker).is_file():
            continue
        candidates = [p for p in root.iterdir() if p.is_dir() and (p / marker).is_file()]
        if len(candidates) != 1:
            raise RuntimeError("Cannot locate " + str(root / marker))
        nested = candidates[0]
        for child in nested.iterdir():
            if child.name == "package.xml" and (root / child.name).exists():
                continue
            target = root / child.name
            if target.exists():
                raise RuntimeError("Refusing SDK normalization overwrite: " + str(target))
            shutil.move(str(child), str(target))
        shutil.rmtree(nested)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--toolchains", type=Path,
                        default=Path(__file__).resolve().parents[2] / "toolchains")
    parser.add_argument("--skip-sdk", action="store_true", help="Provision JDK/native libs only")
    args = parser.parse_args()
    runtime = args.toolchains.resolve()
    downloads = runtime / "downloads"
    downloads.mkdir(parents=True, exist_ok=True)
    archives = {name: fetch(downloads, name) for name in INPUTS}
    jdk = runtime / "jdk17-local"
    # Extract both packages instead of relying on a mutable system JRE. Avoid
    # replacing a complete JDK on an ordinary rerun, which may be in use.
    jdk_stamp = jdk / ".bootstrap-inputs.json"
    expected_stamp = {name: pair[1] for name, pair in INPUTS.items()
                      if name.startswith("openjdk-")}
    complete = all((jdk / name).is_file() for name in
                   ["bin/java", "bin/javac", "lib/modules", "jmods/java.base.jmod"])
    recorded = json.loads(jdk_stamp.read_text()) if jdk_stamp.is_file() else None
    if not complete or recorded != expected_stamp:
        with tempfile.TemporaryDirectory(prefix="jdk-extract-", dir=runtime) as temp:
            extracted = Path(temp)
            for name in expected_stamp:
                subprocess.run(["dpkg-deb", "-x", str(archives[name]), temp], check=True)
            source = extracted / "usr/lib/jvm/java-17-openjdk-amd64"
            if jdk.exists():
                shutil.rmtree(jdk)
            shutil.copytree(source, jdk, symlinks=True)
            # Debian uses absolute /etc links. Materialize those config files locally.
            for path in jdk.rglob("*"):
                if not path.is_symlink():
                    continue
                target = os.readlink(path)
                if target.startswith("/etc/"):
                    packaged = extracted / target.lstrip("/")
                    origin = packaged if packaged.is_file() else Path(target)
                    if origin.is_file():
                        path.unlink()
                        shutil.copy2(origin, path)
        jdk_stamp.write_text(json.dumps(expected_stamp, indent=2) + "\n")
    native = runtime / "native-libs"
    native.mkdir(exist_ok=True)
    subprocess.run(["dpkg-deb", "-x", str(archives["libxkbfile1_1.1.0-1build4_amd64.deb"]),
                    str(native)], check=True)
    sdk = runtime / "android-sdk"
    cli = sdk / "cmdline-tools/latest"
    if not (cli / "bin/sdkmanager").is_file():
        cli.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix="cli-extract-", dir=runtime) as temp:
            extract_zip(archives["commandlinetools-linux-15859902_latest.zip"], Path(temp))
            shutil.move(str(Path(temp) / "cmdline-tools"), str(cli))
    env = os.environ.copy()
    env.update(JAVA_HOME=str(jdk), ANDROID_HOME=str(sdk), ANDROID_SDK_ROOT=str(sdk))
    manager = [str(cli / "bin/sdkmanager"), "--sdk_root=" + str(sdk)]
    proxy = urlparse(env.get("HTTPS_PROXY") or env.get("HTTP_PROXY") or "")
    if proxy.hostname and proxy.port:
        manager += ["--proxy=http", "--proxy_host=" + proxy.hostname,
                    "--proxy_port=" + str(proxy.port)]
    if not args.skip_sdk:
        with (runtime / "sdk-provision.log").open("w") as log:
            subprocess.run(manager + ["--licenses"], input="y\n" * 100, text=True,
                           env=env, stdout=log, stderr=subprocess.STDOUT, check=True)
            subprocess.run(manager + PACKAGES, env=env, stdout=log,
                           stderr=subprocess.STDOUT, check=True)
        normalize_sdk(sdk)
    properties = {}
    if sdk.exists():
        for path in sdk.rglob("source.properties"):
            properties[str(path.relative_to(sdk))] = path.read_text(errors="replace")
    manifest = {"host": "Ubuntu 24.04 x86_64", "inputs": {
        name: {"url": pair[0], "sha256": pair[1]} for name, pair in INPUTS.items()},
        "sdk_packages_requested": PACKAGES, "sdk_source_properties": properties,
        "notes": "SDKmanager verifies repository archive checksums. Package IDs can acquire newer revisions; installed revisions are recorded here.",
        "java_home": str(jdk), "android_home": str(sdk),
        "ld_library_path_prefix": str(native / "usr/lib/x86_64-linux-gnu")}
    (runtime / "provisioning-manifest.json").write_text(json.dumps(manifest, indent=2) + "\n")
    print(json.dumps({key: manifest[key] for key in
                      ["java_home", "android_home", "ld_library_path_prefix"]}, indent=2))


if __name__ == "__main__":
    main()
