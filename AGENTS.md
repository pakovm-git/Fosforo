# BFI contributor instructions

Before changing presentation, read docs/DESIGN-GUIDE.txt and reuse existing native components and resource tokens. Keep package dev.pako.bfi, autosave, activation and Stop behavior. Never weaken Android overlay/input security.

Check with ./gradlew --no-daemon assembleDebug testDebugUnitTest lintDebug or scripts/verify-in-toolbox.sh on Fedora Silverblue. Installation is a separate explicit action. Preserve user settings during device tests. Build success does not demonstrate physical display timing; report device observations and optical measurements separately.

Never commit signing keys, local SDK paths, device logs, personal device identifiers or generated build outputs. Keep screenshots free of private notifications and app lists.

Developer builds: use the debug variant, installed as `Fosforo-dev` with the red launcher icon and the current Git branch below the home title. Keep developer branding in `app/src/debug`; preserve the existing `.fosforo2` developer application ID suffix so updates retain settings and coexist with stable `dev.pako.bfi`. Build from the intended branch; for source archives or CI without Git metadata, supply `-PfosforoBranch=<branch>`. Verify the APK label, branch subtitle and debug icon before installing a developer build. Share developer APKs as `fosforo-dev.apk`.
