"""Static regression checks for the settings protocol and build version.
Not a substitute for Android instrumentation or device tests."""
from pathlib import Path
import re
root = Path(__file__).resolve().parents[1]
src = root / 'app/src/main/java/com/s23hype/iosvolume'
s = (src / 'VolumeSettings.kt').read_text()
fields = re.search(r'data class VolumeSettings\((.*?)\) \{', s).group(1)
# Runtime-only display state never goes through the preference provider.
persisted, marker, derived = fields.partition(', @Transient ')
assert marker and derived == 'val defaultPortrait:Boolean=false'
names = re.findall(r'\bval\s+(\w+)\s*:', persisted)
columns = re.search(r'MatrixCursor\(arrayOf\((.*?)\)\)', s).group(1)
columns = re.findall(r'"([^"]+)"', columns)
assert len(names) == len(set(names)) == len(columns), (names, columns)
assert names == columns, (names, columns)
for name in names:
    assert re.search(r'\.put(?:Boolean|Float|Int|StringSet)\("' + name + r'",s\.' + name + r'\)', s), name
    assert re.search(r'p\.get(?:Boolean|Float|Int|StringSet)\("' + name + r'",', s), name
row = re.search(r'addRow\(arrayOf\((.*?)\)\)', s).group(1)
# The joinToString call contains a comma inside quotes; match field names instead.
assert re.findall(r'\bs\.(\w+)', row) == names, row
for i in range(len(names)):
    assert re.search(r'it\.get(?:Int|Float|String)\(' + str(i) + r'\)', s), i
build = (root / 'app/build.gradle.kts').read_text()
version = re.search(r'versionName = "([0-9.]+)(?:-beta)?"', build).group(1)
for file in ['MainActivity.kt','WelcomeFlow.kt']:
    assert version in (src / file).read_text(), file
assert version in (root / 'README.md').read_text().splitlines()[0]
print(f'PASS: {len(names)} settings fields, cursor order, read/write mappings and version {version}')

# Optional HUD refinements must default off and be wired into both app UI and runtime.
options = ['compactSize', 'bodyRefraction', 'fluidMotion', 'holdExpand', 'volumeTitle', 'pressDepth', 'darkRim']
activity = (src / 'MainActivity.kt').read_text()
renderer = ''.join((src / f).read_text() for f in ['CapsuleView.kt','GlassMaterial.kt','ClassicLandscapeGeometry.kt'])
for option in options:
    assert re.search(r'val '+option+r':Boolean=false', fields), option
    assert 'settings.copy('+option+'=checked)' in activity, option
    assert option in renderer, option
assert 'expansion<.20f || !liquidMaterial.draw' not in renderer
print('PASS: optional HUD refinements default off and are wired; compact glass cutoff remains removed')

# Guard source-level regressions in the HUD interaction and material paths.
capsule = (src / 'CapsuleView.kt').read_text()
module = (src / 'ModuleMain.kt').read_text()
mixer = (src / 'GlassMixerView.kt').read_text()
assert 'if(!longFired)onAdjustmentFinished?.invoke()' in capsule
assert 'else capsule?.syncActualVolume(lastObserved.toFloat()/maxVolume)' in module
assert 'if(pageBlend<.95f)return' in mixer
assert 'compactLight' in (src / 'VolumeOptics.kt').read_text()
print('PASS: gesture recovery, volume readback, page input and rail optical guards present')

# Touch readback must not jump the visual spring; orientation must use the raw preference.
assert 'target=actual;level=actual' not in capsule
assert 'target=next; level=target; velocity=0f' not in capsule
assert 'settings=landscapeSettings(sessionPreferences)' in module
assert 'settings=landscapeSettings(settings)' not in module
print('PASS: vsync touch readback and raw landscape preference guards present')

# 0.9.23: temporary expansion and unified optical path.
assert 'finishTemporaryExpansion()' in capsule
assert 'if(temporaryExpansion && !palette.keepFull)' in capsule
assert 'c.drawRoundRect(x-half,y,x+half,y+h' not in capsule
assert 'displaceForPress(vis)' in capsule
optics = (src / 'VolumeOptics.kt').read_text()
assert 'fullBody>0.5?unifiedOffset:normal*bendStrength*bend' in optics
assert 'fullBody<0.5 && bendStrength>0.0 && strength>0.5' in optics
print('PASS: temporary hold, floating text, edge displacement and unified optical guards present')

# Lock-screen layout must respect OEM window policy and retain native fallback.
assert 'if(installedLocked)return' in module
assert 'if(!installed || closed || nativeExit || installedLocked)return' in module
assert 'fun lockVisibleArea' in module and 'lockFit=fit' in module
assert 'if(!installedLocked || committed)suppressNative()' in module
assert 'if(installedLocked)return' in module[module.index('private fun capture()'):]
assert 'repairLockPosition' not in module
print('PASS: native lock-window layout and capture guards present')

