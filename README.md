<p align="center">
  <img src="metadata/en-US/images/icon.png" alt="BetterBlockerDNS icon" width="96" height="96">
</p>

<h1 align="center">BetterBlockerDNS (BBDNS)</h1>

<p align="center">
  <b>A free, open-source DNS ad blocker for Android.</b><br>
  Blocks ads, trackers, malware, phishing and unwanted content in every app, through a local VPN.<br>
  No root, no account, no analytics.
</p>

<p align="center">
  <a href="https://github.com/buzzqw/BetterBlockerDNS/releases/latest"><img src="https://img.shields.io/github/v/release/buzzqw/BetterBlockerDNS?label=release" alt="Latest release"></a>
  <a href="https://github.com/buzzqw/BetterBlockerDNS/actions/workflows/build.yml"><img src="https://github.com/buzzqw/BetterBlockerDNS/actions/workflows/build.yml/badge.svg" alt="Build status"></a>
  <a href="https://www.gnu.org/licenses/gpl-3.0.html"><img src="https://img.shields.io/badge/license-GPL--3.0-blue" alt="License: GPL-3.0"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0+">
  <a href="https://ko-fi.com/buzzqw"><img src="https://img.shields.io/badge/Ko--fi-Support%20BBDNS-FF5E5B?logo=ko-fi&logoColor=white" alt="Ko-fi"></a>
  <a href="https://www.paypal.com/donate/?business=azanzani%40gmail.com&item_name=BetterBlockerDNS"><img src="https://img.shields.io/badge/PayPal-Donate-00457C?logo=paypal&logoColor=white" alt="PayPal"></a>
</p>

<p align="center">
  <img src="metadata/en-US/images/featureGraphic.png" alt="BetterBlockerDNS — DNS ad blocking, no root" width="800">
</p>

BBDNS is easy enough for everyday use: pick a protection profile and turn it on.
Anyone who wants more can tune every list, rule, resolver and app.

