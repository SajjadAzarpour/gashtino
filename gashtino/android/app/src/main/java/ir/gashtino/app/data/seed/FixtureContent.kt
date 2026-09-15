package ir.gashtino.app.data.seed

import ir.gashtino.app.data.local.CampaignEntity
import ir.gashtino.app.data.local.GeographyDao
import ir.gashtino.app.data.local.GeographyEntity
import ir.gashtino.app.data.local.MissionDao
import ir.gashtino.app.data.local.MissionEntity
import ir.gashtino.app.data.local.PlaceDao
import ir.gashtino.app.data.local.PlaceEntity
import ir.gashtino.app.data.local.RewardDao

/**
 * DEVELOPMENT FIXTURES ONLY — never present these as production content (spec §2).
 *
 * The full 31-province name list is stable public knowledge, but the administrative
 * hierarchy import (with sourced counties, IDs and versions) is a separate release
 * gate tracked in docs/BLOCKERS.md (M1). Counties/destinations here are clearly
 * synthetic samples used to exercise the UI and rule engines.
 *
 * Coordinates are synthetic points within plausible regions, NOT documentary facts;
 * real coordinates and reference photos require sourced imports.
 */
object FixtureContent {

    private val provinces = listOf(
        "tehran" to "تهران", "almas" to "البرز", "qazvin" to "قزوین",
        "qom" to "قم", "markazi" to "مرکزی", "gilan" to "گیلان",
        "mazandaran" to "مازندران", "golestan" to "گلستان", "khorasan_r" to "خراسان رضوی",
        "khorasan_n" to "خراسان شمالی", "khorasan_j" to "خراسان جنوبی", "semnan" to "سمنان",
        "isfahan" to "اصفهان", "yazd" to "یزد", "kerman" to "کرمان",
        "hormozgan" to "هرمزگان", "sistan" to "سیستان و بلوچستان", "khorramabad" to "لرستان",
        "kohgiluyeh" to "کهگیلویه و بویراحمد", "chaharmahal" to "چهارمحال و بختیاری",
        "ilam" to "ایلام", "khuzestan" to "خوزستان", "boyerahmad" to "بوشهر",
        "fars" to "فارس", "kermanshah" to "کرمانشاه", "hamadan" to "همدان",
        "ardabil" to "اردبیل", "zanjan" to "زنجان", "east_azarbaijan" to "آذربایجان شرقی",
        "west_azarbaijan" to "آذربایجان غربی", "kurdestan" to "کردستان",
    )

    // Synthetic base coordinates per province centroid-ish anchors (fixture only).
    private val anchors = mapOf(
        "tehran" to (35.69 to 51.39), "gilan" to (37.28 to 49.59),
        "mazandaran" to (36.56 to 53.06), "isfahan" to (32.65 to 51.67),
        "fars" to (29.61 to 52.53), "kerman" to (30.29 to 57.13),
        "khuzestan" to (31.32 to 48.68), "ardabil" to (38.25 to 48.30),
        "yazd" to (31.90 to 54.36), "hormozgan" to (27.18 to 56.27),
    )

    private fun ring(lat: Double, lng: Double, rKm: Double): String {
        val dLat = rKm / 111.32
        val dLng = rKm / (111.32 * Math.cos(Math.toRadians(lat)))
        val pts = listOf(
            doubleArrayOf(lat - dLat, lng - dLng),
            doubleArrayOf(lat + dLat, lng - dLng),
            doubleArrayOf(lat + dLat, lng + dLng),
            doubleArrayOf(lat - dLat, lng + dLng),
        )
        return "[" + pts.joinToString(",") { "[${it[0]},${it[1]}]" } + "]"
    }

    private fun place(
        id: String, nameFa: String, countyId: String, provinceId: String,
        lat: Double, lng: Double, category: String, photoRes: String,
        introFa: String, checkpoints: String = "[]",
    ) = PlaceEntity(
        id = id,
        nameFa = nameFa,
        aliases = "[]",
        categoryId = category,
        provinceId = provinceId,
        countyId = countyId,
        lat = lat,
        lng = lng,
        zonePolygon = ring(lat, lng, 0.35),
        introFa = introFa,
        photoRes = photoRes,
        photoRights = "تصویر نمونه — جایگزین با رسانهٔ دارای مجوز شود",
        accessStatus = "open",
        lastVerifiedAt = System.currentTimeMillis(),
        checkpoints = checkpoints,
        typicalMinutes = 45,
        sample = true,
    )

    suspend fun seedGeography(dao: GeographyDao) {
        val items = provinces.map { (id, name) ->
            GeographyEntity(id = "prov_$id", parentId = null, nameFa = name, level = "province",
                lat = anchors[id]?.first, lng = anchors[id]?.second, provenance = "fixture")
        }
        // One clearly-synthetic county per anchored province so the browser shows the
        // hierarchy shape; sourced counties arrive with the M1 importer.
        val counties = anchors.keys.map { id ->
            val (lat, lng) = anchors.getValue(id)
            GeographyEntity(id = "co_$id", parentId = "prov_$id",
                nameFa = "شهرستان نمونه $id", level = "county", lat = lat, lng = lng,
                provenance = "fixture")
        }
        dao.upsertAll(items + counties)
    }