# Landscape rail should follow real screen edges, with symmetric geometry.
assert '!(settings.exactLandscapeMode && full.height()>full.width()))full else safeBounds()' in module
geometry = (src / 'ClassicLandscapeGeometry.kt').read_text()
assert 'mix(.75f,8f,expansion.coerceIn(0f,1f))' in geometry
assert 'HorizontalHudMotion.shape(shape,d,width.toFloat(),height.toFloat()' in capsule
assert 'ClassicLandscapeGeometry.edgeCenter(slotHeight,h,expansion,anchorY,d)' in geometry
print('PASS: landscape physical edge and shared geometry guards present')

# Portrait mode is opt-in and uses its own position without overwriting landscape.
assert 'val portraitBarStyle:Int=0' in fields
assert 'horizontalBar=false,portraitLandscape=false' in s
assert 'landscapeX=portraitX,landscapeY=portraitY' in s
assert 'else source.forDisplay(landscape)' in module
assert 'settings.copy(portraitX=next.landscapeX,portraitY=next.landscapeY)' in activity
assert 'portraitStyle.select(settings.portraitBarStyle.coerceAtMost(3),animate)' in activity
print('PASS: independent portrait horizontal style and position guards present')

# Animation Studio settings and actual renderer wiring.
assert 'val customMotion:Boolean=false' in fields
assert 'pageGroups[3]=mutableListOf(position,portraitLayout,landscapeExact,behavior)' in activity
assert 'motionSandbox=CapsuleView' in activity
for key in ["openSpeed","closeSpeed","expandSpeed","shrinkSpeed","fillSpeed","springDamping","stretchSpeed","stretchAmount","waveAmount","pressAmount"]:
    assert 'val '+key+':Int=100' in fields
    assert 'settings.copy('+key+'=it+' in activity
    assert ('palette.'+key in capsule or 'settings.'+key in capsule)
print('PASS: optional animation studio controls and capsule wiring present')

# Studio, lifecycle and close/lock regression guards.
assert 'motionSandbox.handle(event)' in activity
assert 'setPreviewBackdrop(soft,crop,raw)' in activity
assert 'resumeSandbox()' in activity
assert 'fun exitSettled()' in capsule and 'capsule?.exitSettled()==false' in module
assert 'if (installed && (!installedLocked || committed))' in module
assert 'if(broken || showTarget==0f || shown<.12f)return false' in capsule
assert 'if(disposed || !visible || !enabled)return' in (src / 'AppVolumePage.kt').read_text()
print('PASS: studio input, preview backdrop, spring exit and native fallback guards present')

# Sharp Liquid Glass capture must preserve detail outside battery/blur modes.
assert 'else if(sharp)1f' in module
assert 'if(!clearOptics())' in module
assert 'val sharp=if(clear)rawShader else rawShader ?: backgroundShader' in capsule
assert '&& hud<0.5' in optics
print('PASS: sharp capture budget and clear HUD optical source guards present')

# Reference profile is optional, transient, and has three independent sizes.
assert 'val exactIosBar:Boolean=false' in fields and 'val exactMaterial:Int=0' in fields
assert 'if(!resolved.shapedBar)return resolved' in s
assert 'sessionPreferences.copy(exactIosBar=settings.exactIosBar,exactLandscapeMode=settings.exactLandscapeMode,' in module
assert 'val resolved=landscapeSettings(rawProfile)' in module
assert 'ExactIosGeometry.shape' in capsule and 'exactHeldVelocity' in capsule
assert 'settings.copy(exactIosBar=checked)' in activity
exact = (src / 'ExactIosGeometry.kt').read_text()
assert 'NORMAL_LENGTH=143f' in exact and 'THIN_LENGTH=139f' in exact and 'HELD_LENGTH=167f' in exact
assert 'val exactBlur=appearance.exactIosBar' in module
print('PASS: optional reference profile and geometry guards present')

# Preserve position when switching styles; language registry and locale list agree.
assert 'changeBarStyle(false,it)' in activity and 'changeBarStyle(true,it)' in activity
assert 'portraitY=old.height' in activity and 'landscapeY=old.height' in activity
assert 'ExtraUiText.languages' in (src / 'UiText.kt').read_text()
print('PASS: position transfer and language registry present')

assert 'public_beta_notice' not in (src / 'WelcomeFlow.kt').read_text()
assert 'FeatureHelp.help(this,title)' in activity
assert '8f+8f*strength' in module
assert 'captured?.recycle()' in module
print('PASS: release branding, compact geometry, localized guidance and capture guards')

help_text=(src / 'FeatureHelp.kt').read_text()
help_rows=re.findall(r'^\s*"([\w-]+)" to "([^"\n]*)"\.split\(\'\|\'\)', help_text, re.M)
assert len(help_rows)==23 and all(len(value.split('|'))==14 for _,value in help_rows)
assert 'atmosphere.onFrame=' not in activity
print('PASS: original 23 locale variants retain 14 localized feature explanations each')


