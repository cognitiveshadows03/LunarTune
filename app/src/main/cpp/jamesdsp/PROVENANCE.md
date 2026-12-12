# JamesDSP engine — provenance and license

This directory carries the JamesDSP audio engine, written by James Fung
(@james34602), taken from the in-process adaptation that RootlessJamesDSP
(@timschneeb) builds against:

- Engine sources: `jdsp/` — from ThePBone/JamesDSPManager, branch `extensions`
  (the submodule RootlessJamesDSP pins), which is itself drawn from
  james34602/JamesDSPManager.
- Host glue: `../lunartune_dsp.c` — written for LunarTune; a thin JNI layer
  that owns engine instances, holds a mutex between the playback thread and
  the settings thread, and drives three effects: stereo enhancement,
  crossfeed, and the Progenitor 2 reverb.

License: GPL-3.0, the same license LunarTune ships under. The engine's
copyright belongs to James Fung and contributors; LunarTune's changes to the
engine are none — the sources are vendored as they were — and LunarTune's
additions (the host glue and the Kotlin audio processor) are licensed
GPL-3.0 like the rest of the project.
