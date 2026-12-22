# Verification

Run `./gradlew --no-daemon assembleDebug testDebugUnitTest lintDebug`. Unit tests cover scheduling/math, rule resolution, settings serialization and queued changes, controller/session guards, refresh request selection and the local preview clock. These tests do not measure optical display output.

The original development device was a Retroid Pocket Nova on Android 13 with a reported 120 Hz mode. The user observed system BFI output for 1 visible / 1 black, and reported blocked touches beneath the overlay. Native layout, autosave, inline app selection, local preview black frames and theme checks were also performed during development. Other devices, physical display phase and controller input need further verification.

## Manual checks

1. Rotate Home, Settings and Apps while Off, then during a user-started session. Preserve drafts and session intent without crashes or unwanted activation.
2. Check both themes, portrait/landscape, large text and keyboard insets. Card borders stay stationary while overflowing content scrolls.
3. Edit patterns rapidly; reject empty, zero, 13 and overflowing counts without replacing the last valid value. Check valid changes apply to an enabled session after saving.
4. Select apps, use overrides/exclusions, and switch scopes explicitly. Tile taps preserve the preferred scope; long press opens the mode menu without activating output by itself.
5. Check notification Stop, Stop during pending activation/recovery, permission revocation, and lock/unlock with CRT capture ending. The obsolete Resume after unlock control is removed in 1.0. Force-stop/reboot must leave activation Off.
6. Run a timed test and edit the next test duration; the original deadline must hold.
7. Check real overlay output and controller input with a separate game. On Android 13+, check the actual effects and touch input over BFI’s controls too.
8. Measure physical frame presentation and motion clarity with suitable external equipment before claiming display-level timing accuracy.

Device tests can alter preferences. Preserve and restore the user's current settings, themes and display configuration. Do not publish raw device logs or screenshots containing personal information.

## Fosforo-dev GPU capture test build

The debug APK is the separate **Fosforo-dev** app (`dev.pako.bfi.fosforo2`, version
`1.0-gpu-test10`); its code namespace remains `dev.pako.bfi`. Install `fosforo-dev.apk`
alongside stable Fósforo. It updates earlier Fósforo2 builds without clearing their
settings. Its downloaded shaders, accessibility service, notification permission
and capture consent remain separate from stable. Do not uninstall or clear either
app to install this test build. Developer builds have a red icon and show their
Git branch below the home title.

Stop stable Fósforo effects before testing so the two overlays cannot interfere.
Grant access to **Fosforo-dev**, then compare BFI-only, CRT-only and combined output
with the same display mode, shader, pattern and moving game scene. Check touch and
controller response, occasional flashes, notification Stop, scope pause/resume,
lock/unlock and restart after Stop. Run only one app's effects at a time; stop
Fosforo-dev before returning to stable. Preserve both apps' existing settings.
Record software timings and device observations separately; this build alone does
not establish a performance multiplier or physical BFI accuracy.

### BFI recovery without a display event: test10

The scheduled-only recovery regression failed on test9 because the low-rate
state returned no next wakeup. Test10 checks at most 250 ms apart while paused,
including the high-rate hold, and cancels checks once recovered or reset. Tests
cover a missing display notification and a sampled low-rate dip during recovery.
All 166 unit tests, debug/all-ABI assembly, lint, signature/alignment and the Nova
compiler/pixel/bundled-preset/developer-identity checks passed.

Using the Nova's normal Smooth Display Quick Settings tile through ADB, BFI
paused at an observed 60 Hz and recovered automatically at sustained 120 Hz.
The first recovered blackout was submitted 5.137 seconds after recording began;
the sample contained 414 black states in 1,434 BFI callbacks. Capture remained
RUNNING in the same session throughout, with no BFI toggle or capture restart.
The original 120 Hz control and refresh preferences were restored, and app
settings remained byte-for-byte unchanged. These are software/window checks;
optical timing and sustained gameplay remain unmeasured.

The debug state hook reports `displayHz` and `bfiActive` (the renderer's eligibility
snapshot) alongside session/capture state. Use blackout cadence to establish
actual submissions. Android's instrumentation runner can leave accessibility
disconnected; reconnect the developer service through its normal Android settings
before live testing. Avoid UI Automator while capture is active.

### BFI recovery after low refresh: test9

