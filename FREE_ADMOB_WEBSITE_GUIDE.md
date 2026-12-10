# AdMob `app-ads.txt` Deployment & Verification Guide for Baleshwar 360

Your live AdMob `app-ads.txt` endpoint is hosted on **GitHub Pages**:
- **Developer Website (Play Console -> Store settings -> Website):** `https://niharbhuyan.github.io`
- **Live AdMob `app-ads.txt` URL:** `https://niharbhuyan.github.io/app-ads.txt`
- **Exact Record:** `google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0`

> [!IMPORTANT]
> **Why AdMob previously failed (`We couldn't verify Baleshwar 360`):**
> Google Play Console's **Developer Website** for `com.niharsales.baleshwar360` must point to a **public, unauthenticated root domain** hosting `/app-ads.txt`.
> - **Never use `https://ais-dev-*.run.app`**: it returns an `HTTP 302` redirect to an authentication cookie-check page (`/__cookie_check.html`).
> - **Never use `https://ais-pre-*.run.app`**: temporary preview links (`503` when sleeping) fail crawler verification.

---

## Option 1: GitHub Pages (`https://niharbhuyan.github.io/app-ads.txt`) — Live

1. Confirm `https://niharbhuyan.github.io/app-ads.txt` returns `HTTP/2 200` (`text/plain; charset=utf-8`):
   ```bash
   curl -iL https://niharbhuyan.github.io/app-ads.txt
   ```
2. Open **Google Play Console -> Store presence -> Store settings -> Developer contact details -> Website**, enter `https://niharbhuyan.github.io`, and save.
3. Open **Google AdMob -> Apps -> Baleshwar 360 (Android) -> app-ads.txt** and click **Check for updates**.

---

## Option 2: Firebase Hosting Backup (`https://gen-lang-client-0068979333.web.app`)

`.firebaserc` and `firebase.json` are also pre-configured if you want a secondary mirror via `firebase deploy --only hosting --project gen-lang-client-0068979333`.
