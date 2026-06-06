# SailSpeed ⛵

An Android sailing race instrument app built for club racing.
Displays real-time GPS speed, compass heading, VMG, and a race start timer.

## Features

### Speed
- Live GPS speed in knots and km/h
- Smoothed readings for stable display

### Heading & Course
- Compass heading from phone magnetometer
- GPS course over ground
- Course delta (Δ) shown in green/red

### VMG (Velocity Made Good)
- Set windward and leeward mark GPS positions at rounding
- Live bearing and distance to active mark
- Auto-switches target mark based on sailing direction
- Green = closing on mark, Red = moving away

### Race Timer
- 3 or 5 minute start sequence
- Sync buttons: Start @ 3, Start @ 2, Start @ 1
- RRS flag status messages:
  - *Class Flag will go up at 3*
  - *Class Flag Up · Prep will go up at 2*
  - *Class and Prep Flags Up · Prep will go down at 1*
  - *Class Flag Up · Class will go down at Start*
- Auto-switches to elapsed race timer after gun

## Installation

### Option A — Download APK directly
1. Go to [Releases](https://github.com/bennyccy/SailSpeedV1.0/releases)
2. Download the latest `.apk` file to your Android phone
3. On your phone go to **Settings → Install unknown apps** and allow installs from your browser
4. Tap the downloaded `.apk` to install

### Option B — Build from source
1. Clone this repo
2. Open in Android Studio
3. Connect your Android phone
4. Hit ▶ Run

## Requirements
- Android 8.0 (API 26) or higher
- GPS enabled
- Location permission granted

## How to Use

### Before the race
- Mount phone horizontally on the boat
- Open app — it locks to landscape automatically

### Setting marks
- Sail to windward mark → tap **Set Windward Mark**
- Sail to leeward mark → tap **Set Leeward Mark**
- App auto-flips sailing direction at each rounding
- Tap the **▲/▼ toggle** to manually override direction

### Start sequence
- Tap **3 MIN** or **5 MIN** to select sequence length
- Tap **Start @ 3** when the class flag goes up
- Use **Start @ 2** or **Start @ 1** to re-sync if needed
- Timer auto-switches to elapsed time after the gun

## Built With
- Kotlin
- Android GPS (LocationManager)
- Android Compass (SensorManager)

## License
MIT License — free to use and modify