Returning to a running Flycast game reproduced physical display-mode transitions
between 60 and 120 Hz, with brief high-rate intervals lasting over two seconds.
The immediate eligibility policy submitted four BFI recovery bursts during that
entry; a later steady 60 Hz sample had zero black states in 1,236 callbacks.
An initial two-second recovery still submitted seven black states during the
longer burst, so the final recovery interval is five seconds.

The regression replays those captured transitions through the shared eligibility
gate. It failed before adding a five-second stable-high recovery interval and
passes afterward. Additional cases check sustained recovery without intervening
samples, repeated low-rate resets, invalid-rate rejection, the recovery wakeup
deadline and fresh-session reset. Debug assembly, all 164 unit tests, lint, APK
signature/alignment and the existing Nova compiler/pixel/identity checks passed.
Settings remained byte-for-byte unchanged after installing test9.

The final Flycast entry trace had zero blackout submissions across 552 callbacks
after the initial 0.4 seconds, with capture still RUNNING in the same session.
Sustained-high recovery is covered by the timed gate tests; the device remained
at 60 Hz on Home and ignored a temporary preferred-mode request, so that recovery
was not established on-device. The original display preference was restored and
the existing Flycast game returned to the foreground. These are software/window
checks, not optical panel measurements or verification of other emulators.

### Native Slang bindings: test8

Test8's Nova instrumentation reproduces the former `Unsupported uniform PassOutputSize0`
failure with a two-pass shader, then checks the corrected indexed output/feedback
sizes, positional lookup sampling with repeat wrap, named lookup/pass sizes and
the `OriginalHistory0` current-image alias. Two rendered frames distinguish cleared
feedback from the preceding pass output. Exact expected RGBA values are checked
within one byte. Scalar parameters `CellSize1` and `CellSize` also render correctly;
before the type guard, the fixture failed with `Unsupported shader input Cell1`.

Debug assembly for all four ABIs, 160 unit tests, lint, APK signature and 16 KiB
ZIP alignment passed. On-device native compiler diagnostics, block-layout pixels,
resource bindings, all five bundled presets and developer identity checks passed.
Saved preferences remained byte-for-byte unchanged after the test8 update. This
does not check the complete downloaded corpus, reference-image parity, sustained
gameplay, optical BFI timing or controller-to-panel latency.

### Earlier GPU capture builds

Build verification on 21 December 2026 used the existing `android-dev` Fedora 44
container, its OpenJDK 25.0.4.1 and SDK platform 36 / Build Tools 36.0.0, with the
repository-pinned Gradle 9.3.1 wrapper. `./gradlew --no-daemon testDebugUnitTest
assembleDebug lintDebug` passed: 157 tests, zero failures or skips, APK assembly
and lint successful. The static-live-capture regression test failed before the
render policy fix and passed afterward. No device installation, sustained game
benchmark or optical timing measurement was performed for this build.

During a later Nova/Flycast check, the first GPU test build remained RUNNING with
Newpixie CRT and BFI off. Short game-surface presentation samples were about
29.97 FPS with effects and 29.98 FPS without; the tester reported immediate
response with effects off. This identifies added effects-path response delay,
not an optical latency measurement or a demonstrated game FPS regression.

`1.0-gpu-test2` renders on capture arrival and coalesces queued requests to the
newest frame. Its request-queue regression tests fail with the previous policy
that retained the first request. Check response in the same game/scene, static
capture with a shader-parameter edit, combined CRT/BFI, scope pause/resume and
Stop. The benefit in button-to-screen latency still needs a device comparison.

The second build passed assembly, lint and all 159 unit tests in `android-dev`.
APK signature/alignment checks passed. It was installed over the first test build
on the Nova with effects stopped; its preferences were byte-for-byte unchanged
and stable Fósforo remained installed.

A later running test2 session used Newpixie CRT with BFI off. Request-to-draw
medians were about 0.01 ms with no coalesced requests; draw plus swap medians
varied between about 0.8 ms and 17.2 ms across short windows. Flycast remained
near 29.98 FPS. A six-second graphics trace localized the long waits to
`eglSwapBuffers` / output `queueBuffer` (about 15.7 ms mean per swap in that
trace). Native off-CPU sampling identified `penguinQueueBuffer` in the Nova's
system `libpenguin_impl.so` calling `usleep`, accounting for about 42% of the
shader thread's sampled wall time. Vendor frame pacing was enabled; no system
properties were changed. These observations locate a submission wait, not total
controller-to-panel latency. Raw traces and system binaries remain outside Git.

