# Independent review of RetroArch code reuse

Checked 2026-12-21, independently of the author of [the reuse proposal](RETROARCH-CODE-REUSE.md). **The proposed nine-file compiler subset is reusable under MIT; no GPL source was found in that subset.** The surrounding RetroArch renderer is a separate licensing and integration decision.

## License and provenance checks

I inspected every file's complete grant/disclaimer, independently fetched the first 22 lines and blob identifiers through GitHub at revision `0dba3604873f41c37cd166dfb700a335743cc343`, and recomputed each staged file's Git blob SHA-1 over its complete bytes. All nine matched both the upstream responses and the previously captured pinned tree. Every grant explicitly applies to that individual file. [Pinned upstream tree](https://github.com/libretro/libretro-common/tree/0dba3604873f41c37cd166dfb700a335743cc343).

| File in libretro-common | Verified Git blob |
| --- | --- |
| `gfx/shaders/rslc_front.c` | `e3e0d4552000d6d44b7d5143b9e04d5e9a44fa78` |
| `gfx/shaders/rslc_ir.c` | `f0bd994e1c27f4b0948dc20cea3a341d0358a9fe` |
| `gfx/shaders/rslc_emit.c` | `f2a89ee3e1b91cea0c7abe76154ce36107d6e91c` |
| `gfx/shaders/rslc_share.h` | `a68090b55587eada074a8e295d859fc5b93493b8` |
| `include/gfx/shaders/rslc.h` | `6a172decd6c95411203b08da039afb384cd68550` |
| `include/gfx/shaders/rslc_build.h` | `06c72e9f1acdbfe28ace6a2801ce92533ea13724` |
| `include/gfx/shaders/spirv_words.h` | `1c62572e4341d9146f1d93814ff03fd08849d521` |
| `include/boolean.h` | `9d0d7c129ea8de341881f0fac28cd39e5f14a5f5` |
| `include/retro_common_api.h` | `043fc07a8555534355694587025b93b29bf71a1e` |

One factual correction to the proposal's table: **`rslc_emit.c` says Copyright 2010–2026**, rather than 2026. Preserve this alongside the 2026 and 2010–2020 notices when packaging the complete grant/disclaimer in the APK. Source headers alone do not place those notices in a binary APK; an included notices asset does. Recording the pin and modifications is good provenance practice, rather than an extra MIT condition. The actual MIT condition is retaining copyright and permission notices in copies/substantial portions. [Emitter grant](https://github.com/libretro/libretro-common/blob/0dba3604873f41c37cd166dfb700a335743cc343/gfx/shaders/rslc_emit.c#L1-L21), [API grant](https://github.com/libretro/libretro-common/blob/0dba3604873f41c37cd166dfb700a335743cc343/include/gfx/shaders/rslc.h#L1-L21).

I also compiled and linked the three C units plus the parent's existing smoke harness independently with host `cc`, both include roots, `RSLC_NO_DXBC` and `-lm`. This corroborates the non-system include/link closure for that configuration. It does not certify every macro configuration, Android ABI or driver. [Upstream include/API boundary](https://github.com/libretro/libretro-common/blob/0dba3604873f41c37cd166dfb700a335743cc343/include/gfx/shaders/rslc.h#L25-L75).

The proposal correctly distinguishes the GPL-3.0-or-later renderer from this file-licensed subset. GPL-covered binary reuse still requires the applicable notices and corresponding-source arrangements on conveyance; independent aggregation and combined derivatives must be distinguished. MIT Fósforo source is compatible with a GPL combination, but the combined distribution cannot simply be represented as entirely MIT. [Renderer header](https://github.com/libretro/RetroArch/blob/2048365ef4c083f8f6373313a5baf02ae6994f42/gfx/drivers_shader/shader_glsl.c#L1-L15), [actual GPL terms, sections 5–6](https://github.com/libretro/RetroArch/blob/2048365ef4c083f8f6373313a5baf02ae6994f42/COPYING).

## Practical acceptance gaps

- Compiler output must reach a matching host interface. Vertex/fragment varying names, vertex attribute locations, block layout and sampler bindings all need link/draw tests. Reflection offsets and types are not interchangeable with Fósforo's existing name-only uniform upload. [Reflection types and printed interface contract](https://github.com/libretro/libretro-common/blob/0dba3604873f41c37cd166dfb700a335743cc343/include/gfx/shaders/rslc.h#L117-L199), [naming/flattening contract](https://github.com/libretro/libretro-common/blob/0dba3604873f41c37cd166dfb700a335743cc343/include/gfx/shaders/rslc.h#L299-L327).
- The compiler expects includes expanded and stages split. It supplies neither a complete preset runtime nor captured-away emulator metadata. Flattening has explicit array/struct/bool/layout limits; choosing it must preserve actionable errors rather than silently dropping fields. [API contract](https://github.com/libretro/libretro-common/blob/0dba3604873f41c37cd166dfb700a335743cc343/include/gfx/shaders/rslc.h#L25-L39), [flattening limits](https://github.com/libretro/libretro-common/blob/0dba3604873f41c37cd166dfb700a335743cc343/include/gfx/shaders/rslc.h#L309-L317).
- Imported source remains untrusted native compiler input. Keep Fósforo's source/archive bounds and use the compiler's arena ceiling with checked errors; do not retry failed allocations without limits. Host compilation does not prove memory safety or bounded execution time. [Allocator and arena API](https://github.com/libretro/libretro-common/blob/0dba3604873f41c37cd166dfb700a335743cc343/include/gfx/shaders/rslc.h#L329-L399).

No additional licensing blocker was found. Shader-asset redistribution remains governed by its separate audit. This review did not certify an APK, every imported shader, visual parity, input latency or BFI timing.
