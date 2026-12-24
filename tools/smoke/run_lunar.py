#!/usr/bin/env python3
# Julia
# A visual customization mod for Minecraft using Minecraft Forge.
# https://github.com/opZywl/juliavisuals
# Reference: https://lucas-lima.xyz

"""Runs real Lunar Client 1.8.9 in a sandbox and waits for ZAVZ to load a test build of Julia."""
import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import time
import zipfile
from pathlib import Path

LUNAR = Path(os.environ["USERPROFILE"]) / ".lunarclient"
MULTIVER = LUNAR / "offline" / "multiver"
PAYLOAD_LINE = re.compile(rb"Zywl-Payload-Class:[^\r\n]*")
CLASSPATH = [
    "common-0.1.0-SNAPSHOT-all-nomappings.jar",
    "lunar-platform-mappings-v1_8.jar",
    "optifine-0.1.0-SNAPSHOT-all.jar",
    "genesis-0.1.0-SNAPSHOT-all.jar",
    "legacy-0.1.0-SNAPSHOT-all-nomappings.jar",
    "lunar-lang.jar",
    "lunar.jar",
]


def test_jar(visuals, smoke, output):
    with zipfile.ZipFile(visuals) as main, zipfile.ZipFile(smoke) as extra, zipfile.ZipFile(output, "w", zipfile.ZIP_STORED) as merged:
        for item in main.infolist():
            data = main.read(item.filename)
            if item.filename == "META-INF/MANIFEST.MF":
                data = PAYLOAD_LINE.sub(b"Zywl-Payload-Class: xyz.zywl.visuals.smoke.SmokeBootstrap", data)
            merged.writestr(item.filename, data)
        for item in extra.infolist():
            if item.filename.startswith(("xyz/zywl/visuals/smoke/", "xyz/zywl/visuals/core/SmokeEvents")):
                merged.writestr(item.filename, extra.read(item.filename))


def newest(folder):
    candidates = [path for path in folder.iterdir() if path.is_dir()]
    return max(candidates, key=lambda path: path.stat().st_mtime)


def natives():
    folders = [path for path in (MULTIVER / "natives").iterdir() if (path / "lwjgl64.dll").is_file()]
    return max(folders, key=lambda path: path.stat().st_mtime)


def java():
    runtimes = [runtime for holder in (LUNAR / "jre").iterdir() for runtime in holder.iterdir() if (runtime / "bin" / "javaw.exe").is_file()]
    return max(runtimes, key=lambda path: path.name) / "bin" / "javaw.exe"


def external_files():
    names = ["OptiFine_v1_8.jar"]
    for path in sorted(MULTIVER.rglob("*.json")):
        relative = path.relative_to(MULTIVER)
        if relative.parts[0] not in ("cache", "natives", "overrides"):
            names.append(relative.as_posix())
    return ",".join(names)