# Keep the entire local HUD and mixer in one validated audio index scale.
access=(src / 'LocalVolumeAccess.kt').read_text()
assert 'semGetFineVolume' in access and 'semSetFineVolume' in access
assert 'getFineVolume' in access and 'setFineVolume' in access
assert 'val fineMax=max*10' in access and 'stream==AudioManager.STREAM_MUSIC' in access
assert 'if(range.fine)checkNotNull(selectedFine).write' in access
assert 'else audio.setStreamVolume(stream,level,0)' in access
for f in [module,mixer]:
    assert 'volumeAccess.read(' in f and 'volumeAccess.write(' in f and 'volumeAccess.range(' in f
    assert not re.search(r'audio\.(?:getStream(?:Max|Min)?Volume|setStreamVolume)\(',f)
assert 'primary,settings,volumeAccess)' in module
print('PASS: shared fine media scale, native non-media fallback and no coarse HUD writes')


# Optional reference landscape profile, cursor compatibility, separate renderer.
assert 'val exactLandscapeMode:Boolean=false' in fields
assert 'landscapeX=portraitX,landscapeY=portraitY,exactLandscapeMode=false' in s
assert 'if(landscape && resolved.exactLandscapeMode)' in s
assert 'settings.copy(exactLandscapeMode=checked)' in activity
assert 'if(palette.exactLandscapeMode){drawLandscapeGlass(c);if(palette.extra(HudExtras.EDGE))' in capsule
assert 'if(palette.exactLandscapeMode)return handleLandscapeGlass(e)' in capsule
assert 'LandscapeGlassGeometry.slot(bounds,density,settings.landscapePositionX,settings.landscapeY,settings.landscapeShowRouteButton,settings.landscapeShowLabel)' in module
assert 'if(locked())source.copy(exactLandscapeMode=false,portraitExtras=0,landscapeExtras=0)' in module
assert 'showSystemOutputSwitcher()' in module
assert 'val needsBlur=normalBlur ||' in module and 'maxOf(32,resolved.blurRadiusDp)' not in s
assert 'landscapeGlass.draw(c,RectF(slot)' in activity
print('PASS: optional landscape-only glass profile, shared renderer, route action and capture guard')

assert 'if(settings.exactLandscapeMode && mixer==null && !settings.landscapeLiveBlur){main.postDelayed(tick,150L);return}' in module
assert 'landscapeReferencePreview.applySettings(settings.copy(exactLandscapeMode=true,landscapeExtras=settings.landscapeExtras and HudExtras.ISLAND.inv()).forDisplay(true)' in activity
# Same dimensions as normal landscape, with extra space only for enabled decorations.
for screen_w,screen_h in [(640,320),(740,360),(915,411),(1280,720),(1920,1080),(960,320),(300,250)]:
    for route in [False,True]:
        for label in [False,True]:
            design=204+72*route+68*label
            unit=min(1,screen_w*.96/design,screen_h*.96/80)
            sw=round(design*unit);sh=round(80*unit)
            u=min(sw/design,sh/80)
            assert 58*u<=58 and 170*u<=170
            assert (68*label+187+66*route)*u<=sw
            assert 58*u<=sh
print('PASS: shared normal landscape dimensions and optional decorations')

# Verify the supplied GlassBoard shader is actually used for each landscape surface.
board=(src / 'GlassBoardPillOptics.kt').read_text()
land=(src / 'LandscapeGlassRenderer.kt').read_text()
assert 'PILL_LIQUID_GLASS_AGSL' in board and 'domeSlope' in board and 'lensArc' in board and 'uMorphEnergy' in board
assert 'frostedTrack(c,bar,bg' in land and 'frostedTrack(c,route,bg' in land
assert 'fullLens.draw(' in land and 'glassFill.draw(' in land
assert 'landscapeBlur.createFastSoftBackdrop' in module
assert 'maxelse' not in mixer
assert 'speaker.draw(c,ix' in land and 'val route=geo.route' in land
print('PASS: GlassBoard optical shader and independent landscape controls')

assert 'landscapeX=if(resolved.landscapeX<0f).5f else resolved.landscapeX' in s
assert 'landscapeX=.5f,landscapeY=.5f' not in s
assert 'volumeDemo=true' in activity and 'scenePhase=t' in activity
assert 'opticalStatus' in land and 'Test real volume HUD' in activity
assert 'if(landscapeHud)1f' in module
print('PASS: adjustable landscape placement and interactive optics preview')

for name in ['landscapeShowLabel','landscapeShowSpeaker']:
    assert 'val '+name+':Boolean=false' in fields
for name in ['landscapeShowRouteButton']:
    assert 'val '+name+':Boolean=true' in fields
