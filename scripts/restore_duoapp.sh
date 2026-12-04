#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
python3 - <<'PY'
import base64, gzip, pathlib
b64 = pathlib.Path("scripts/DuoApp.kt.gz.b64").read_text().strip()
data = gzip.decompress(base64.b64decode(b64))
path = pathlib.Path("app/src/main/java/com/duo/app/ui/DuoApp.kt")
path.parent.mkdir(parents=True, exist_ok=True)
path.write_bytes(data)
print(f"Restored {path} ({len(data)} bytes)")
assert b"CloserScreen" in data
print("OK")
PY
