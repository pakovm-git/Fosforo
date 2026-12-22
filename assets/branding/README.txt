Fósforo branding — 2026-11-12

fosforo-crt-icon.svg: editable 2D vector source matching Android launcher artwork.
fosforo-wordmark.svg: editable text; install/use the bundled Jersey 15 font from
app/src/main/res/font to reproduce its appearance in a vector editor. Font license
and attribution remain in app assets/Jersey15-OFL.txt and THIRD-PARTY-NOTICES.txt.

The native launcher foreground uses cached VectorDrawable gradients and paths;
the adaptive background and Android 13 monochrome layer remain separate. Home
uses native text so the accented name remains accessible and resolution independent.
The supplied concept sheets guide palette and CRT identity, not new features,
Nintendo marks, performance claims or a change to the approved native layout.

Developer variant: app/src/debug/res/drawable contains a provisional red palette
of the same CRT geometry. Debug resource overlays also set the launcher/home title
to Fosforo-dev and add build-time Git branch identification. Keep this variant
when changing the stable artwork; it identifies experimental installs. Android
themed icons use the existing system-tinted monochrome layer.
