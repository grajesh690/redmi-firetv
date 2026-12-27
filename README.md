# Redmi Fire TV: debloat and Clean Home

Scripts and a small ad-free launcher for a Redmi Fire TV (model AFTMV00, Fire OS 7.7, 1 GB RAM). Everything works over ADB, without root, and can be undone.

Tested on one TV only. Package names and behaviour may differ on other models and Fire OS versions.

## Debloat

`packages.txt` lists the packages to disable. To disable them:

```bash
adb connect <tv-ip>:5555
while read -r p; do adb -s <tv-ip>:5555 shell pm disable-user --user 0 "$p" </dev/null; done < packages.txt
```

Check the list first. It includes Spotify, the Silk browser, Amazon Kids and Amazon Photos, which you may use.

On the test TV, `com.amazon.ftvads.deeplinking` stayed on because Fire OS protects it.

Don't disable Alexa (`com.amazon.vizzini`). Fire OS turns it back on at restart, and the [dumbtv](https://github.com/humblemuzzu/dumbtv) project reports that disabling it can leave an "Unable to Detect Your Remote" message on screen that can't be dismissed.

Optional settings used on the test TV:

```bash
adb shell settings put global window_animation_scale 0.5
adb shell settings put global transition_animation_scale 0.5
adb shell settings put global animator_duration_scale 0.5
adb shell settings put secure screensaver_enabled 0
```

With the screensaver off, the TV sleeps after 5 idle minutes.

### Limit idle apps

**Not yet tested on a TV.** `./limit-apps.sh <tv-ip>` keeps up to 8 idle apps in memory instead of 32. This frees memory, but apps you used recently may reopen more slowly. Add a number to try another limit, for example `./limit-apps.sh <tv-ip> 12`.

### Block Fire OS updates

**Not yet tested on a TV.** An update could undo the debloat or break Clean Home. Blocking updates also blocks security fixes, so turn off ADB when you don't need it.

1. On your router, block the servers in `update-servers.txt` by DNS or domain name. This is the part that stops updates. Unblock them before a factory reset, because setup may need them.
2. Run `./block-updates.sh <tv-ip>`. It turns off the updater packages Fire OS allows, then checks whether the TV can still find each server. It only recognises DNS blocking.

Amazon can change its update servers, so run the script again from time to time.

### Undo

To undo all of the above, run `./undo.sh <tv-ip>` and restart the TV. Remove the router block separately.

## Clean Home

`launcher/` is a launcher with a clock, app tiles and a short settings menu. It has no ads, libraries, permissions or internet access.

![Clean Home on the TV, with a clock and a grid of app tiles](screenshots/home.png)

| Settings menu | Hold OK on a tile |
|---|---|
| ![Settings menu with Network, Apps, Bluetooth, Device and All settings](screenshots/settings.png) | ![Tile menu with Move to front, Move left, Move right and Hide](screenshots/tile-menu.png) |

The screenshots show version 1.0. Version 1.2 adds a white ring around the selected tile, side menus in the same style, and small Settings and Fire TV buttons at the top right. Only the selected app shows its name. **Version 1.2 is not yet tested on a TV.**

- Hold OK on a tile to move or hide it.
- The Home button uses an accessibility service. It only receives events from Amazon's home screen and can't read screen content.
- In version 1.0, Amazon's home screen shows for about 2 to 3 seconds before Clean Home opens. Since version 1.1, it is hidden behind a plain background for up to 3 seconds while Clean Home loads.
- HDMI inputs and the display and sound settings are only available through **Settings > Display, sound, inputs…**, because Fire OS restricts them to Amazon apps.

### Build

Needs macOS and Java (built with Java 21). Download these from Google and unpack them:

- [platform-34-ext7_r03.zip](https://dl.google.com/android/repository/platform-34-ext7_r03.zip) into `launcher/sdk/platform/`
- [build-tools_r34-macosx.zip](https://dl.google.com/android/repository/build-tools_r34-macosx.zip) into `launcher/sdk/build-tools/`

Using them means accepting the [Android SDK licence](https://developer.android.com/studio/terms). Then run:

```bash
./launcher/build.sh
```

Builds are signed with `launcher/signing.keystore`, which is included so that updates install over the existing app. Before making this repo public, or if you are building your own copy, delete that file and the build will create a new key. An app signed with a new key only installs after the old one is removed.

### Install

This replaces any other accessibility services that are turned on.

```bash
adb install -r launcher/clean-home.apk
adb shell settings put secure enabled_accessibility_services local.cleanhome/local.cleanhome.HomeService
adb shell settings put secure accessibility_enabled 1
```

To remove it, run `./launcher/remove-launcher.sh <tv-ip>`. This also turns off all accessibility services.

---

Menu icons are from Google's [Material Icons](https://github.com/google/material-design-icons) (Apache 2.0). Not affiliated with Amazon or Xiaomi.
