![Deal Watch for Android. Example alert for wireless earbuds at 85% off.](docs/cover.svg)

# Deal Watch

Deal Watch checks public shopping listings in India and sends Android notifications when a product matches your discount and category filters. Tap an offer to check the price and availability in the store. No account or desktop connection is required.

**Android 9+** · **30 cities** · **31 categories** · **Java** · **Version 2.1**

[Build and install](#build-and-install) · [Configure alerts](#configure-alerts) · [Technical guide](docs/TECHNICAL.md) · [Report an issue](https://github.com/saipraneeth-github/Deal-Tracker/issues)

## Configure alerts

Want to hear about **electronics at least 80% off**? In **Alerts**, choose your city, tap **Clear** under Categories, then enable **Tech**. Turn on both **80–89%** and **90%+**. Leave **70–79%** off.

| What you want | 70–79% | 80–89% | 90%+ |
| --- | :---: | :---: | :---: |
| Only the steepest discounts | Off | Off | On |
| At least 80% off | Off | On | On |
| Only the middle band | Off | On | Off |
| Every qualifying discount | On | On | On |

Expand a category group to select individual items such as dairy or snacks. Use **Send test notifications** to check each enabled band. Turning off all three bands silences notifications while scanning continues. Switch off **Deal alerts** to pause scanning too.

## Explore the results

| Tab | What you can do |
| --- | --- |
| **Deals** | Search products or stores. Choose **My alerts** to see matches for your filters. Tap the city banner to switch locations. |
| **Saved** | Bookmark a price for later. Each city has its own saved list. |
| **Alerts** | Set categories, discount bands and Smart ranking. Android controls sound and notification delivery. |

**Smart ranking** uses price changes, comparable store prices and similarity to your bookmarks to order offers. It groups matching packs and hides unusually high MRPs. Switch it off to see all qualifying listings in discount order. The [scoring guide](docs/TECHNICAL.md#smart-ranking) explains what the score means.

> [!IMPORTANT]
> Discounts compare the listed price with the maximum retail price (MRP). A 90% discount does not mean the price fell 90% yesterday. [DotBuy city pages](https://dotbuy.app/cities/) cover part of each catalogue and can share prices across cities. Confirm your exact pack, delivery address, stock and checkout price in the store.

## Build and install

This repository distributes source code. On Windows, install JDK 17, Android SDK Platform 35, Build Tools 35.0.0 and Platform Tools. Set `JAVA_HOME` and `ANDROID_HOME`, and put `adb` on your PATH.

```powershell
git clone https://github.com/saipraneeth-github/Deal-Tracker.git
cd Deal-Tracker
.\build.ps1
adb install -r .\DealWatch.apk
```

Connect an Android device with USB debugging authorized for the install command. Open **Deal Watch**, allow notifications, then choose a city. The build runs both test suites and signs the APK locally. See [build and signing](docs/TECHNICAL.md#build-and-signing) if you already have a copy signed with another key.

## Timing and privacy

Android schedules eight category pages about every 15 minutes. A full pass normally takes about an hour. There are no app-defined quiet hours. Battery restrictions, connectivity and Do Not Disturb can affect delivery.

Bookmarks, settings and ranking data stay on the device. The app requests public city pages and product thumbnails. Opening a link hands it to a browser or store app. Deal Watch does not request GPS, shopping credentials or access to other apps’ private data.

Deal Watch is independent of DotBuy and the retailers it links to.
