#!/usr/bin/env python3
# Julia
# A visual customization mod for Minecraft using Minecraft Forge.
# https://github.com/opZywl/juliavisuals
# Reference: https://lucas-lima.xyz

"""Runs the real game in a sandbox and reports what happened to Julia.

The sandbox has its own game directory and its own user profile, so the user's
.minecraft and .zywl stay untouched. Assets and libraries are only read.
"""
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

MINECRAFT = Path(os.environ["APPDATA"]) / ".minecraft"
RUNTIME_ROOT = (
    Path(os.environ["LOCALAPPDATA"])
    / "Packages/Microsoft.4297127D64EC6_8wekyb3d8bbwe/LocalCache/Local/runtime"
)
JAVA8 = RUNTIME_ROOT / "jre-legacy/windows-x64/jre-legacy/bin/java.exe"
FORGE_ID = "1.8.9-forge1.8.9-11.15.1.2318-1.8.9"
JVM_FLAGS = [
    "-Xmx2G",
    "-XX:+UnlockExperimentalVMOptions",
    "-XX:+UseG1GC",
    "-XX:G1NewSizePercent=20",
    "-XX:G1ReservePercent=20",
    "-XX:MaxGCPauseMillis=50",
    "-XX:G1HeapRegionSize=32M",
]
OPTIONS = """lang:en_US
pauseOnLostFocus:false
guiScale:2
renderDistance:6
fancyGraphics:true
maxFps:120
soundCategory_master:0.0
soundCategory_music:0.0
tutorialStep:none
skipMultiplayerWarning:true
"""


def library_path(name):
    group, artifact, version = name.split(":")[:3]
    return MINECRAFT / "libraries" / Path(*group.split(".")) / artifact / version / f"{artifact}-{version}.jar"


def allowed(rules):
    if not rules:
        return True
    verdict = False
    for rule in rules:
        os_rule = rule.get("os")
        if os_rule is None or os_rule.get("name") == "windows":
            verdict = rule.get("action") == "allow"
    return verdict


def classpath_and_natives(sandbox):
    forge = json.loads((MINECRAFT / "versions" / FORGE_ID / f"{FORGE_ID}.json").read_text(encoding="utf-8"))
    base = json.loads((MINECRAFT / "versions/1.8.9/1.8.9.json").read_text(encoding="utf-8"))
    entries = []
    seen = set()
    natives = sandbox / "natives"
    natives.mkdir(parents=True, exist_ok=True)
    for library in forge["libraries"] + base["libraries"]:
        if not allowed(library.get("rules")):
            continue
        name = library["name"]
        if "natives" in library:
            suffix = library["natives"].get("windows")
            if not suffix:
                continue
            suffix = suffix.replace("${arch}", "64")
            group, artifact, version = name.split(":")[:3]
            jar = MINECRAFT / "libraries" / Path(*group.split(".")) / artifact / version / f"{artifact}-{version}-{suffix}.jar"
            if jar.is_file():
                with zipfile.ZipFile(jar) as archive:
                    for entry in archive.namelist():
                        if entry.lower().endswith(".dll"):
                            target = natives / Path(entry).name
                            if not target.exists():
                                target.write_bytes(archive.read(entry))
            continue
        key = ":".join(name.split(":")[:2])
        if key in seen:
            continue
        path = library_path(name)
        if path.is_file():
            seen.add(key)
            entries.append(str(path))
    entries.append(str(MINECRAFT / "versions/1.8.9/1.8.9.jar"))
    return os.pathsep.join(entries), natives


