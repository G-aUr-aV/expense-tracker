# Adding a theme

Cointrack ships four scenes with independent light and dark palettes. **System** follows Android. **Pure black** uses the night art and keeps the accent colors, with a black canvas and darker panels. Pick a scene at setup or change it under **Settings → Appearance**. Changes save immediately.

<p>
  <img src="screenshots/appearance.png" width="23%" alt="Coast in Appearance" />
  <img src="screenshots/winter-day.png" width="23%" alt="Christmas in daylight" />
  <img src="screenshots/koi-black.png" width="23%" alt="Koi with a black canvas" />
  <img src="screenshots/orbit.png" width="23%" alt="Orbit in dark mode" />
</p>

## One file for a new palette

Open [ThemeCatalog.kt](../app/src/main/java/dev/gaurav/cointrack/ThemeCatalog.kt). Insert an entry in `Edition` immediately above `ORBIT`. For example, this variation reuses the tram and its animated light.

```kotlin
    PLUM("plum", "Plum", Landscape.TRAM,
        Inks(0xFBF5FF, 0x31193B, 0xFFFFFF, 0x75256D, 0x3048AF, 0x00665F, 0xA43819, 0xA52365),
        Inks(0x200F28, 0xFFF7FF, 0x36203D, 0xEDADFF, 0xC3ACFF, 0x73EBD1, 0xFFB580, 0xFFA0B5)),
```

Give the new entry a short, unique, lowercase ID and a readable name. The ID travels with the ledger and its backups. Keep it stable across renames and changes in order. The two `Inks` rows are day and night. Each value is a six-digit RGB color.

| Role | Typical use |
| --- | --- |
| canvas | Page background, shading over art, text on dark-mode action buttons |
| ink | Titles, amounts, primary text |
| panel | Panels, keypad, tab bar |
| action | Save, selected days and primary series |
| secondary | Comparisons, Repeat, Recap |
| positive | Income, refunds and available amounts |
| warm | Category highlights and reminders |
| rose | Category highlights and chart segments |

The palette derives muted text, dividers, containers, pressed states, chart colors, contrast colors and Material 3 roles. Error colors stay consistent across editions. [CointrackTheme.kt](../app/src/main/java/dev/gaurav/cointrack/CointrackTheme.kt) supplies the palette, typography, shapes, text selection and Material colors. Use the semantic roles via `colors` or `MaterialTheme.colorScheme`. Keep edition names out of individual screen code.

The gallery and welcome screen iterate over the catalog. Theme changes flow through the keypad, controls, sheets, charts, day and year views, wallet, receipts, budget progress, settings, backup and sync screens. The reminder job reads the saved appearance when choosing a notification accent. Android controls how it displays notifications, its own file picker and system launch surfaces. The launcher and startup colors use Coast. Merchant and bank images keep their identifying colors. Exported workbooks and Google Sheets keep a consistent, printable document template across display changes.

### System controls

[SystemBars.kt](../app/src/main/java/dev/gaurav/cointrack/SystemBars.kt) sets icon brightness on the activity and sheet windows. On the Android 15 test image the three navigation buttons kept the device colors when the app was in the opposite mode. The app supplies a contrasting strip under those buttons. The strip uses only the overlap of the [navigation and tappable insets](https://developer.android.com/develop/ui/compose/system/insets), so a gesture area stays in the app palette.

When checking a release, open a dark scene on a light Android 15 device with three-button navigation. Open the payment sheet, check both rows of system icons, then reverse the two modes. Repeat with gesture navigation. Check the rendered result as well as the window flags.

## Add different artwork

1. Put a pair of 2:1 WebP images in [drawable-nodpi](../app/src/main/res/drawable-nodpi). The bundled images are 1280 × 640. Compose the subject toward the right, with a clear left side for live numbers. Leave room for cropping at the top and bottom. Keep text and controls out of the bitmap.
2. Add a `Landscape` in the same catalog with both drawable IDs and one effect. Choose `GLOW`, `SNOW`, `RIPPLE` or `METEOR`. Reference it from the new edition. A new type of animation belongs in [Scene.kt](../app/src/main/java/dev/gaurav/cointrack/Scene.kt).
3. Document the origin and rights for the images. Check both modes and large text. The renderer aligns the subject to the end, mirrors the illustration in right-to-left layouts and shades the text area. It decodes reduced-size thumbnails off the UI thread and bounds its bitmap cache to 12 MiB.

The eight bundled illustrations were generated for Cointrack with OpenAI image generation. The source pairs show a coastal tram, a snowy village under an aurora, koi around water lilies and a ringed planet above an observatory. They were scaled to fill a 1280 × 640 frame, cropped around the right center and encoded at WebP quality 89. The adaptive launcher artwork is a separate vector. [Merchant and bank credits](brands.md) cover the pre-existing brand assets.

## Compatibility

Room schema 4 adds one nullable `edition` column to `preferences`. An older or unknown ID resolves to Coast. Light and Dark keep their historical stored keys `Daylight` and `Night`. The `System` and `Black` values are also stable. Adding a catalog entry requires no migration or new permission. The setting is part of an encrypted ledger backup. Choosing a scene on the welcome screen takes effect in the database when the user starts the ledger.

## Verification

From the repository root, follow the [SDK setup](development.md), then run the following.

```sh
./gradlew testDebugUnitTest --rerun \
  --tests '*ThemeCatalogTest' --tests '*ArtworkTest' --tests '*MotionTest' \
  --tests '*PostcardTest' --tests '*ThemeFlowTest'
python3 tools/preview.py
```

- **ThemeCatalogTest** checks stable IDs, display modes, fallback behavior, contrast on panels and buttons, system navigation contrast, and chart and calendar colors.
- **ArtworkTest** samples the rendered pixels behind text in four layouts. It requires a contrast ratio of 4.5 for normal labels and 3 for large totals. It cycles day and night art twice to exercise cache eviction.
- **MotionTest** adds and undoes an expense for each scene. It compares the illustration while the animation plays and after it settles, with motion both enabled and reduced. To record the rendered frames, set `COINTRACK_MOTION_FRAMES=1` and use `--rerun`. Each frame advances the Compose clock by 32 ms.
- **PostcardTest** selects each combination in the real gallery, reopens the saved settings through Room and exercises rapid changes, setup, privacy, compact type and landscape.
- **ThemeFlowTest** renders the same fictional ledger for every theme and explicit mode. It checks for palette colors in the rendered pixels and exports the running catalog. The comparison includes 17 screens per combination, with the Appearance frames supplied by PostcardTest.

Open the resulting `local-review/Cointrack-<version>-preview.html` offline. Pick a screen and mode. Click a phone to enlarge it, use arrow keys to browse and Escape to close. The source images and catalog are in `app/build/reports/grove`. Inspect the pictures and the smallest text before shipping. Pixel checks cannot judge composition or how an animation feels in the hand.