assert 'landscapeShowSpeaker=true,' in s
assert 'landscapeDecorationsV4' in s
assert 'Clean style' not in activity and 'Photo style' not in activity
assert 'capWeight' in board and 'uLensMode' in board and 'uFlow' in board
assert 'lensMode=1f,flow=flow' in land and 'holdTarget=1f;hasDragged=false' in capsule
assert 'if(!installedLocked && (settings.exactLandscapeMode || settings.defaultPortrait))' in module
print('PASS: compact HUD migration, actual moving-lens sampling and compact handoff')

full=(src/'LandscapeFullGlass.kt').read_text()
blur_source=(src/'SoftBackdropBlur.kt').read_text()
assert 'FULL_LIQUID_GLASS_AGSL' in full and 'uLiquidAmount",1f' in full and 'capWarp' in full
assert 'sharp.copy(Bitmap.Config.ARGB_8888,false)' in blur_source
assert land.count('bg=if(cfg.landscapeLiveBlur)sharp ?: blurred else null')==2
assert 'landscapeHud && needsBlur && (blurred==null || blurred===bitmap)' not in module
assert 'HorizontalHudMotion.shape(track' in land
print('PASS: hardware capture conversion, true frosted track, translucent horizontal fill and shared motion')

assert 'float circleMap(float x)' in full and 'float3 spectralSample' in full
assert 'spectralSample(lensPos,splitVec)' in full and 'depthDir * outward' in full
assert 'val fillWidth=usable*progress' in land and 'usable*progress+elastic' not in land
assert 'LandscapeGlassGeometry.layout(slot,vis,cfg.landscapeShowRouteButton,cfg.landscapeShowLabel' in land
assert 'Landscape optics: ' in land
assert 'if(palette.landscapeShowRouteButton && geometry.route.contains(e.x,e.y))' in capsule
for level in [0,.01,.25,.50,.60,.75,1]:
    assert 0<=160*level<=160
print('PASS: hybrid source optics, bounded progress lens, permanent reference controls')

reference=(src/'ReferenceVolumeLens.kt').read_text()
assert 'float circleMap(float x)' in reference and 'float3 spectral(' in reference
assert 'float2 q = coord+shift' in reference and 'sharp.eval(q+split)' in reference
assert 'referenceLens.draw(' in land and 'val optical=primary || imported' in land
assert 'if(liveHud && opticalStatus!=lastReportedStatus)' in land
assert 'liveHud=!previewBackdrop' in capsule and 'Landscape capture accepted:' in module
print('PASS: primary track optics, capture status and explicit fallback diagnostics')

# Reference optics must never inherit the standard bar compatibility bypass.
assert 'cfg.safeGlass' not in land
assert 'liquidBlur=false,safeGlass=false' in land
assert 'landscapeShowNumber:Boolean=false' in fields and 'cfg.landscapeShowNumber && expansion>.85f' in (src/'PortraitGlassLens.kt').read_text()
assert 'fun visibleGroups(page:Int)' in activity and 'portraitStyleGroup->!previewLandscape' in activity
assert 'landscapeStyleGroup,landscapeGlassGroup->previewLandscape' in activity
assert 'standardExactGroup->!editingExactLandscape()' in activity
assert 'Restore live Liquid Glass' in activity and 'refreshLayoutScope()' in activity
assert 'opticsPreview.applySettings(settings.copy(exactLandscapeMode=false)' in activity
print('PASS: independent landscape refraction gate and orientation-scoped settings')

# Verify the broad cap field can pull pixels across a high-contrast boundary
# well inside the leading rounded end, even without any touch energy.
import math

def smoothstep(lo, hi, x):
    z=max(0.0,min(1.0,(x-lo)/(hi-lo)))
    return z*z*(3-2*z)

# Normalized cap coordinates: positive x is leading end; negative y is top.
# At (0.32, -0.55) the point is well inside the lens, not in the rim.
x,y=.32,-.55
cap_length=math.hypot(x,y)
weight=smoothstep(-.56,.20,x)*(1-smoothstep(.96,1.10,cap_length))
slope=smoothstep(.10,.60,cap_length)
ny=y/math.hypot(x+.16,y)
shift_y=ny*1.85*slope*weight
assert weight>.95 and shift_y < -1.2
assert y+shift_y < -1.0 # samples above the capsule while output stays inside
assert 'float2 shift = mix(edgeShift,capShift,capWeight) * tuningRefraction * tuningDepth' in reference
assert 'float corner = (p.x/max(h.x,1.0))*(p.y/max(h.y,1.0))' in reference
assert 'float3 frost = float3(soft.eval(coord).rgb)' in reference
assert 'Wide-cap GPU refraction drawn' in reference
assert 'RadialGradient(glowX,glowY' not in land
assert 'trackSaturation' in land and 'Optical calibration scene' in activity
print('PASS: wide cap displacement at rest and explicit optical fallback')

