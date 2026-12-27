<div align="center">

# Clean Home for Fire TV

**A fast, ad-free home screen for a Redmi Fire TV, with scripts to debloat it and block updates.**

No root · No ads · No app permissions · Can be undone

[Clean Home](#clean-home) · [Debloat](#debloat) · [Block updates](#block-updates) · [Undo](#undo) · [Build](#build)

<table>
  <tr>
    <th>Before: Amazon</th>
    <th>After: Clean Home</th>
  </tr>
  <tr>
    <td><img src="screenshots/before-amazon-home.png" width="360" alt="Amazon's Fire TV home screen, with an ad filling most of the screen and a small row of apps at the bottom"></td>
    <td><img src="screenshots/home.png" width="360" alt="Clean Home with a clock and app tiles, and no ads"></td>
  </tr>
</table>

</div>

> [!NOTE]
> Tested on one TV only: model AFTMV00, Fire OS 7.7.1.8, 1 GB RAM. Package names and behaviour may differ on other models and versions.

## What's inside

| | What it does | Tested on the TV |
|---|---|---|
| **[Clean Home](#clean-home)** | Replaces Amazon's home screen with a clock and your apps | Yes |
| **[Debloat](#debloat)** | Turns off preinstalled apps and services you may not need | Yes |
| **[Block updates](#block-updates)** | Stops Fire OS updating itself, using NextDNS | Yes |
| **[Limit idle apps](#limit-idle-apps)** | Keeps fewer unused apps in memory | Not yet |

You need a computer with `adb`, and **ADB debugging** turned on under **Settings > Device & Software > Developer options**. In the commands below, replace `<tv-ip>` with your TV's address. Connect first:

```bash
adb connect <tv-ip>:5555
```

> [!IMPORTANT]
> Turn ADB debugging off again when you finish.

## Clean Home

<div align="center">

<p><img src="screenshots/home.png" width="860" alt="Clean Home on the TV: a clock, Settings and Fire TV buttons, and app tiles with a white ring around the selected one"></p>

<table>
  <tr>
    <th>Settings menu</th>
    <th>Hold OK on a tile</th>
  </tr>
  <tr>
    <td><img src="screenshots/settings.png" width="360" alt="Settings side menu with Network, Apps, Remotes &amp; Bluetooth, Device &amp; Software, and Display, sound, inputs"></td>
    <td><img src="screenshots/tile-menu.png" width="360" alt="Side menu for the Netflix tile with Move right and Hide"></td>
  </tr>
</table>

</div>

- **Just your apps.** A clock, app tiles, and small Settings and Fire TV buttons.
- **Yours to arrange.** Hold OK on a tile to move or hide it.
- **Quick.** About 0.7 seconds from pressing Home in an app, measured from YouTube and the Appstore.
- **Private.** No ads, libraries, permissions or internet access.

### Install

[Build the app](#build) first.

> [!WARNING]
> These commands replace any other accessibility services that are turned on.

```bash
adb install -r launcher/clean-home.apk
adb shell settings put secure enabled_accessibility_services local.cleanhome/local.cleanhome.HomeService
adb shell settings put secure accessibility_enabled 1
```

To remove it, run `./launcher/remove-launcher.sh <tv-ip>`. This also turns off all accessibility services.

<details>
<summary><b>How the Home button works, and its limits</b></summary>

- Clean Home uses an accessibility service. It only receives events from Amazon's home screen and can't read screen content.
- Amazon's home screen opens first and Clean Home replaces it. In 4 test presses, Amazon's screen did not show. It can take longer just after a restart, while the TV is busy.
- After you open Amazon's screen with the **Fire TV** button, Home stays there. Open any app and press Home to return.
- HDMI inputs and the display and sound settings are only available through **Settings > Display, sound, inputs…**, because Fire OS restricts them to Amazon apps.

</details>

<details>
<summary><b>Version history</b></summary>

| Version | What changed |
|---|---|
| **1.3** | Same look as 1.2, and opens straight away. This is the version in the screenshots. |
| 1.2 | New look: white ring, side menus and top buttons. Withdrawn, because Amazon's screen showed briefly. |
| 1.0 | First version, shown below. |

<img src="screenshots/clean-home-1.0.png" width="600" alt="Clean Home 1.0 with a clock, app tiles, and Settings and Fire TV tiles at the bottom">

</details>

## Debloat

Check [`packages.txt`](packages.txt) first. It includes Spotify, the Silk browser, Amazon Kids and Amazon Photos, which you may use. Then turn the packages off:

```bash
while read -r p; do adb -s <tv-ip>:5555 shell pm disable-user --user 0 "$p" </dev/null; done < packages.txt
```

> [!WARNING]
> Don't disable Alexa (`com.amazon.vizzini`). Fire OS turns it back on at restart, and the [dumbtv](https://github.com/humblemuzzu/dumbtv) project reports that disabling it can leave an "Unable to Detect Your Remote" message that can't be dismissed.

On the test TV, `com.amazon.ftvads.deeplinking` stayed on because Fire OS protects it.

<details>
<summary><b>Optional: faster animations and no screensaver</b></summary>

```bash
adb shell settings put global window_animation_scale 0.5
adb shell settings put global transition_animation_scale 0.5
adb shell settings put global animator_duration_scale 0.5
adb shell settings put secure screensaver_enabled 0
```

With the screensaver off, the TV sleeps after 5 idle minutes.

</details>

## Block updates

An update could undo the debloat or break Clean Home. This uses a free [NextDNS](https://nextdns.io) profile on the TV only, and it still worked after a restart.

**1. Add both addresses to the NextDNS Denylist**

```text
softwareupdates.amazon.com
updates.amazon.com
```

**2. Point the TV at your profile**

```bash
adb shell settings put global private_dns_specifier <id>.dns.nextdns.io
adb shell settings put global private_dns_mode hostname
```

**3. Turn off the forced updater and check the block**

```bash
./block-updates.sh <tv-ip>
```

> [!CAUTION]
> This blocks security fixes too. Let an update through now and then by switching the two Denylist entries off.

<details>
<summary><b>Troubleshooting</b></summary>

- **The TV says "No internet":** check NextDNS first.
- **Some servers show as open, and the script says updates are not fully blocked:** it also lists shared download servers, which are not on the Denylist. Check that the two addresses above show as blocked.
- **`distro-download.amazon.com` always shows as blocked:** it has no address anywhere.
- **Only the forced updater turns off:** Fire OS protects the main one.
- **Blocking on the router instead:** this can work if the router blocks by DNS. The website filters on an Airtel Sercomm AOT-4221SR did not.
- **Later on:** Amazon can change its update servers, so run the script again from time to time.

</details>

## Limit idle apps

**Not yet tested on a TV.** This keeps up to 8 idle apps in memory instead of 32. It frees memory, but apps you used recently may reopen more slowly.

```bash
./limit-apps.sh <tv-ip>
```

Add a number to try another limit, for example `./limit-apps.sh <tv-ip> 12`.

## Undo

This undoes the debloat, the optional settings, the update block and the app limit. Restart the TV afterwards.

```bash
./undo.sh <tv-ip>
```

It doesn't remove Clean Home. See [Install](#install) for that.

## Build

Needs macOS and Java (built with Java 21).

1. Download these from Google and unpack them. Using them means accepting the [Android SDK licence](https://developer.android.com/studio/terms).

   | Download | Unpack into |
   |---|---|
   | [platform-34-ext7_r03.zip](https://dl.google.com/android/repository/platform-34-ext7_r03.zip) | `launcher/sdk/platform/` |
   | [build-tools_r34-macosx.zip](https://dl.google.com/android/repository/build-tools_r34-macosx.zip) | `launcher/sdk/build-tools/` |

2. Build the app:

   ```bash
   ./launcher/build.sh
   ```

> [!WARNING]
> Builds are signed with `launcher/signing.keystore`, which is included so that updates install over the existing app. If you are building your own copy, delete that file and the build will create a new key. Before making this repo public, replace the key and remove it from the git history. An app signed with a new key only installs after the old one is removed.

---

<div align="center">
<sub>Menu icons are from Google's <a href="https://github.com/google/material-design-icons">Material Icons</a> (Apache 2.0). Not affiliated with Amazon or Xiaomi.</sub>
</div>
