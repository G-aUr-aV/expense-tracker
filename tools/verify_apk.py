"""Check a signed Cointrack release APK or sign a throwaway copy for CI."""
import argparse
import os
from pathlib import Path
import secrets
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile

A = "{http://schemas.android.com/apk/res/android}"
PACKAGE = "dev.gaurav.cointrack"
SELF = PACKAGE + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
PROFILE = "androidx.profileinstaller.ProfileInstallReceiver"


def require(ok, message):
    if not ok:
        raise ValueError(message)


def validate_manifest(root):
    require(root.tag == "manifest" and root.get("package") == PACKAGE, "Wrong application ID")
    require(root.get(A+"versionCode") == "1" and root.get(A+"versionName") == "0.1.0", "Check release version")
    require(root.get(A+"sharedUserId") is None, "Unexpected shared UID")
    require(all(node.tag in {"application", "uses-sdk", "permission", "uses-permission"}
                for node in root), "Unexpected capability")
    sdk = root.find("uses-sdk")
    require(sdk is not None and sdk.get(A+"minSdkVersion") == "26"
            and sdk.get(A+"targetSdkVersion") == "36", "Unexpected SDK versions")
    declared = root.findall("permission")
    require(len(declared) == 1 and declared[0].get(A+"name") == SELF
            and declared[0].get(A+"protectionLevel") in {"signature", "0x2", "2"},
            "Only the app's signature permission is allowed")
    require([p.get(A+"name") for p in root.findall("uses-permission")] == [SELF],
            "Unexpected permission in offline app")
    require(len(root.findall("application")) == 1, "Expected one application")
    app = root.find("application")
    for flag in ["debuggable", "testOnly", "usesCleartextTraffic", "persistent"]:
        require(app.get(A+flag, "false") == "false", "Unexpected " + flag)
    require(app.get(A+"allowBackup") == app.get(A+"fullBackupContent") == "false"
            and app.get(A+"backupAgent") is None and app.get(A+"dataExtractionRules"),
            "Unexpected backup policy")
    allowed = {
        ("activity", PACKAGE + ".MainActivity"): "true",
        ("receiver", PROFILE): "true",
        ("service", "androidx.room.MultiInstanceInvalidationService"): "false",
        ("provider", "androidx.startup.InitializationProvider"): "false",
    }
    for node in app:
        name = node.get(A+"name")
        expected = allowed.pop((node.tag, name), None)
        require(expected and node.get(A+"exported") == expected, "Unexpected component or exposure")
        if name == PROFILE:
            require(node.get(A+"permission") == "android.permission.DUMP", "Unprotected profile receiver")
        if node.tag == "activity":
            filters = node.findall("intent-filter")
            require(len(filters) == 1 and [(n.tag, n.get(A+"name")) for n in filters[0]] ==
                    [("action", "android.intent.action.MAIN"), ("category", "android.intent.category.LAUNCHER")],
                    "Unexpected launcher entry point")
    require(not allowed, "Required components missing")


def verify(apk, sdk):
    tools = sdk / "build-tools/36.0.0"
    analyzer = sdk / "cmdline-tools/latest/bin/apkanalyzer"
    subprocess.run([tools / "apksigner", "verify", "--verbose", apk], check=True)
    subprocess.run([tools / "zipalign", "-c", "-P", "16", "4", apk], check=True)
    with zipfile.ZipFile(apk) as archive:
        require(archive.testzip() is None, "Corrupt APK")
        require(len(set(archive.namelist())) == len(archive.namelist()), "Duplicate ZIP entry")
        require(not any(name.lower().endswith((".p12", ".jks", ".keystore", ".db", ".ctbackup",
                                               ".grove", ".xlsx", ".pem", ".key", ".env"))
                        for name in archive.namelist()), "Private file in APK")
    xml = subprocess.check_output([analyzer, "manifest", "print", apk])
    validate_manifest(ET.fromstring(xml))
    print("Cointrack APK policy passed")


def test_copy(source, sdk):
    # No developer signing material is needed or retained.
    with tempfile.TemporaryDirectory(prefix="cointrack-") as folder:
        key, apk = Path(folder) / "temporary.p12", Path(folder) / "test.apk"
        env = dict(os.environ, COINTRACK_TEMP_PASS=secrets.token_urlsafe(40))
        subprocess.run(["keytool", "-genkeypair", "-noprompt", "-keystore", key, "-storetype", "PKCS12",
                        "-storepass:env", "COINTRACK_TEMP_PASS", "-alias", "fixture", "-keyalg", "RSA",
                        "-keysize", "3072", "-validity", "2", "-dname", "CN=Cointrack packaging test"],
                       check=True, env=env)
        subprocess.run([sdk / "build-tools/36.0.0/apksigner", "sign", "--ks", key,
                        "--ks-pass", "env:COINTRACK_TEMP_PASS", "--out", apk, source], check=True, env=env)
        verify(apk, sdk)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--test-sign", action="store_true", help="Check an unsigned build using a disposable key")
    args = parser.parse_args()
    (test_copy if args.test_sign else verify)(args.apk, Path(os.environ["ANDROID_HOME"]))
