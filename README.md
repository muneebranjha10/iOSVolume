# Faderfin — 1.5.4

Formerly iOSVolume. The Android package and settings provider are unchanged. The opening screen and About now credit the iPhone volume display as design inspiration and clarify independence from Apple. Version 1.5.3 cancels multi-touch volume drags, restores confirmed per-app levels on failed reads and releases rejected capture frames.

Portrait uses a vertical capsule. Landscape restores the translucent 1.5.0 glass track and moving lens. Long press opens the vertical capsule mixer. **Volume bar → Bar controls → Show volume number** controls both orientations and starts off on fresh installs.

After the privacy screen, finish setup once. Reopen it from **About → Setup & diagnostics**. The optional superuser check reads only recent iOSVolume log entries from the current System UI process. It cannot activate LSPosed, change the scope or restart System UI. A missing log entry is inconclusive.

On keyguard, portrait uses a vertical capsule sized to the secure Samsung window. Screen sampling and the expanded mixer stay disabled. Unsupported windows retain Samsung controls.

The home screen now offers Volume bar, Mixer and About. The longer thin bar keeps the narrow width and Full first timing from 1.4.8. Advanced styling and motion options are hidden. Existing preferences remain readable.

Version 1.4.7 matches the comparison video’s default 100% portrait mixer depth and 34 dp mixer corner radius. Landscape fill gets up to 6.5% extra refraction while held, independent of slider velocity or overscroll. Custom landscape tuning still applies.

Version 1.4.6 uses the portrait shader for all Liquid Glass surfaces, clears the optional blur once and removes the mandatory landscape blur. The 1.4.5 update selects Liquid Glass for both panels and the mixer, enables Exact Landscape Glass with its live backdrop and fill, and keeps subsequent choices. The original Glasmio 0.1.7 lens runs on Android Canvas. Live HUD surfaces use available screen samples. Settings use generated colors. Compatibility mode, locked screens, unavailable samples and unsupported GPU paths retain fallbacks.
### Blue Glass on portrait displays
The portrait **Default capsule** now uses the Blue Glass simulation proportions, independently of Exact iOS Bar. Press a volume key to show it. The default panel size is 55%, about 16.6% of the usable display width at rest. In **Volume bar → Portrait → Volume preview → Panel size**, tap 30%, 40% or 55%, or use the slider for 30–115% in 1% steps. Only the clear chamber refracts the backdrop. The white level is opaque. Full first keeps the capsule wide for 850 ms after the first visible frame, even when key callbacks repeat. A completed drag may narrow it earlier. The thin portrait rail uses 5 × 139 units compared with the full 46 × 143. Hold the thin bar to expand temporarily. Startup supports Thin first and Always full capsule. The held width grows by 7% and height by 6%. Settings use the same Glasmio lens math over an app-generated backdrop. Drag past an endpoint to stretch the lens, then release to settle. Long press without moving for the mixer.

When migrating from before 1.4.2 the module selects the vertical Liquid Glass profile, sets refraction to 100%, disables glass compatibility mode, and clears conflicting portrait Island, edge press and efficiency flags. Subsequent choices are retained. The landscape profile has separate controls. Upgrading from 1.4.2 changes its old 100% default to 55% once and preserves other sizes. Keyguard still uses the original secure window without screen sampling.

The shader uses the actual backdrop. The blue artwork and simulated gesture track in the video are demonstration material only. The axes of the panel, glyph and lens use one fitted coordinate system. Device behavior still needs verification on Samsung firmware.

Glasmio shader portions © 2026 NEORUAA, Apache-2.0. See the notice and license in app/src/main/assets/licenses.

