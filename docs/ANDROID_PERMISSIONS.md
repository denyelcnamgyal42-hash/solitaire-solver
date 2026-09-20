# Android permissions

The application declares overlay, foreground service, media-projection foreground service, and notification permissions only. It has no INTERNET or Accessibility permission/service.

Start capture from the visible activity after granting overlay permission. Android supplies the projection consent dialog for every new session. A token is consumed once; a stopped session needs fresh consent. The service must call startForeground before obtaining MediaProjection and register a callback before creating its virtual display.

Reference: https://developer.android.com/media/grow/media-projection

The app never bypasses protected windows. Black captures stop recommendations and display the blocked-capture message. Black pixels alone cannot distinguish a genuinely black screen from a protected window, so switch to a visible, unprotected board to diagnose.

The user must manually make all moves. No touches are injected. The overlay receives touches only inside its own compact window.
