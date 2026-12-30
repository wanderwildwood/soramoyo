<img src="screenshots/icon-512.png" width="96" alt="">

# Sky

The days ahead, the rain radar and weather alerts, with your own weather station if you have one. For the [Mudita Kompakt](https://mudita.com/products/kompakt/) and other E Ink devices with Android 11 or later.

| | | | |
|---|---|---|---|
| ![Today](screenshots/1-today.png) | ![Forecast](screenshots/2-forecast.png) | ![Radar](screenshots/3-radar.png) | ![An alert](screenshots/4-alert.png) |

## Features

- **Today:** the weather now, the next twelve hours, and the day in a sentence or two.
- **Forecast:** the days ahead, each with its own page of hours, rain, wind, sun and moon.
- **Radar:** the last two hours of rain, and an estimate of the next half hour.
- **Alerts:** official warnings in about 150 countries, with a notification for serious ones if you want it.
- **Almanac:** moon phases, sunrise and sunset, worked out on the phone with no signal needed.
- **Your own station:** Ecowitt, Weather Underground, WeatherFlow Tempest or Davis WeatherLink Live.
- **Two places:** home and work, say, one press apart.

Everything it does, in detail: [the guide](docs/GUIDE.md).

## Install

Download [soramoyo.apk](https://github.com/wanderwildwood/soramoyo/releases/latest/download/soramoyo.apk) and open it on the phone. For updates, use [InkWell](https://github.com/kongeskog/inkwell) or [Obtainium](https://github.com/ImranR98/Obtainium).

## Privacy

No account, no ads and no tracking. Your place is rounded to about a kilometer before it is sent for the forecast, radar and alerts. The full list is in the [privacy policy](PRIVACY.md).

## Building

```
./gradlew assembleRelease
```

Without a signing key of your own in `signing/`, the APK comes out unsigned.

## Credits and license

A fork of [kRadar](https://github.com/ok1cdj/kRadar) by Ondřej Koloničný, whose radar this is. Radar data by [RainViewer](https://www.rainviewer.com/api.html), forecast by [Open-Meteo](https://open-meteo.com/) (CC BY 4.0), map from [Natural Earth](https://www.naturalearthdata.com/), icons from [Material Symbols](https://fonts.google.com/icons), interface with Mudita's [MMD](https://github.com/mudita/MMD).

[GPL-3.0](LICENSE). Questions and ideas: [Discord](https://discord.gg/UMW8yJg7dQ).