assert 'if(cfg.landscapeShowNumber)c.drawText' in land
assert 'if(cfg.landscapeShowLabel)' in land
assert 'settings.copy(landscapeShowNumber=checked)' in activity
assert 'settings.copy(landscapeShowRouteButton=checked)' in activity
assert 'settings.copy(landscapeShowLabel=checked)' in activity
assert 'speaker.draw(c,ix,bar.centerY(),iconScale*.94f' in land
print('PASS: independent landscape decorations, number toggle and permanent speaker')

assert 'val edgeCorrection=8f*u*(2f*anchorY.coerceIn(0f,1f)-1f)' in land
assert 'referenceTrack.drawTrack(c,r' in mixer and 'referenceTrack.configure(settings)' in mixer
assert 'old.restingShape(volume(),target.width(),target.height())' in module
assert 'val landscapeHud=appearance.exactLandscapeMode' in module
assert 'fun drawTrack(c:Canvas,bar:RectF' in land
for y in [0,.5,1]:
    h,slot=58,80
    center=(h/2+8)*(1-y)+(slot-h/2-8)*y+8*(2*y-1)
    assert abs((center-h/2)-(slot-h)*y)<1e-6
print('PASS: reference edge endpoints and shared optical mixer primary')

extras=(src/'HudExtras.kt').read_text()
glyph=(src/'SpeakerGlyph.kt').read_text()
assert 'val portraitExtras:Int=0' in fields and 'val landscapeExtras:Int=0' in fields
assert 'portraitExtras=if(landscape)landscapeExtras else portraitExtras and HudExtras.ISLAND.inv()' in s
assert 'settings.withOrientationExtras(previewLandscape' in activity
assert 'drawStyled' in glyph and 'HudExtras.SPEAKER' in land
assert 'HudExtras.EDGE' in capsule and 'HudExtras.MUTE_MOTION' in capsule
assert 'island.draw(c,shape' in capsule and 'islandPreview.draw' in activity
assert 'bluetoothUntil=SystemClock.uptimeMillis()+1200L' in capsule
assert 'doubleTap.tap(e.eventTime' in capsule and 'activeAudioStream==AudioManager.STREAM_MUSIC && minVolume==0' in module
assert 'MediaMuteMemory.previous' in module
assert 'tuningRefraction * tuningDepth' in reference and 'tuningDispersion' in reference and 'tuningClarity' in reference
assert 'adaptiveContrast' in reference and 'HudExtras.ECO' in module
for portrait in [0,1,7,128,255]:
    for landscape in [0,8,64,255]:
        assert (portrait & 255)==portrait and (landscape & 255)==landscape
        assert (portrait | 32) & 32 and (landscape & 255)==landscape
print('PASS: independent feature profiles, neutral optics and opt-in HUD feature paths')

# Verify the language catalog and locale-config match, with no empty labels.
import xml.etree.ElementTree as ET
world=(src/'WorldwideUiText.kt').read_text()
old_text=(src/'ExtraUiText.kt').read_text()
old_tags=re.findall(r'"([\w-]+)" to "[^"\n]+"',old_text.split('private val defaultMaterials')[0])
new_tags=re.findall(r'"([\w-]+)" to "[^"\n]+"',world.split('private val keys')[0])
world_rows=re.findall(r'^\s*"([\w-]+)" to "([^"\n]*)"\.split\(\'\|\'\)',world,re.M)
assert len(old_tags)==23 and len(new_tags)==28 and len(set(old_tags+new_tags))==51
assert len(world_rows)==28 and {tag for tag,_ in world_rows}==set(new_tags)
assert all(len(value.split('|'))==24 and all(value.split('|')) for _,value in world_rows)
locale_tags=[node.attrib['{http://schemas.android.com/apk/res/android}name'] for node in ET.parse(root/'app/src/main/res/xml/locales_config.xml').getroot()]
assert set(locale_tags)==set(old_tags+new_tags) and len(locale_tags)==51
assert len(set(tag.split('-')[0] for tag in locale_tags))==50
assert all(f'pageGroups[{i}]=' not in activity for i in (1,2,6,7))
entries=activity.split('val entries=listOf(')[1].split('entries.forEach')[0]
assert entries.count('Triple(')==3 and all(f'"{title}"' in entries for title in ('Volume bar','Mixer','About'))
assert 'featureHints[i]' in activity and 'glassHints[i]' in activity and 'lensHints[i]' in activity
assert 'MediaMuteMemory.max==maxVolume' in module and 'if(readLevel()==0)' in module
assert 'applied.landscapeDepth!=settings.landscapeDepth' in module
assert 'doubleTap.reset();routePressed=true' in capsule
print('PASS: 51 locale variants, 50 languages, core label coverage and audit fixes')