def collect(game, smoke, process_code, started, stdout_path):
    summary = {"exit_code": process_code, "seconds": round(time.time() - started)}
    crash_dir = game / "crash-reports"
    crashes = sorted(crash_dir.glob("*.txt")) if crash_dir.is_dir() else []
    summary["crash_reports"] = [str(path) for path in crashes]
    summary["native_crashes"] = [str(path) for path in game.glob("hs_err_pid*")]
    log = game / "logs/fml-client-latest.log"
    if not log.is_file():
        log = game / "logs/latest.log"
    lines = log.read_text(encoding="latin-1", errors="replace").splitlines() if log.is_file() else []
    interesting = []
    pattern = re.compile(r"(xyz\.zywl|Zywl Julia|\[Julia\]|/Julia\]|Hooks:|Hooks in:|Module '|NoClassDefFound|NoSuchField|NoSuchMethod|IllegalAccess|UnsatisfiedLink|VerifyError|ClassFormat|StackOverflow|OutOfMemory|FATAL)")
    for index, line in enumerate(lines):
        if pattern.search(line):
            interesting.append(line[:400])
            for follow in lines[index + 1 : index + 26]:
                if follow.startswith(("\tat ", "Caused by", "java.", "\t... ")) or re.match(r"^[a-zA-Z_.]+(Exception|Error)", follow):
                    interesting.append(follow[:300])
                else:
                    break
    (smoke / "julia-log.txt").write_text("\n".join(interesting), encoding="utf-8")
    summary["visuals_log_lines"] = len(interesting)
    summary["visuals_errors"] = [
        line[:300] for line in interesting if re.search(r"(/ERROR|/FATAL|Exception|Error:|failed during)", line) and not line.startswith("\t")
    ][:60]
    report = smoke / "report.txt"
    if report.is_file():
        text = report.read_text(encoding="utf-8", errors="replace").splitlines()
        summary["report_tail"] = [line[:300] for line in text[-6:]]
        summary["report_errors"] = [line[:600] for line in text if " ERROR " in line or " TIMEOUT " in line][:40]
        summary["states"] = [line[:1600] for line in text if " STATE " in line or " JULIA " in line][-6:]
        summary["finished"] = any(" FINISHED" in line for line in text)
    else:
        summary["finished"] = False
    summary["screenshots"] = sorted(path.name for path in (smoke / "screenshots").glob("*.png")) if (smoke / "screenshots").is_dir() else []
    summary["stdout"] = str(stdout_path)
    return summary


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", required=True, type=Path)
    parser.add_argument("--name", required=True)
    parser.add_argument("--smoke-jar", required=True, type=Path)
    parser.add_argument("--mod", action="append", default=[], type=Path)
    parser.add_argument("--external-load", action="store_true", help="wait at the main menu until a test build of ZAVZ, given the sandbox home, loads the project")
    parser.add_argument("--scenario", default="full")
    parser.add_argument("--timeout", type=int, default=1200)
    parser.add_argument("--seed-home", type=Path, help="directory copied over the sandbox user profile")
    parser.add_argument("--seed-game", type=Path, help="directory copied over the sandbox game directory")
    parser.add_argument("--width", type=int, default=1280)
    parser.add_argument("--height", type=int, default=720)
    args = parser.parse_args()

    sandbox = args.root / args.name
    if sandbox.exists():
        shutil.rmtree(sandbox)
    game = sandbox / "game"
    home = sandbox / "home"
    smoke = sandbox / "smoke"
    (game / "mods").mkdir(parents=True)
    home.mkdir(parents=True)
    smoke.mkdir(parents=True)
    (game / "options.txt").write_text(OPTIONS, encoding="utf-8")
    if args.seed_home:
        shutil.copytree(args.seed_home, home, dirs_exist_ok=True)
    if args.seed_game:
        shutil.copytree(args.seed_game, game, dirs_exist_ok=True)
    shutil.copy2(args.smoke_jar, game / "mods" / args.smoke_jar.name)
    for jar in args.mod:
        shutil.copy2(jar, game / "mods" / jar.name)

    classpath, natives = classpath_and_natives(sandbox)
    environment = dict(os.environ, USERPROFILE=str(home), HOME=str(home))
    environment.pop("_JAVA_OPTIONS", None)
    environment.pop("JAVA_TOOL_OPTIONS", None)
    mode = "zavz" if args.external_load else "mods"
    command = [
        str(JAVA8),
        *JVM_FLAGS,
        f"-Djava.library.path={natives}",
        "-Dfml.noGrab=true",
        f"-Duser.home={home}",
        f"-Dsmoke.out={smoke}",
        f"-Dsmoke.mode={mode}",
        f"-Dsmoke.scenario={args.scenario}",
        "-cp",
        classpath,
        "net.minecraft.launchwrapper.Launch",
        "--username", "JuliaTest",
        "--version", FORGE_ID,
        "--gameDir", str(game),
        "--assetsDir", str(MINECRAFT / "assets"),
        "--assetIndex", "1.8",
        "--uuid", "11111111222233334444555555555555",
        "--accessToken", "0",
        "--userProperties", "{}",
        "--userType", "legacy",
        "--width", str(args.width),
        "--height", str(args.height),
        "--tweakClass", "net.minecraftforge.fml.common.launcher.FMLTweaker",
    ]
    stdout_path = sandbox / "stdout.txt"
    started = time.time()
    with open(stdout_path, "wb") as stdout:
        process = subprocess.Popen(command, cwd=game, env=environment, stdout=stdout, stderr=subprocess.STDOUT, creationflags=0x08000000)
    (sandbox / "pid.txt").write_text(str(process.pid), encoding="utf-8")
    try:
        deadline = started + args.timeout
        while process.poll() is None and time.time() < deadline:
            time.sleep(0.5)
        timed_out = process.poll() is None
        if timed_out:
            process.kill()
            process.wait(30)
    finally:
        if process.poll() is None:
            process.kill()
    summary = collect(game, smoke, process.returncode, started, stdout_path)
    summary["timed_out"] = timed_out
    injected = smoke / "injected.flag"
    summary["external_load"] = injected.read_text(encoding="utf-8") if injected.is_file() else None
    summary["sandbox"] = str(sandbox)
    native_log = home / ".zywl/injector/native.log"
    if native_log.is_file():
        summary["native_log_tail"] = native_log.read_text(encoding="utf-8", errors="replace").splitlines()[-12:]
    (sandbox / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")
    print(json.dumps(summary, indent=2))
    return 0 if summary["finished"] and not summary["crash_reports"] and not summary["native_crashes"] else 1


if __name__ == "__main__":
    sys.exit(main())
