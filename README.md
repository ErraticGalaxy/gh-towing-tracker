# G&H Towing Tracker — Native Android App (Kotlin / Jetpack Compose)

A standalone native Android app built to track **only G&H Towing tugboats** across the Texas Gulf Coast so maintenance and shore-support crews can see where each tug is, whether it's moored/ready to board, and get turn-by-turn driving directions straight to the dock.

## Features
- **100% Standalone:** Connects directly from your Android phone to **AISstream.io** via WebSocket (no separate server required).
- **Pre-loaded G&H Fleet (28 Tugboats):** Includes Bay-Houston Towing and Suderman & Young tugs with their MMSI numbers, classes, and home ports—plus an in-app **+ Add Tug** dialog.
- **Maintenance-First View:**
  - **Map Tab:** Native interactive map with **Satellite (Dock View)** and **Street** toggle, custom directional markers, and **Fit Fleet** button.
  - **Fleet Tab:** Searchable & filterable list sorted with **Moored** tugs first (showing how long each tug has been tied up), port filters, and saved maintenance notes.
  - **Directions to Dock:** Tapping any tug lets you launch Google Maps turn-by-turn navigation directly to the boat's coordinates.
- **Built-in Demo Mode:** Works immediately out of the box with simulated Texas Gulf Coast positions until you add your free AISstream.io API key in the **AIS Setup** tab.

## Installing the APK on Your Android Phone
1. Copy `app/build/outputs/apk/debug/app-debug.apk` to your Android phone (via USB, Google Drive, or email).
2. Tap the APK file on your phone and allow **"Install from unknown sources"** if prompted.
3. Open **G&H Towing Tracker**, tap **AIS Setup** at the bottom right, paste your free [aisstream.io](https://aisstream.io) API key, and tap **Connect Live AIS**.
