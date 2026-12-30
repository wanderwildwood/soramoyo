# Sky — Privacy Policy

Version 0.13.14. Last updated 30 December 2026.

## The short version

The developer collects nothing about you. There is no account, no sign-up, no analytics, no advertising and no crash reporting, and no server belonging to the developer that the app talks to. To show the weather, Sky has to say roughly where you are: your position, rounded to about a kilometer, or a town you chose, goes to Open-Meteo for the forecast and to RainViewer for the radar, and, for weather alerts, to the US National Weather Service, which answers only for places in the United States, and, for a place outside them, to KDE's public alert server as well. With Instant alerts on, a subscription for the area around it goes to KDE's alert server, and the phone holds one connection, which carries no position, to Mozilla's push server. If you have a weather station, it is read on your own network, or from Weather Underground if you choose that. Apart from the words of a place search, which go to Open-Meteo, nothing else leaves the phone.

## Where it comes from

Sky began as kRadar, an open-source radar app; the forecast, almanac, station and alert screens were added to it.

## What the app stores, and where

Only what you set: a place you chose and, if you add one, a second place (each its name and its latitude and longitude, rounded to two decimal places), which of the two was shown last, which kind of weather station you have and its address on your network, the units you prefer, whether the weather goes to the lock screen, whether the notification for serious alerts is on, and, if you chose Weather Underground, your station ID and API key. The API key is sealed with AES-GCM under a key held in the phone's keystore, which cannot be taken off the phone; after a reinstall or on a new phone it has to be typed again.

Of the phone's own position, only the last one found is kept, already rounded to two decimal places (about a kilometer), so the lock screen can bring its weather up to date while the app is closed. Each new position replaces it; no history is kept. The forecast, air quality and radar are held in memory while the app is open and are not written to storage. The exception is a small cache for the lock screen and the apps listed below: the temperature, the condition, the day's high and low, and when rain or snow starts or stops, with the wind and gusts, the day's snow, whether heavy snow is falling or due, the time they were fetched, and the place the forecast was for (rounded to two decimals, with its time zone). With Instant alerts on, the phone also keeps what the push connection needs: the push address and the random id Mozilla's push server gave it, the keys that open the messages, and the alert server's id for the subscription with the middle of its box and when it was last renewed. All of it is deleted when the setting is turned off; if the alert server cannot be reached just then, only the subscription's id is kept, until the server confirms it is deleted. For weather alerts, only the alert services' names for the alerts already seen are kept, each with when it runs out, so the same alert is not announced twice (each is forgotten a day after it ends), and, for the last alerts fetched, each one's kind, severity and times, and none of its text.

All of it lives in the app's own private storage on the phone. Uninstalling the app deletes it. There is no cloud copy and no backup held by the developer. The manifest sets `allowBackup="false"`, and its data-extraction rules leave everything (the places, the station, the Weather Underground key and the rest) out of both a cloud backup and a direct transfer to a new phone.

## Permissions, and what each is for

From `app/src/main/AndroidManifest.xml`:

- `INTERNET`: to fetch the forecast, air quality and place search from Open-Meteo, the radar from RainViewer and weather alerts from the National Weather Service and, outside the United States, KDE's public alert server, and to read your weather station if you set one, on your home network or from Weather Underground.
- `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION`: to know where to fetch the forecast for and where to center the radar. Asked for only when you press the button to allow it. Read from Android's own location service, not Google's, and rounded to about a kilometer before anything else in the app sees it. While a place is set in settings, the phone's position is not read at all. Sky does not ask for background location.
- `CHANGE_WIFI_MULTICAST_STATE`: to hear a WeatherFlow Tempest, whose hub broadcasts its readings on the home network (UDP port 50222); Android discards those broadcasts unless an app asks to hear them. Held only while Sky is listening for a Tempest.
- `POST_NOTIFICATIONS`: to show a notification when a serious alert is issued for your place, only while Settings, Notifications for serious alerts, is on.
- `FOREGROUND_SERVICE`, `WAKE_LOCK` and `RECEIVE_BOOT_COMPLETED`: for Instant alerts, only while that setting is on. The connection to the push server is held by a foreground service, which shows a quiet notification for as long as it runs; the phone is kept awake for the moments it takes to connect and to handle a message; and the connection is started again after the phone restarts or Sky is updated. Android's WorkManager uses the same three for the quarter-hourly alert check.

- `ACCESS_NETWORK_STATE`: for Instant alerts, so the connection to the push server waits for a network and connects again when the network changes. WorkManager, which the app is built on, uses it too, to run the alert check only when the phone has a network. It reads nothing about you.

