# Google Play Store Listing & Submission Guide — Cocktail Manager

This document contains ready-to-paste Play Store copy, exact answers for every Google Play Console policy questionnaire, and the step-by-step release checklist.

---

## 1. Release Artifact

- **Signed Android App Bundle (`.aab`)**: `app/build/outputs/bundle/release/app-release.aab`
- **Application ID**: `io.github.logangman.cocktailmanager`
- **Version**: `1.0` (`versionCode = 1`)
- **Min / Target / Compile SDK**: `24` / `37` / `37`
- **R8 Code & Resource Shrinking**: Enabled (mapping file is embedded automatically inside the `.aab` at `BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map`)
- **16 KB Page Size Alignment**: Verified (`0x4000` ELF alignment for `arm64-v8a` and `x86_64`)

---

## 2. Main Store Listing Copy

### App Name (16 / 30 characters)
```
Cocktail Manager
```

### Short Description (79 / 80 characters)
```
Track your home bar, discover cocktails you can make, and plan shopping lists.
```

### Full Description (~1,420 / 4,000 characters)
```
Turn your home bar into a craft cocktail lounge—100% offline and completely private.

Cocktail Manager helps you track the bottles and mixers you have on hand, instantly see which drinks you can make right now, and plan your next bottle run with a smart shopping list.

KEY FEATURES

• Curated Classic Library
Start with 28 timeless cocktail recipes—including Old Fashioned, Margarita, Negroni, Daiquiri, Manhattan, Espresso Martini, Whiskey Sour, Mojito, Paper Plane, and more—complete with step-by-step instructions, garnishes, and custom glassware illustrations.

• My Bar Inventory
Check off the spirits, liqueurs, juices, mixers, syrups, and bitters you currently have in stock. Organize by category, search quickly, or add custom ingredients for your own bottles.

• "Can Make" Smart Matcher
Instantly see every cocktail you can mix right now with what's in your bar, plus "Almost There" drinks that are only 1 or 2 ingredients away.

• Smart Shopping List
Pick the cocktails you want to make for your next gathering or weekend, and automatically build a grouped shopping list of only the missing ingredients you need to buy—then move bought items straight into My Bar.

• Custom Recipe Editor
Create your own signature cocktails or tweak any built-in recipe with custom ingredients, measurements, optional garnishes, glassware styles, and drink colors.

• Easy Backup & Recipe Sharing
Export a full JSON backup of your recipes and bar inventory, import backups onto a new device, or share individual recipes with friends as formatted text or a Cocktail Manager JSON file.

• Clean Material Design & Themes
Enjoy a refined light and dark theme designed for comfortable reading in any lighting.

• 100% Offline & Private
No account required, no ads, no tracking, and no internet connection needed. All your recipes and bar inventory stay privately on your device.

Please enjoy responsibly. Intended for adults of legal drinking age.
```

### Release Notes (`en-US`, for v1.0)
```
Initial release of Cocktail Manager:
• 28 classic cocktail recipes with step-by-step instructions and glassware illustrations
• My Bar ingredient inventory and "Can Make" recipe matcher
• Smart Shopping List for planning cocktails and restocking missing bottles
• Custom recipe editor, favorites, and light/dark themes
• Offline JSON backup/restore and recipe sharing
```

### Store Settings
- **App or game**: App
- **Free or paid**: Free
- **Category**: Food & Drink
- **Tags** (optional, up to 5): `Food & drink`, `Recipes`
- **Contact email**: `gerhard.logan@gmail.com` (or your preferred public Play Store support email)
- **Website** (optional): `https://github.com/logan-g-man/Cocktail-Manager`

---

## 3. Store Graphics Checklist

Generated graphic assets in `play-store-assets/`:

| Asset | File | Status | Dimensions | Requirement |
| :--- | :--- | :--- | :--- | :--- |
| App icon | `play-store-assets/app-icon-512.png` | Ready | 512 × 512 px PNG | 32-bit PNG, max 1 MB |
| Feature graphic | `play-store-assets/feature-graphic-1024x500.png` | Ready | 1024 × 500 px PNG | PNG/JPEG, max 15 MB |
| Phone screenshots | Capture from device / emulator (min 2, recommended 5) | To capture | 9:16 portrait PNG/JPEG (e.g., 1080 × 2400) | Min 2, max 8 |