    suspend fun seedPlaces(dao: PlaceDao) {
        val c = anchors.entries.mapIndexed { i, (id, a) ->
            place(
                id = "pl_garden_$id", nameFa = "باغ نمونهٔ ${provinces.first { it.first == id }.second}",
                countyId = "co_$id", provinceId = "prov_$id",
                lat = a.first + 0.004 * (i + 1), lng = a.second + 0.004 * (i + 1),
                category = "garden", photoRes = "gas_destination_persian_garden",
                introFa = "یک باغ نمونه برای آزمایش رابط کاربری؛ دادهٔ واقعی واردات مجوزدار است.",
                checkpoints = """[{"id":"cp1","label":"ورودی","lat":${a.first + 0.004 * (i + 1) + 0.001},"lng":${a.second + 0.004 * (i + 1)}}]""",
            )
        }
        val heritage = place("pl_ruins_te", "تپه باستانی نمونه", "co_tehran", "prov_tehran",
            35.68, 51.40, "historical", "gas_destination_heritage_ruins",
            "نمونهٔ مکان تاریخی؛ منبع واقعی ندارد.")
        val forest = place("pl_forest_ar", "دریاچهٔ جنگلی نمونه", "co_ardabil", "prov_ardabil",
            38.26, 48.31, "natural", "gas_destination_forest_lake",
            "نمونهٔ مکان طبیعی.")
        val village = place("pl_village_ma", "روستای نمونهٔ مازندران", "co_mazandaran", "prov_mazandaran",
            36.57, 53.07, "village", "gas_destination_village_dusk",
            "نمونهٔ روستا برای دسته‌بندی روستایی.")
        val pier = place("pl_pier_ho", "پل چوبی نمونهٔ هرمزگان", "co_hormozgan", "prov_hormozgan",
            27.19, 56.28, "natural", "gas_destination_coastal_pier", "نمونهٔ ساحلی.")
        val desert = place("pl_desert_ya", "کویر نمونهٔ یزد", "co_yazd", "prov_yazd",
            31.91, 54.37, "natural", "gas_destination_desert_badlands", "نمونهٔ کویری.")
        dao.upsertAll(listOf(heritage, forest, village, pier, desert) + c)
    }

    suspend fun seedMissions(dao: MissionDao) {
        dao.upsert(MissionEntity(
            id = "ms_route_gardens", kind = "thematic",
            titleFa = "مسیر باغ‌های ایران", bodyFa = "سه باغ نمونه را ببین و نشان مسیر را بگیر.",
            steps = """["pl_garden_tehran","pl_garden_isfahan","pl_garden_fars"]""",
            awardXp = 80, sample = true,
        ))
        dao.upsert(MissionEntity(
            id = "ms_story_fortress", kind = "narrative",
            titleFa = "قصهٔ دژ", bodyFa = "راوی این مأموریت داستانی ساختگی است و برچسب «داستانی» دارد.",
            steps = """[{"placeId":"pl_ruins_te","story":"ایستگاه اول — روایت ساختگی"}]""",
            awardXp = 60, sample = true, storyFictional = true,
        ))
        dao.upsert(MissionEntity(
            id = "ms_season_four", kind = "seasonal",
            titleFa = "چهار فصل، یک مقصد", bodyFa = "در هر فصل سال یک بازدید تأییدشده بده.",
            steps = """[]""", awardXp = 100, sample = true,
        ))
        dao.upsert(MissionEntity(
            id = "ms_group_village", kind = groupKind,
            titleFa = "گشت گروهی روستا", bodyFa = "همهٔ اعضا باید ایستگاه را جداگانه تأیید کنند.",
            steps = """["pl_village_ma"]""", completion = everyoneRule, awardXp = 120, sample = true,
        ))
    }

    const val groupKind = "group"
    const val everyoneRule = "everyone"

    suspend fun seedRewards(dao: RewardDao) {
        val now = System.currentTimeMillis()
        dao.upsertCampaign(CampaignEntity(
            id = "cp_sample_cafe", partnerId = "partner_sample_1",
            titleFa = "۱۰٪ تخفیف چای‌خانهٔ نمونه", termsFa = "فقط یک بار و آنلاین در محل. این «پیشنهاد نمونه» است و کسب‌وکار واقعی نیست.",
            locationNoteFa = "نزدیک باغ نمونهٔ تهران",
            startEpochMs = now - 86400000L, endEpochMs = now + 30 * 86400000L,
            quota = 100, sample = true,
        ))
    }
}
