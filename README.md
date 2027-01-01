# Eagle Eye Sound

An Android car dashboard and controller for JBL PartyBox speakers, styled after a white 2005 "Eagle Eye" Civic.
Unofficial: not made or endorsed by JBL, Harman or Honda.

## Download on your phone
Open this repository in the phone's browser, tap **Releases**, then tap **EagleEyeSound.apk**.
Allow "Install unknown apps" when Android asks. A new release appears after each successful build.
Each build has its own debug signature, so uninstall the old app before installing a newer one.

## Get the APK

### Way 1: GitHub builds it (nothing to install on your computer)
1. Create a new repository on github.com.
2. Upload everything inside this folder, including the hidden `.github` folder.
   With Git: `git init && git add . && git commit -m "Eagle Eye Sound" && git branch -M main`,
   then `git remote add origin <your repo link>` and `git push -u origin main`.
3. Open the **Actions** tab and wait for **Build APK** to turn green.
4. Open that run and download **EagleEyeSound-apk** at the bottom. Unzip it.
5. Copy `app-debug.apk` to your phone, tap it, and allow "Install unknown apps".

### Way 2: Android Studio
Open this folder, let it sync, then choose **Build > Build APK(s)**.
The file appears in `app/build/outputs/apk/debug/`.

## Use it
1. Turn on the speaker. Close the official JBL PartyBox app (only one control app can connect).
2. Open Eagle Eye Sound, tap **Connect speaker**, then **Scan**, then your speaker.
3. To hear music, also pair the speaker in the phone's normal Bluetooth settings.
4. Widget: long-press the home screen. Tiles: edit your Quick Settings panel.

## Features
Your own car photo on the dashboard, stock, mild or sport kit, your number plate, black roof, rim colours, clock, phone temperature,
GPS speed with warning, trip distance, spoken welcome.

Volume dial, play/pause, next/previous, lights (on/off, 12 patterns, colours), bass boost,
equalizer presets, DJ sounds, scenes, your own presets, two speakers with balance,
stereo link, 3D car you can rotate, garage with paint colours, sleep timer, volume limit, battery and firmware cards, widget, 3 Quick Settings tiles, black or white theme.

## Code map
| File | What it does |
|---|---|
| `protocol/JblProtocol.kt` | Builds and reads speaker messages |
| `ble/SpeakerLink.kt` | One Bluetooth connection, command queue, heartbeat |
| `ble/BleManager.kt` | Scanning, up to two speakers, all commands |
| `data/` | Presets, scenes, settings (saved only on the phone) |
| `ui/` | Screens and car graphic |
| `car/Car3D.kt` | The 3D car |
| `system/` | Widget, tiles, background service |

## Not yet proven on a real speaker
The messages follow your description and public reverse-engineering notes:
- https://github.com/BaggaBruh/jbl-partybox-ha (PROTOCOL.md)
- https://github.com/louim-lbs/PartyPair (docs/PROTOCOL.md)
- https://github.com/magdesign/JBL_Partybox

Speaker models differ. Test volume first, at a low level.
- Equalizer uses the 3-band message. Some newer models use another format and may ignore it.
- DJ sounds and colours may not work on every model.
- Stereo link needs two speakers already paired in stereo once with the official app.
- Two speakers at once depends on your phone and models.
- "Not reported" means the speaker did not send that value.

## Internet use

The live map (OpenStreetMap) and outside temperature (Open-Meteo) are off until you turn them on. Nothing else uses the internet.