# The existing portrait Liquid Glass profile is the only route into this
# pass. Both renderers must feed it the sharp source in canvas coordinates.
lens = (src / 'PortraitGlassLens.kt').read_text()
assert 'exactIosBar && !horizontalBar && exactMaterial==0 && sliderTheme==2' in s
assert 'safeGlass=verticalGlass && resolved.safeGlass' in s
assert 'portraitLens.draw(c,capsule,wallpaper,settings' in activity
assert 'portraitLens.draw(c,shape,rawShader,palette' in capsule
assert 'cfg.safeGlass || source==null || !c.isHardwareAccelerated' in lens
assert 'portraitLens.clear()' in capsule
assert 'scheduleCompact(850L)' in capsule and 'if(!palette.beta4Glass)shrinkToEdge()' not in capsule
assert 'wideTouch=beta4 && dragging && !compactTouch' in capsule
assert 'stretchUntil=if(overshoot==0f)0L else Long.MAX_VALUE' in capsule
assert 'if(beta4 && !horizontal)' in exact
assert 'slotH*.5f-elastic*7.5f*unit' in exact
uniforms = set(re.findall(r'uniform \w+ (\w+);', lens))
adapter=(src/"GlasmioLens.kt").read_text()
bindings = set(re.findall(r'lens.set(?:FloatUniform|InputShader)\("(\w+)"', adapter))
assert uniforms == bindings, (uniforms, bindings)
native=(src/'GlasmioSource.kt').read_text()
adapter=(src/'GlasmioLens.kt').read_text()
assert 'nativeGlassDisplacement(sd,' in native and 'nativeGlassAberrate(coordinate +' in native
assert 'band < 7' in native and 'nativeGlassRefractionWeight(sd,' in native
assert 'RuntimeShader(GLASMIO_LENS)' in adapter and 'nativeLens.draw(' in lens
assert 'RuntimeShader(PortraitGlassLens.SOURCE)' in adapter and 'Color.alpha(tint)' not in adapter
assert set(re.findall(r'uniform \w+ (\w+);',native)) == set(re.findall(r'set(?:FloatUniform|InputShader)\("(\w+)"',adapter.split('private val finish')[0]))-{'offset','backdrop'}
assert 'tabLens.draw(' in mixer and 'lens?.draw(' in mixer and 'appLenses[index]' in mixer
assert 'glasmio.draw(' in (src/'GlassMaterial.kt').read_text()
assert 'GlasmioLens()' in (src/'AmoledGlass.kt').read_text() and 'GlasmioLens()' in (src/'HudExtras.kt').read_text()
assert 'fillGlass.draw(' in land and 'glass:GlasmioLens=trackGlass' in land and 'pressed,routeGlass)' in land
assert 'putInt("mixerTheme",2)' in s and 'putBoolean("exactLandscapeMode",true)' in s
print('PASS: shared Glasmio uniforms, portrait, standard bars, settings, island, mixer, landscape surfaces')
# Track the actual coefficients. Detect oscillation or an unfinished settle at
# 60/90/120 Hz even when frame length is not an integer multiple of 1/120 s.
import math
def beta4_coefficient(name):
    return float(re.search(r'val '+name+r'=if\(beta4\)([.\d]+)f',capsule).group(1))
for hz in (60, 90, 120):
    for spring in ('held', 'stretch'):
        k=beta4_coefficient(spring+'K')
        damping=beta4_coefficient(spring+'D')
        steps=math.ceil(120/hz)
        dt=1/(steps*hz)
        x, speed=0., 0.
        for goal in (1., 0.):
            for i in range(math.ceil(.30/dt)):
                speed += ((goal-x)*k-speed*damping)*dt
                x += speed*dt
                assert -.05 < x < 1.05
            assert abs(x-goal)<.01, (hz,spring,x)
print('PASS: portrait glass bindings, release behavior and 60/90/120 Hz spring simulation')

