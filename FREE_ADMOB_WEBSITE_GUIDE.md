# Developer Website & AdMob `app-ads.txt` Guide for Baleshwar 360

Your official AdMob `app-ads.txt` endpoint is configured on **GitHub Pages**:
- **Developer Website:** `https://niharbhuyan.github.io`
- **Live `app-ads.txt` URL:** `https://niharbhuyan.github.io/app-ads.txt` (`HTTP/2 200`, `text/plain; charset=utf-8`)
- **Privacy Policy URL:** `https://niharbhuyan.github.io/privacy.html`
- **Account & Data Deletion URL:** `https://niharbhuyan.github.io/data-deletion.html`

---

## Option 1: GitHub Pages (`https://niharbhuyan.github.io`) — Primary Live Domain

Your `docs/` folder contains all static files needed for GitHub Pages:
- `docs/app-ads.txt` -> `google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0`
- `docs/index.html` -> Official landing page so `https://niharbhuyan.github.io/` returns `200 OK`
- `docs/privacy.html` -> Google Play compliant Privacy Policy
- `docs/data-deletion.html` -> Account & Data Deletion page

> [!IMPORTANT]
> Make sure `index.html`, `privacy.html`, and `data-deletion.html` from `docs/` are committed alongside `app-ads.txt` in your `niharbhuyan.github.io` repository so `https://niharbhuyan.github.io/` and `https://niharbhuyan.github.io/privacy.html` do not return `404`.

### Google Play Console & AdMob Steps:
1. Open **Google Play Console -> Store presence -> Store settings -> Developer contact details**.
2. Set **Website** to: `https://niharbhuyan.github.io` and save changes.
3. Verify `https://niharbhuyan.github.io/app-ads.txt` returns HTTP `200` plain text:
   ```bash
   curl -iL https://niharbhuyan.github.io/app-ads.txt
   ```
4. Open **Google AdMob -> Apps -> Baleshwar 360 (Android) -> app-ads.txt** and click **Check for updates**.

> [!NOTE]
> Never enter temporary `ais-dev-*.run.app` or `ais-pre-*.run.app` preview URLs in Play Console's Website field—`ais-dev-*` returns a `302` login cookie check that fails AdMob's crawler.

---

## Option 2: Firebase Hosting Backup (`https://gen-lang-client-0068979333.web.app`)

`.firebaserc` and `firebase.json` are also pre-configured if you ever want a secondary Firebase Hosting mirror (`firebase deploy --only hosting --project gen-lang-client-0068979333`).
