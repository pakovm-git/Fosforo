# BFI 0.7.0 integration checkpoint

## Fósforo2 GPU capture experiment (21 December 2026)

The test branch replaces the ImageReader/CPU upload described in the original
checkpoint below with MediaProjection output into the renderer's SurfaceTexture.
`updateTexImage` and its transform matrix feed an external-texture GPU copy into
the existing multipass shader pipeline. The trusted TextureView output, capture
exclusion, native BFI clock and capture consent remain in place.

Input readiness is asynchronous and scoped to the current capture gate, as are
arrival, completion and failure callbacks. One VirtualDisplay is retained across
scope pauses; a late readiness callback cannot resume a paused capture. Stop and
lock stop the old gate before releasing the display/projection, then the renderer
releases its own input Surface. First-frame readiness follows a successful EGL
buffer submission. Static capture retains the previous processed texture while
BFI continues; changing shader parameters still rerenders it.

The second test build renders CRT on capture-frame arrival instead of waiting
for the native blackout clock to request a draw. Shader setting changes also
request a draw, including on static screens. Pending draws retain the newest
frame/timing request while keeping at most one draw queued behind the active
draw. The native BFI clock still computes and invalidates blackout slots on
vsync independently of CRT rendering. This removes an avoidable scheduling wait;
it does not remove MediaProjection or TextureView composition latency.

