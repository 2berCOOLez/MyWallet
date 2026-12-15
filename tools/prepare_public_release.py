#!/usr/bin/env python3

import hashlib
from pathlib import Path
import re
import subprocess
import sys
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "dist" / "MyWallet-source.zip"
PATTERNS = {
    "private key": re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----"),
    "access token": re.compile(
        r"gh[pousr]_[A-Za-z0-9]{30,}|github_pat_[A-Za-z0-9_]{30,}|"
        r"(?:AKIA|ASIA)[A-Z0-9]{16}|AIza[A-Za-z0-9_-]{35}|xox[baprs]-[A-Za-z0-9-]{20,}|"
        r"sk-(?:proj-|svcacct-)?[A-Za-z0-9_-]{20,}|hf_[A-Za-z0-9]{25,}|"
        r"npm_[A-Za-z0-9]{30,}|sb_secret_[A-Za-z0-9_-]{20,}|sk_live_[A-Za-z0-9]{20,}"
    ),
    "JWT": re.compile(r"eyJ[A-Za-z0-9_-]{8,}\.eyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{16,}"),
    "credential in URL": re.compile(
        r"(?i)(?:postgres(?:ql)?|mysql|mongodb(?:\+srv)?|https?)://[^\s/:]+:[^\s/@]+@"
    ),
    "personal path": re.compile(r"/(?:Users|home)/[^/\s]+|[A-Z]:\\Users\\[^\\\s]+"),
    "email address": re.compile(r"[A-Za-z0-9_.+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"),
    "credential assignment": re.compile(
        r'''(?i)(?:api[_-]?key|password|passwd|secret|access[_-]?token|storePassword|keyPassword)'''
        r'''\s*[=:]\s*["'][^"'\s]{8,}["']'''
    ),
    "device serial": re.compile(r"(?i)\bserial(?:Number)?\s*[=:]\s*[A-Za-z0-9]{6,}"),
}

def git(*args, input_data=None):
    return subprocess.run(
        ["git", *args], cwd=ROOT, input=input_data, stdout=subprocess.PIPE,
        stderr=subprocess.PIPE, check=True,
    ).stdout

def source_paths():
    candidates = git("ls-files", "--cached", "--others", "--exclude-standard", "-z")

    ignored = subprocess.run(
        ["git", "check-ignore", "--no-index", "--stdin", "-z"], cwd=ROOT,
        input=candidates, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
    )
    if ignored.returncode not in (0, 1):
        raise RuntimeError("Could not evaluate Git ignore rules")
    excluded = set(ignored.stdout.split(b"\0"))
    return sorted({
        name.decode("utf-8") for name in candidates.split(b"\0")
        if name and name not in excluded and (ROOT / name.decode("utf-8")).exists()
    })

def approved_binary_hashes():
    # Reviewed, generated from scripts/icons.mjs; no photos or ancillary PNG metadata.
    approved = {
        "web/iphone/dist/icon-180.png": "6acb421ae36641178e215e45d2fdf353a1fe719d9b826c3ea6dc0781fe62cfb2",
        "web/iphone/dist/icon-192.png": "b694e56a234277d3b3e92bae8e9e5c558514607903c11ddb357474278e28cda0",
        "web/iphone/dist/icon-512.png": "11f67ecc786ff2a18171d4d365f15837c5fd063b454c11bac5f9177f2cc3faff",
    }
    ocr = ROOT / "app/src/main/assets/ocr"
    for name, digest in re.findall(r"(\w+\.traineddata): ([a-f0-9]{64})", (ocr / "README.md").read_text()):
        approved[f"app/src/main/assets/ocr/{name}"] = digest
    return approved

def check_sources(paths):
    approved = approved_binary_hashes()
    payload = {}
    findings = []
    for name in paths:
        path = ROOT / name
        if path.is_symlink() or not path.is_file():
            findings.append(f"{name}: symlink or unsupported file")
            continue
        data = path.read_bytes()
        if name in approved:
            if hashlib.sha256(data).hexdigest() != approved[name]:
                findings.append(f"{name}: binary differs from documented SHA-256")
        elif name == "gradle/wrapper/gradle-wrapper.jar":
            pass
        else:
            try:
                content = data.decode("utf-8")
                if "\0" in content:
                    raise ValueError("binary content")
            except (UnicodeDecodeError, ValueError):
                findings.append(f"{name}: unreviewed binary file")
                continue
            for label, pattern in PATTERNS.items():
                for match in pattern.finditer(content):
                    line = content.count("\n", 0, match.start()) + 1
                    findings.append(f"{name}:{line}: {label}")
        payload[name] = data
    if findings:
        raise ValueError("Public source check failed:\n" + "\n".join(findings))
    return payload

def main():

    OUTPUT.unlink(missing_ok=True)
    payload = check_sources(source_paths())
    if not payload:
        raise ValueError("No source files found")
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    temporary = OUTPUT.with_suffix(".tmp")
    try:
        with ZipFile(temporary, "w", compression=ZIP_DEFLATED) as archive:
            for name, data in payload.items():
                info = ZipInfo("MyWallet/" + name, date_time=(2000, 1, 1, 0, 0, 0))
                info.create_system = 3
                info.external_attr = (0o100755 if name == "gradlew" else 0o100644) << 16
                info.compress_type = ZIP_DEFLATED
                archive.writestr(info, data)
        temporary.replace(OUTPUT)
    finally:
        temporary.unlink(missing_ok=True)
    print(f"Checked {len(payload)} files; created dist/{OUTPUT.name}")
    print("No Git history, device logs, IDE settings or build outputs included.")

if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, RuntimeError, subprocess.CalledProcessError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
