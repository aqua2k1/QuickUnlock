"""Verify the APK signer and R8-adapted Xposed metadata; accepts no private keys."""
import hashlib
import re
import sys
import zipfile
from pathlib import Path

apk, report, certificate = map(Path, sys.argv[1:])
expected = hashlib.sha256(certificate.read_bytes()).hexdigest()
report_text = report.read_text()
# Build Tools 37 labels this "V3.0 Signer"; older versions use "Signer #1".
actual = {digest.lower() for digest in re.findall(
    r"certificate SHA-256 digest:\s*([0-9a-fA-F]{64})", report_text)}
if not re.search(r"^Number of signers: 1$", report_text, re.MULTILINE) or actual != {expected}:
    raise SystemExit("APK signer does not match the supplied signing key")
with zipfile.ZipFile(apk) as archive:
    prefix = "META-INF/xposed/"
    entries = [s.strip() for s in archive.read(prefix + "java_init.list").decode().splitlines()
               if s.strip() and not s.lstrip().startswith("#")]
    if len(entries) != 1 or not re.fullmatch(r"[A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*", entries[0]):
        raise SystemExit("Invalid Xposed entry point")
    descriptor = ("L" + entries[0].replace(".", "/") + ";").encode()
    dex_files = [n for n in archive.namelist() if re.fullmatch(r"classes\d*\.dex", n)]
    if not any(descriptor in archive.read(n) for n in dex_files):
        raise SystemExit("R8 entry point was not retained/adapted correctly")
    scope = archive.read(prefix + "scope.list").decode().strip()
    if scope != "com.android.systemui":
        raise SystemExit("Unexpected Xposed scope")
    props = dict(line.strip().split("=", 1)
                 for line in archive.read(prefix + "module.prop").decode().splitlines()
                 if line.strip() and not line.lstrip().startswith("#"))
    if any(props.get(k) != v for k, v in {
        "minApiVersion": "102", "targetApiVersion": "102",
        "staticScope": "true", "autoHotReload": "false"
    }.items()):
        raise SystemExit("Unexpected Xposed module properties")
print("APK signature, signing certificate and Xposed metadata verified.")