`1.0-gpu-test3` sets an explicit upcoming CRT presentation timestamp to target
that firmware pacing path. It passed assembly, lint and all 164 unit tests. Check
the same Flycast scene, measure submission waits again, and compare response.
Combined CRT/BFI timing and controller-to-panel latency remain unverified for
this build.

Test3 was subsequently installed with effects stopped. Preferences were
byte-for-byte unchanged, stable Fósforo remained installed, and accessibility
reconnected. The tester then reported almost instant response. This running
session used **Lottes with BFI off**, whereas the preceding test2 trace used
Newpixie; it is not a controlled same-shader speedup comparison.

Three five-second test3 windows contained 452 draws, with median draw plus swap
times around 0.98–1.03 ms and no draws over 8 ms. A separate six-second graphics
trace contained 239 shader swaps: mean 0.355 ms, maximum 0.706 ms. The main
display callback cadence was approximately 120 Hz. Buffer queue counter pairs
in that trace measured these handoff intervals:

| Interval | Median | 95th percentile |
| --- | ---: | ---: |
| Captured buffer queued to shader acquisition | 0.245 ms | 0.507 ms |
| Shader acquisition to output buffer queued | 0.722 ms | 0.981 ms |
| Output buffer queued to TextureView acquisition | 3.763 ms | 5.101 ms |

These are software handoffs, not full GPU execution times or physical input
latency. They exclude the source app's input/rendering and subsequent panel
presentation. The largest measured remaining interval is the TextureView
handoff. Android's [surface architecture](https://source.android.com/docs/core/graphics/arch-sv-glsv)
describes the extra composition step that a separate SurfaceView can avoid;
this app's earlier Nova SurfaceView path blocked input. Any alternative output
must first preserve trusted input, capture exclusion, native blackout timing and
Stop/lock lifecycle behavior. This profiling pass changed no app code or device
settings; test3 remains the installed build.

### Test4: BFI independent of shader window buffers

With Dolphin, Lottes, 120 Hz and the 1,1 pattern, the tester reported flashing
while test3 remained RUNNING with capture active. A five-second software cadence
sample had 496 native draws, 107 skipped target slots and 103 consecutive repeated
black/clear states. Shader draw plus swap stayed below 2.2 ms. A separate six-second
graphics trace found the window RenderThread waiting for free buffers: dequeue
averaged 7.54 ms and reached 21.27 ms. Off-CPU sampling located about 47% of that
thread's wall time under BufferQueueProducer waiting for a free slot.

The same Dolphin scene with Fósforo CRT off had 773 native draws, no skipped
target slots and one repeated state; a five-second trace had 600 UI frames and
0.023 ms mean window dequeue. Restarting combined output briefly produced steady
software cadence, then another trace returned to 10.22 ms mean dequeue and
173 repeated BFI states in its paired cadence sample. The tester confirmed that
visible flashing continued. These samples diagnose software scheduling; a draw
or preferred target is not evidence that the panel presented that black state.
The separate Flycast stop has not yet been reproduced or assigned a cause.

Test4 submits blackout alpha transactions from a static, separate trusted window,
leaving shader window redraws driven by captured input. Assembly, lint, all 164
unit tests, APK signature and alignment passed. It was installed with effects
stopped; preferences were byte-for-byte unchanged and stable Fósforo remained
installed. Retest combined Dolphin and Flycast, input, BFI-only, CRT-only, scope
pause/resume, Stop and lock. Device presentation results are pending.

A confirmed test4 combined session used Newpixie (the earlier test3 failure used
Lottes). Its six-second graphics trace had 720 main display callbacks; window
dequeue averaged 0.285 ms, maximum 3.254 ms, and main doFrame maximum was 5.874 ms.
The paired cadence had 972 BFI transactions, no skipped target slots and no
black-window buffer redraws. A second six-second compositor trace classified all
719 blackout transactions as on-time with no jank; the shader-window transactions
were also on-time. These are transaction/presentation software records, not an
optical measurement or a same-shader speedup factor.

