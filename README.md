# SmartSpend

SmartSpend is an offline-first Android Personal Finance & Expense Management app built with Jetpack Compose, Material 3, Room SQLite, and native Android Home Screen Widgets.

## Build & Download APK Directly on GitHub

This repository includes an automated GitHub Actions workflow (`.github/workflows/build-apk.yml`) so you can build and download an installable Android `.apk` directly from GitHub.

### Option 1: Download the Latest APK from GitHub Releases (Easiest)
1. Open your repository on GitHub and click **Releases** (on the right sidebar).
2. Under the **Latest** release, tap **`SmartSpend-debug.apk`** under **Assets** to download it.
3. Open the downloaded `.apk` file on your Android device and tap **Install** (allow installation from unknown sources if prompted).

### Option 2: Trigger a New Build Manually on GitHub
1. Go to the **Actions** tab in your GitHub repository.
2. Select **Build & Download SmartSpend APK** on the left.
3. Click **Run workflow** → **Run workflow**.
4. Once the run finishes (green checkmark), either download the APK from **Releases** or scroll down to **Artifacts** on the workflow summary page and download **`SmartSpend-APK`**.

### Optional: Signed Release APK & Play Store AAB
To also generate a signed release APK/AAB in GitHub Actions, add these **Repository Secrets** under **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: Base64-encoded contents of your `.jks` upload keystore
- `STORE_PASSWORD`: Keystore password
- `KEY_PASSWORD`: Key password for the `upload` key alias
