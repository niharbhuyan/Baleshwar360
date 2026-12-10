# Baleshwar 360 — Google Play Console App Content & Data Safety Guide

Use these exact verified answers when completing the **App content** section in Google Play Console. Every answer aligns with the current `AndroidManifest.xml`, `app/build.gradle.kts`, and `privacy.html`.

---

## 1. Privacy Policy
- **Privacy Policy URL**: Host `privacy.html` from this release kit at your public HTTPS domain (e.g., `https://<your-domain>/privacy.html`) and paste the live URL into Play Console → *App content → Privacy policy*.
- **In-app access**: Already included in-app via *Settings / Essentials → Privacy Policy* (`PrivacyPolicySheet.kt`).

---

## 2. Ads & `app-ads.txt`
- **Contains ads?**: **Yes** (Google AdMob banner ads, Publisher ID `pub-4880243637225183`).
- **Advertising ID Declaration**:
  - Does your app use Advertising ID? **Yes** (purposes: **Advertising or marketing**, **Fraud prevention, security, and compliance**)
  - *Why*: `AndroidManifest.xml` declares `com.google.android.gms.permission.AD_ID` as required by the Google Mobile Ads SDK (`play-services-ads`) on Android 13+, while disabling ad personalization and analytics AD_ID collection (`google_analytics_adid_collection_enabled = false`, `google_analytics_default_allow_ad_personalization_signals = false`, and `ACCESS_ADSERVICES_AD_ID` removed).
- **`app-ads.txt` Verification**: Live at `https://niharbhuyan.github.io/app-ads.txt` (with Developer Website set to `https://niharbhuyan.github.io` in Play Console; **never** use temporary `ais-dev-*.run.app` or `ais-pre-*.run.app` preview links):
  `google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0`

---

## 3. Data Safety Form (Exact Responses)
- **Does your app collect or share any of the required user data types?** **Yes** *(optional Civic Eye cloud reports via Firebase + AdMob diagnostics/non-personalized ads)*.
- **Is all of the user data collected by your app encrypted in transit?** **Yes** (HTTPS / TLS for Firebase, Google Maps, OpenWeatherMap, Open-Meteo, and RSS APIs).
- **Do you provide a way for users to request that their data is deleted?** **Yes** — link your `privacy.html` (Section 6: Account & Data Deletion via `niharbhuyan@gmail.com`) and note in-app **Clear Cached Data** for local Room caches.
- **Data Types to Declare**:
  1. **Personal info → Name & Email address** *(Optional, only if user signs in with Google for Civic Eye cloud sync)*:
     - Collected: Yes | Shared: No | Optional: Yes | Purpose: App functionality, Account management.
  2. **Location → Approximate & Precise location** *(Optional, Foreground only)*:
     - Collected: Yes (only when user attaches GPS to a Civic Eye report) | Shared: No | Optional: Yes | Purpose: App functionality.
  3. **Photos and videos → Photos** *(Optional, zero-permission Android Photo Picker / Camera)*:
     - Collected: Yes (only photos explicitly attached to Civic Eye reports) | Shared: No | Optional: Yes | Purpose: App functionality.
  4. **App activity & Device/Other IDs** *(Google Mobile Ads SDK / Firebase Cloud Messaging)*:
     - Collected: Yes (crash/diagnostic/FCM token/non-personalized ad telemetry by Google SDKs) | Shared: Yes (Google AdMob / Firebase) | Purpose: Advertising or marketing, App functionality.

---

## 4. Permissions Compliance Audit (Verified Clean)
| Permission | Status | Purpose / Play Policy Compliance |
|---|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Declared (Normal) | Live weather, RSS news, maps, offline status |
| `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` | Declared (Optional, Foreground only) | Nearby landmarks, shelter distance, optional Civic Eye GPS tag. **No background location.** |
| `CAMERA` | Declared (Optional, Runtime) | Civic Eye photo evidence capture & QR scan |
| `RECORD_AUDIO` | Declared (Optional, Runtime) | Voice-to-text search / foreground voice trigger |
| `POST_NOTIFICATIONS`, `VIBRATE`, `RECEIVE_BOOT_COMPLETED` | Declared (Optional) | Chandipur tide alerts & severe weather notifications |
| `USE_BIOMETRIC` | Declared (Optional) | Device-local biometric preference |
| `SEND_SMS`, `CALL_PHONE` | **REMOVED** | Replaced with zero-permission `ACTION_SENDTO` (`smsto:`) & `ACTION_DIAL` (`tel:`) |
| `READ_EXTERNAL_STORAGE`, `READ_MEDIA_*` | **NOT DECLARED** | Uses zero-permission Android Photo Picker (`PickVisualMedia`) |
| `ACCESS_BACKGROUND_LOCATION`, `QUERY_ALL_PACKAGES`, `SYSTEM_ALERT_WINDOW`, `REQUEST_INSTALL_PACKAGES` | **NOT DECLARED** | Fully Play-compliant |

---

## 5. Additional App Content Declarations
- **App Access**: All core features are accessible without login. *(If reviewers test Civic Eye cloud submission, provide test notes stating Google Sign-In is optional and only required to submit a cloud-synced civic report; browsing all tabs, maps, weather, news, and tourism works immediately with no login.)*
- **Government Apps**: Select **No** — Baleshwar 360 is an independent community guide (clearly disclosed in the store listing, in-app Privacy Policy, and `privacy.html`), NOT an official government app.
- **News Apps Declaration**: If selecting News/displaying aggregated RSS headlines, complete the **News app** declaration in Play Console listing developer contact (`niharbhuyan@gmail.com`), independent publisher ownership (Nihar Bhuyan), and transparent attribution to RSS sources (Google News, Sambad English, Pragativadi).
- **Target Audience & Content**: Ages **13+** (General audience; not designed for children under 13).
- **Content Rating (IARC)**: Complete questionnaire (no violence, no sexual content, no gambling; includes user-generated Civic Eye reports with moderation/reporting disclaimer) → expected rating **Everyone / PEGI 3**.
- **Target API & Technical Check**:
  - `applicationId`: `com.niharsales.baleshwar360`
  - `minSdk`: `24` | `targetSdk`: `36` | `compileSdk`: `36` (exceeds Google Play's API 35 requirement)
  - Dynamic Code Loading (DCL): None.
  - Signing: Upload `.aab` signed with your Play Console upload key (`upload_certificate.pem` included in this folder for fingerprint verification).