Both cadence windows nevertheless contained one repeated 1,1 state while target
steps remained consecutive. Target drift relative to advertised 120 Hz was
7.47 ms and 5.86 ms across those windows. Test5 corrects accumulated clock error;
its refresh-mismatch and backward-target tests both failed before the clock fix.
The separate Flycast stop still needs a confirmed test5 reproduction.

Test5 passed assembly, lint, all 166 tests and signature/alignment checks, then
was installed with effects stopped and preferences byte-for-byte unchanged.
In a confirmed combined Dolphin/Newpixie session, three eight-second samples
contained 2,888 blackout transactions with no skipped target slots, no repeated
1,1 states and no blackout-window buffer redraws. Capture remained RUNNING. A
separate six-second compositor trace classified all 719 blackout transactions
and 717 shader-window transactions as on-time with no jank. Physical/optical
timing and the separate Flycast stop still require verification.

Test5 also exposes `--ez stop true` on the existing DUMP-permission debug receiver,
calling the normal runtime Stop path. Use this ADB command before future updates
instead of asking the tester to press Stop. Starting still requires the ordinary
capture-consent flow. Cadence start deletes the previous CSV even if output is
off, preventing a stopped session from returning stale evidence.

The bounded shell-only cadence CSV now distinguishes `bfi` alpha submissions from
`native` static-window buffer draws (target zero). After collecting at least 200
samples with a 120 Hz display and 1,1 pattern, run
`python3 scripts/check-bfi-cadence.py /path/to/output-cadence.csv`.
It requires no skipped slots or repeated states in that sample, rejecting both
the sustained buffer-starvation failure and the isolated clock slips in earlier
captures. This is a software regression check, not an optical accuracy claim.
Keep device CSVs and traces outside Git.

### Test6: preserve shaders when an app selects 60 Hz

The tester's failed Flycast game session stopped with `LOW_RATE`, not a crash or
capture timeout. The Nova physically switched to 60 Hz. Enabling the existing
maximum-refresh request did not prevent it; a temporary 120 Hz vote on both
owned roots was visible in SurfaceFlinger, but adding a two-second settling
period still ended at 60 Hz. Those unsuccessful experimental changes were
removed. The original refresh-request preference was restored.

Modern output now pauses BFI below its existing 100 Hz minimum without changing
saved preferences. Combined output retains the shader, projection and capture
session. BFI-only output without a refresh request suspends and resumes through
the existing controller; its enabled intent and timed deadline survive. With a
refresh request enabled, its transparent output remains alive to cast the
configured window vote, including a start at 60 Hz. Blackout is still disabled
until a supported rate returns. Android may continue to override that vote.
A standard text toast reports
the observed rate once per low-rate transition. No app is permanently classified
as incompatible, and a return to a supported rate restores BFI. Invalid display
rates, missing permissions and other readiness failures retain their checks;
legacy output retains its low-rate stop.

On the Nova, the original stop was reproduced again in Flycast's frontend before
the fallback. With test6, a four-second 60 Hz sample had 242 clear blackout
submissions and 237 shader draws; capture and session identity remained unchanged.
The app-owned 1280x960 Newpixie buffer visibly contained the processed frontend
and the explanation toast. The normal screenshot confirmed the toast at the
bottom. This is a frontend regression check of the same low-rate trigger, not a
new game-motion/input-latency result.

A separate BFI-only session suspended at 60 Hz and later resumed in the same
session at 120 Hz. Its resumed four-second sample contained 483 blackout
submissions, 242 black. Do not assume a fixed 1.5-second app-switch settling
time; wait for the observed rate to recover before judging resume. ADB Stop
removed both windows and capture. Tests restored the original preferences
byte-for-byte, kept stable Fósforo installed, and ended with effects stopped.
The requested-rate BFI-only path was also checked at stable 60 Hz: its trusted
windows remained attached and transparent, with no black submissions in the
four-second sample. Mode changes can occur several seconds after an app switch;
sample after observing the physical mode rather than after a fixed delay. A
separate startup regression failed before preserving the window vote and passed
after the correction.
Assembly, lint, all 171 unit tests, APK signature and alignment passed.

Dolphin's residual flashing remains unresolved. A later test5 eight-second
combined-output trace had no skipped/repeated submission targets, yet its 959
blackout states mapped to only 956 distinct actual compositor display frames.
Two display frames contained multiple blackout changes (up to three). Earlier
on-time classifications therefore did not establish one blackout state per
physical refresh. Test6 changes low-rate fallback, not this 120 Hz presentation
path. Optical phase, gameplay input latency and a fresh Dolphin game retest are
still unmeasured for test6.

