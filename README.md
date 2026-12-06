# Glow Launcher

Minimal text launcher for Android 8.0+ (API 26+): clock, favourite apps as plain text,
swipe-up app drawer, glowing text, and a big customization screen. Built with Kotlin + Jetpack Compose.

## Build
1. Install Android Studio (Koala / Ladybug or newer). Open this folder. Let Gradle sync.
2. For testing performance use the **release** variant: Build > Select Build Variant > release,
   then Build > Build APK(s). (Compose debug builds are visibly laggy; release is smooth.)
   The release build is signed with the debug key so it installs directly.
3. Install, press Home, pick "Glow Launcher" > Always.

## Gestures
- Swipe up: app drawer | Swipe down: notification shade | Swipe left/right: dialer/camera (changeable)
- Double-tap: lock screen (needs the accessibility service, Android 9+)
- Long-press empty space: Customize | Long-press an app: menu (rename, hide, move, info, uninstall)

## Source map
Cfg.kt (all settings + presets) · Ui.kt (GlowText, background, clock) · Home.kt · Drawer.kt
SettingsScreen.kt · Dialogs.kt · Apps.kt (app list, icon cache) · Actions.kt · GlowAccessibilityService.kt
