# Deal Watch technical guide

[Project overview](../README.md) · [Build and signing](#build-and-signing) · [Tests](#tests) · [Troubleshooting](#troubleshooting)

Deal Watch 2.1 is a Java Android application with package ID `local.dealwatch`, minimum API 28 and target API 35. The app runs on the phone and uses Android framework APIs. It has no application server, external inference service or runtime dependency on a connected PC.

## Architecture

```mermaid
flowchart TD
    A[Android JobScheduler] --> B[Watch]
    B --> C[DotBuy city and category pages]
    C --> D[Product variants and prices]
    D --> E[Validate URLs, price and age]
    E --> F[Update city cache and identify changes]
    F --> G[Deals and Saved]
    F --> H[Apply alert filters]
    G --> I[Optional ranking and grouping]
    H --> I
    I --> J[Browse results]
    I --> K[Notify for new or cheaper matches]
```

| Module | Responsibility |
| --- | --- |
| [Main](../src/Main.java), [Glyph](../src/Glyph.java) | Native views, search, city picker, bookmarks and settings |
| [Watch](../src/Watch.java) | Job lifecycle, network requests, parsing, cache and changes |
| [City](../src/City.java), [Categories](../src/Categories.java) | City identifiers, storage suffixes and scan order |
| [Rules](../src/Rules.java), [Alerts](../src/Alerts.java) | Category membership, discount bands and notification channels |
| [Picks](../src/Picks.java), [Ranker](../src/Ranker.java) | Comparison data, grouping, preference profile and score |
| [Photos](../src/Photos.java) | Thumbnail host checks, decoding and memory cache |

## Scan lifecycle

1. Android schedules persisted job 1 every 900,000 ms with a network requirement. Job 2 requests a one-time batch. The service skips an overlapping start. A stopped worker receives an interrupt.
2. The worker snapshots the active city, loads its cached listings and discards observations at least 24 hours old. It reads eight consecutive categories from a circular list of 31. Alert filters do not narrow these requests.
3. For each category, the worker requests `https://dotbuy.app/{city}/{category}/`. Connection and read timeouts are 10 and 12 seconds. The response limit is 4,000,000 bytes. The worker waits 650 ms between iterations.
4. The parser concatenates type-1 Next.js page payloads and reads the embedded `initialProducts` array. The app consumes only the variants present in that page. This is a website format that may change.
5. The product supplies its ID, name, category and optional age. Variants provide the retailer, quantity, price, MRP, URL and optional image. Only HTTPS product links with an approved authority pass. Unrecognized category slugs fall back to the scanned category.
6. The worker writes the updated city snapshot. If any page succeeded, the cursor moves by eight. If every page failed, it stays put. The status reflects the latest batch. A city change prevents old results from triggering notifications in the new city.

### Eligibility and changes

Let `P` be the offered price and `M` the MRP for the same variant. Both must be positive. The accepted interval is `0.02 × M ≤ P ≤ 0.30 × M`. The lower bound rejects extreme outliers. A reported age above 86,400 seconds fails the check. Missing age is accepted.

The displayed percentage is `floor(100 − 100 × P / M)` with a small floating-point tolerance. An offer at ₹450 against ₹3,000 is 85% off and belongs only to the 80–89% band.

The cache uses the product URL as its key. A new URL, a lower price or a previously flagged listing that clears its MRP check becomes a notification candidate. Unchanged listings do not replay when settings change. Expiry or removal can make a returning listing eligible again.

## Smart ranking

The default mode groups and ranks qualifying results. Disabling it preserves the baseline price and age checks. The Saved tab retains individual bookmarks.

### Comparable offers

The grouping key combines catalogue ID, normalized name and numeric pack text. Missing identifiers or ambiguous quantities fall back to the URL. For example, `500 g` and `500g` normalize together. Different pack sizes remain separate. Within a group, the cheapest eligible variant wins.

For price comparisons, the app looks for the same normalized pack in other stores on the same product page. It flags an MRP at least 1.5 times the lowest retained MRP for that URL and pack, or at least 1.5 times the median MRP of two or more other stores. Smart ranking hides flagged results. These checks can miss misleading prices or incorrectly group similar variants.

### Preference model and score

The app builds a profile from the active city’s saved snapshots. Each example contributes a category feature with weight 2 and distinct eligible title tokens with weight 1. The model sums these vectors and measures cosine similarity to each candidate. An empty profile contributes zero. Removing a bookmark removes its contribution on the next rebuild.

| Input | Definition |
| --- | --- |
| `off` | Displayed discount percentage |
| `affinity` | Cosine similarity, from 0 to 1 |
| `drop` | (previous qualifying price − current price) / previous qualifying price |
| `edge` | (lowest peer price − current price) / lowest peer price |

Both price ratios are clamped to [−1, 1] and default to zero when the reference is missing.

```text
raw = 45 + 1.1 × (off − 70) + 18 × affinity + 20 × drop + 15 × edge
score = clamp(round(raw − penalty), 0, 100)
```

The penalty is 40 for a flagged MRP and zero otherwise. Smart ranking normally removes flagged entries before sorting. Scores sort descending with lower price breaking ties. The coefficients are hand-set. A score is a relative ordering signal, not an estimate of the probability of saving money.

## Alerts and local storage

The app applies enabled categories and bands before ranking notification candidates. Only fresh winners trigger a normal notification. Each band has its own channel and notification ID. A new notification replaces the previous one for that band and previews up to three products. Test mode bypasses freshness and can display an empty-band message.

| Band | Android channel | Notification ID |
| --- | --- | --- |
| 70–79% | `tier70` | 70 |
| 80–89% | `tier80` | 80 |
| 90%+ | `tier90` | 90 |

The private `data` SharedPreferences file stores global alert and ranking preferences. Cache, scan status, cursor, saved URLs and bookmark snapshots are city-specific. Hyderabad uses unsuffixed keys for backward compatibility. Other cities use a dot and city slug. An expired bookmark remains available as a saved snapshot. Clearing app storage removes these records.

The [manifest](../AndroidManifest.xml) requests internet access, network state, notifications and boot completion for persisted scheduling. Android backup is disabled. The app sends city and category paths to DotBuy, requests images from selected retailer hosts and delegates product URLs to Android. No login token is required.

## Build and signing

Use Windows PowerShell, JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set `JAVA_HOME` and `ANDROID_HOME` to their installation roots. Install Platform Tools for device testing.

```powershell
.\build.ps1
adb devices
adb install -r .\DealWatch.apk
adb shell am start -n local.dealwatch/.Main
```

[build.ps1](../build.ps1) compiles the Java sources, runs two standalone JVM test suites, generates DEX with D8, packages resources with AAPT, aligns the APK, signs it and verifies the signature. It also supports unpacked tools under `build/jdk-*`, `build/android-15` for build tools and `build/android-35` for the platform.

The first build creates a local signing key in `build/local.jks`. Windows protects its password in `build/key.dpapi` for that user account. Keep a secure backup of signing material outside the repository. A different key cannot update an installed copy. Avoid deleting the entire build directory if it holds your only signing key.

## Tests

The build runs [RulesTest](../tests/RulesTest.java) for category coverage, all eight band combinations and percentage boundaries. [RankerTest](../tests/RankerTest.java) covers similarity, pack normalization, MRP flags, score behavior and concise titles. These are deterministic checks. They do not validate the live website or Android delivery.

To exercise a device, allow notifications, select one band and category, and use **Send test notifications**. Repeat with all three bands. Save and remove an offer, then switch cities and back to check isolation. To inspect a background run on a connected test device, use the following commands.

```powershell
adb shell cmd jobscheduler get-job-state local.dealwatch 1
adb shell cmd jobscheduler run -f local.dealwatch 1
adb logcat -d -s DealWatch | Select-Object -Last 5
```

A forced job makes real network requests and may send real alerts. The log reports page counts, listings checked, cached matches, changes, flagged MRPs and ranked results.

## Troubleshooting

| Symptom | Check |
| --- | --- |
| Empty feed after switching cities | Wait for a batch, clear search and check the selected band. Refresh requests the next eight categories. |
| Repeated zero-page scans | Check connectivity and inspect the parser for changes to the embedded page format. |
| Deals appear without notifications | Check the master switch, enabled bands, category filters, Android permission and channel settings. Existing matches do not replay. |
| Different prices in the store | Verify the variant, address, seller and checkout conditions. The source is a city-level snapshot. |
| Delayed delivery | Check battery restrictions and Do Not Disturb. Android controls periodic job timing. |
| Update rejected | Verify the package ID and signing key. Uninstalling removes local data. |
