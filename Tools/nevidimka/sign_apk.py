"""Puts the owner's API keys into an unsigned APK, aligns and signs it. Runs on the owner's computer only.

    python sign_apk.py --apk unsigned.apk --out Nevidimka.apk --secrets DIR --build-tools DIR

DIR with secrets holds local.properties (TELEGRAM_APP_ID, TELEGRAM_APP_HASH), signing-key.p12 and
signing-password.txt. Their contents are never printed.
"""
import argparse
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

ASSET = "assets/nevidimka_api.properties"
KEY_ALIAS = "nevidimka"


def read_api_keys(path):
    values = {}
    for line in path.read_text(encoding="utf-8-sig").splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            values[key.strip()] = value.strip()
    app_id, app_hash = values.get("TELEGRAM_APP_ID", ""), values.get("TELEGRAM_APP_HASH", "")
    if not re.fullmatch(r"[1-9]\d{0,9}", app_id):
        sys.exit("TELEGRAM_APP_ID is empty or is not a number")
    if not re.fullmatch(r"[0-9a-fA-F]{32}", app_hash):
        sys.exit("TELEGRAM_APP_HASH is empty or is not 32 hexadecimal characters")
    return f"TELEGRAM_APP_ID={app_id}\nTELEGRAM_APP_HASH={app_hash}\n"


def tool(build_tools, name):
    for candidate in (name + ".exe", name + ".bat", name):
        path = build_tools / candidate
        if path.exists():
            return str(path)
    sys.exit(f"{name} is not found in {build_tools}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", type=pathlib.Path, required=True)
    parser.add_argument("--out", type=pathlib.Path, required=True)
    parser.add_argument("--secrets", type=pathlib.Path, required=True)
    parser.add_argument("--build-tools", type=pathlib.Path, required=True)
    args = parser.parse_args()

    keys = read_api_keys(args.secrets / "local.properties")
    password_file = args.secrets / "signing-password.txt"
    # the intermediate files hold the API keys, so they live next to the other secrets and are removed
    with tempfile.TemporaryDirectory(dir=args.secrets) as folder:
        work = pathlib.Path(folder) / "work.apk"
        aligned = pathlib.Path(folder) / "aligned.apk"
        shutil.copyfile(args.apk, work)
        with zipfile.ZipFile(work, "a", zipfile.ZIP_DEFLATED) as archive:
            if ASSET in archive.namelist():
                sys.exit("This APK already has API keys")
            archive.writestr(ASSET, keys)
        subprocess.run([tool(args.build_tools, "zipalign"), "-P", "16", "4", str(work), str(aligned)], check=True)
        subprocess.run([
            tool(args.build_tools, "apksigner"), "sign",
            "--ks", str(args.secrets / "signing-key.p12"), "--ks-type", "PKCS12", "--ks-key-alias", KEY_ALIAS,
            "--ks-pass", f"file:{password_file}",
            "--v4-signing-enabled", "false",
            "--out", str(args.out), str(aligned),
        ], check=True, env=os.environ)
    subprocess.run([tool(args.build_tools, "apksigner"), "verify", "--print-certs", str(args.out)], check=True)
    print(f"{args.out} {args.out.stat().st_size / 1e6:.1f} MB")


if __name__ == "__main__":
    main()
