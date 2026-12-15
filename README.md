# Crown & Lance

**Crown & Lance** (`com.happypuppy.crownandlance`) is a 16-bit SNES/Amiga-inspired medieval strategy and action spiritual successor to *Defender of the Crown*, built with libGDX `1.14.2` (Kotlin) across `:core` (pure-Kotlin simulation + shared libGDX layer), `:app` (Android `minSdk = 26`, `targetSdk = 36`), and `:ios` (MobiVM/RoboVM `3.0.2`, Universal iPhone + iPad).

## Features
- **Two Campaign Scales:** *Quick Crown* (10 shires) and *Grand Realm* (18 shires) across the island of Eldermere, featuring 4 asymmetric playable Houses (*Ashford*, *Highkeep*, *Thorn*, *Ironhorn*), 4 Rival Baron AI personalities (*Dreadstone*, *Blackfen*, *de Vane*, *Frostford*), and rebel outlaw ally *Kestrel of Briarwood*.
- **4-Season Cycle & Herald Events:** Spring levy discounts & mud, Summer plains/coast taxes, Autumn crosswinds & raid loot bonuses, and Winter frozen-river ice crossings.
- **Three Touch-Adapted Action Vignettes:**
  1. **Grand Joust:** Rhythm-timed `SPUR` charge, damped Lance Reticule alignment, and `0.35 s` Golden Impact Ring `STRIKE` across Helm Crest, Shield Boss, and Pauldron zones.
  2. **Castle Raid:** Corridor spacing (`RETREAT` / `GUARD` / `ADVANCE`), directional swipe parry against `0.45 s` telegraphs, Riposte windows, Treasury Chests, and Captive Noble rescues before the Castle Bell Alarm sounds.
  3. **Fortress Siege:** `240 Hz` sub-stepped catapult physics with Wind Banner, Wall-Breaker Boulders, Alchemical Fire Pots, and Brimstone Morale Volleys.
- **Solo & Local Pass-and-Play (2-4P):** 100% offline-first (zero `INTERNET` permission), with an opaque Pass-Device Privacy Curtain and atomic between-turn auto-save.

## Build & Verify
```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Run `:core` pure-Kotlin unit tests directly:
```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :core:test
```

## Privacy & License
- **Privacy Policy:** [https://guyguy2.github.io/CrownAndLance/privacy.html](https://guyguy2.github.io/CrownAndLance/privacy.html) (100% offline, zero data collection, zero ads)
- **License:** Licensed under the [MIT](LICENSE) License.