def log_config(sandbox):
    log = sandbox / "logs" / "latest.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    config = sandbox / "log4j.xml"
    config.write_text(
        f"""<?xml version="1.0" encoding="UTF-8"?>
<Configuration status="WARN">
  <Appenders>
    <File name="File" fileName="{log}" immediateFlush="true" append="false">
      <PatternLayout pattern="[%d{{HH:mm:ss}}] [%t/%level]: %msg{{nolookups}}%n"/>
    </File>
  </Appenders>
  <Loggers>
    <Root level="info"><AppenderRef ref="File"/></Root>
  </Loggers>
</Configuration>
""",
        encoding="utf-8",
    )
    return config, log


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", required=True, type=Path)
    parser.add_argument("--name", required=True)
    parser.add_argument("--visuals", required=True, type=Path)
    parser.add_argument("--smoke-jar", required=True, type=Path)
    parser.add_argument("--scenario", default="full")
    parser.add_argument("--timeout", type=int, default=600)
    parser.add_argument("--seed-home", type=Path)
    parser.add_argument("--variant", default="")
    args = parser.parse_args()

    sandbox = args.root / args.name
    if sandbox.exists():
        shutil.rmtree(sandbox)
    game = sandbox / "game"
    home = sandbox / "home"
    smoke = sandbox / "smoke"
    for folder in (game, home, smoke):
        folder.mkdir(parents=True)
    if args.seed_home:
        shutil.copytree(args.seed_home, home, dirs_exist_ok=True)
    (game / "options.txt").write_text("lang:en_US\npauseOnLostFocus:false\nguiScale:2\nrenderDistance:6\nsoundCategory_master:0.0\ntutorialStep:none\n", encoding="utf-8")
    jar = sandbox / "julia-lunar-test.jar"
    test_jar(args.visuals, args.smoke_jar, jar)
    config, log = log_config(sandbox)

    classpath = os.pathsep.join(str(MULTIVER / name) for name in CLASSPATH)
    ui = newest(LUNAR / "ui")
    command = [
        str(java()),
        "--add-modules", "jdk.naming.dns",
        "--add-exports", "jdk.naming.dns/com.sun.jndi.dns=java.naming",
        "-Dlog4j2.formatMsgNoLookups=true",
        "--add-opens", "java.base/java.io=ALL-UNNAMED",
        "-Dlunar.webosr.url=file:index.html",
        "-Xmx3072m",
        f"-Djava.library.path={natives()}",
        f"-Dlog4j.configurationFile={config}",
        f"-Dichor.logsFile={sandbox / 'logs' / 'ichor-boot.log'}",
        f"-Dichor.fabric.localModPath={sandbox / 'mods'}",
        "-Dichor.usingIsolatedProfiles=true",
        f"-Duser.home={home}",
        f"-Dsmoke.out={smoke}",
        f"-Dsmoke.scenario={args.scenario}",
        f"-Dsmoke.variant={args.variant}",
        "-XX:+DisableAttachMechanism",
        "-cp", classpath,
        "com.moonsworth.lunar.genesis.Genesis",
        "--version", "1.8.9",
        "--launcherVersion", "3.7.31-ow",
        "--username", "JuliaTest",
        "--uuid", "11111111222233334444555555555555",
        "--accessToken", "0",
        "--userProperties", "{}",
        "--assetIndex", "1.8",
        "--gameDir", str(game),
        "--assetsDir", str(LUNAR / "shared" / "assets"),
        "--texturesDir", str(LUNAR / "textures"),
        "--uiDir", str(ui),
        "--webosrDir", str(natives()),
        "--workingDirectory", ".",
        "--classpathDir", str(MULTIVER),
        "--width", "1280",
        "--height", "720",
        "--ichorClassPath", ",".join(CLASSPATH),
        "--ichorExternalFiles", external_files(),
    ]
    stdout_path = sandbox / "stdout.txt"
    started = time.time()
    environment = dict(os.environ, USERPROFILE=str(home), HOME=str(home))
    with open(stdout_path, "wb") as stdout:
        process = subprocess.Popen(command, cwd=game, env=environment, stdout=stdout, stderr=subprocess.STDOUT, creationflags=0x08000000)
    (sandbox / "pid.txt").write_text(str(process.pid), encoding="utf-8")
    ready = False
    deadline = started + args.timeout
    while process.poll() is None and time.time() < deadline:
        if not ready and log.is_file() and b"Starting Lunar client" in log.read_bytes():
            time.sleep(25)
            (smoke / "ready.flag").write_text("ready", encoding="utf-8")
            ready = True
        time.sleep(0.5)
    timed_out = process.poll() is None
    if timed_out:
        process.kill()
        process.wait(30)
    report = smoke / "report.txt"
    text = report.read_text(encoding="utf-8", errors="replace").splitlines() if report.is_file() else []
    lines = log.read_text(encoding="utf-8", errors="replace").splitlines() if log.is_file() else []
    interesting = [line[:300] for line in lines if re.search(r"\[Julia\]|Julia|xyz\.zywl|NoSuch|NoClassDef|IllegalAccess|VerifyError|ClassFormat", line)]
    (smoke / "julia-log.txt").write_text("\n".join(interesting), encoding="utf-8")
    crashes = sorted(str(path) for path in (game / "crash-reports").glob("*.txt")) if (game / "crash-reports").is_dir() else []
    summary = {
        "exit_code": process.returncode,
        "seconds": round(time.time() - started),
        "timed_out": timed_out,
        "ready": ready,
        "finished": any(" FINISHED" in line for line in text),
        "crash_reports": crashes,
        "native_crashes": [str(path) for path in game.glob("hs_err_pid*")],
        "report_errors": [line[:600] for line in text if " ERROR " in line or " TIMEOUT " in line][:40],
        "report_tail": [line[:200] for line in text[-5:]],
        "visuals_log": interesting[:40],
        "screenshots": sorted(path.name for path in (smoke / "screenshots").glob("*.png")) if (smoke / "screenshots").is_dir() else [],
        "test_jar": str(jar),
    }
    (sandbox / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")
    print(json.dumps(summary, indent=2))
    return 0 if summary["finished"] and not crashes else 1


if __name__ == "__main__":
    sys.exit(main())
