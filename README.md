# GlassLayer ColorOS Fix
LSPosed module (scope: System UI) that lets GlassLayer's notification glass show on ColorOS 16.
ColorOS paints its own blur drawable (and a flat fill on group children) over the stock row background GlassLayer edits.
This module forces the stock-drawable path in `NotificationBackgroundViewExtImp.draw()`.
Enable it in LSPosed with System UI scope, then reboot (or restart System UI).

## v2
Removes every ColorOS notification layer found in SystemUI: row blur swap, group-child fill,
`NotificationOverlayBackgroundView`, group header background/mask, custom card background.
Switches are the `KILL_*` constants at the top of `ModuleMain.java`.

## v3
Volume panel: `VolumeBlurManager.getVolumePanelBackground` returns a plain rounded `GradientDrawable` (GlassLayer only glasses those).
