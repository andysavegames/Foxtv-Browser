# FoxTV Permanent Release Signing Setup

## Why "Package Conflicts With an Existing Package" Happened

Android only allows a new APK to update an existing app in-place (preserving all bookmarks, extensions, settings, and logins) when three rules are met:

1. **Same Package ID** (`com.aistudio.foxtv.rkwmpx`).
2. **Exact Same Digital Signing Key** — Every Android APK is cryptographically signed. Previously, if a build runner generated a fresh temporary debug key on each run, every build had a brand-new signature, so Android rejected updates as a package conflict.
3. **Equal or Higher `versionCode`** — Handled automatically by GitHub Actions (`100 + build number`).

Other apps from the Play Store or GitHub never show this conflict because they sign every update with one permanent private key.

---

## One-Time Setup (5 Minutes)

Follow these steps once. After that, every future GitHub Actions build will sign FoxTV with the exact same permanent release key.

### Step 1: Generate Your Permanent Keystore (`my-upload-key.jks`)

> **Important:** Keep `-alias upload` exactly as written — FoxTV's release signing configuration expects the key alias to be `upload`. Pick a strong password you will remember (use the same password for both store and key passwords to keep setup simple).

**On Windows (PowerShell/CMD), macOS, or Linux** *(requires Java / JDK installed)*:

```bash
keytool -genkeypair -v -keystore my-upload-key.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000 -storetype PKCS12 -dname "CN=FoxTV,OU=Release,O=FoxTV,L=Home,ST=Home,C=US"
```

*(No PC? You can run the exact same command in **GitHub Codespaces** in your browser or in **Termux** on Android after running `pkg install openjdk-21`.)*

### Step 2: Back Up `my-upload-key.jks` Safely

Save a backup copy of `my-upload-key.jks` and its password in a safe private place (such as a password manager or encrypted cloud drive). **Never commit `my-upload-key.jks` to Git.** If you lose this file, you would have to generate a new key and uninstall once to switch keys again.

### Step 3: Convert `my-upload-key.jks` to a Single-Line Base64 String

- **macOS / Linux / Termux / Codespaces:**
  ```bash
  base64 -w 0 my-upload-key.jks > keystore_base64.txt
  # On macOS (if -w is unsupported):
  base64 -i my-upload-key.jks | tr -d '\n' > keystore_base64.txt
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Content -NoNewline keystore_base64.txt
  ```

Copy the entire contents of `keystore_base64.txt` (then delete `keystore_base64.txt` when done).

### Step 4: Add the 3 Secrets in GitHub

In your GitHub repository, open:
**Settings → Secrets and variables → Actions → New repository secret**

Add these three secrets:

| Secret Name | Value |
| :--- | :--- |
| `KEYSTORE_BASE64` | The single-line Base64 text from `keystore_base64.txt` |
| `STORE_PASSWORD` | The keystore password you entered in Step 1 |
| `KEY_PASSWORD` | The key password you entered in Step 1 *(usually same as `STORE_PASSWORD`)* |

### Step 5: Run the Workflow & Install Once

1. Push a commit or run **Actions → Build FoxTV APK → Run workflow**.
2. Download the new signed Release APK from **Releases** (32-bit `armeabi-v7a` for most Android 9 / 2GB TVs, or 64-bit `arm64-v8a` for 64-bit TVs).
3. **One last time only:** Uninstall your older debug-signed FoxTV build from your TV, then install this signed Release APK.

From this point forward, every new FoxTV release from GitHub will install directly as an **Update** without uninstalling or losing any app data.
