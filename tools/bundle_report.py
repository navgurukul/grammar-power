"""Size and system-bar report for a release bundle (used by .github/workflows/pr.yml).

  python -I tools/bundle_report.py app-release.aab --label pr --json report.json [--fail-on-calls]

Prints Markdown for the job summary:
- the bundle's size, and how much of it is code, resources, assets and the rest, with the biggest files;
- R8's own shrink, optimisation and obfuscation figures (r8.json), which Play reads for "Improve memory with R8";
- every call left in the code (ours or a library's) to the window APIs that Android 15 deprecates for edge-to-edge,
  which Play lists as "Your app uses deprecated APIs or parameters for edge-to-edge". Class names are put back
  through R8's mapping, so they read like the Play Console's list.
--fail-on-calls exits with an error if any such call is left. Needs dexdump from the Android SDK's build-tools.
"""
import argparse
import glob
import json
import os
import re
import subprocess
import sys
import tempfile
import zipfile

# Deprecated in Android 15 (behavior-changes-15, "Edge-to-edge enforcement").
DEPRECATED_METHODS = [
    "Landroid/view/Window;.setStatusBarColor:",
    "Landroid/view/Window;.getStatusBarColor:",
    "Landroid/view/Window;.setNavigationBarColor:",
    "Landroid/view/Window;.getNavigationBarColor:",
    "Landroid/view/Window;.setNavigationBarDividerColor:",
    "Landroid/view/Window;.getNavigationBarDividerColor:",
    "Landroid/view/Window;.setDecorFitsSystemWindows:",
    "Landroid/view/Window;.setStatusBarContrastEnforced:",
    "Landroid/view/Window;.isStatusBarContrastEnforced:",
]
# Setting the cutout mode: SHORT_EDGES, NEVER and DEFAULT are deprecated in Android 15.
CUTOUT_FIELD = "Landroid/view/WindowManager$LayoutParams;.layoutInDisplayCutoutMode:I"


def dexdump_path():
    if os.environ.get("DEXDUMP"):
        return os.environ["DEXDUMP"]
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    tools = sorted(glob.glob(os.path.join(sdk, "build-tools", "*", "dexdump")))
    if not tools:
        sys.exit("::error::dexdump not found (set ANDROID_HOME or DEXDUMP).")
    return tools[-1]


def read_mapping(text):
    """Obfuscated class name -> original, from R8's mapping file."""
    names = {}
    for line in text.splitlines():
        m = re.match(r"^(\S+) -> (\S+):$", line)
        if m:
            names[m.group(2)] = m.group(1)
    return names


def deprecated_calls(dex_files, mapping):
    """(class, method, api) for each call to a deprecated system-bar API or write of the cutout mode."""
    found = set()
    dexdump = dexdump_path()
    for dex in dex_files:
        out = subprocess.run([dexdump, "-d", dex], capture_output=True, text=True, errors="replace", check=True).stdout
        cls = method = "?"
        pending = False
        for line in out.splitlines():
            m = re.match(r"^\s+#\d+\s+: \(in L([^;]+);\)", line)
            if m:
                cls, pending = m.group(1).replace("/", "."), True
                continue
            if pending:
                m = re.match(r"^\s+name\s+: '([^']*)'", line)
                if m:
                    method, pending = m.group(1), False
                continue
            if "invoke-" in line:
                for api in DEPRECATED_METHODS:
                    if api in line:
                        found.add((mapping.get(cls, cls), method, api.split(";.")[1].rstrip(":")))
            elif CUTOUT_FIELD in line and re.search(r"\|\w+: iput ", line):
                found.add((mapping.get(cls, cls), method, "layoutInDisplayCutoutMode (set)"))
    return sorted(found)


def kind(name):
    if name.startswith("base/dex/"):
        return "code"
    if name.startswith("base/res/") or name == "base/resources.pb":
        return "resources"
    if name.startswith("base/assets/"):
        return "assets"
    if name.startswith("base/lib/"):
        return "native libraries"
    return "other"


def mb(n):
    return f"{n / 1_000_000:.2f} MB"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("aab")
    ap.add_argument("--label", default="bundle")
    ap.add_argument("--json")
    ap.add_argument("--fail-on-calls", action="store_true")
    args = ap.parse_args()

    size = os.path.getsize(args.aab)
    parts, entries = {}, []
    with zipfile.ZipFile(args.aab) as z, tempfile.TemporaryDirectory() as tmp:
        for i in z.infolist():
            if i.is_dir():
                continue
            parts.setdefault(kind(i.filename), [0, 0])
            parts[kind(i.filename)][0] += i.compress_size
            parts[kind(i.filename)][1] += i.file_size
            entries.append((i.compress_size, i.file_size, i.filename))
        names = z.namelist()
        mapping_name = next((n for n in names if n.endswith("proguard.map")), None)
        mapping = read_mapping(z.read(mapping_name).decode("utf-8", "replace")) if mapping_name else {}
        r8_name = next((n for n in names if n.endswith("r8.json")), None)
        r8 = z.read(r8_name).decode("utf-8", "replace") if r8_name else ""
        dex_files = []
        for n in names:
            if n.startswith("base/dex/") and n.endswith(".dex"):
                dex_files.append(z.extract(n, tmp))
        calls = deprecated_calls(dex_files, mapping)

    print(f"### Bundle: {args.label}\n")
    print(f"**{mb(size)}** ({size:,} bytes). R8 mapping in the bundle: {'yes' if mapping_name else 'no'}.\n")
    print("| Part | In the bundle | Unpacked |\n|---|---|---|")
    for k, (c, u) in sorted(parts.items(), key=lambda kv: -kv[1][0]):
        print(f"| {k} | {mb(c)} | {mb(u)} |")
    print("\nBiggest files (in the bundle):\n")
    for c, u, n in sorted(entries, reverse=True)[:10]:
        print(f"- `{n}`: {mb(c)} ({mb(u)} unpacked)")
    print()
    if r8:
        print("<details><summary>R8 statistics (r8.json, as Play reads them)</summary>\n\n```json")
        print(r8[:4000])
        print("```\n</details>\n")
    else:
        print("No r8.json in the bundle: Play estimates R8's work instead of reading it.\n")
    if calls:
        print(f"**{len(calls)} call(s) to window APIs that Android 15 deprecates for edge-to-edge:**\n")
        for c, m, api in calls:
            print(f"- `{api}` from `{c}.{m}`")
    else:
        print("No calls to the window APIs that Android 15 deprecates for edge-to-edge.")
    print()

    if args.json:
        with open(args.json, "w", encoding="utf-8") as f:
            json.dump({"label": args.label, "size": size, "parts": parts, "calls": calls, "r8_json": bool(r8)}, f)
    if args.fail_on_calls and calls:
        sys.exit("::error::The bundle still calls window APIs that Android 15 deprecates for edge-to-edge (listed in the "
                 "job summary). Play lists these as a recommended fix.")


if __name__ == "__main__":
    main()
