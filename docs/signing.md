# Stable personal signing for development builds

Debug APKs produced on fresh CI runners normally use different generated debug keys. Android will not update an installed package with an APK signed by a different key. The original 0.1.0 build did not have a persistent key. Set up a persistent signature before collecting substantial data. If Android reports an incompatible signature, do not uninstall until any important data is backed up; the old app's data is not automatically transferable.

## Owner setup (one time)

On a trusted computer with a Java JDK, run this command from a private folder outside Git. Let keytool prompt for a strong password. Use the same password for the PKCS12 key and keystore.

```powershell
keytool -genkeypair -v -keystore screentime-personal.p12 -storetype PKCS12 -keyalg RSA -keysize 2048 -validity 10000 -alias screentime
```

Keep a secure backup of the keystore and password. Do not commit either, send them in chat, or put them in an APK or public artifact.

In the repository's Settings > Secrets and variables > Actions, create these two repository secrets:

- `SCREENTIME_KEYSTORE_BASE64`: the base64-encoded keystore bytes. On Windows PowerShell, run the following locally to put the value on your clipboard, then paste directly into the GitHub secret field and clear the clipboard.
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path .\screentime-personal.p12))) | Set-Clipboard
  ```
- `SCREENTIME_KEYSTORE_PASSWORD`: the keystore password.

Manually run the Android build workflow from the Actions tab. Download the `ScreenTime-personal` artifact. If both secrets are supplied, CI signs with the persistent owner key. If neither is supplied, CI produces a disposable debug artifact. The signing key is available only to the build steps and removed afterward; it is not uploaded as an artifact.

Future builds using the same personal key and a compatible version code can be installed with `adb install -r` without resetting the app's data. Keep the key and repository workflow under your control.