Experimental Samsung SystemUI LSPosed module by [s23_hype](https://t.me/s23_hype).

## Features
- Adaptive volume capsule and thin edge rail with spring, wave and particle motion.
- Optional landscape stacked-glass mixer with adjustable position.
- Custom fill, icon, glass tint and glow colors; cyan applies to all volume icons. Optional safer glass rendering mode.
- Optional Ice or Aurora edge glow with adjustable intensity, synchronized with the capsule-to-rail spring.
- Liquid Glass, Live Blur and Frosted materials, adjustable refraction (0–200%), blur radius (0–40 dp), and optional blur behind Liquid Glass.
- System volume and supported Samsung per-app volume controls.
- Modern categorized settings, animated liquid-glass sliders, animated navigation, HSV/HEX color editor, and privacy information and optional Telegram invitation.

## Installation and compatibility
Requires Android 15+ and a compatible LSPosed/libxposed environment. Enable only System UI scope and restart once. Device and firmware support varies; use the stock panel fallback where necessary. Disable the module and restart if unstable. Compatibility and 120 FPS are not guaranteed on every device.

Live screen samples are used in memory for glass effects; the module does not save or transmit frames. Report issues with device model, One UI version and relevant logs or a screen recording without private content.

Based on GlassLayer 1.4.0 by drdisagree (revision bd2e7ceeace2ecf05703bf847901eecbf8b96ff5), GPLv3. AndroidLiquidGlass by Kyant, Apache 2.0. Original licenses retained.

Advanced optical controls: reflection, rim brightness, shadow depth and tint strength (0–200%). Applies to volume lenses; compatibility mode bypasses refraction.

Lock-screen capsule (enabled by default, configurable): uses Samsung's existing volume window and does not sample the lock screen or expose the expanded mixer while locked. Protected or unsupported OEM panels retain the stock fallback.

Lock-screen layout follows the native Samsung window position and policy, with a bounded initialization wait and diagnostic fallback logs.

Expanded capsule stream support: ringtone, alarm, notification and system volumes, alongside media and calls. System ringer and DND policy remain authoritative.

Stability pass: audio readback, capture failure handling, stale callback checks, app-volume gesture validation and configuration fallback. CI checks the settings provider schema and version consistency before compilation.

Optional native expanded-window hook: Samsung's separate VolumePanelExpandWindow is handed to the custom mixer on supported firmware. Unsupported expanded variants and locked/dual-audio panels retain stock behavior. No global interception of dialogs or hardware keys.

Native expansion/dismissal lifecycle guard: stop custom window stabilization during OEM exit; cancel stale callbacks, avoid recursive dismissal in onStop. CI verifies the packaged APK signature and LSPosed metadata.

Settings and onboarding translations: English, Russian and Arabic. Android 15 (API 35) minimum; Samsung SystemUI hook compatibility remains firmware-dependent. Keyguard state is authoritative for layout; screen sampling remains blocked while locked or when Samsung reports lock-screen state.

Remote playback capsules: supported Samsung dynamic media rows (including Spotify Connect when exposed as a dynamic stream) use the OEM store for volume adjustments. Fixed-volume routes, unsupported firmware and native expanded remote panels retain Samsung behavior.

0.9.15: validate the committed window position, bound recovery from OEM window displacement, avoid stretching a capsule-sized capture across the mixer, and retry delayed remote volume state/store initialization. Device validation remains required.

0.9.16: optional always-full capsule, percentage in the full capsule, local touch-volume step haptics (respects Android feedback settings), 3/5-second HUD duration options with longer mixer idle time, battery-friendly 33 ms glass capture pacing, and Crystal/Aurora/Minimal appearance presets. Existing settings remain compatible; new options default off. Actual display refresh and power savings depend on device and firmware.

0.9.17: lock-screen native draw is no longer blocked during layout readiness. Delay hiding stock content until native window geometry is usable, repair clipped volume-window offsets while retaining OEM gravity and security policy, and restore the native panel rather than dismissing on an incomplete lock-screen handoff. No lock-screen pixel capture. Firmware testing required.

0.9.18: optional Classic horizontal landscape capsule with rotated portrait spring geometry, upright icons and optical sampling; existing landscape styles retained. Fix preview preference overwrite, always-full demo, mixer backdrop crop reuse, volume readback retry, remote store re-resolution, and incomplete handoff fallback. Device testing remains required.

0.9.19: unified full/compact HUD optics and tint, continuous body refraction and subtle dark rim; smaller portrait and classic-horizontal capsules, translucent optical fill, hold-to-expand with Volume label, hardware press depth response, smoother spring motion, matching material previews. Optional themes and preferences remain intact. Screen sampling remains disabled while locked; shader and firmware validation required.

0.9.20: seven independently optional iOS refinements (compact dimensions, full-body refraction, fluid springs, hold-to-expand, expansion title, hardware press depth, dark rim) under Layout & motion, all off by default. Enable/disable all changes only those flags. The shared thin/full material path remains a bug fix, including when refinements are disabled. Classic horizontal and stacked styles remain selectable. Title placement uses the available space above or below the HUD. Real-device rendering and interaction testing required.

0.9.21: stabilize long-press timeout recovery and strict optional hold behavior, quantized local/remote slider readback, route-change timeout restoration, app mixer transition input gating and gain readback, body refraction capture margin and thin-rail brightness compensation. Existing 47 preferences retained. Requires Samsung device validation.

0.9.22: real-time touch and confirmed audio readback now use a continuous vsync spring rather than jumping the displayed level. More visible directional elastic motion, bounded spring return, fallback second-press detection on confirmed local volume changes, preserved raw landscape preference before installation, and preview consistency. Always Full continues to override shrinking. No settings migration. Device validation required.

0.9.23: unified full-body HUD refraction with a single continuous displacement field and no extra edge/chromatic sample in that mode; hold-to-expand returns to thin on release/cancel; floating Volume text without a container; slightly stronger optional dark rim; separate curved hardware edge response and capsule displacement. Existing optional settings retained. The unified shader falls back to a translucent surface if unavailable; Samsung device verification required.

0.9.24: lock-screen path fits the custom capsule into Samsung's existing native window without changing its WindowManager attributes, keeps the stock children visible until the custom frame is confirmed, uses scaled touch coordinates, allows delayed lock-state initialization, and ends the transient HUD on lock/unlock transitions. Small or unsupported native windows retain stock fallback. No locked-screen capture or mixer. Device logs and firmware tests still required.

0.9.25: horizontal landscape HUD uses physical display bounds instead of system-bar insets while unlocked. Both horizontal styles use mirrored top/bottom geometry, with a 0.75 dp thin-state edge gap and 8 dp full-state gap. Preview and mixer resting origin follow the geometry. Existing status-bar policy, portrait and lock-screen window handling are retained. Device testing required, especially around display cutouts and system icons.

0.9.26: independent portrait volume style (Default capsule, Stacked glass, Classic horizontal), portrait horizontal position and vertical position, orientation-selectable previews and shared horizontal HUD renderer. Portrait defaults to the original vertical capsule; horizontal mode defaults to top center when selected. Landscape preferences and optional refinements retained. Device testing required, including lock-screen native layout and display cutouts.

0.9.27: Animation Studio with ten optional motion controls, bounded spring time scaling, three presets, reset and an actual CapsuleView sandbox with synthetic background and no audio writes. Applies to the capsule in both orientations; does not customize launcher animations or mixer morphs. Default custom motion off. Device testing required.

0.9.28: stability fixes for Animation Studio touch and lifecycle, synthetic local glass preview, closed HUD input, custom exit settling, native lock-window fallback cleanup, mixer coordinate transforms, per-app row write validation and icon reuse, and zero-refraction/zero-fill paths. All 61 preferences retained. Real-device testing required.

0.9.29: sharp Liquid Glass uses native-resolution ROI captures where the pixel budget permits, prioritizing texture detail over backdrop update cadence. Explicit blur and battery modes retain their existing behavior; clear HUD never substitutes a blurred texture and disables chromatic multi-sampling. Higher resolution synthetic preview. No lock-screen sampling changes. Device performance and visuals need testing.

0.9.30: optional Exact iOS Bar reference profile with separate Liquid Glass/Blur material, reference-proportioned normal/rail/held geometry, distinct hold spring, flat warm-white fill, grey glyph, floating title and dark glass. Raw customization stays saved. Measurements are estimated from cropped 480x720 reference; absolute dimensions, blur and timing are not verified against the original device. Horizontal geometry is adapted from portrait. Lock-screen capture remains off. Device comparison required.

0.9.31: style switching carries the current normalized height and side between vertical and horizontal bars, rather than resetting to the top. 23 language choices including Brazilian Portuguese; 60 translated core UI labels in each of 20 new languages, existing Russian/Arabic dictionaries preserved. Untranslated text falls back to English. Position precision and translations require device/native-speaker review.

1.0.0: compact Exact iOS Bar (46 × 143 dp normal, 8 × 139 dp rail, 58 × 167 dp held); same reference proportions with smaller touch slots. Clean static dark settings UI, no beta gate, localized feature guidance in all 23 supported languages, privacy disclosure retained. Reduced capture ROI for full-body glass, no unnecessary preview blur, stale unpublished frame cleanup. Version is release-branded, not a claim of device-level bug-free validation. Build remains signed debug APK as before.


1.0.1: AMOLED Liquid Glass settings redesign. True black app window, reflective dark-glass cards and buttons, shader-backed hero and segmented controls, custom menu glyphs, refreshed native switches and sliders, matching onboarding and color dialogs, and shorter navigation transitions. App-only visual changes; all volume preferences, SystemUI hooks, screen-capture policies and LSPosed scope are preserved. Glass is rendered from synthetic in-app gradients, not sampled screen content. Physical-device visual testing required.


1.0.2: App Motion — unified non-consuming press and spring-release feedback for settings controls, cancellable forward/back page exit and entrance transitions, native activity transitions on Android 15+, and paired dialog window transitions for onboarding, color, language, app selection and license dialogs. System animation scale is respected. No changes to SystemUI hooks or persisted preferences. Device visual and interaction testing required.


1.0.3: Preserve Samsung fine media volume in the capsule and mixer. Read and write native fine indices when a supported Samsung API pair is available (typically 0–150 rather than 0–15). Native hardware key step policy remains untouched, including Sound Assistant. Failed fine writes never fall back to a potentially louder coarse write. Other streams and remote routes retain their existing handling. Physical-device testing of fine volume and Bluetooth routes is required.


1.1.0: Optional Exact Landscape Glass (Layout & motion). Reference-proportioned centered HUD, a translucent live-blurred track, an independently refracting spring-animated inner lens with moving specular edge, numerical level, left label and circular output control. The route button requests Android's output switcher and falls back to the existing mixer on compatible streams if declined. Seven appended preferences default to the old style; portrait and locked windows retain existing behavior. Preview uses the same geometry and renderer with synthetic pixels. No claim of pixel-identical rendering or device verification. Live backdrop capture remains blocked on lock screen.


1.1.1: GlassBoard v1.1-beta6 optical pill shader and three-pass soft backdrop blur ported from the supplied source into Exact Landscape Glass. The original curved bevel, chromatic dispersion, frosted body, vibrancy, specular rim and morph-energy equations are retained; sampling coordinates are adapted to the existing iOSVolume capture system. No root capture daemon or keyboard-specific drawable lifecycle is added. Independently hide route button, label, speaker icon or numerical level. Hide route button to recenter slider. Fixed prior mixer Kotlin syntax error. Device testing still required.


1.1.2: Restore landscape X/Y positioning (top center when unset), stronger GlassBoard refraction with full soft-body blend, larger moving lens deformation, slower visible springs and reveal, adaptive capture cadence and higher sharp-capture budget. Animated synthetic preview background and interactive volume demo with optical status; real HUD test action requests native volume UI without changing volume. No capture of other apps in settings preview. Runtime capture and shader success depend on device; no secure-screen capture changes.


1.1.3: Compact reference landscape HUD (3.47:1 track, capped at 48dp high, approximately 166.5dp wide), independent optional decorations and Clean/Photo presets. One-time migration hides landscape label, route button, speaker and number; existing other preferences remain unchanged. Actual GlassBoard lens sampling now bends and magnifies live scene pixels around the moving cap, with signed drag warp and continuous contact energy; outer shell samples the frosted texture with restrained highlights. Compact frame readiness and layout changes updated to match geometry. No claim of exact photo matching or device verification.


1.1.4: Two-stage landscape glass rendering: fully sampled frosted outer track and persistent full GlassBoard optical fill. Convert hardware-backed captures before CPU blur, retain the previous valid frame if blur fails, and never substitute raw pixels for the frosted track. Port the supplied FULL_LIQUID_GLASS_AGSL with mapped coordinates and continuous meniscus refraction. Share normal landscape geometry and spring curves (58dp full, 52dp compact; 80dp slot). No new capture permission or root daemon; secure/locked capture restrictions remain. Device shader and live capture verification still required.


1.1.5: Reference mode keeps the speaker, numerical level and audio-output button permanent; removes the external label and decoration switches. Exact animated progress determines the inner lens width, without stretch extending the fill beyond its level. GlassBoard's full shader now incorporates the supplied GlassLayer 1.3.0 APK's circle-map optical displacement and seven-sample spectral channel mixing (adapted to existing sharp/soft backdrop input). Expanded capture margin provides neighboring scene pixels for leading-edge refraction. Original landscape height and spring curves preserved. Runtime logs report the actual renderer status; device-specific GPU and visual validation still required. No APK code or root daemon is executed or bundled.


1.1.6: ReferenceVolumeLens is a compact primary AGSL lens using the supplied GlassLayer circle-map and seven spectral samples with GlassBoard sharp/soft frost and wet-rim blending. Broader shoulder displacement samples real neighboring backdrop pixels; refraction remains active at rest and is clipped to the exact animated fill. The previous full and pill shaders are retained as fallbacks. Logs distinguish real HUD primary shader, fallback, missing capture, compatibility mode and software canvas. First valid capture logs texture dimensions only, not image data. Existing height, animation, permanent icons and lock-screen capture restrictions preserved. Requires real-device validation.


1.1.7: Exact Landscape Glass no longer inherits the standard bar/mixer compatibility bypass. Its existing live blur and liquid fill toggles explicitly control its own optical renderer; actual GPU failures still use the existing fallback. The standard compatibility preference remains saved and unchanged. Layout & motion now displays only the selected orientation's style controls, hides standard-only controls while editing the special landscape profile, and labels shared controls. Appearance links directly to the independent landscape settings and previews standard material. One-tap Restore live Liquid Glass restores landscape-only optics. No new settings schema or capture permissions. Physical-device optical validation still required.


1.1.8: Source-derived wide-cap optics. GlassLayer 1.3.0's signed-distance circleMap displacement, radial depth term and signed corner chromatic sampling remain the base; a broad rounded-end optical field replaces the earlier narrow cap weight. GlassBoard's sharp/soft blending is retained with a softly frosted center and clear displaced cap. All optical color comes from the actual mapped capture, with subtle neutral tint and directional rim; fake fallback highlight removed. Outer blur is less tinted and less saturated. Calibration preview uses a moving high-contrast boundary through the actual renderer, not a mock rendering. Existing volume fraction clipping, geometry, animation, permanent icons and lock-screen restrictions unchanged. The numerical test below models the new shader's displacement on a synthetic boundary; it is not an Android GPU or device test.


1.1.9: Independent landscape toggles for the floating output button, Volume / Slider label, and numerical level. The speaker remains visible and is approximately 13% larger. Preserve the previously visible route/number and hidden label on upgrade, then honor each saved toggle. Slightly clearer primary lens body with reduced tint; retain wide-cap refraction, live blur, original height and motion. Actual device rendering and compilation require verification.


1.2.0: Reference landscape edge placement uses the same physical screen bounds as standard horizontal HUDs, removing the extra system-bar inset and internal 8dp gap at the vertical endpoints. Preview, hit testing and restore geometry share the corrected shape. Expanded mixer primary row uses the same live-blurred reference track and optical progress lens instead of the solid white fill; other mixer rows retain their existing style. Mixer panel fades in behind the reference row, and close origin uses the actual target capsule dimensions/anchors. Reference capture maintains paired sharp/soft samples during the mixer transition. Keyguard behavior unchanged. Physical device verification required.


1.2.1: Increase the Exact Landscape Glass speaker glyph scale from 0.88 to 0.94 (approximately 6.8%), with a tiny number-spacing adjustment. Shared reference track applies the change to the standalone HUD, preview and primary mixer slider. No change to bar dimensions, optics, or animations.


1.3.0: Opt-in orientation feature profiles (original, animated, battery saver), primary landscape optical tuning (refraction, clarity, dispersion, depth), speaker mute crossfade, physical-edge press on edge-anchored HUDs, slower liquid collapse to zero, optional top-centered black Island volume style, Bluetooth route-change pulse while the volume HUD is visible, media-only double-tap mute/restore, adaptive lens tint and text contrast, and an efficient rendering mode (capture pacing and lower sampling budget). No global Bluetooth connection overlay or battery indication; no hardware camera-cutout integration. Existing settings and reference geometry remain default. New provider columns append to the existing schema, with neutral defaults for older providers. Secure/locked capture restrictions unchanged. Android GPU and device verification required.


1.3.1: Usability and source audit follow-up. New dedicated Extra features page with orientation selector, descriptions for the eight new switches, glass and lens explanations, and a prominent layout entry. Searchable offline language picker with system-default option; 51 locale variants representing 50 languages (Simplified and Traditional Chinese are two variants). Existing 23 locale variants and translations preserved; 28 new languages translate 24 core labels each, with English fallback for untranslated descriptions and advanced labels. Not a complete translation of every screen. Fix reference preview when Island is enabled, preserve the current Island choice during settings reload, clear stale double-tap state on unrelated gestures and setting changes, remember mute restore only after confirmed zero volume and matching scale, clear stale Bluetooth badge on disconnect, and invalidate capture on optical range/efficiency changes. No change to default landscape geometry or shader equations. Static regressions and physical-device verification remain distinct.
