package com.example.data.remote

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class PrayerTimesData(
    val fajr: String = "--:--",
    val dhuhr: String = "--:--",
    val asr: String = "--:--",
    val maghrib: String = "--:--",
    val isha: String = "--:--",
    val hijriDateAr: String = "التقويم الهجري",
    val locationName: String = "القاهرة",
    val dailyAyahText: String = "﴿فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا﴾",
    val dailyAyahRef: String = "الشرح: 5-6"
)

object SpiritualApiClient {
    private const val TAG = "SpiritualApiClient"
    const val CAIRO_QURAN_RADIO_URL = "https://n0e.radiojar.com/8s5u5tpdtwzuv"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    val morningEveningAdhkar: List<Pair<String, Int>> = listOf(
        "سبحان الله وبحمده، سبحان الله العظيم" to 33,
        "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير" to 10,
        "اللهم إني أعوذ بك من الهم والحزن، والعجز والكسل، والجبن والبخل، وضلع الدين وغلبة الرجال" to 3,
        "حسبي الله لا إله إلا هو عليه توكلت وهو رب العرش العظيم" to 7,
        "اللهم صلِّ وسلم على نبينا محمد" to 10
    )

    suspend fun fetchPrayerAndAyah(
        latitude: Double = 30.0444,
        longitude: Double = 31.2357,
        locationLabel: String = "القاهرة"
    ): PrayerTimesData = withContext(Dispatchers.IO) {
        var result = PrayerTimesData(locationName = locationLabel)
        try {
            // 1. AlAdhan API by coordinates (method=5 Egyptian General Authority of Survey)
            val aladhanUrl =
                "https://api.aladhan.com/v1/timings?latitude=$latitude&longitude=$longitude&method=5"
            val req = Request.Builder().url(aladhanUrl).get().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    val data = JSONObject(body).optJSONObject("data")
                    val timings = data?.optJSONObject("timings")
                    val hijri = data?.optJSONObject("date")?.optJSONObject("hijri")
                    val day = hijri?.optString("day").orEmpty()
                    val monthAr = hijri?.optJSONObject("month")?.optString("ar").orEmpty()
                    val year = hijri?.optString("year").orEmpty()
                    if (timings != null) {
                        result = result.copy(
                            fajr = timings.optString("Fajr", "--:--").take(5),
                            dhuhr = timings.optString("Dhuhr", "--:--").take(5),
                            asr = timings.optString("Asr", "--:--").take(5),
                            maghrib = timings.optString("Maghrib", "--:--").take(5),
                            isha = timings.optString("Isha", "--:--").take(5),
                            hijriDateAr = if (day.isNotEmpty() && monthAr.isNotEmpty()) "$day $monthAr $year هـ" else result.hijriDateAr
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "AlAdhan API fetch error: ${e.message}")
        }

        try {
            // 2. Daily inspirational Ayah via AlQuran Cloud API
            val ayahNumber = ((System.currentTimeMillis() / 86_400_000L) % 6236L).toInt().coerceIn(1, 6236)
            val quranReq = Request.Builder()
                .url("https://api.alquran.cloud/v1/ayah/$ayahNumber/quran-uthmani")
                .get()
                .build()
            client.newCall(quranReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                    val text = data?.optString("text").orEmpty()
                    val surah = data?.optJSONObject("surah")?.optString("name").orEmpty()
                    val numInSurah = data?.optInt("numberInSurah", 1) ?: 1
                    if (text.isNotBlank()) {
                        result = result.copy(
                            dailyAyahText = "﴿$text﴾",
                            dailyAyahRef = "$surah: $numInSurah"
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Quran API fetch error: ${e.message}")
        }

        result
    }
}