The store also lists `com.wanderwildwood.soramoyo.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` because it reads the APK. AndroidX declares it for its own internal receivers; it is signature-level and namespaced to this app, so nothing else can hold it and it grants no access to anything on the phone.

The app declares no cleartext traffic, so Android refuses plain http for all of it; everything on the internet is asked over https. The one plain-text request Sky ever makes is to your own Ecowitt gateway or Davis WeatherLink Live, which serve plain http and nothing else, at the address you typed. Android's network security config cannot say "any private address", so the app makes that request itself, over a plain socket, and only after checking that the address (and every address a name resolves to) is a private one: 10.x.x.x, 172.16-31.x.x, 192.168.x.x, 169.254.x.x, or the IPv6 equivalents (fc00::/7, fe80::/10). Any other address is refused and nothing is sent. Redirects are not followed. No other plain-text request is made.

Nothing a permission grants access to is sent anywhere, except as described in the next section.

## Who else receives anything

These services receive a request from the app, and see your IP address as any web request does. Nothing is routed through the developer.

Hosts contacted:

- **api.open-meteo.com** (Open-Meteo): the forecast, including its quarter-hour rain forecast for the next two hours, and its current conditions when your station cannot be reached. Sent: your position rounded to about a kilometer, or your chosen place, and the units.
- **air-quality-api.open-meteo.com** (Open-Meteo): air quality and pollen, with each forecast. Sent: the same rounded position.
- **geocoding-api.open-meteo.com** (Open-Meteo): only when you search for a place in settings. Sent: the words you typed and the phone's language.
- **api.rainviewer.com**, and the tile server its response names: the radar. Sent: the same rounded position, in the address of the map tile.
- **api.weather.gov** (US National Weather Service): weather alerts, with each forecast and, while the alert notification is on, about every quarter hour in the background when the phone has a network, at a time Android picks to suit the battery. Sent: the same rounded position, with the app's name and the address of its source repository, which the Weather Service asks callers to give. It answers only for places in the United States; elsewhere Sky asks the next host. When it cannot answer for a place that may be in the United States, Sky keeps what it had until the next check and asks no other host.
- **alerts.kde.org** (KDE's public alert server, which gathers the warnings of national weather, civil-protection, earthquake and tsunami services): alerts for places outside the United States, at the same times. Sent: a box about a kilometer each side of the same rounded position, then the ids of the alerts it named, with the app's name and the address of its source repository. With Instant alerts on, see below. KDE's own [privacy notice](https://invent.kde.org/webapps/foss-public-alert-server/-/wikis/Privacy) covers the server.
- **Instant alerts**, only while that setting is on (off at first):
  - **alerts.kde.org** keeps a subscription: a box about five kilometers each side of the same rounded position, the push address below, and the public keys that let it encrypt messages to this phone and nothing else. It sends a message when an alert is added or changed in that box; Sky then fetches the alerts as above. Sky renews the subscription monthly, makes a new one when the place moves out of the middle of the box, and deletes it when the setting is turned off. The server deletes one not renewed for a year.
  - **push.services.mozilla.com** (Mozilla's push server, the one Firefox uses): Sky holds one connection to it, which is how the messages reach the phone without another app. It knows a random id for the phone and the push address it gave out; the messages pass through it encrypted, and it cannot read them.
- **api.weather.com** (Weather Underground): only if you choose Weather Underground as your station. Sent: your own station ID and API key.
- **Your own Ecowitt gateway or Davis WeatherLink Live**, at the address you enter, over your home network: only if you choose one. A Tempest is not contacted; the app listens for it.

The Almanac (the moon, moonrise and moonset, dawn, dusk and daylight) is worked out on the phone from the same rounded position or your chosen place, and contacts no host.

On the phone, Sky asks Home (`com.wanderwildwood.iori`), when it is installed, whether its dark mode switch is on, and follows it; it hands Home nothing. It also looks whether DuraSpeed, a battery saver some phones have, is installed, to show the reminder about Instant alerts only where it is needed.

To four other apps of the author's, each answered only when it carries that app's own release certificate:

- **Glance** (`com.wanderwildwood.hitome`), the lock-screen app: the weather lines above, and Sky's drawing of the sky, are handed to Glance, to show on the lock screen and, if you choose Glance for it, on KompaktOS's sleep screen, where anyone holding the phone can read them. When the lock screen is looked at and the last forecast is more than half an hour old, Sky fetches a new one from the same hosts, for your chosen place or the phone's rounded position. Settings, The weather on the lock screen, turns it off.
- **Time** (`com.wanderwildwood.tokei`), the alarm clock: with its weather line switched on in Time's own settings, Time can ask Sky for one short line of weather to show on its ringing screen. Sky fetches it the same way, for the same place, and hands it to Time and nothing else.
- **Wander** (`com.wanderwildwood.sanpo`), the author's walking game: it can ask Sky what the sky is doing so the weather in its wood follows the real one. It is handed the sky (clear, fog, rain or snow, and whether rain or snow starts or stops in the next hours), the wind and gusts, the moon's phase and today's moonrise and moonset, the kind of the most significant US weather alert in force (none, heat, winter storm, smoke or other; never its text), whether heavy snow is falling or due, the snow over the next day, and the hemisphere (north, south or tropic; never where). It all comes from what Sky has already fetched, from the last forecast, and nothing is fetched for it alone. If the last forecast is older than half an hour, it is renewed for next time and Wander does without.
- **Log** (`com.wanderwildwood.kuchiki`), the author's game of a fallen redwood: it can ask Sky the same question Wander asks, so the weather at its log follows the real one, and it is handed the same answer, from what Sky has already fetched, on the same terms. Nothing is fetched for it alone.

No analytics, advertising or crash-reporting service is contacted.

In About, "feed the llamas" opens a donation page (square.link), wanderthe.dev opens the author's website and the source link opens its public repository (github.com), in your browser and only when you press them. The app does not fetch either page and learns nothing about whether you went.

No data is sold, rented, or shared for advertising. There is no profiling, no personalization, and no automated decision-making about you.

## Legal basis (EU / EEA and UK)

Processing on the device is carried out for your own purposes and at your own direction. Where the app contacts an outside service, that request is made at your request and is necessary to provide the feature you asked for (Article 6(1)(b) GDPR); that operator is an independent controller for what it then does, under its own policy.

## Children

The app is suitable for all ages and does not knowingly collect anything from anyone, of any age, because the developer does not collect anything.

<!-- shared-about privacy section -->
## Who we are

Sky is made by wander wildwood, an independent developer: one person, not a company. wander wildwood is the data controller for anything the app itself handles, and that is very little. What you put in Sky stays on your phone. The only things that go out are the requests described above: a request for the forecast, air quality and pollen, with your position rounded to about a kilometer or the place you chose, to Open-Meteo, and the words of a place search, too; a request for radar map tiles of that area, to RainViewer; a request for the alerts there, to the US National Weather Service and, for a place outside the US, to KDE's alert server as well; with Instant alerts on, a subscription for an area of about five kilometers around it, to KDE's alert server, and one connection that carries no position, to Mozilla's push server; and, if you chose Weather Underground, your station ID and API key, to Weather Underground. Nothing is sent to the developer, so the developer holds no data about you.

## How to contact us

Write to email@wanderthe.dev about your data, this policy or anything else. The same address is in the app, under About.

## Your rights

If you are in the EU, the EEA or the UK, the GDPR gives you the right to:

- see the personal data held about you (access)
- have it corrected (rectification) or deleted (erasure)
- limit how it is used (restriction)
- object to its use (objection)
- get a copy to take elsewhere (portability)
- withdraw your consent at any time, where something rests on it
- complain to a data protection supervisory authority, for example the one where you live

Similar laws elsewhere, such as the CCPA in California, give you the right to know, delete and correct, and to opt out of the sale or sharing of your data. Nothing from Sky is sold or shared.

Since Sky keeps what it stores only on your phone, you can exercise most of these rights yourself: change your places and your station in Settings, clear the app's data in Android's settings, or uninstall the app, which deletes all of it. For anything you cannot do yourself, write to the address above.

Sky connects to Open-Meteo, RainViewer, the US National Weather Service, KDE's alert server, Mozilla's push server and Weather Underground. They are separate from this app and from its developer, and what they receive is covered by their own privacy policies; ask them about what they hold.

If you point Sky at a server of your own, what that server keeps is yours to manage.
<!-- /shared-about privacy section -->

<!-- shared-about legal section -->
## How long data is kept

What the app keeps on this phone stays until you delete it, clear the app's data in Android's settings or uninstall the app. Anything saved, shared or synced outside the app stays there until it is removed there. How long a service or a server keeps a request is set by whoever runs it.
<!-- /shared-about legal section -->

## Changes

If a later version changes what the app stores or which hosts it contacts, this policy is updated in the same release and the change is described in the release notes. The source is public, so any claim here can be checked against the code: <https://github.com/wanderwildwood/soramoyo>. GitHub reports its license as GPL-3.0.
