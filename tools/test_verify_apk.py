"""Small fixtures for the APK policy. No Android device or real ledger required."""
import unittest
import xml.etree.ElementTree as ET
from verify_apk import A, validate_manifest

FIXTURE = """<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="dev.gaurav.cointrack" android:versionCode="4" android:versionName="0.4.0">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="36"/>
    <permission android:name="dev.gaurav.cointrack.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
        android:protectionLevel="signature"/>
    <uses-permission android:name="dev.gaurav.cointrack.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"/>
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
    <uses-permission android:name="android.permission.INTERNET"/>
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/>
    <application android:usesCleartextTraffic="false" android:allowBackup="false" android:fullBackupContent="false"
        android:dataExtractionRules="@xml/extraction_rules">
        <activity android:name="dev.gaurav.cointrack.MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.SEND"/>
                <category android:name="android.intent.category.DEFAULT"/>
                <data android:mimeType="text/plain"/>
                <data android:mimeType="image/*"/>
            </intent-filter>
        </activity>
        <service android:name="dev.gaurav.cointrack.ReminderJob"
            android:permission="android.permission.BIND_JOB_SERVICE" android:exported="false"/>
        <service android:name="dev.gaurav.cointrack.CloudJob"
            android:permission="android.permission.BIND_JOB_SERVICE" android:exported="false"/>
        <activity android:name="com.google.android.gms.common.api.GoogleApiActivity" android:exported="false"/>
        <activity android:name="com.google.android.gms.auth.api.signin.internal.SignInHubActivity" android:exported="false"/>
        <service android:name="com.google.android.gms.auth.api.signin.RevocationBoundService"
            android:permission="com.google.android.gms.auth.api.signin.permission.REVOCATION_NOTIFICATION" android:exported="true"/>
        <service android:name="androidx.room.MultiInstanceInvalidationService" android:exported="false"/>
        <provider android:name="androidx.startup.InitializationProvider" android:exported="false"/>
        <receiver android:name="androidx.profileinstaller.ProfileInstallReceiver"
            android:exported="true" android:permission="android.permission.DUMP"/>
    </application>
</manifest>"""


class ApkPolicyTest(unittest.TestCase):
    def test_expected(self):
        validate_manifest(ET.fromstring(FIXTURE))

    def test_permission_variants(self):
        for tag in ["uses-permission", "uses-permission-sdk-23"]:
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                root = ET.fromstring(FIXTURE)
                ET.SubElement(root, tag, {A+"name": "android.permission.GET_ACCOUNTS"})
                validate_manifest(root)

    def test_changed_flags(self):
        for path, name, value in [
            (".", "versionCode", "1"), ("permission", "protectionLevel", "normal"),
            ("application", "allowBackup", "true"), ("application", "debuggable", "true"),
            ("application", "testOnly", "true"), ("application", "usesCleartextTraffic", "true"),
            ("application/provider", "exported", "true"), ("application/service", "exported", "true"),
            ("application/service", "permission", ""), ("application/activity/intent-filter/data", "mimeType", "*/*"),
            ("application/receiver", "permission", ""), ("application/activity", "exported", "false"),
        ]:
            with self.subTest(path=path, name=name), self.assertRaises(ValueError):
                root = ET.fromstring(FIXTURE)
                root.find(path).set(A+name, value)
                validate_manifest(root)

    def test_sms_rejected(self):
        root = ET.fromstring(FIXTURE)
        root.findall("uses-permission")[1].set(A+"name", "android.permission.READ_SMS")
        with self.assertRaises(ValueError):
            validate_manifest(root)

    def test_extra_entry_points(self):
        for path, tag in [("application", "activity-alias"), ("application/activity", "intent-filter")]:
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                root = ET.fromstring(FIXTURE)
                ET.SubElement(root.find(path), tag)
                validate_manifest(root)