The third test build supplies an upcoming native-display timestamp to CRT output
with `EGL_ANDROID_presentation_time`. Expired callback targets advance by whole
display periods; before the first callback the target is one period ahead.
Devices without the extension retain their previous submission path. The native
blackout clock, capture consent, exclusion and trusted window are unchanged.
This targets an observed Nova firmware frame-pacing sleep during buffer queuing.
A later running test3 trace confirmed short swaps; the tester reported nearly
instant response. See TESTING.md for shader differences and timing limits. The API
uses the monotonic clock described in the [EGL extension specification](https://registry.khronos.org/EGL/extensions/ANDROID/EGL_ANDROID_presentation_time.txt).

The fourth test build separates blackout from the shader's window buffers.
`NativeBfiView` draws one black buffer in a second non-touchable, non-focusable
accessibility window. Its vsync callback changes that window's alpha with a
SurfaceControl transaction tagged with the selected frame timeline. It does not
invalidate the shader tree or request transparent GL buffers for BFI-only output.
Both owned window roots must be ready and excluded before MediaProjection starts;
early GL input readiness waits for exclusion. The existing session gate still
owns late callbacks. Pause hides both windows and stops the clock; Stop removes
both windows and releases the transaction. No child SurfaceView or input-security
override is introduced. Root access and API33 frame-timeline tagging use narrowly
scoped private APIs; unsupported operations stop the effects.

Test5 also quantizes the gap between consecutive presentation targets instead of
dividing elapsed session time by the advertised period. The Nova's target clock
drifts slightly from the advertised 120 Hz, so an absolute session anchor could
insert an extra phase step even without missed callbacks. Per-gap quantization
retains skipped-frame advancement and ignores duplicate/backward targets without
accumulating that frequency error.

Test6 handles a reported refresh rate below the existing 100 Hz BFI minimum as
a temporary BFI pause on modern output. A combined session keeps its projection,
shader and epoch; a BFI-only session uses the existing suspended state unless a
refresh request needs its transparent window to remain alive. Blackout stays off
while that request is pending or overridden. A standard bottom toast explains
the observed rate, and BFI resumes when a supported rate
returns. App exclusions, timed deadlines, Stop and saved effect selections retain
their existing meaning. This does not alter blackout presentation at 120 Hz or fix
Dolphin's remaining compositor deadline misses. See TESTING.md for evidence and
[native shader research](NATIVE-SHADER-RESEARCH.md) plus its
[independent review](NATIVE-SHADER-RESEARCH-REVIEW.md) for the separate compatibility
investigation; no shader compiler/backend migration is included.

The debug application is Fosforo-dev (`dev.pako.bfi.fosforo2`), installed separately
from stable. See [test steps](TESTING.md#fosforo-dev-gpu-capture-test-build). Builds,
unit tests and lint cannot establish physical panel timing or a speedup factor.

The app remains `dev.pako.bfi` and updates the existing installation without clearing preferences. This checkout is `outputs/bfi-main`; `outputs/android-bfi` and the private `outputs/android-shader` prototype are preserved. The upstream starting commit is `9e77e4a`.

## Test7: RetroArch compiler reuse

Test7 vendors the audited MIT `rslc` subset from libretro-common commit `0dba3604873f41c37cd166dfb700a335743cc343` and builds it for Android through the NDK/JNI. Original Slang stage source is passed to the actual compiler after bounded include expansion and stage selection; the handwritten syntax rewrites are removed. Compilation occurs at pipeline creation, not during frame rendering.

Uniform blocks retain their layout. The compiler identifies required members and original semantic names; linked GLES reflection supplies buffer sizes, offsets and matrix strides. Required UBO members are matched by block and byte offset, including GLES-reserved identifiers renamed by the compiler. Push constants become a uniform struct; reflected names preserve parameter identity. A canonical varying prefix matches Slang locations across stage names. Active uniform arrays and structs remain explicitly unsupported rather than being uploaded as unrelated scalar parameters.

The capture, trusted windows, BFI scheduling and refresh-rate fallback are unchanged. This improves the language-compilation boundary; it neither supplies missing RetroArch host semantics nor establishes a frame-time improvement. See [license audit](RETROARCH-CODE-REUSE.md), [independent verification](RETROARCH-CODE-REUSE-REVIEW.md) and [native shader research](NATIVE-SHADER-RESEARCH.md).

## Test8: indexed texture bindings

Texture-size uniforms follow Slang's `NameSizeN` convention: `PassOutputSize0`, `PassFeedbackSize0`, `UserSize0` and `OriginalHistorySize0` resolve to their matching images. Named aliases and the older `NameNSize` spelling continue to work. Only vec2/vec4 uniforms use size dispatch, so scalar shader parameters such as `CellSize1` retain their values.

Positional `UserN` samplers share the named lookup texture and its configured filtering, mipmaps and wrap mode. `OriginalHistory0` references the current captured image; this does not add an earlier-frame history ring. Feedback allocation and forward-dependency checks remain in the existing renderer. No capture or BFI timing changes are included.

## Test9: stable BFI recovery after a low-rate pause

Live BFI eligibility is shared by the runtime and blackout output. A reported rate below 100 Hz pauses BFI immediately; recovery then requires five continuous seconds at a supported rate. Each new low-rate observation restarts that recovery window. Starting a new session at high refresh remains immediate.

A single cancellable main-thread callback rechecks recovery even when app monitoring is idle or BFI-only output is suspended. It explicitly synchronizes the output when the controller's state is otherwise unchanged. Stop and a new start clear the pending recovery. Shader capture, saved settings and timed deadlines retain their existing behavior. The transparent BFI-only window used to request higher refresh remains available while blackouts are gated off.

## Test10: recovery without display notifications

While BFI is paused, its single recovery callback now checks the reported rate every 250 ms, including during the five-second high-rate hold. A low-rate sample no longer cancels all future checks. This lets recovery proceed even when no display-change notification or app-identity poll arrives, and catches intervening low-rate dips. Recovery and Stop still cancel the checks. The debug-only inspection state exposes reported display Hz and the renderer's BFI-enabled snapshot without changing eligibility.

## Accepted scope

- Separate BFI / CRT switches, one Start/Stop, existing app scope, settings autosave and notification/tile Stop.
- Real native-resolution CRT and native-vsync BFI from Shader 0.5.0. Beam is excluded.
- Remove normal Home/Settings animations and the in-app decorative BFI mask. Add a separate moving-source Test effects screen, explicitly started, 15 seconds maximum and stopped on leaving.
- CRT parameters and local Slang/ZIP imports. Bundle Lottes and Newpixie plus the explicitly licensed zfast Composite and Geom sources with their original notices and GPL text. An explicit complete Libretro source download exposes the remaining Shader prototype presets and upstream folder categories; local imports remain available.
- After lock: release capture. If BFI was selected and Resume after unlock is on, resume BFI alone; CRT needs new consent. CRT-only ends. Do not save a changed CRT preference on lock.
- Further UI polish is deferred at the user's request.

## Architecture retained

BfiRuntime/BfiController remain the enabled-intent owner, including epochs, deadlines, scopes and Stop. ExperimentService is still the foreground resource adapter. On API33+ EffectsSession joins the proven Shader pipeline to this controller: trusted accessibility FrameLayout, persistent TextureView/EGL output, separate native blackout View driven by preferred expected-presentation timestamps, ImageReader CPU upload at native dimensions, bounded one-frame gate, multipass GLES3.1 compiler. No root, Shizuku, input injection or accessibility tree inspection.

CaptureExclusion uses HiddenApiBypass 6.1 and a private SurfaceControl transaction only on this app's own output root. This unsupported private API is essential to avoiding recursive capture with the existing architecture on Nova/API33; failure must stop safely. Other devices/OS versions are unverified. Internet permission is used for explicit HTTPS source downloads only. Protected content remains uncapturable. Captures are not recorded or uploaded.

On API33+ the real output stays visible over BFI controls, using the global pattern; app rules apply when leaving BFI. While scope suspends output, the trusted root is hidden, its vsync work pauses and the existing virtual display surface is detached. Resume reuses the same projection/virtual display rather than consuming a token twice. Stop closes projection, ImageReader, EGL, window and clock. Rotation with CRT ends the session rather than reusing stale dimensions. Original SurfaceView BFI remains on API26–32 and pauses over controls because it can block touch. Multi-step BFI is a new API33+ path; legacy two-count app overrides retain their prior meaning.

## Files to start with

- `effects/EffectsSession.kt`, `effects/EffectAccessibilityService.kt`: Android resources and lifecycle.
- `effects/NativeBfiView.kt`, `PresentationClock.kt`, `OverlayTextureView.kt`: working display timing and window composition. Keep this architecture.
- `effects/ShaderPipeline.kt`, `ShaderSource.kt`, `ShaderCatalog.kt`, `ShaderImports.kt`: validated Slang subset, parameter controls, dependency closures, native resolution/GPU budget.
- `state/BfiRuntime.kt`, `ExperimentService.kt`: app scope, capture readiness, lock fallback and service cleanup.
- `ui/TestEffectsActivity.kt`: independent real OpenGL source, explicit timed effects.
- `ui/ShaderActivity.kt`: basic bounded settings UI, parameters and imports.
- `third_party/newpixie-frame`: pinned licensed original image source and standard-library generator; not an APK dependency.
- `app/src/debug/.../InspectOutputReceiver.kt`: DUMP-permission shell-only output/cadence capture. Absent from release builds.

## Persistence

Existing schema1 keys remain unchanged. Added effect selection keys are `useBfi` (true by default), `useCrt` (false), shaderId, parameter map, optional alternating multiStepPattern. They are preferences, never session enabled intent. Old stores therefore keep BFI and do not begin screen capture. Invalid inputs fail validation. Imported files remain app-private and outside Git.

## Next UI pass

Keep the logo, blueprint under system bars, system theme and bounded-card rules. Polish wording/layout only after device verification. In particular, distinguish two-count patterns from a nonempty multi-step override; indicate BFI-only fallback after unlock; make capture/setup prerequisites obvious. Do not add inline previews or beam.

## Observed issue on 11 November

Over a static Dolphin interface, Android stopped delivering new capture frames and the copied Shader watchdog stopped the session after three seconds. The unchanged Shader 0.5.0 prototype also stopped on the same screen. The BFI integration now retains the last frame when the source is static; it still stops if the first frame never arrives or an accepted frame remains unprocessed. Rendering and BFI timing remain unchanged.

## Complete source library

`ShaderLibrary` resolves official Libretro master to a commit, downloads the immutable GitHub archive, and activates a validated `ShaderLibraryArchive` snapshot atomically. Limits: 128 MiB compressed, 256 MiB expanded, 32 MiB per file, 50,000 entries; checked paths, duplicate rejection, CRC checks and cancellation. Complete source files and notices are retained; nothing is executed. Incomplete downloads never replace the active snapshot. Snapshots are immutable and previous revisions are retained so active shader sessions cannot lose their dependencies. Re-downloading the installed revision skips the archive transfer. Updates are explicit, not scheduled. The current archive is ~53 MiB compressed / ~70 MiB installed.

Choices are indexed from `.slangp` paths into upstream top-level categories. Stable path-based IDs and featured names preserve selection. Search/category filtering never saves a new selection. Selected sources have bounded expansion and parser/adaptation checks before saving; final GPU compilation may still reject unsupported features. The existing 128 MiB shader-target/lookup allocation budget remains. See SHADER-LIBRARY-SOURCES.md for source and license evidence.

## Activation review before publication

Pending settings saves and screen-capture consent carry a runtime command token; Stop or another activation command invalidates stale requests. Changing CRT during a timed session retains the original absolute deadline across capture consent; expired requests cannot become continuous sessions. Advanced custom-duration CRT tests request consent directly and retain the chosen duration. The native blackout follows the saved BFI selection even in post-lock BFI-only fallback; disabling BFI there ends the fallback until CRT is started again with fresh consent.
