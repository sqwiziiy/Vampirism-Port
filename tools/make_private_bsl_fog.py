#!/usr/bin/env python3
"""Make a new private copy of the owner's unmodified BSL 10.1.10 for the RC8 owner test.
Usage: python3 tools/make_private_bsl_fog.py INPUT.zip NEW-OUTPUT.zip
Never edits the input, downloads a pack, installs anything or overwrites a file.
"""
import argparse
import hashlib
import io
import os
from pathlib import Path
import tempfile
import zipfile

SOURCE_SHA256 = "4a4d282e0adbabc5d4eb6dfabc53c035ddbbf237e1f27fa784d840cb4a8923a9"
SOURCE_BYTES = 1137708
TARGET = "shaders/lib/atmospherics/fog.glsl"
HEADER = "void Fog(inout vec3 color, vec3 viewPos) {"
NORMAL = "NormalFog(color, viewPos);"

# Original compatibility code. No shader-pack files are included in Vampirism Port.
# Unbound GLSL uniforms are zero, so the copy fails closed without the supported adapter.
DECLARATIONS = """uniform vec3 vampirismFogRange;
uniform vec3 vampirismFogColor;
void ApplyVampirismAirFog(inout vec3 color, vec3 viewPos) {
    if (vampirismFogRange.y <= vampirismFogRange.x || isEyeInWater != 0) return;
    vec3 worldDir = mat3(gbufferModelViewInverse) * viewPos;
    float d = vampirismFogRange.z > 0.5
        ? max(length(worldDir.xz), abs(worldDir.y)) : length(viewPos);
    float amount = smoothstep(vampirismFogRange.x, vampirismFogRange.y, d);
    color = mix(color, pow(max(vampirismFogColor, vec3(0.0)), vec3(2.2)), amount);
}
"""

def make_private_copy(source, destination):
    if destination.exists() or destination.is_symlink():
        raise ValueError("Choose a NEW output filename. No files have been overwritten.")
    with source.open("rb") as f:
        raw = f.read(SOURCE_BYTES + 1)
    if len(raw) != SOURCE_BYTES or hashlib.sha256(raw).hexdigest() != SOURCE_SHA256:
        raise ValueError("Expected the unmodified BSL 10.1.10 archive (Modrinth version 7va59jcf)")
    with zipfile.ZipFile(io.BytesIO(raw)) as zin:
        src = zin.read(TARGET).decode("ascii").replace("\r\n", "\n")
        if src.count(HEADER) != 1 or src.count(NORMAL) != 1:
            raise ValueError("Unexpected atmospheric shader layout; no output written")
        patched = src.replace(HEADER, DECLARATIONS + HEADER).replace(NORMAL, NORMAL + "\n\tApplyVampirismAirFog(color, viewPos);")
        with tempfile.NamedTemporaryFile(dir=destination.parent, prefix=".vp-bsl-", suffix=".tmp", delete=False) as f:
            tmp = Path(f.name)
        try:
            with zipfile.ZipFile(tmp, "w") as zout:
                zout.comment = zin.comment
                for entry in zin.infolist():
                    data = patched.replace("\n", "\r\n").encode("ascii") if entry.filename == TARGET else zin.read(entry)
                    zout.writestr(entry, data)
            with zipfile.ZipFile(tmp) as check:
                if check.testzip() is not None:
                    raise ValueError("Failed to verify generated zip")
            # Atomically exposes only a finished file; refuses a racing or pre-existing target.
            os.link(tmp, destination)
        finally:
            tmp.unlink(missing_ok=True)

if __name__ == "__main__":
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("original_bsl_zip", type=Path)
    ap.add_argument("new_private_zip", type=Path)
    args = ap.parse_args()
    try:
        make_private_copy(args.original_bsl_zip, args.new_private_zip)
    except (OSError, ValueError, zipfile.BadZipFile) as e:
        ap.exit(1, f"Stopped: {e}\n")
    print(f"Created {args.new_private_zip}. For private local testing only; do not redistribute.")
