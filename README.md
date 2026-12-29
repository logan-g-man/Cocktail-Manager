# Cocktail Manager

An offline-first Android app for tracking your home bar inventory, discovering cocktails you can mix right now, building smart shopping lists, and saving custom recipes—built with Kotlin, Jetpack Compose, Material 3, and Room.

> **100% Offline & Private:** Cocktail Manager requests no `INTERNET` permission, requires no account, contains no ads or analytics SDKs, and stores all data locally on your device.

## How to Install

1. **Join the Google Group:** [Cocktail Manager Alpha Testing](https://groups.google.com/u/3/g/cocktail-manager-alpha-testing)
2. **Opt-in to Alpha Testing:** [Join Alpha Testing](https://play.google.com/apps/testing/io.github.logangman.cocktailmanager)
3. **Install the App:** Download from the [Google Play Store](https://play.google.com/store/apps/details?id=io.github.logangman.cocktailmanager)
> If the Google Play page does not load, wait a few minutes for your Alpha testing opt-in to propogate and then try again.

---

## Features

- **Expanded Cocktail Starter Library (Explore)**  
  Ships offline with 684 classic and modern cocktail recipes and 270 bar ingredients sourced from [Bar Assistant Public Data](https://github.com/bar-assistant/data) (MIT License), complete with ranked structured search (by name, spirit, ingredient, or style), spirit/category filters, favorites, an alphabetical fast-scroll scrubber, step-by-step instructions, garnishes, and custom Material 3 glassware illustrations.
- **Flexible First-Launch Setup (Onboarding)**  
  Choose on first launch whether to preload the full 684-recipe starter library or start fresh with an empty custom bar.
- **Custom Cocktail Photos & Display Preferences**  
  Attach or replace photos on custom and preloaded recipes using Android's permissionless Photo Picker (stored privately as optimized WebP files), with a Display Preferences sheet to show custom photos everywhere, only on recipe details, or clean Material glassware icons everywhere.
- **My Bar Inventory & Multiple Bar Shelves**  
  Track spirits, liqueurs, juices, mixers, syrups, and bitters/garnishes you have on hand across one or more custom bar shelves. Filter by category, search quickly, fast-scroll alphabetically, or add your own custom ingredients.
- **Can Make Matcher**  
  Instantly see which cocktails you can make right now with your active bar shelf, plus "Almost There" recipes missing just 1 or 2 ingredients.
- **Per-Shelf Smart Shopping List (Shop)**  
  Select cocktails you want to make on each bar shelf and automatically generate a grouped shopping list of only the missing ingredients—then check off bought bottles and move them directly into **My Bar**.
- **Custom Recipe Editor**  
  Create original recipes or customize built-in ones with custom ingredients, measurements, optional garnishes, custom cocktail photos, glassware styles, and drink colors.
- **Offline Backup & Recipe Sharing**  
  Export or import a full JSON backup of your recipes, custom photos, bar shelves, and inventory via Android's document picker, or share individual recipes (including custom photos) as formatted text or a `.json` file through the Android Share Sheet (supports opening `.json` files via `ACTION_VIEW` and `ACTION_SEND`).
- **Light & Dark Themes**  
  Edge-to-edge Material 3 design with a warm terracotta/espresso palette and persistent light/dark mode toggle.

---

## Tech Stack

- **Language:** Kotlin (`2.4.21`)
- **UI:** Jetpack Compose, Material 3 (`compose-bom 2026.06.00`), Navigation Compose (`2.10.2`)
- **Images:** Coil Compose (`3.4.0`), AndroidX ExifInterface (`1.4.2`) for offline custom cocktail photos
- **Persistence:** Room (`2.8.5`, schema v4) with KSP (`2.3.14`), exported schema history (`app/schemas/`), and `SharedPreferences`
- **Concurrency:** Kotlin Coroutines & StateFlow (`1.11.0`), AndroidX Lifecycle (`2.11.1`)
- **Build:** Android Gradle Plugin `9.5.3` · Gradle `9.6.0` · R8 code & resource shrinking
- **Release & SDK Levels:** Version `1.1` (`versionCode = 2`) · `minSdk = 24` · `targetSdk = 37` · `compileSdk = 37`

---

## Project Structure

```text
app/src/main/
├── java/com/example/cocktailmanager/
│   ├── data/
│   │   ├── local/        # Room database (v4), DAOs, entities, converters, SeedData, CocktailPhotoStorage
│   │   ├── repository/   # CocktailRepository & RoomCocktailRepository
│   │   └── transfer/     # JSON backup/recipe codec (with photos), FileProvider sharing, text formatter
│   ├── domain/model/     # Domain models, enums, CocktailMatcher, CocktailSearchEngine
│   └── ui/
│       ├── canmake/      # "Can Make" matcher screen & ViewModel
│       ├── components/   # Reusable cards, CocktailArtwork, BarShelfSwitcher, glassware, LazyListFastScroller
│       ├── detail/       # Cocktail detail view, favorites, sharing
│       ├── editor/       # Create/edit custom recipe & photo picker screen & ViewModel
│       ├── explore/      # Recipe library browse, ranked search, filters & fast scroller
│       ├── mybar/        # Bar inventory management screen & ViewModel
│       ├── navigation/   # Bottom bar & NavHost (CocktailApp)
│       ├── onboarding/   # First-launch setup screen & ViewModel (preload vs. start fresh)
│       ├── settings/     # Display preferences (photo/icon modes) bottom sheet
│       ├── shelves/      # Multi-bar shelf management ViewModel
│       ├── shopping/     # Per-shelf smart shopping list planner & preferences
│       ├── theme/        # Material 3 colors, typography & theme preference
│       └── transfer/     # Backup/import bottom sheet, preview dialog & ViewModel
└── resources/
    └── starter_library.json  # Bundled offline catalog (684 recipes, 270 ingredients)

scripts/
└── import_bar_assistant_data.py  # Generates sanitized starter_library.json from bar-assistant/data
```

---

## Building & Running

### Prerequisites
- Android Studio with JDK 17+ and Android SDK 37 installed

### Debug Build & Tests
```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Run release lint checks
./gradlew :app:lintRelease

# Assemble debug APK
./gradlew :app:assembleDebug
```

### Signed Release App Bundle (`.aab`)
Create a `keystore.properties` file in the project root (ignored by Git):

```properties
storeFile=path/to/your-upload-key.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

Then build the signed, R8-optimized release bundle:

```bash
./gradlew :app:bundleRelease
```

The signed output is generated at `app/build/outputs/bundle/release/app-release.aab`.

---

## Privacy Policy & Play Store

- **Google Play Store:** [Cocktail Manager on Google Play](https://play.google.com/store/apps/details?id=io.github.logangman.cocktailmanager)
- **Project Page (GitHub Pages):** [logan-g-man.github.io/Cocktail-Manager](https://logan-g-man.github.io/Cocktail-Manager/)
- **Privacy Policy:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) · [Web version (GitHub Pages)](https://logan-g-man.github.io/Cocktail-Manager/privacy-policy.html)

## License & Attribution

Cocktail Manager is licensed under the [MIT License](LICENSE).

Starter cocktail recipes and ingredient metadata are derived from [Bar Assistant Public Data](https://github.com/bar-assistant/data) under the MIT License. See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) for full license text and attribution details.

*Intended for adults of legal drinking age. Please enjoy responsibly.*