## 0.7.0 integration

Run all existing tests plus the ported clock, Slang conversion/import, capture gate, dimensions, pixel packing and settings-migration tests. The debug-only InspectOutputReceiver requires Android DUMP permission and samples only this app's output TextureView; it is absent from release builds. Output is intentionally excluded from normal screenshots while CRT is active, so a normal screenshot alone cannot establish shader operation.

Preserve current device preferences before tests. Check BFI-only, CRT-only, combined, actual GPU output at native dimensions, notification/Home/QS Stop, effects over BFI controls on API33+, scope suspension/resume, a static capture lasting over three seconds, timed test/exit, and lock/unlock BFI-only fallback. Do not run UIAutomator while capturing: it temporarily disconnects accessibility services and invalidates the test. Use known controls/capture coordinates instead. Keep physical/optical claims separate from software timestamps.

## Complete library verification (11 November 2026)

The real immutable Libretro archive was installed with the app's archive code on the host: 2,662 presets, 36 source categories, all eight featured presets parsed/adapted with their complete dependencies. The Nova downloaded and indexed the same full archive through the UI; rechecking showed up-to-date without another archive transfer. Mattias, zfast Composite, Geom, Geom Deluxe, Hyllian NTSC Rainbow and VHS/Godot each reached RUNNING with an attached alpha-1 accessibility window, and their app-owned GPU output was sampled at 1280×960. This is software/render evidence, not optical timing or a game performance benchmark. Unit coverage includes path escape, cancellation, dependency reference resolution, source notices, categories and incomplete-install preservation. Search filtering left settings byte-for-byte unchanged.

The Nova firmware kept the tested window in landscape even after rotation requests; a genuine portrait re-layout was not established in this pass. Search persistence and unchanged saved preferences were checked, but this is not a verified portrait-layout result.

The complete library occupied 85,233 KiB (~83.2 MiB allocated) on the Nova filesystem, compared with ~68.3 MiB of source payload. Archive download files were removed after installation. Original BFI preferences were verified byte-for-byte restored; window-manager rotation ended in its original automatic/free mode.

### Shader library compatibility and automation (2026-11-11)

`Check installed shaders` checks the complete local snapshot using the current
OpenGL ES driver and resolution. It compiles/links actual shader stages, loads
LUTs, allocates framebuffer targets under the existing memory limit and renders
two offscreen frames. Shared malformed parameter sources and failed stages are
cached only for that check. No screen capture, videos or external uploads occur.
The committed compatible index excludes failures; the report remains reopenable.
Manual imports and selection use the same probe, before changing the selection.
Passing is not an optical, performance or visual-correctness guarantee.

The debug-only DUMP-protected InspectOutputReceiver supports `check_library`,
`check_shader` and `state` for unattended checks. These hooks are absent from the
release manifest. State includes library progress. Results are app-private.

On the Nova, UI Automator dumping suppresses accessibility services temporarily,
which stops effects with ACCESSIBILITY and can produce false-negative CRT tests.
Use shell-only state/GPU checks while effects are active; do not run UI Automator
between starting capture and evaluating output. The downloaded Mattias shader
was verified RUNNING with capture and 1280x960 source/output in that workflow.

On this firmware, restoring test DataStore bytes requires temporarily unbinding
only BFI accessibility before force-stop, then restoring the original service list
after restarting. Otherwise the system can immediately rebind the process and
retain the old in-memory preferences. Other accessibility services must be kept.

### Jersey 15 and shader studio
The shader browser owns one recycling scroller and renders cached synthetic still
thumbnails with the existing GPU pipeline. Studio previews use synthetic pixels
and need no capture consent. Check that they animate only while the studio is
open, react to shader parameters, and are not filtered locally a second time when
live CRT already covers the app. Controller X stops locally; Y confirms a reset
of only the current shader parameters or BFI pattern. Test dialog buttons as well
as footer hints. BFI 1,1,2,1 must show five separate tiles V B V V B. Check the
status-bar/header seam and card corner borders in both system themes. These UI
checks do not prove optical BFI timing or every downloaded shader's output.
