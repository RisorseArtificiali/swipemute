<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.risorseartificiali.swipemute"><img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" width="240"/></a>
</p>

<p align="center">
  <a href="#how-this-project-is-built"><img alt="AI-assisted, human-owned development" src="docs/badges/ai-assisted.svg"/></a>
</p>

# SwipeMute

Android app that mutes your microphone in meetings when you swipe the volume down on your Bluetooth earbuds, and unmutes it when you swipe up. Licensed under GPL-3.0-or-later.

<p>
  <img src="docs/screenshots/main.png" width="300" alt="SwipeMute's main screen: the microphone state, waiting for a call, and the switches for listening, the floating bubble and the meeting's mute button">
  <img src="docs/screenshots/guide.png" width="300" alt="The swipe guide and the recent activity log">
</p>

## How a swipe mutes you

A swipe down on the earbuds during an internet call (Meet, Teams, WhatsApp and the like) mutes you, a swipe up unmutes you, and tapping the floating bubble switches between the two. Swipes do nothing during a regular phone call. SwipeMute mutes you in one of two ways.

### In-app mute: supported meeting apps only

SwipeMute presses the meeting app's own microphone button, as if you had tapped it. The meeting app shows you as muted, to you and to everyone else in the meeting.

- Supported apps: Google Meet and Microsoft Teams, in the phone's language.
- Teams: SwipeMute uses the Mute button of Teams' call notification, which works with the phone locked too. This needs notification access. Without it, the button on screen is used, as for Meet.
- Meet: SwipeMute presses the microphone button on Meet's call screen through its accessibility service. With the phone locked it turns the screen on for about a second, presses the button and turns the screen off again; the phone stays locked. You can turn this off with the "Wake the screen for Meet" switch.
- With the phone unlocked, the button must be on screen: the meeting is in front and shows its controls.

### System mute: every app

When the in-app mute cannot be used, SwipeMute turns on the phone's system microphone mute. This works with any meeting or call app, so nobody hears you. The meeting app does not know about it: it keeps showing you as unmuted, to you and to the others.

| | In-app mute | System mute |
|---|---|---|
| Apps | Supported meeting apps only (list below) | Any meeting or call app |
| The meeting shows you as muted | Yes, to you and to the others | No, it keeps showing you as unmuted |
| Others hear you | No | No |
| Needs | Notification access (Teams) or the accessibility service (Meet and Teams) | Nothing extra |
| Used | Whenever the meeting's button can be reached | In every other case |

Supported apps for the in-app mute:

| App | Package | Button labels |
|---|---|---|
| Google Meet | `com.google.android.apps.tachyon` | Read from the app in the phone's language |
| Microsoft Teams | `com.microsoft.teams` | Read from the app in the phone's language |

The list lives in `app/src/main/res/raw/meeting_apps.txt`.

Meet hides its controls a few seconds after you last touch the screen, and its microphone button disappears with them. So with the phone unlocked and lying still during a Meet call, the system mute is the normal case; locking the phone lets SwipeMute wake the screen and press the button. SwipeMute deliberately does not tap the screen on its own to bring the controls back.

An unmute always lifts every mute SwipeMute set. If the meeting's own mute cannot be reached (meeting not on screen, no notification button), SwipeMute shows a "still muted in the meeting" notification and lifts the mute as soon as the meeting's call screen is back. At the end of a call SwipeMute lifts its own mutes.

## Requirements

- Android 12 or later.
- Bluetooth earbuds that change the call volume when you swipe on them. Tested with Huawei FreeBuds Pro 4 on a realme phone with Android 16.

## Install

