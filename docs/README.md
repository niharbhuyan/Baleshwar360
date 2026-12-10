# Baleshwar 360 - Official Developer Website & AdMob Verification

This directory contains the static website for **Baleshwar 360** (`com.niharsales.baleshwar360`), hosted at **`https://niharbhuyan.github.io`**.

## Files
- `index.html`: Official landing page (`https://niharbhuyan.github.io/`), app features, privacy policy, and AdMob verification center.
- `app-ads.txt`: Official IAB Tech Lab app-ads.txt record (`https://niharbhuyan.github.io/app-ads.txt`):
  ```text
  google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0
  ```
- `privacy.html`: Dedicated Google Play Store compliant Privacy Policy (`https://niharbhuyan.github.io/privacy.html`).
- `data-deletion.html`: Dedicated Account & Data Deletion instructions page (`https://niharbhuyan.github.io/data-deletion.html`).

> **Important:** Never enter temporary preview URLs (`ais-dev-*.run.app` or `ais-pre-*.run.app`) as your Google Play Store Developer Website—`ais-dev-*` redirects crawlers to an auth cookie page (`302`), causing AdMob verification to fail.

## Deployment & Verification Checklist

### 1. GitHub Pages (`https://niharbhuyan.github.io`)
1. Ensure `docs/index.html`, `docs/app-ads.txt`, `docs/privacy.html`, and `docs/data-deletion.html` are pushed to your `niharbhuyan.github.io` repository (or deployed via `.github/workflows/deploy-pages.yml`).
2. Verify `https://niharbhuyan.github.io/app-ads.txt` returns HTTP `200 OK` plain text (`google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0`).

### 2. Google Play Store Configuration
In Google Play Console:
- Go to **Store presence** > **Store settings** > **Developer contact details**.
- Set **Website** to `https://niharbhuyan.github.io` and save changes.

### 3. AdMob Verification
In Google AdMob Console:
- Go to **Apps** > **Baleshwar 360 (Android)** > **app-ads.txt**.
- Click **Check for updates** after Play Store listing changes propagate.
