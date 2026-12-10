# Baleshwar 360 - Official Developer Website & AdMob Verification

This directory contains the ready-to-deploy static website for **Baleshwar 360** (`com.niharsales.baleshwar360`).

## Files
- `index.html`: Official landing page, app features, download hub, privacy policy, and AdMob verification center.
- `app-ads.txt`: Official IAB Tech Lab app-ads.txt record:
  ```text
  google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0
  ```
- `privacy.html`: Dedicated Google Play Store compliant Privacy Policy.
- `data-deletion.html`: Dedicated Account & Data Deletion instructions page.

> **Important:** Never enter temporary preview URLs (`ais-dev-*.run.app` or `ais-pre-*.run.app`) as your Google Play Store Developer Website—`ais-dev-*` redirects crawlers to an auth cookie page (`302`), causing AdMob verification to fail.

## Free Hosting Options

### 1. GitHub Pages (`https://niharbhuyan.github.io/app-ads.txt`) — Live AdMob Domain
1. Push this repository (or `docs/`) to `https://github.com/niharbhuyan/niharbhuyan.github.io` (`.github/workflows/deploy-pages.yml` is included for GitHub Actions deployments).
2. Verify `https://niharbhuyan.github.io/app-ads.txt` returns HTTP `200 OK` plain text: `google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0`.

### 2. Firebase Hosting Backup (`https://gen-lang-client-0068979333.web.app`)
Run `firebase deploy --only hosting --project gen-lang-client-0068979333` from the project root if you want a Firebase Hosting mirror.

### 3. Google Play Store Configuration (for AdMob)
In Google Play Console:
- Go to **Store presence** > **Store settings** > **Developer contact details**.
- Enter `https://niharbhuyan.github.io` in the **Website** field and save changes.

### 4. AdMob Verification
In Google AdMob Console:
- Go to **Apps** > **Baleshwar 360 (Android)** > **app-ads.txt**.
- Click **Check for updates** after Play Store listing changes propagate.