### Recommended Screenshots to Capture (30 seconds in Android Studio)
Run the app on your phone or Android Studio emulator and use **Running Devices → Take Screenshot** (or `adb exec-out screencap -p > screen.png`) for these 5 screens:
1. **Explore** — Recipe library with glassware illustrations and category filters
2. **Cocktail Detail** — Classic recipe (e.g., Old Fashioned or Negroni) showing ingredients, garnishes, and step-by-step instructions
3. **My Bar** — Stocked spirits, liqueurs, and mixers checked off
4. **Can Make** — Cocktails ready to mix right now + "Almost There" matches
5. **Shop** — Smart shopping list grouping missing ingredients for selected cocktails

---

## 4. Privacy Policy Hosting (GitHub Pages — 1 Minute Setup)

Your privacy policy is ready at `docs/privacy-policy.html` (and `PRIVACY_POLICY.md`).

1. Commit and push `docs/privacy-policy.html` to your GitHub repo (`https://github.com/logan-g-man/Cocktail-Manager`).
2. In GitHub, open **Settings → Pages**.
3. Under **Build and deployment → Source**, choose **Deploy from a branch**.
4. Select branch **`master`** and folder **`/docs`**, then click **Save**.
5. Once live (usually ~1 minute), enter this URL in Play Console under **App content → Privacy policy**:
   `https://logan-g-man.github.io/Cocktail-Manager/privacy-policy.html`

---

## 5. Play Console "App Content" Declarations (Exact Answers)

Complete every item under **Policy and programs → App content**:

1. **Privacy policy**:
   - Enter `https://logan-g-man.github.io/Cocktail-Manager/privacy-policy.html`
2. **App access**:
   - Select **All functionality is available without special access** (the app has no login or paywall).
3. **Ads**:
   - Select **No, my app does not contain ads**.
4. **Content rating (IARC)**:
   - Category: **Reference, News, or Educational** or **All Other App Types / Utility, Productivity, Communication, or Other**.
   - **IMPORTANT — Controlled Substances / Alcohol**: Answer **Yes** to **References to or use of alcohol** (because recipes include alcoholic spirits and liqueurs). Answer **No** to violence, sexual content, profanity, gambling, user interaction, and digital purchases.
5. **Target audience and content**:
   - **CRITICAL**: Select **18 and over** ONLY. Do **not** include age groups under 18 (apps featuring alcoholic drink recipes can be rejected under the Families Policy if children are included in the target audience).
   - "Could your store listing unintentionally appeal to children?" → **No**.
6. **News apps**: **No**
7. **COVID-19 contact tracing and status apps**: **No**
8. **Data safety**:
   - "Does your app collect or share any of the required user data types?" → **No**
   - *(Reason: The app declares no `INTERNET` permission, has no third-party analytics/ad SDKs, stores all data locally on-device, and only supports user-initiated sharing via Android's Share Sheet and system Auto Backup, which are exempt under Google Play's Data Safety policy.)*
9. **Government apps**: **No**
10. **Financial features**: **My app doesn't provide any financial features**
11. **Health apps**: **My app does not have any health features**
12. **Advertising ID**: **No**

---

## 6. Uploading & Releasing in Play Console

1. **Create App**:
   - Open [Google Play Console](https://play.google.com/console) → **Create app**.
   - Enter App name (`Cocktail Manager`), Default language (`English (United States)`), **App**, **Free**, accept declarations, and click **Create app**.
2. **Enroll in Play App Signing**:
   - Under **Test and release → Setup → App signing**, let Google manage and protect your app signing key (recommended default). Your local `keystore.properties` key will act as your **upload key**.
   - **Back up your keystore file and `keystore.properties` securely offline!** Never commit them to Git.
3. **Complete Store Listing & App Content**:
   - Fill out **Store presence → Main store listing** using Section 2 & 3 above.
   - Complete all **App content** questionnaires using Section 5 above.
4. **Testing Track (Important for Personal Accounts)**:
   - If your Play Console account is a **personal developer account created after November 2023**, Google requires running a **Closed test with at least 12 testers opted in continuously for 14 days** before applying for Production access.
   - Go to **Test and release → Testing → Closed testing**, create a track/release, upload `app/build/outputs/bundle/release/app-release.aab`, add release notes, add your testers' email list, and send for review.
   - *(If you have an **Organization** account or an older account exempt from the 14-day closed test requirement, you can upload directly to **Production** after internal testing.)*
5. **Verify Pre-Launch Report & Promote to Production**:
   - Review Play Console's automated Pre-Launch Report for any crashes or accessibility notes.
   - Once closed testing requirements are satisfied, apply for / roll out to **Production**!
