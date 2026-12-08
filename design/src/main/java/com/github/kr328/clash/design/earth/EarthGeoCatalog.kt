package com.github.kr328.clash.design.earth

import kotlin.math.*

data class EarthLocation(
    val code: String,
    val city: String,
    val flag: String,
    val lon: Float,
    val lat: Float,
)

data class EarthPin(
    val id: String,
    val name: String,
    val location: EarthLocation,
    val delayMs: Int,
    val isSelected: Boolean = false,
    val isRelay: Boolean = false,
)

object EarthGeoCatalog {
    val LOCAL_ORIGIN = EarthLocation(
        code = "CN",
        city = "本地",
        flag = "\uD83C\uDDE8\uD83C\uDDF3",
        lon = 121.47f,
        lat = 31.23f,
    )

    val DEFAULT_EXIT = EarthLocation(
        code = "HK",
        city = "香港",
        flag = "\uD83C\uDDED\uD83C\uDDF0",
        lon = 114.17f,
        lat = 22.32f,
    )

    private data class MatchRule(
        val location: EarthLocation,
        val keywords: List<String>,
        val wordCodes: List<String> = emptyList(),
    )

    private val rules = listOf(
        MatchRule(
            EarthLocation("HK", "香港", "\uD83C\uDDED\uD83C\uDDF0", 114.17f, 22.32f),
            listOf("\uD83C\uDDED\uD83C\uDDF0", "香港", "hongkong", "hong kong", "hkbn", "hkt", "pccw"),
            listOf("hk", "hkg")
        ),
        MatchRule(
            EarthLocation("TW", "台北", "\uD83C\uDDF9\uD83C\uDDFC", 121.56f, 25.03f),
            listOf("\uD83C\uDDF9\uD83C\uDDFC", "台湾", "台灣", "台北", "臺北", "新北", "台中", "高雄", "taiwan", "taipei", "hinet"),
            listOf("tw", "tpe")
        ),
        MatchRule(
            EarthLocation("JP-OSA", "大阪", "\uD83C\uDDEF\uD83C\uDDF5", 135.50f, 34.69f),
            listOf("大阪", "osaka", "kansai"),
            listOf("kix", "osa")
        ),
        MatchRule(
            EarthLocation("JP", "东京", "\uD83C\uDDEF\uD83C\uDDF5", 139.69f, 35.68f),
            listOf("\uD83C\uDDEF\uD83C\uDDF5", "日本", "东京", "東京", "japan", "tokyo", "saitama"),
            listOf("jp", "jpn", "tyo", "nrt")
        ),
        MatchRule(
            EarthLocation("SG", "新加坡", "\uD83C\uDDF8\uD83C\uDDEC", 103.82f, 1.35f),
            listOf("\uD83C\uDDF8\uD83C\uDDEC", "新加坡", "狮城", "獅城", "星洲", "singapore"),
            listOf("sg", "sgp", "sin")
        ),
        MatchRule(
            EarthLocation("KR", "首尔", "\uD83C\uDDF0\uD83C\uDDF7", 126.97f, 37.56f),
            listOf("\uD83C\uDDF0\uD83C\uDDF7", "韩国", "韓國", "首尔", "首爾", "春川", "korea", "seoul"),
            listOf("kr", "kor", "icn")
        ),
        MatchRule(
            EarthLocation("US-SJ", "圣何塞", "\uD83C\uDDFA\uD83C\uDDF8", -121.89f, 37.33f),
            listOf("圣何塞", "聖何塞", "硅谷", "旧金山", "san jose", "silicon", "san francisco"),
            listOf("sjc", "sfo")
        ),
        MatchRule(
            EarthLocation("US-SEA", "西雅图", "\uD83C\uDDFA\uD83C\uDDF8", -122.33f, 47.61f),
            listOf("西雅图", "西雅圖", "seattle"),
            listOf("sea")
        ),
        MatchRule(
            EarthLocation("US-NY", "纽约", "\uD83C\uDDFA\uD83C\uDDF8", -74.00f, 40.71f),
            listOf("纽约", "紐約", "美东", "美東", "new york", "ashburn", "virginia"),
            listOf("nyc", "jfk", "ewr")
        ),
        MatchRule(
            EarthLocation("US-LA", "洛杉矶", "\uD83C\uDDFA\uD83C\uDDF8", -118.24f, 34.05f),
            listOf("\uD83C\uDDFA\uD83C\uDDF8", "美国", "美國", "洛杉矶", "洛杉磯", "美西", "达拉斯", "芝加哥", "凤凰城", "united states", "america", "los angeles", "dallas"),
            listOf("us", "usa", "lax")
        ),
        MatchRule(
            EarthLocation("UK", "伦敦", "\uD83C\uDDEC\uD83C\uDDE7", -0.12f, 51.51f),
            listOf("\uD83C\uDDEC\uD83C\uDDE7", "英国", "英國", "伦敦", "倫敦", "united kingdom", "britain", "london"),
            listOf("uk", "gb", "lhr")
        ),
        MatchRule(
            EarthLocation("DE", "法兰克福", "\uD83C\uDDE9\uD83C\uDDEA", 8.68f, 50.11f),
            listOf("\uD83C\uDDE9\uD83C\uDDEA", "德国", "德國", "法兰克福", "法蘭克福", "柏林", "germany", "frankfurt"),
            listOf("de", "fra")
        ),
        MatchRule(
            EarthLocation("NL", "阿姆斯特丹", "\uD83C\uDDF3\uD83C\uDDF1", 4.90f, 52.37f),
            listOf("\uD83C\uDDF3\uD83C\uDDF1", "荷兰", "荷蘭", "阿姆斯特丹", "netherlands", "amsterdam"),
            listOf("nl", "ams")
        ),
        MatchRule(
            EarthLocation("FR", "巴黎", "\uD83C\uDDEB\uD83C\uDDF7", 2.35f, 48.86f),
            listOf("\uD83C\uDDEB\uD83C\uDDF7", "法国", "法國", "巴黎", "france", "paris"),
            listOf("fr", "cdg")
        ),
        MatchRule(
            EarthLocation("CH", "苏黎世", "\uD83C\uDDE8\uD83C\uDDED", 8.54f, 47.37f),
            listOf("\uD83C\uDDE8\uD83C\uDDED", "瑞士", "苏黎世", "switzerland", "zurich"),
            listOf("ch", "zrh")
        ),
        MatchRule(
            EarthLocation("SE", "斯德哥尔摩", "\uD83C\uDDF8\uD83C\uDDEA", 18.06f, 59.33f),
            listOf("\uD83C\uDDF8\uD83C\uDDEA", "瑞典", "sweden", "stockholm"),
            listOf("se", "arn")
        ),
        MatchRule(
            EarthLocation("IT", "米兰", "\uD83C\uDDEE\uD83C\uDDF9", 9.19f, 45.46f),
            listOf("\uD83C\uDDEE\uD83C\uDDF9", "意大利", "italy", "milan", "rome"),
            listOf("it", "mil")
        ),
        MatchRule(
            EarthLocation("AU", "悉尼", "\uD83C\uDDE6\uD83C\uDDFA", 151.21f, -33.87f),
            listOf("\uD83C\uDDE6\uD83C\uDDFA", "澳洲", "澳大利亚", "澳大利亞", "悉尼", "墨尔本", "australia", "sydney"),
            listOf("au", "syd")
        ),
        MatchRule(
            EarthLocation("CA", "多伦多", "\uD83C\uDDE8\uD83C\uDDE6", -79.38f, 43.65f),
            listOf("\uD83C\uDDE8\uD83C\uDDE6", "加拿大", "多伦多", "温哥华", "canada", "toronto", "vancouver"),
            listOf("ca", "yyz", "yvr")
        ),
        MatchRule(
            EarthLocation("IN", "孟买", "\uD83C\uDDEE\uD83C\uDDF3", 72.88f, 19.07f),
            listOf("\uD83C\uDDEE\uD83C\uDDF3", "印度", "孟买", "india", "mumbai"),
            listOf("in", "bom")
        ),
        MatchRule(
            EarthLocation("TR", "伊斯坦布尔", "\uD83C\uDDF9\uD83C\uDDF7", 28.97f, 41.01f),
            listOf("\uD83C\uDDF9\uD83C\uDDF7", "土耳其", "turkey", "istanbul"),
            listOf("tr", "ist")
        ),
        MatchRule(
            EarthLocation("RU", "莫斯科", "\uD83C\uDDF7\uD83C\uDDFA", 37.62f, 55.75f),
            listOf("\uD83C\uDDF7\uD83C\uDDFA", "俄罗斯", "俄羅斯", "莫斯科", "russia", "moscow"),
            listOf("ru", "mow")
        ),
        MatchRule(
            EarthLocation("AE", "迪拜", "\uD83C\uDDE6\uD83C\uDDEA", 55.27f, 25.20f),
            listOf("\uD83C\uDDE6\uD83C\uDDEA", "阿联酋", "迪拜", "dubai", "uae"),
            listOf("ae", "dxb")
        ),
        MatchRule(
            EarthLocation("TH", "曼谷", "\uD83C\uDDF9\uD83C\uDDED", 100.50f, 13.75f),
            listOf("\uD83C\uDDF9\uD83C\uDDED", "泰国", "泰國", "曼谷", "thailand", "bangkok"),
            listOf("th", "bkk")
        ),
        MatchRule(
            EarthLocation("VN", "胡志明", "\uD83C\uDDFB\uD83C\uDDF3", 106.66f, 10.82f),
            listOf("\uD83C\uDDFB\uD83C\uDDF3", "越南", "vietnam"),
            listOf("vn", "sgn")
        ),
        MatchRule(
            EarthLocation("MY", "吉隆坡", "\uD83C\uDDF2\uD83C\uDDFE", 101.68f, 3.14f),
            listOf("\uD83C\uDDF2\uD83C\uDDFE", "马来西亚", "馬來西亞", "malaysia"),
            listOf("my", "kul")
        ),
        MatchRule(
            EarthLocation("PH", "马尼拉", "\uD83C\uDDF5\uD83C\uDDED", 120.98f, 14.60f),
            listOf("\uD83C\uDDF5\uD83C\uDDED", "菲律宾", "菲律賓", "philippines", "manila"),
            listOf("ph", "mnl")
        ),
        MatchRule(
            EarthLocation("BR", "圣保罗", "\uD83C\uDDE7\uD83C\uDDF7", -46.63f, -23.55f),
            listOf("\uD83C\uDDE7\uD83C\uDDF7", "巴西", "brazil", "sao paulo"),
            listOf("br", "gru")
        ),
        MatchRule(
            EarthLocation("AR", "布宜诺斯艾利斯", "\uD83C\uDDE6\uD83C\uDDF7", -58.38f, -34.60f),
            listOf("\uD83C\uDDE6\uD83C\uDDF7", "阿根廷", "argentina"),
            listOf("ar")
        )
    )

