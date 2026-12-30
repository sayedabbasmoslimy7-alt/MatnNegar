# Release signing

The repository never stores the production keystore. Android updates must be signed with the same private key used for the previous public release; losing this key prevents in-place updates.

## Create a keystore

Run this on a trusted computer and keep the generated file in a secure backup:

~~~bash
keytool -genkeypair -v -keystore matnnegar-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias matnnegar
~~~

Do not commit the .jks file or put its passwords in source code.

## Configure GitHub Actions

Add these repository Actions secrets:

- ANDROID_KEYSTORE_BASE64: Base64 encoding of the entire keystore file.
- ANDROID_KEYSTORE_PASSWORD: keystore password.
- ANDROID_KEY_ALIAS: matnnegar (or the alias chosen above).
- ANDROID_KEY_PASSWORD: private-key password.

Linux/macOS Base64:

~~~bash
base64 -w 0 matnnegar-release.jks
~~~

PowerShell Base64:

~~~powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("matnnegar-release.jks"))
~~~

When all four secrets are configured, the CI workflow builds and uploads a signed release APK in addition to the debug APK. Without them, CI still builds the debug APK only.

**Important:** keep at least two secure backups of the keystore and passwords. Never rotate the key for an already-published application.