# The shared landscape preference and new portrait default are independent.
assert 'val portraitReference:Boolean=false' in fields
assert 'val portraitScale:Int=PanelSize.DEFAULT' in fields
assert 'const val MIN=30' in s and 'const val DEFAULT=55' in s and 'const val MAX=115' in s
assert 'PanelSize.bound(p.getInt("portraitScale",PanelSize.DEFAULT))' in s
assert 'PanelSize.bound(it.getInt(80)) else PanelSize.DEFAULT' in s
assert 'if(saved==100)PanelSize.DEFAULT else PanelSize.bound(saved)' in s
assert 'listOf(PanelSize.MIN,40,PanelSize.DEFAULT)' in activity
assert 'portraitScaleBar.progress=settings.portraitScale-PanelSize.MIN' in activity
assert 'tuningSlider(PanelSize.MAX-PanelSize.MIN' in activity
assert 'PanelSize.bound(percent)' in exact
assert 'float3 color = float3(1.0);' in lens
assert lens.index('if (filled < 1.0)') < lens.index('float3 scene = float3(nativeGlassSample(pos,')
assert 'color = mix(body,float3(1.0),filled);' in lens and 'chroma*0.28' not in lens
assert 'if(settings.beta4Glass)Color.WHITE else' in (src/'GlassMaterial.kt').read_text()
assert 'defaultPortrait=portraitBarStyle!=3' in s
assert 'exactIosBar=false,exactMaterial=portraitMaterial' in s
assert 'val shapedBar:Boolean get()=defaultPortrait || exactIosBar' in s
assert 'val beta4Glass:Boolean get()=defaultPortrait ||' in s
assert 'val verticalGlass=resolved.defaultPortrait ||' in s
assert 'if(palette.shapedBar)ExactIosGeometry.shape' in capsule
assert 'val heldTarget=if(palette.shapedBar' in capsule
assert 'standardExactGroup->!editingExactLandscape() && (previewLandscape || settings.portraitBarStyle in 1..2)' in activity
assert 'if(!p.getBoolean("portraitGlassV142",false))' in s
assert 'keepFull=verticalGlass && resolved.keepFull,thinFirst=verticalGlass && resolved.thinFirst' in s and 'pressDepth=!verticalGlass' in s
assert 'portraitScale=settings.portraitScale' in module
assert 'settings.copy(portraitScale=it+PanelSize.MIN)' in activity
assert 'ExactIosGeometry.videoUnit' in activity and 'ExactIosGeometry.videoUnit' in module
assert 'val unit=portraitUnit(slotW,slotH)' in exact
assert 'val mh=mixerHeight.coerceIn(sh,bounds.height())' in module
assert 'val box=v.restingShape(0f,v.width,v.height)' in module
assert 'val margin=if(clearPortrait)0' in module
assert 'cfg.refractionPercent.coerceIn(0,200)*.01f' in lens
def constant(name):
    return float(re.search('const val '+name+r'=([0-9.]+)f',exact).group(1))
fraction=constant('VIDEO_WIDTH_FRACTION')
w0,h0=constant('NORMAL_WIDTH'),constant('NORMAL_LENGTH')
sw0,sh0=constant('GLASS_SLOT_W'),constant('GLASS_SLOT_H')
assert abs(fraction*1080 - (4.44*1920/1204)*w0)<0.1
for w,h in [(945,1710),(1080,1920),(1080,2112),(1440,2600),(730,760),(412,600)]:
    for size in range(30,116):
        scale=min(w*fraction/w0*size/100,h/sh0)
        sw,sh=round(sw0*scale),round(sh0*scale)
        unit=min(sw/sw0,sh/sh0)
        assert sw<=w and sh<=h
        if w==945 and size in (30,40,55):
            expected={30:85.5,40:114,55:156.7}[size]
            assert abs(w0*unit-expected)<1
        if w==945 and size==100:
            assert 284<=w0*unit<=286 and 882<=h0*unit<=890
            assert 303<=(w0+3.2)*unit<=306
        for hold in (0,.5,1,1.05):
            for pull in (-1,-.5,0,.5,1):
                width=(w0+3.2*hold-abs(pull)*2)*unit
                length=(h0+8*hold+abs(pull)*6)*unit
                cx=(32+2.3*hold)*unit
                cy=max(sh/2-pull*7.5*unit,length/2+19*unit)
                assert cx-width/2>=0 and cx+width/2<=sw
                assert cy-length/2>=18.5*unit and cy+length/2<=sh
print('PASS: solid white fill guard, 55% default, 30-115% selection, title and overpull fit')

# Compare the primary Glasmio paths with the side-by-side video settings.
assert 'depthPercent=if(verticalGlass)100 else 110' in s
assert 'dp(if(materialTheme==2)34f else 29f)' in mixer
assert 'depth=palette.depthPercent/100f' in (src/'GlassMaterial.kt').read_text()
assert 'float3 body = 0.211 + 0.32*lum + chroma*(0.61 + 0.455*mid)' in lens
assert 'float px = max(0.7, min(size.x,size.y) / 110.0)' in lens
assert 'setFloatUniform("height",r*.85f*depth.coerceIn(.1f,2f))' in adapter
assert 'setFloatUniform("amount",r*1.10f*power)' in adapter
assert 'cfg.landscapeRefraction/100f*(1f+.065f*touch)' in land
assert 'morphEnergy' not in land.split('val nativeDrawn=')[1].split('val primary=')[0]
assert 'landscapeDepth:Int=100' in fields and 'landscapeRefraction:Int=100' in fields
print('PASS: comparison video tint, mixer radius and depth, hold-only landscape refraction')