> [!TIP]
> **Help bring BBDNS to Google Play.** Google requires a closed test with at
> least 12 testers for 14 days before an app can be published. It takes two
> minutes: join the [bbdns-testers group](https://groups.google.com/g/bbdns-testers),
> then install the app from the [Play testing page](https://play.google.com/apps/testing/com.buzzqw.bbdns).
> Details in [Become a tester](#become-a-tester).

**Contents:**
[Install](#install) ·
[Getting started](#getting-started) ·
[Features](#features) ·
[How it works](#how-it-works) ·
[Privacy](#privacy-and-permissions) ·
[Battery](#performance-and-battery-life) ·
[Troubleshooting](#troubleshooting) ·
[Build](#building-from-source) ·
[Contributing](#contributing) ·
[Security](SECURITY.md) ·
[Accessibility](ACCESSIBILITY.md)

---

## Screenshots

<p align="center">
  <img src="metadata/en-US/images/phoneScreenshots/1.png" alt="Home dashboard with protection active" width="30%">
  <img src="metadata/en-US/images/phoneScreenshots/2.png" alt="Blocklists and protection presets" width="30%">
  <img src="metadata/en-US/images/phoneScreenshots/3.png" alt="Protection profiles" width="30%">
</p>
<p align="center">
  <img src="metadata/en-US/images/phoneScreenshots/4.png" alt="DNS resolver and DNS over HTTPS" width="30%">
  <img src="metadata/en-US/images/phoneScreenshots/5.png" alt="DNS server list" width="30%">
  <img src="metadata/en-US/images/phoneScreenshots/6.png" alt="Settings" width="30%">
</p>

---

## Install

Download `BetterBlockerDNS-<version>.apk` from the
[latest release](https://github.com/buzzqw/BetterBlockerDNS/releases/latest)
and open it on your phone (Android 7.0 or newer). Allow installing from your
browser or file manager when Android asks.

Official APKs are built by GitHub Actions from the tagged source and signed
with the project key. Updates install over the previous version and keep your
settings.

A Google Play version is coming soon. Every release is already published on
the Play closed test, with the same version as GitHub: installing from the
store also stops Android from asking to scan the APK at every update.

### Become a tester

Before an app can be published, Google Play requires a closed test with at
least 12 testers for 14 days. You can help:

1. Join the [bbdns-testers group](https://groups.google.com/g/bbdns-testers)
   with your Google account.
2. On your phone, open
   [play.google.com/apps/testing/com.buzzqw.bbdns](https://play.google.com/apps/testing/com.buzzqw.bbdns)
   with the same account, accept the invitation and install BBDNS from Play.
3. Keep the app installed for at least 14 days.

The Play build is signed with the same key as the GitHub releases, so it
installs over an existing APK without losing your settings. Bugs and
suggestions go to the [issue tracker](https://github.com/buzzqw/BetterBlockerDNS/issues).

## Getting started

1. **Open BBDNS and tap the power button.** Android asks to allow a VPN
   connection: accept it. The VPN is local and your traffic never leaves the
   phone through a BBDNS server, because there is none.
2. **Choose a protection profile.** *Pro* is recommended. *Essential* and
   *Balanced* break fewer sites; *Aggressive* and *Maximum* block more.
3. **Keep protection always on.** Open the tip on the home screen to enable
   *Always-on VPN* and remove the battery restrictions for BBDNS. Otherwise
   some phones (Xiaomi, Samsung, Huawei, OnePlus…) stop it in the background.
4. **If a site or app stops working,** open *Recently blocked* on the home
   screen, tap the domain and allow it. You can undo it from the message that
   appears at the bottom.

---

## Features

### Blocking
- **Native [HaGeZi](https://github.com/hagezi/dns-blocklists) catalogue**:
  - Multi LIGHT, NORMAL, PRO, PRO mini, PRO++, PRO++ mini, ULTIMATE, ULTIMATE mini;
  - Threat Intelligence Feeds (full, medium, mini);
  - Fake, Pop-Up Ads, DynDNS, Badware Hoster, Most Abused TLDs;
  - DoH / VPN / Tor / Proxy Bypass, URL Shortener, Anti-Piracy;
  - Native Trackers (Apple, Samsung, Xiaomi, TikTok);
  - No Safesearch, NSFW, Gambling, Social Networks.
- **Native [StevenBlack](https://github.com/StevenBlack/hosts) catalogue**:
  the unified hosts file plus the fakenews, gambling, porn and social
  extensions.
- **One-tap protection profiles**: Essential, Balanced, Pro (recommended),
  Aggressive and Maximum. From Balanced upwards a profile also enables the
  AdGuard DNS filter and StevenBlack Unified, and a profile only manages the
  Multi/TIF group plus that filter, so your other lists are kept.
- **Compatibility allowlist** for banking, payments, public administration,
  app stores, push notifications and captive portals. Rules also cover
  subdomains: `paypal.com` includes `www.paypal.com`.
- **Extra ads list**: an optional list bundled with the app that adds mobile
  ad networks and measurement endpoints missing from the default tiers. It
  does not remove YouTube video ads, which share their servers with the
  videos.
- **Custom lists and rules**: hosts, ABP, DNSMasq, wildcard, regex and plain
  domains, plus your own allow and block rules. ABP/uBlock lists work for their
  hostname rules (`||ads.example.com^`): element hiding, scriptlets and path
  filters are skipped because DNS cannot see them.
- **AI Shield (optional, experimental)**: a second check for domains that no
  list or rule covers. It blocks the ones that look like ads, trackers or
  phishing. It is off by default: turn it on in *Settings → Behavior*, where
  you also download its small model (about 270 KB) and choose the sensitivity.
  Domains are checked on the phone, and your allow rules always win.
- **Automatic list updates**, every 6 hours to once a week.

### DNS
- **DNS over HTTPS (RFC 8484)** with a built-in catalogue: Cloudflare
  (standard, security, family), Google, Quad9 (standard, unsecured, ECS),
  AdGuard (standard, family), DNS.SB, Control D (standard, malware, ads,
  family), DNSBunker, DNS4EU (unfiltered, protective, child, no ads,
  child + no ads), or your own endpoint.
- **Plain DNS resolvers**: Google, Cloudflare, Quad9, AdGuard, OpenDNS,
  CleanBrowsing, DNS.SB, Control D, DNS4EU and Yandex, in their standard and
  filtered variants, or your own servers.
- **DNS bypass protection**: optionally closes DNS-over-TLS and the known
  DNS-over-HTTPS endpoints, so browsers and apps cannot resolve names outside
  the filter. Android Private DNS stays off.
- **SafeSearch**: optionally answers Google, Bing and YouTube with the
  addresses that force SafeSearch and YouTube restricted mode. It is a DNS
  redirect: no certificate, no traffic decryption.
- **CNAME cloaking**: a site cannot smuggle a tracker in through its own name.
  When the answer to an allowed domain points to a blocked one, the answer is
  blocked too and the log says so (with DoH, which is what lets the app read
  the answer).
- **Notice page for blocked sites**: optionally answers a blocked site with a
  page on the phone that names the list that blocked it and can let it through
  for ten minutes. Plain HTTP only, no certificate, nothing decrypted.

### Control
- **Per-app rules**: block Wi-Fi or mobile data for a single app, let an app
  bypass the VPN, or skip only its DNS filtering.
- **Quick exclusions** for banking apps, system apps and Google services.
- **Block when the screen is off**, separately for Wi-Fi and mobile data.
- **Pause** protection for 15 minutes or more from the home screen, the
  notification or an automation app.
- **Logs and statistics**: block rate, top blocked domains and apps, which
  blocklists caused the blocks and their share, 30-day history, and "why was
  this blocked?" for any domain. Touch and hold a domain in the log to select
  several and allow or block them together. Turn on *Detailed logs*
  for full hostnames, ports and endpoints.

### Everyday use
- **Quick Settings tile** and **home screen widget** to see the status and
  start, stop or resume protection with one tap.
- **Automation intents** for Tasker, MacroDroid, Home Assistant or `adb`; see
  [Automation](docs/AUTOMATION.md).
- **App lock** with password, pattern or fingerprint, backup and restore, Material 3
  theming with dynamic colours and AMOLED black.
- **Languages**: English, Italian, German, Spanish, French, Brazilian
  Portuguese and Simplified Chinese.

---

## How it works

BBDNS creates a **local VPN** on the phone. Android sends all traffic through
it, and the packet engine (written in C, from NetGuard) handles it on the
device:

1. **DNS queries** are checked against the enabled lists and your rules, then
   by AI Shield if you turned it on. A
   blocked domain gets an empty answer, so the app never connects to it — or,
   if *Notice page* is on, an address that leads to a page on the phone that
   explains the block. An allowed query goes to the resolver you chose, over
   HTTPS when DoH is on; the aliases in that answer are checked as well, so a
   tracker hidden behind a CNAME is still blocked.
2. **New connections** are checked against the per-app, IP and screen-off
   rules. Packets of an accepted connection then pass straight through.
3. **When a rule changes**, the open connections are closed, so the new rule
   applies immediately.

Only one VPN can be active on Android at a time: BBDNS cannot run together
with another VPN app.

## Privacy and permissions

- Filtering happens **on the phone**. BBDNS has no servers, accounts, ads,
  analytics or crash reporting.
- The network requests BBDNS makes itself are **DNS queries** to the resolver
  you choose, **list downloads** from the sources you enable, the **AI Shield
  model** from GitHub only when you ask for it, and a **version check** against GitHub Releases when you open the app (at most once a day).
  The version check sends nothing but the request itself: no account, no identifier, no
  domain and no phone data.
- Logs and statistics stay on the device; you can turn logs off or clear them.

| Permission | Why |
|---|---|
| VPN (asked by Android) | filter traffic on the device |
| Internet, network state | forward DNS and traffic, download lists, detect Wi-Fi/mobile |
| Query all packages | show your apps for per-app rules |
| Foreground service, notifications | keep protection running and show its status |
| Start at boot | restart protection after a reboot |
| Biometric | optional app lock |

The full privacy policy, including what leaves the phone and what never does,
is in [PRIVACY.md](PRIVACY.md).

---

## Performance and battery life

Always-on protection must not drain the battery, so every layer is optimised:

- **Native packet engine.** The data path runs in C. Only DNS queries and the
  first packet of each new TCP or UDP connection reach the Kotlin rule engine.
  Streaming, calls, games and QUIC traffic are forwarded without a JNI call per
  packet.
- **One lookup per connection.** The app that owns a connection is resolved
  once and cached. Non-DNS traffic is recorded once per destination every few
  minutes, in batched database writes, and the destination name is never looked
  up on the network.
- **Compact blocklist index.** Lists are compiled into 64-bit hash sets, suffix
  sets, TLD sets and pre-compiled regexes. Millions of rules fit in little
  memory and each lookup is instant. Unchanged lists are not reloaded.
- **Quiet with the screen off.** The protection and speed notifications stop
  refreshing, and the home screen stops sampling CPU, battery and history in
  the background.
- **DNS over HTTPS cache.** Answers are reused for 60 seconds and connections
  are kept alive, so repeated queries avoid a new TLS handshake. After a
  Wi-Fi/mobile switch the old connection is dropped at once, so queries do not
  wait for it to time out.
- **Light logging.** Release builds write only warnings and errors to the
  system log.

The home screen can show live CPU and battery usage, so you can check the real
cost of protection at any time.

---

## Troubleshooting

**A site or app does not work.** Allow the blocked domain from *Recently
blocked* on the home screen, or from the log. *Why was this blocked?* shows
the list that blocked it. A less aggressive profile also helps. If AI Shield
blocked it, allow the domain or choose the *Safe* sensitivity.

**Protection turns off by itself.** Some phones stop background apps even
while charging (Xiaomi, Samsung, Huawei, OnePlus…). BBDNS checks every 30
minutes, or every 15 while its battery use is restricted, and restarts protection, but Android refuses that restart while the app
is battery-restricted: in that case a *Protection is off* notification appears,
with buttons that open the battery and *Always-on VPN* settings. Enable
*Always-on VPN* for BBDNS and remove its battery restrictions (on Xiaomi also
allow *Autostart*); see [dontkillmyapp.com](https://dontkillmyapp.com) for your
phone brand.

**Ads still appear.** Turn off *Private DNS* in Android settings and the
*Secure DNS* option inside Chrome, Brave or Firefox: both resolve names without
asking BBDNS. Then check whether the ad comes from a host DNS can block at all.

**YouTube ads are never blocked.** YouTube plays pre-roll and mid-roll ads
from the same servers used for the videos, and the ads inside the app are
delivered in the same responses as the video metadata. A DNS filter cannot
separate them without breaking playback: the ad and the video come from the same
`*.googlevideo.com` hosts, and which of the two is played is decided by a path in
a request the player cannot work without. BBDNS does not install a local
certificate to read HTTPS traffic, which is the only way to remove them, so the
*Extra ads* list only adds third-party ad networks and tracking endpoints; it
does not change what YouTube shows.

To watch YouTube without ads, use the browser or a client instead of the app:

- open YouTube in **Firefox for Android with uBlock Origin**, and put `youtube.com`
  in the extension's allow list: uBlock Origin then skips YouTube and an
  extension such as *Improve YouTube* or *Control Panel for YouTube* removes the
  ads inside the page;
- or use a client that does not play ads, such as NewPipe, LibreTube, SmartTube
  (TV) or a patched YouTube app.

**"Another VPN took over."** Android allows only one VPN. Turn BBDNS back on
when you are done with the other VPN.

**Banking or payment app problems.** Keep the compatibility allowlist on, or
use *Quick exclusions → Banking apps*.

---

## Building from source

Requirements: JDK 17 or newer, Android SDK 36 (minSdk 24), Android NDK
27.0.12077973 and CMake 3.22.1. On Debian or Ubuntu,
`scripts/setup_android_sdk.sh` installs all of them.

```bash
./gradlew :app:assembleDebug     # debug APK
./gradlew :app:assembleRelease   # release APK (debug-signed without a keystore)
./gradlew :app:bundleRelease     # app bundle for Google Play
./gradlew :app:lintDebug         # lint
```

The APK is written to `app/build/outputs/apk/`. Release signing reads
`BBDNS_KEYSTORE`, `BBDNS_KEYSTORE_PASSWORD`, `BBDNS_KEY_ALIAS` and
`BBDNS_KEY_PASSWORD` from the environment; without them the build falls back
to debug signing, which is what F-Droid and other external builders use.

### Continuous integration and releases

- Every commit is built by the **Build** workflow. Its APK is for verification
  only and is never published.
- The version lives in `version.properties`. To release, run
  `./gradlew bumpVersion`, add the notes to `CHANGELOG.md`, commit, and push a
  tag such as `v1.0.34`.
- The **Release** workflow then builds the APK and the app bundle signed with
  the project key, checks the signing certificate and the version, and
  publishes the GitHub release with both files and the notes of that version.
  The same bundle is uploaded to the Google Play testing tracks.
- Once the release is published, `scripts/email_release_link.sh` emails the
  maintainer the link to it and its notes, without attachments.
- `scripts/build_release.sh` builds the same signed package locally, only when
  it is needed for tests, and emails it as a ZIP. It reads the signing
  settings from `~/.config/bbdns/release.env`. Keep the keystore outside the
  repository and back it up.
- Google Play accepts app bundles only: `scripts/build_play_bundle.sh` builds
  one signed with the same key, and [`docs/PLAY.md`](docs/PLAY.md) lists the
  console steps, the declarations and the store listing.
  `scripts/upload_play_bundle.sh` uploads that bundle to a track through the
  Play Developer API once the service account is configured.

### Project structure

```
app/src/main/
├── assets/blocklists/    # lists bundled inside the APK
├── cpp/                  # native packet engine (sessions, TCP/UDP/ICMP)
└── java/com/buzzqw/bbdns/
    ├── core/             # logging, utilities, constants
    ├── data/             # database, cache, repositories, services
    ├── domain/           # models, use cases, managers
    ├── presentation/     # Compose UI, navigation, ViewModels
    │   └── screens/settings/subSettings/dns/
    │       ├── hosts/    # blocklist parser and rule database
    │       └── lists/    # catalogues, profiles, allowlist, bundled lists
    └── service/          # VPN, firewall rules, tile, widget, notifications
```

---

## Contributing

- **Bugs and ideas:** open an [issue](https://github.com/buzzqw/BetterBlockerDNS/issues/new/choose)
  with your Android version, phone model and BBDNS version.
- **Translations:** strings live in `app/src/main/res/values-<language>/strings.xml`.
  Corrections and new languages are welcome as pull requests.
- **Code:** keep the build and `./gradlew :app:lintDebug` free of errors, and
  add a user-facing entry to `CHANGELOG.md`.

## Security

Found a security issue? **Do not open a public issue.** Report it privately via
[GitHub Security Advisories](https://github.com/buzzqw/BetterBlockerDNS/security/advisories/new)
or email **azanzani@gmail.com** with `[BBDNS SECURITY]` in the subject. See
[SECURITY.md](.github/SECURITY.md) for the supported versions, scope and
coordinated-disclosure policy.

## Support the project

BBDNS is free and has no paywall. If it is useful to you, you can support
development:

- **PayPal**: [Donate with PayPal](https://www.paypal.com/donate/?business=azanzani%40gmail.com&item_name=BetterBlockerDNS)
- **Ko-fi**: [ko-fi.com/buzzqw](https://ko-fi.com/buzzqw)

## License

BBDNS is distributed under the **GNU General Public License v3.0**. The native
packet engine derives from [NetGuard](https://github.com/M66B/NetGuard) by
Marcel Bokhorst. AI Shield is ported from
[BlockAds](https://github.com/pass-with-high-score/blockads-android) (GPL-3.0)
and downloads the [blockads-ai](https://github.com/pass-with-high-score/blockads-ai)
model (MIT). The copyright notices of the original authors are kept in
the source files. The HaGeZi and StevenBlack lists keep their own licenses and
attribution requirements.

- GPLv3: <https://www.gnu.org/licenses/gpl-3.0.html>
- HaGeZi DNS Blocklists: <https://github.com/hagezi/dns-blocklists>
- StevenBlack hosts: <https://github.com/StevenBlack/hosts>
