# GlassLayer ColorOS Fix
LSPosed module (scope: System UI) that lets GlassLayer's notification glass show on ColorOS 16.
ColorOS paints its own blur drawable (and a flat fill on group children) over the stock row background GlassLayer edits.
This module forces the stock-drawable path in `NotificationBackgroundViewExtImp.draw()`.
Enable it in LSPosed with System UI scope, then reboot (or restart System UI).