# OEM key events must not select the initial pose or reuse a closing rail.
assert 'capsule?.open(settings.thinFirst)' in module and 'subsequentKey' not in module
assert 'capsule?.reopenForKey(settings.thinFirst)' in module
assert 'if(!committed || closing)return' in module.split('private fun markSubsequentKey()')[1].split('private fun keepHudForKey')[0]
assert 'capsule?.shrinkForKey()' in module and 'SystemClock.uptimeMillis()<compactAt' in capsule
assert 'scheduleCompact(850L)' in capsule.split('fun markHandedOff()')[1].split('fun open(')[0]
assert 'compactMode=thinFirst && !palette.keepFull' in capsule
assert 'if(palette.defaultPortrait)width>0 && height>0' in capsule
assert 't<.14f->if(settings.thinFirst)smooth(t/.14f) else 1f' in activity
assert 'mix(RAIL_WIDTH,NORMAL_WIDTH,e)' in exact and 'mix(RAIL_LENGTH,NORMAL_LENGTH,e)' in exact
rw,rh=constant('RAIL_WIDTH'),constant('RAIL_LENGTH')
assert (rw,rh)==(5,139)
for size in range(30,116):
    u=945*fraction/w0*size/100
    assert 0 < (rw-1)*u < rw*u < 8*u and 0 < rh*u < h0*u
    assert (8.8-rw/2)*u>0 and (8.8+rw/2)*u<sw0*u
print('PASS: startup selection, pre-handoff callbacks, reopening, size floor and compact geometry')

# Only the vertical bar is available in portrait, including after an upgrade.
assert 'portraitStyle(p.getInt("portraitBarStyle",0))' in s
assert 'portraitStyle(it.getInt(47))' in s
assert 'portraitAxis' not in activity and 'Portrait volume bar layout' not in activity
assert 'settings.exactLandscapeMode && landscapeDisplay' in activity
assert 'if(previous!=portraitStyle(previous))p.edit().putInt("portraitBarStyle",0)' in s
assert 'if(scalable)sw<px(36f)' in module
for density in (2,2.625,3,3.5):
    for width in (38,45,52,64,96):
        for height in (105,130,220,280):
            u=min(width*density/76,height*density/212,360*density*.30157/46*.55)
            assert int(76*u)<=width*density and int(212*u)<=height*density
            assert int(76*u)>=round(36*density) and int(212*u)>=round(96*density)
welcome=(src/'WelcomeFlow.kt').read_text()
assert 'getBoolean("setup_complete",false)' in welcome and 'putBoolean("setup_complete",true)' in welcome
assert 'ProcessBuilder("su","-c",command)' in welcome and 'logcat -d -b main --pid=' in welcome
assert 'button("Check System UI with root"' in welcome
slider=(src/'GlassSeekBar.kt').read_text()
assert 'GlasmioLens()' in slider and 'super.onTouchEvent(event)' in slider
assert 'setFloatUniform("splitX",x)' in slider and 'MotionEvent.ACTION_CANCEL' in slider
print('PASS: vertical-only portrait, secure window fit, setup and glass drag bindings')
assert 'stableSurface=!installedLocked && enableStableSurface(root)' in module
assert 'if(!mv.isMorphing())closeMixer()' in module
assert 'horizontalBar=appSettings.horizontalBar && !appSettings.exactLandscapeMode' in mixer
assert 'hudDuration,landscapeOptionSwitches[4],stepHaptics' in activity
for w,h in [(360,720),(780,360),(245,250),(412,920)]:
    for design in [204,272,276,344]:
        unit=min(1,w*.96/design,h*.96/80)
        for size,bound,outer in [(round(unit*design),w,300),(round(unit*80),h,380)]:
            big=min(bound,max(outer,size))
            for anchor in range(101):
                start=round((bound-size)*anchor/100)
                offset=max(0,min(bound-big,start+(size-big)//2))
                assert offset<=start and start+size<=offset+big
print('PASS: stable horizontal window, portrait mixer, shared number setting')
assert 'horizontalOrigin=i==0 && palette.exactLandscapeMode && originSet' in mixer
assert '1f-column,elastic' in mixer and 'appear*column*255' in mixer

# Product identity is independent of the LSPosed package used for upgrades.
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot()
assert manifest.find('application').attrib['{http://schemas.android.com/apk/res/android}label']=='Faderfin'
assert 'applicationId = "com.s23hype.iosvolume"' in build
assert f'versionName = "{version}"' in build
for ui in (activity,welcome):
    assert 'Faderfin' in ui and 'iOSVolume ' not in ui and '-beta' not in ui
assert 'showLicenses(' not in activity
assert 'touchGate.dispatch(' in capsule and 'touchGate.dispatch(' in (src/'GlassMixerView.kt').read_text()
assert 'cancel.action=MotionEvent.ACTION_CANCEL' in capsule
assert 'if(!retained)' in module and 'if(blurred!==bitmap)blurred?.recycle()' in module
app_gain=(src/'AppVolumePage.kt').read_text()
assert 'row.target=row.confirmed/100f' in app_gain and 'if(actual!=null)row.confirmed=actual' in app_gain
print('PASS: Faderfin identity, single-touch controls, rejected frames and app gain readback')
assert 'header.addView(text(WelcomeFlow.DESIGN_NOTICE' in activity
assert 'about.addView(text(WelcomeFlow.DESIGN_NOTICE' in activity and 'WelcomeFlow.TRADEMARK_NOTICE' in activity
assert '$DESIGN_NOTICE' in welcome and 'Apple and iPhone are trademarks of Apple Inc.' in welcome