Download the APK from the [latest release](https://github.com/RisorseArtificiali/swipemute/releases/latest) and open it on the phone, or install it with `adb install`. Each release also lists the APK's SHA-256 checksum. The `.aab` file next to it is the bundle for Google Play, which a phone cannot install.

Releases are signed with this certificate. To check an APK, run `apksigner verify --print-certs` on it and look for this SHA-256 digest. Older build-tools print it after `Signer #1 certificate SHA-256 digest:`, version 37 after `V3.0 Signer: certificate SHA-256 digest:`.

```
1ae994f3b15d430a71573b2b3555b59c3620d6075a622118bd943030cd29a35d
```

Android installs an update only if it carries the same signature as the installed app. A build you made yourself is signed with your own debug key, so uninstall it before installing a release, and the other way round.

## Build from source

Build with JDK 21 and the Android SDK:

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`./gradlew testDebugUnitTest` runs the unit tests. The libraries the app uses and their licenses are in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

## Setup

SwipeMute asks for each permission when you turn on the feature that needs it:

- Nearby devices, when you turn on "Listen for gestures": required, SwipeMute cannot follow the call without it. Notifications are asked at the same time, for the listening notification and the "still muted in the meeting" notice.
- Display over other apps, when you turn on the floating bubble: optional. Without it the microphone state shows only in the notification.
- Notification access, from the "Mute Teams from its call notification" card: optional. It lets a swipe use Teams' own Mute button, also with the phone locked.
- The accessibility service "SwipeMute: meeting mute button": optional. The app first shows what the service reads and asks you to agree, then opens the accessibility settings. A service turned on straight from the settings stays inactive until you agree in the app. Without it and without notification access, SwipeMute uses the system mute, and the meeting keeps showing you as unmuted.

## Privacy

- SwipeMute has no internet permission and no network code: nothing leaves the phone unless you share the event log yourself.
- Its event log stays in the app's private storage and holds only times, volume values, call states and mute results, never what is on screen.
- Backup and device transfer are off for its data.
- The accessibility service receives events only from Meet and Teams. It ignores other apps' windows: it checks which app each one belongs to and keeps nothing from them.

The full privacy policy is in [PRIVACY.md](PRIVACY.md).

## Known limits

- The earbud swipe and the phone's volume keys reach Android as the same volume change, so SwipeMute tells them apart as follows:
  - With the screen on and the accessibility service on, SwipeMute sees the key press and ignores the change.
  - With the screen off and the call on the earbuds, Android does not show the key to the service, so a press of volume down mutes you and volume up unmutes you, as a swipe would. The same happens with the screen on when the accessibility service is off.
  - With the call on the phone's speaker or earpiece, no volume change counts as a swipe, so the keys never change the mute.

  Huawei earbuds do tell a swipe from a key on their own private channel, but SwipeMute stays with the standard Bluetooth volume so it works with any earbuds.
- A swipe that cannot move the call volume is not seen: a swipe down with the volume already at its lowest, or up at its highest, changes nothing in Android, so SwipeMute gets no signal. Keep the call volume off the ends.
- In the first minutes after the phone restarts, Android can deliver the volume changes late, because it is still busy with the start-up backlog: in one test, three minutes after a restart, swipes went unanswered for about a minute and a half and arrived after the call had ended. Half an hour after the restart the same sequence worked in real time. A late change is also judged by where the call's audio is when it arrives, not when it happened.
- Android does not say which app changed the volume. Another app installed on the phone can step the call volume during a meeting with earbuds in, and SwipeMute takes that for a swipe and mutes or unmutes you, pressing the meeting's own button when it can. Install only apps you trust; any app can already switch the phone's system microphone mute without SwipeMute.
- Single press, double tap and the other press gestures cannot be used. During a call the FreeBuds Pro 4 send single press and double tap as "hang up" to the phone's call system, and the other presses send nothing to Android.
- Meeting labels are read from Meet and Teams in the phone's language, with English as a fallback. A language set for Meet or Teams alone, or Teams in a work profile, gets the English labels only; with any other label SwipeMute uses the system mute.

## How this project is built

SwipeMute is written with heavy AI assistance and human ownership. A coding agent does most of the writing, and the maintainer coordinates it: deciding what gets built, reviewing every change, and owning the result. The badge at the top of this page says it plainly and links here.
