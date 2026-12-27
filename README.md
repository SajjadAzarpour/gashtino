<img src="docs/portfolio/cover.png" width="100%" alt="Gashtino | گشتینو • Kotlin, Jetpack Compose and Room">

**Gashtino** is an offline travel passport for exploring Iran. Pick a destination, take a photo on location and collect a stamp after the app checks the visit on the device.

<p dir="rtl" align="right"><strong>گشتینو</strong> یک گذرنامهٔ دیجیتال برای سفر در ایرانه. مقصدت رو پیدا کن، همون‌جا عکس بگیر و مهر بازدید رو در گذرنامه‌ات نگه دار. اطلاعات سفر روی گوشی می‌مونه.</p>

<p align="center">
  <a href="gashtino/screenshots/art_00_home.png"><img src="gashtino/screenshots/art_00_home.png" width="31%" alt="Destinations and nearby travel ideas"></a>
  <a href="gashtino/screenshots/art_01_destination_hero.png"><img src="gashtino/screenshots/art_01_destination_hero.png" width="31%" alt="Garden destination with visit details"></a>
  <a href="gashtino/screenshots/juice_06_passport_s17.png"><img src="gashtino/screenshots/juice_06_passport_s17.png" width="31%" alt="Personal passport and collected stamp"></a>
</p>

<p align="center"><a href="gashtino/screenshots">View all screenshots</a></p>

## How a visit becomes a stamp

1. **Plan a route.** The [offline planner](gashtino/android/app/src/main/java/ir/gashtino/app/core/geo/OfflineRoutePlanner.kt) estimates distance and time from ordered stops and transport mode. It works without map tiles or live traffic.
2. **Record a visit.** CameraX captures a photo. The [verification engine](gashtino/android/app/src/main/java/ir/gashtino/app/core/verify/VerificationEngine.kt) weighs location accuracy, sample age and the destination boundary. An uncertain reading can go to review.
3. **Keep the memory.** The [award engine](gashtino/android/app/src/main/java/ir/gashtino/app/core/award/AwardEngine.kt) gives each grant a unique key so replaying an event cannot earn the same stamp twice. [Room](gashtino/android/app/src/main/java/ir/gashtino/app/data/local/GashtinoDatabase.kt) stores the local record.

This build uses [sample destinations](gashtino/android/app/src/main/java/ir/gashtino/app/data/seed/FixtureContent.kt). The [background queue](gashtino/android/app/src/main/java/ir/gashtino/app/data/sync/SyncWorker.kt) runs locally and the passport belongs to the app.

## Explore the Android project

Open [gashtino/android](gashtino/android) in Android Studio with JDK 17 and Android SDK 35. The app targets devices running Android 8.0 or newer.

```sh
cd gashtino/android
sh gradlew :app:testDebugUnitTest
```

[Visit and award tests](gashtino/android/app/src/test/java/ir/gashtino/app/core) · [Compose screens](gashtino/android/app/src/main/java/ir/gashtino/app/ui) · [Engineering decisions](gashtino/docs/DECISIONS.md)

---

Native Android · Persian RTL · [Sajjad Azarpour](https://github.com/SajjadAzarpour)