    private val tokenSplitter = Regex("[^a-z0-9]+")

    fun resolveLocation(nodeName: String): EarthLocation? {
        if (nodeName.isBlank()) return null
        val lower = nodeName.lowercase()
        for (rule in rules) {
            if (rule.keywords.any { lower.contains(it) }) {
                return rule.location
            }
        }
        val tokens = tokenSplitter.split(lower).filter { it.isNotEmpty() }.toSet()
        for (rule in rules) {
            if (rule.wordCodes.any { it in tokens }) {
                return rule.location
            }
        }
        return null
    }

    fun latLonToUnitVec(latDeg: Float, lonDeg: Float): FloatArray {
        val phi = Math.toRadians(latDeg.toDouble())
        val lam = Math.toRadians(lonDeg.toDouble())
        val cosPhi = cos(phi)
        return floatArrayOf(
            (cosPhi * sin(lam)).toFloat(),
            sin(phi).toFloat(),
            (cosPhi * cos(lam)).toFloat(),
        )
    }

    fun midpointLonLat(a: EarthLocation, b: EarthLocation, weightB: Float = 0.52f): Pair<Float, Float> {
        val va = latLonToUnitVec(a.lat, a.lon)
        val vb = latLonToUnitVec(b.lat, b.lon)
        val wa = 1f - weightB
        val x = va[0] * wa + vb[0] * weightB
        val y = va[1] * wa + vb[1] * weightB
        val z = va[2] * wa + vb[2] * weightB
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-5f)
        val rawLat = Math.toDegrees(asin((y / len).coerceIn(-1f, 1f).toDouble())).toFloat()
        // Keep long trans-oceanic routes from tilting too far toward the poles
        val clampedLat = rawLat.coerceIn(-32f, 34f)
        val lon = Math.toDegrees(atan2((x / len).toDouble(), (z / len).toDouble())).toFloat()
        return lon to clampedLat
    }

    fun angularDistanceRad(a: EarthLocation, b: EarthLocation): Float {
        val va = latLonToUnitVec(a.lat, a.lon)
        val vb = latLonToUnitVec(b.lat, b.lon)
        val dot = (va[0] * vb[0] + va[1] * vb[1] + va[2] * vb[2]).coerceIn(-1f, 1f)
        return acos(dot)
    }

    fun haversineKm(a: EarthLocation, b: EarthLocation): Int {
        val r = 6371.0
        val dLat = Math.toRadians((b.lat - a.lat).toDouble())
        val dLon = Math.toRadians((b.lon - a.lon).toDouble())
        val la1 = Math.toRadians(a.lat.toDouble())
        val la2 = Math.toRadians(b.lat.toDouble())
        val h = sin(dLat / 2).pow(2) + cos(la1) * cos(la2) * sin(dLon / 2).pow(2)
        return (2 * r * asin(min(1.0, sqrt(h)))).roundToInt()
    }
}
