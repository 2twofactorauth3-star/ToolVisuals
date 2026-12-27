from pathlib import Path
import hashlib
import json
import os
import re
import shutil
import subprocess

source = Path(__file__).resolve().parent
root = source.parents[1]
output = root / "src/main/resources/META-INF/toolvisuals/frame"
output.mkdir(parents=True, exist_ok=True)
binary = output / "toolvisuals_frame.dll"
work = root / "build/frame-core"
work.mkdir(parents=True, exist_ok=True)
compiler = os.getenv("RUSTC") or shutil.which("rustc") or root / "build/rust-bootstrap/toolchain/bin/rustc.exe"
sysroot = Path(subprocess.check_output([compiler, "--print", "sysroot"], text=True).strip())
linker = sysroot / "lib/rustlib/x86_64-pc-windows-gnu/bin/self-contained/x86_64-w64-mingw32-gcc.exe"
command = [compiler, "--edition=2021", "--crate-type=cdylib", "--crate-name=toolvisuals_frame",
           "--target=x86_64-pc-windows-gnu", "-Copt-level=3", "-Cpanic=abort", "-Cstrip=symbols",
           "-Ccodegen-units=1", "-Clto=fat", "-Clink-arg=-Wl,--no-insert-timestamp",
           "--remap-path-prefix", str(root) + "=.", source / "lib.rs", "-o", work / binary.name]
if linker.is_file():
    command.extend(["-C", "linker=" + str(linker)])
subprocess.run(command, cwd=work, check=True)
shutil.copyfile(work / binary.name, binary)

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

metadata = {"abi": 1, "target": "x86_64-pc-windows-gnu", "sha256": digest(binary),
            "rustc": subprocess.check_output([compiler, "--version"], text=True).strip(),
            "sources": {p.name: digest(p) for p in sorted(source.glob("*.rs"))}}
(output / "frame.json").write_text(json.dumps(metadata, indent=2) + "\n", encoding="utf-8")
bridge = root / "src/main/java/ru/he3hauka/toolvisuals/client/optimization/frame/FrameCore.java"
text = bridge.read_text(encoding="utf-8")
updated, count = re.subn(r'DIGEST = "[0-9a-f]{64}"', 'DIGEST = "' + metadata["sha256"] + '"', text)
if count != 1:
    raise RuntimeError("Missing frame library hash pin")
bridge.write_text(updated, encoding="utf-8", newline="\n")
print("FRAME_CORE_OK", binary.stat().st_size, metadata["sha256"])
