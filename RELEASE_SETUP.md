# Quanta Android Release & Conflict-Free Update Guide

This project includes an automated GitHub Actions workflow (`.github/workflows/android-ci.yml`) that:
- Runs unit tests (`./gradlew :app:testDebugUnitTest`).
- Builds an updateable **Debug APK** signed with the same `debug.keystore` restored from `debug.keystore.base64`.
- Builds a signed **Release APK** using your **single persistent upload keystore** (`my-upload-key.jks`, alias `upload`) whenever release signing secrets are configured.
- Auto-increments `versionCode` (using `github.run_number`) and `versionName` (`1.0.<run_number>`) so every new build installs right over the previous one.
- Publishes both APKs as downloadable GitHub Release assets on every push to `main` or `v*` tag.

---

## Why "Package conflicts with an existing package" happens (and how to prevent it)

Android rejects an APK update if **either**:
1. The new APK is signed with a **different key** than the installed app (for example, installing a release APK over a debug APK, or regenerating a new keystore for each build), **or**
2. The new APK has a **lower or equal `versionCode`**.

To update smoothly every time:
- Generate **one** upload keystore (`my-upload-key.jks`) with alias `upload` and **keep reusing it forever**. Never regenerate it.
- Note: If you currently have the **Debug** build installed on your phone, uninstall it **once** before installing your first **Signed Release** APK. After that, every new Release APK updates right in place without losing data!

---

## Step 1: Generate Your Persistent Release Keystore (Once)

Run this locally on your computer and back up `my-upload-key.jks` somewhere safe (never commit it to Git):

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
```

## Step 2: Base64-Encode the Keystore

- **macOS:** `base64 -i my-upload-key.jks | pbcopy`
- **Linux:** `base64 -w 0 my-upload-key.jks`
- **Windows (PowerShell):** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Clipboard`

## Step 3: Add GitHub Repository Secrets

Go to **GitHub → Your Repo → Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret Name | Value |
| :--- | :--- |
| `UPLOAD_KEYSTORE_BASE64` | Base64 text of `my-upload-key.jks` from Step 2 |
| `STORE_PASSWORD` | Password you set for `my-upload-key.jks` |
| `KEY_PASSWORD` | Password you set for the `upload` key alias |

*(Optional)* If you ever remove `app/google-services.json` from Git, also add `GOOGLE_SERVICES_JSON_BASE64`.

## Step 4: Register Release SHA-1 & SHA-256 in Firebase (for Google Sign-In)

Run:

```bash
keytool -list -v -keystore my-upload-key.jks -alias upload
```

Add the printed **SHA-1** and **SHA-256** fingerprints to your Android app (`com.aistudio.quanta.xrmkqv`) inside **Firebase Console → Project Settings → Your apps**, so Google Sign-In works seamlessly on the signed Release APK.
