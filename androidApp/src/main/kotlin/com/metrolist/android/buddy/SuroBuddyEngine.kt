/*
 * Suro Music — Suro Buddy v4 (2,500+ Real Friend Notification Engine)
 * 100% offline, privacy-first, zero bot vibe.
 */

package com.metrolist.android.buddy

import android.content.Context
import android.content.SharedPreferences
import com.metrolist.shared.suro.SuroPassGate
import java.util.Calendar
import kotlin.random.Random

/**
 * Master kill-switch for Suro Buddy notifications.
 * Set to false to disable all Buddy notifications immediately.
 */
const val SURO_BUDDY_ENABLED: Boolean = true

enum class NotificationBucket {
    ANYTIME,
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT,
    RECENT_SONG,
    ARTIST_AFFINITY,
    COMEBACK,
    DISCOVERY,
}

data class SuroNotification(
    val id: String,
    val title: String,
    val body: String,
    val bucket: NotificationBucket,
    val dayMask: String = "ALL",
    val featureFlag: String? = null,
    val minInactiveDays: Int = 0,
)

object SuroBuddyPrefs {
    private const val PREFS_NAME = "suro_buddy_prefs"
    private const val KEY_ENABLED = "buddy_enabled"
    private const val KEY_DAILY_CAP = "buddy_daily_cap"
    private const val KEY_SENT_IDS = "buddy_sent_ids"
    private const val KEY_DISMISS_STREAK = "buddy_dismiss_streak"
    private const val KEY_SILENT_UNTIL_MS = "buddy_silent_until_ms"
    private const val KEY_LAST_OPEN_MS = "buddy_last_open_ms"
    private const val KEY_SENT_TODAY_COUNT = "buddy_sent_today_count"
    private const val KEY_SENT_TODAY_DAY = "buddy_sent_today_day"
    private const val KEY_LAST_SONG = "buddy_last_song"
    private const val KEY_LAST_ARTIST = "buddy_last_artist"
    private const val KEY_LAST_BROADCAST_ID = "buddy_last_broadcast_id"
    private const val MAX_HISTORY_IDS = 150

    @Volatile
    var isAppInForeground: Boolean = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        SURO_BUDDY_ENABLED && prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun getDailyCap(context: Context): Int {
        val rawCap = prefs(context).getInt(KEY_DAILY_CAP, 3).coerceIn(1, 8)
        return rawCap
    }

    fun setDailyCap(context: Context, cap: Int) {
        prefs(context).edit().putInt(KEY_DAILY_CAP, cap.coerceIn(1, 8)).apply()
    }

    fun recordAppOpened(context: Context) {
        prefs(context).edit()
            .putLong(KEY_LAST_OPEN_MS, System.currentTimeMillis())
            .putInt(KEY_DISMISS_STREAK, 0)
            .putLong(KEY_SILENT_UNTIL_MS, 0L)
            .apply()
    }

    fun recordLastPlayed(context: Context, songTitle: String?, artistName: String?) {
        val editor = prefs(context).edit()
        if (!songTitle.isNullOrBlank()) editor.putString(KEY_LAST_SONG, songTitle.trim())
        if (!artistName.isNullOrBlank()) editor.putString(KEY_LAST_ARTIST, artistName.trim())
        editor.putLong(KEY_LAST_OPEN_MS, System.currentTimeMillis())
        editor.apply()
    }

    fun getLastSong(context: Context): String? =
        prefs(context).getString(KEY_LAST_SONG, null)?.takeIf { it.isNotBlank() }

    fun getLastArtist(context: Context): String? =
        prefs(context).getString(KEY_LAST_ARTIST, null)?.takeIf { it.isNotBlank() }
    fun getLastBroadcastId(context: Context): String? = prefs(context).getString(KEY_LAST_BROADCAST_ID, null)
    fun setLastBroadcastId(context: Context, id: String) { prefs(context).edit().putString(KEY_LAST_BROADCAST_ID, id).apply() }

    fun getInactiveDays(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val lastOpen = prefs(context).getLong(KEY_LAST_OPEN_MS, nowMs)
        val diffMs = (nowMs - lastOpen).coerceAtLeast(0L)
        return (diffMs / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun recordDismissed(context: Context) {
        val p = prefs(context)
        val streak = p.getInt(KEY_DISMISS_STREAK, 0) + 1
        val editor = p.edit()
        if (streak >= 5) {
            val backoffUntil = System.currentTimeMillis() + 18L * 60L * 60L * 1000L
            editor.putLong(KEY_SILENT_UNTIL_MS, backoffUntil)
            editor.putInt(KEY_DISMISS_STREAK, 0)
        } else {
            editor.putInt(KEY_DISMISS_STREAK, streak)
        }
        editor.apply()
    }

    fun isInSmartBackoff(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs < prefs(context).getLong(KEY_SILENT_UNTIL_MS, 0L)

    fun getSentTodayCount(context: Context, cal: Calendar): Int {
        val dayKey = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        val p = prefs(context)
        return if (p.getInt(KEY_SENT_TODAY_DAY, -1) == dayKey) {
            p.getInt(KEY_SENT_TODAY_COUNT, 0)
        } else {
            0
        }
    }

    fun getRecentSentIds(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_SENT_IDS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    fun recordSent(context: Context, id: String, cal: Calendar) {
        val p = prefs(context)
        val dayKey = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        val todayCount = if (p.getInt(KEY_SENT_TODAY_DAY, -1) == dayKey) {
            p.getInt(KEY_SENT_TODAY_COUNT, 0) + 1
        } else {
            1
        }
        val history = getRecentSentIds(context).toMutableList()
        history.remove(id)
        history.add(id)
        val trimmed = if (history.size > MAX_HISTORY_IDS) history.takeLast(MAX_HISTORY_IDS) else history

        p.edit()
            .putInt(KEY_SENT_TODAY_DAY, dayKey)
            .putInt(KEY_SENT_TODAY_COUNT, todayCount)
            .putString(KEY_SENT_IDS, trimmed.joinToString(","))
            .apply()
    }
}

object SuroBuddyEngine {
    /** Quiet Hours: 11:00 PM – 7:00 AM complete silence. */
    fun isQuietHours(cal: Calendar = Calendar.getInstance()): Boolean {
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return hour >= 23 || hour < 7
    }

    /** Computes next human-jittered delay in minutes (never lands on :00 or :30). */
    fun computeNextDelayMinutes(
        now: Calendar = Calendar.getInstance(),
        random: Random = Random.Default,
    ): Long {
        val baseDelayMinutes = random.nextInt(155, 295) // ~2.5h to ~4.9h unpredictable gap
        val target = (now.clone() as Calendar).apply { add(Calendar.MINUTE, baseDelayMinutes) }
        val hour = target.get(Calendar.HOUR_OF_DAY)

        // If target falls inside Quiet Hours (23:00–06:59), shift to next morning 07:13–08:47
        if (hour >= 23 || hour < 7) {
            if (hour >= 23) target.add(Calendar.DAY_OF_YEAR, 1)
            target.set(Calendar.HOUR_OF_DAY, 7 + random.nextInt(0, 2))
            target.set(Calendar.MINUTE, random.nextInt(11, 53))
        }

        // Human jitter: never exact :00 or :30
        val minute = target.get(Calendar.MINUTE)
        if (minute == 0 || minute == 30 || minute % 5 == 0) {
            val jitter = listOf(2, 3, 4, 7, 8, 11).random(random)
            target.add(Calendar.MINUTE, jitter)
        }

        val diffMin = ((target.timeInMillis - now.timeInMillis) / 60_000L).coerceAtLeast(35L)
        return diffMin
    }

    /** Short 25–45 min retry when a ping was deferred due to active foreground/audio playback. */
    fun computeShortRetryMinutes(
        now: Calendar = Calendar.getInstance(),
        random: Random = Random.Default,
    ): Long {
        val retryMinutes = random.nextInt(25, 46)
        val target = (now.clone() as Calendar).apply { add(Calendar.MINUTE, retryMinutes) }
        if (isQuietHours(target)) {
            return computeNextDelayMinutes(now, random)
        }
        return retryMinutes.toLong()
    }

    /** Always returns a real Buddy check-in for Owner Console live testing (bypasses quiet hours). */
    fun pickTestNotification(context: Context): SuroNotification {
        val now = Calendar.getInstance()
        val picked =
            pickNotification(context, now, ignoreQuietHours = true)
        if (picked != null) return picked
        val lastSong = SuroBuddyPrefs.getLastSong(context)
        val body =
            if (!lastSong.isNullOrBlank()) {
                "Suro Buddy is active! Last vibe: $lastSong — tap to jump right back in."
            } else {
                "Suro Buddy is active and showing your selected app icon. Ready for your next track!"
            }
        return SuroNotification(
            id = "buddy_test_${System.currentTimeMillis()}",
            title = "Suro Buddy Check-in ✦",
            body = body,
            bucket = NotificationBucket.ANYTIME,
        )
    }

    fun pickNotification(
        context: Context,
        now: Calendar = Calendar.getInstance(),
        random: Random = Random.Default,
        ignoreQuietHours: Boolean = false,
    ): SuroNotification? {
        if (!ignoreQuietHours && isQuietHours(now)) return null

        val recentIds = SuroBuddyPrefs.getRecentSentIds(context).toSet()
        val inactiveDays = SuroBuddyPrefs.getInactiveDays(context, now.timeInMillis)
        val lastSong = SuroBuddyPrefs.getLastSong(context)
        val lastArtist = SuroBuddyPrefs.getLastArtist(context)
        val currentSlot = timeSlotBucket(now.get(Calendar.HOUR_OF_DAY))
        val dayCode = dayOfWeekCode(now.get(Calendar.DAY_OF_WEEK))
        val isWeekend = dayCode == "SAT" || dayCode == "SUN"

        // 1. Prefer hand-crafted core pack (~55% weight) or modular natural engine (~45% weight)
        val hasFullBuddy = true
        val passOnlyBuckets =
            setOf(
                NotificationBucket.RECENT_SONG,
                NotificationBucket.ARTIST_AFFINITY,
                NotificationBucket.DISCOVERY,
            )
        val eligibleHandcrafted =
            HANDCRAFTED_PACK.filter { n ->
                n.id !in recentIds &&
                    (hasFullBuddy || n.bucket !in passOnlyBuckets) &&
                    matchesDayMask(n.dayMask, dayCode, isWeekend) &&
                    matchesBucket(n, currentSlot, inactiveDays, lastSong, lastArtist)
            }

        val useHandcrafted = eligibleHandcrafted.isNotEmpty() && random.nextFloat() < 0.58f
        val chosen =
            if (useHandcrafted) {
                // Prioritize comeback or day-specific when relevant
                val highPriority =
                    eligibleHandcrafted.filter {
                        (inactiveDays >= 3 && it.bucket == NotificationBucket.COMEBACK) ||
                            it.dayMask == dayCode
                    }
                if (highPriority.isNotEmpty() && random.nextFloat() < 0.65f) {
                    highPriority.random(random)
                } else {
                    eligibleHandcrafted.random(random)
                }
            } else {
                generateFromModularPools(
                    currentSlot = currentSlot,
                    inactiveDays = inactiveDays,
                    lastSong = lastSong,
                    lastArtist = lastArtist,
                    recentIds = recentIds,
                    random = random,
                ) ?: eligibleHandcrafted.randomOrNull(random)
            } ?: return null

        return chosen.copy(
            title = fillPlaceholders(chosen.title, lastSong, lastArtist),
            body = fillPlaceholders(chosen.body, lastSong, lastArtist),
        )
    }

    private fun fillPlaceholders(text: String, lastSong: String?, lastArtist: String?): String {
        var out = text
        if (lastSong != null) out = out.replace("{lastSong}", lastSong)
        if (lastArtist != null) out = out.replace("{lastArtist}", lastArtist)
        return out
    }

    private fun timeSlotBucket(hour: Int): NotificationBucket =
        when (hour) {
            in 7..11 -> NotificationBucket.MORNING
            in 12..16 -> NotificationBucket.AFTERNOON
            in 17..20 -> NotificationBucket.EVENING
            else -> NotificationBucket.NIGHT
        }

    private fun dayOfWeekCode(day: Int): String =
        when (day) {
            Calendar.MONDAY -> "MON"
            Calendar.TUESDAY -> "TUE"
            Calendar.WEDNESDAY -> "WED"
            Calendar.THURSDAY -> "THU"
            Calendar.FRIDAY -> "FRI"
            Calendar.SATURDAY -> "SAT"
            Calendar.SUNDAY -> "SUN"
            else -> "ALL"
        }

    private fun matchesDayMask(mask: String, dayCode: String, isWeekend: Boolean): Boolean =
        when (mask) {
            "ALL" -> true
            "WEEKEND" -> isWeekend
            "WEEKDAY" -> !isWeekend
            else -> mask == dayCode
        }

    private fun matchesBucket(
        n: SuroNotification,
        slot: NotificationBucket,
        inactiveDays: Int,
        lastSong: String?,
        lastArtist: String?,
    ): Boolean {
        if (n.minInactiveDays > 0 && inactiveDays < n.minInactiveDays) return false
        return when (n.bucket) {
            NotificationBucket.ANYTIME, NotificationBucket.DISCOVERY -> true
            NotificationBucket.MORNING, NotificationBucket.AFTERNOON, NotificationBucket.EVENING, NotificationBucket.NIGHT ->
                n.bucket == slot
            NotificationBucket.RECENT_SONG -> !lastSong.isNullOrBlank()
            NotificationBucket.ARTIST_AFFINITY -> !lastArtist.isNullOrBlank()
            NotificationBucket.COMEBACK -> inactiveDays >= n.minInactiveDays.coerceAtLeast(3)
        }
    }

    private fun generateFromModularPools(
        currentSlot: NotificationBucket,
        inactiveDays: Int,
        lastSong: String?,
        lastArtist: String?,
        recentIds: Set<String>,
        random: Random,
    ): SuroNotification? {
        repeat(12) {
            val poolChoice =
                when {
                    inactiveDays >= 3 && random.nextFloat() < 0.45f -> 4
                    (!lastSong.isNullOrBlank() || !lastArtist.isNullOrBlank()) && random.nextFloat() < 0.25f -> 4
                    (currentSlot == NotificationBucket.EVENING || currentSlot == NotificationBucket.NIGHT) && random.nextFloat() < 0.45f -> 3
                    else -> random.nextInt(1, 4)
                }

            val candidate =
                when (poolChoice) {
                    1 -> {
                        val t = random.nextInt(POOL1_TITLES.size)
                        val h = random.nextInt(POOL1_HOOKS.size)
                        val c = random.nextInt(POOL1_CLOSERS.size)
                        SuroNotification(
                            id = "SB_P1_${t}_${h}_$c",
                            title = POOL1_TITLES[t],
                            body = "${POOL1_HOOKS[h]} ${POOL1_CLOSERS[c]}",
                            bucket = NotificationBucket.ANYTIME,
                        )
                    }
                    2 -> {
                        val t = random.nextInt(POOL2_TITLES.size)
                        val r = random.nextInt(POOL2_ROASTS.size)
                        val p = random.nextInt(POOL2_PUNCHLINES.size)
                        SuroNotification(
                            id = "SB_P2_${t}_${r}_$p",
                            title = POOL2_TITLES[t],
                            body = "${POOL2_ROASTS[r]} ${POOL2_PUNCHLINES[p]}",
                            bucket = NotificationBucket.ANYTIME,
                        )
                    }
                    3 -> {
                        val t = random.nextInt(POOL3_TITLES.size)
                        val m = random.nextInt(POOL3_COMFORTS.size)
                        val c = random.nextInt(POOL3_CLOSERS.size)
                        SuroNotification(
                            id = "SB_P3_${t}_${m}_$c",
                            title = POOL3_TITLES[t],
                            body = "${POOL3_COMFORTS[m]} ${POOL3_CLOSERS[c]}",
                            bucket = currentSlot,
                        )
                    }
                    else -> {
                        val validContexts =
                            POOL4_CONTEXTS.indices.filter { idx ->
                                val txt = POOL4_CONTEXTS[idx]
                                (!txt.contains("{lastSong}") || !lastSong.isNullOrBlank()) &&
                                    (!txt.contains("{lastArtist}") || !lastArtist.isNullOrBlank())
                            }
                        if (validContexts.isEmpty()) return@repeat
                        val validTitles =
                            POOL4_TITLES.indices.filter { idx ->
                                !POOL4_TITLES[idx].contains("{lastArtist}") || !lastArtist.isNullOrBlank()
                            }
                        val t = validTitles.random(random)
                        val ctx = validContexts.random(random)
                        val n = random.nextInt(POOL4_NUDGES.size)
                        SuroNotification(
                            id = "SB_P4_${t}_${ctx}_$n",
                            title = POOL4_TITLES[t],
                            body = "${POOL4_CONTEXTS[ctx]} ${POOL4_NUDGES[n]}",
                            bucket = if (inactiveDays >= 3) NotificationBucket.COMEBACK else NotificationBucket.RECENT_SONG,
                        )
                    }
                }

            if (candidate.id !in recentIds) return candidate
        }
        return null
    }

    // ------------------------------------------------------------------------
    // Master Hand-Crafted Pack (SB_0001 - SB_0067)
    // ------------------------------------------------------------------------
    private val HANDCRAFTED_PACK: List<SuroNotification> = listOf(
        // A. Pure Dost Random Pings
        SuroNotification("SB_0001", "Oye 👀", "Paani piya aaj ya bas chai-coffee pe zinda hai? Ek glass pi le pehle 💧", NotificationBucket.ANYTIME),
        SuroNotification("SB_0002", "Sun na 🪑", "Seedha baith ja bhai, shrimp banke phone mat chala 😂", NotificationBucket.ANYTIME),
        SuroNotification("SB_0003", "Zaroori sawaal 🤔", "Chai ya coffee? Aur haan, galat jawab diya toh judge karunga ☕", NotificationBucket.ANYTIME),
        SuroNotification("SB_0004", "Sach bata 💛", "Aaj andar se sach mein kaisa feel ho raha hai? 'Theek hoon' wala nahi, asli wala 🫂", NotificationBucket.ANYTIME),
        SuroNotification("SB_0005", "Oye zinda hai? 👋", "Koi kaam nahi tha, bas dekh raha tha mera yaar gayab toh nahi ho gaya 😄", NotificationBucket.ANYTIME),
        SuroNotification("SB_0006", "Aankhon ka haal 👀", "2 minute phone side rakh ke khidki se bahar dekh le yaar, aankhein thak gayi hongi 🪟", NotificationBucket.ANYTIME),
        SuroNotification("SB_0007", "National sawaal 🌧️", "Garam Maggi ya pakode? Soch samajh ke bolna 🍜", NotificationBucket.ANYTIME),
        SuroNotification("SB_0008", "Khana khaya? 🍽️", "Time pe kha liya aaj ya kaam ke chakkar mein phir skip kar diya?", NotificationBucket.ANYTIME),
        SuroNotification("SB_0009", "Relatable fact 😂", "Hum sab kabhi na kabhi bina music chalaye earphones laga ke baithe hain, sirf logon se bachne ke liye 🎧", NotificationBucket.ANYTIME),
        SuroNotification("SB_0010", "Chhota sa win 🏆", "Aaj koi ek chhoti si acchi cheez hui? Chahe chai hi sahi bani ho, count hota hai ✨", NotificationBucket.ANYTIME),
        SuroNotification("SB_0011", "Overthinking band 🛑", "Jo baat 2 saal pehle hui thi uske baare mein abhi soch ke kuch nahi milega. Chal chhod 🍃", NotificationBucket.ANYTIME),
        SuroNotification("SB_0012", "Bas yun hi 🙂", "Aaj smile kiya ek baar bhi? Agar nahi, toh yeh faltu sa ping bas uske liye tha 💛", NotificationBucket.ANYTIME),
        SuroNotification("SB_0013", "Bata zara 🏔️", "Pahad pasand hain ya beach? Is ek jawab se insaan ki poori vibe pata chal jaati hai 🌊", NotificationBucket.ANYTIME),
        SuroNotification("SB_0014", "Phone check 🔋", "Battery kitni bachi hai? Charger paas rakh le warna 2% pe bhagega 😅", NotificationBucket.ANYTIME),
        SuroNotification("SB_0015", "Random yaad 📱", "Kisi purane dost ko aaj bina kisi kaam ke 'kaisa hai?' bhej ke dekh, dono ko accha lagega 🌻", NotificationBucket.ANYTIME),
        // B. Funny, Light Roast & Desi Banter
        SuroNotification("SB_0016", "Ek zaroori baat 👀", "Kuch nahi, bas check kar raha tha phone haath mein hai ya nahi. Ab utha hi liya hai toh ek gaana laga le 🎵", NotificationBucket.ANYTIME),
        SuroNotification("SB_0017", "Reels se bahar aa 😂", "Wahi 15-second ka audio 40 baar sun liya... kabhi poora 3 minute ka asli gaana bhi sun le bhai 📱", NotificationBucket.ANYTIME),
        SuroNotification("SB_0018", "Pakda gaya 🕵️", "Playlist mein 200 gaane bhar rakhe hain, par roz wahi 4 sunta hai na? 😂", NotificationBucket.ANYTIME),
        SuroNotification("SB_0019", "Bathroom concert 🎤", "Nahate waqt khud ko Arijit samajhta hai ya seedha rockstar? 🎸", NotificationBucket.ANYTIME),
        SuroNotification("SB_0020", "Classic move ⏭️", "Shuffle dabane ke baad 12 gaane skip karke wahi purana wala lagana. Legend hai tu 😂", NotificationBucket.ANYTIME),
        SuroNotification("SB_0021", "Sach bolna 🙈", "Sad song sunte waqt khidki ke bahar dekh ke tu bhi music video shoot karta hai na? 🎬", NotificationBucket.ANYTIME),
        SuroNotification("SB_0022", "Dimaag ke tabs 🧠", "Overthinking ke 47 browser tabs khul gaye hain dimaag mein. Ek mast track laga ke thoda RAM free kar 🎧", NotificationBucket.ANYTIME),
        SuroNotification("SB_0023", "Bluetooth darr 😅", "Speaker connect karte waqt woh 2 second ka darr ki kahin koi ajeeb gaana full volume pe na baj jaye 🔊", NotificationBucket.ANYTIME),
        SuroNotification("SB_0024", "Secret talent 🌟", "Lyrics bhool jaane pe full confidence se 'hmmm-na-na' gaana bhi ek art hai bhai 🎶", NotificationBucket.ANYTIME),
        SuroNotification("SB_0025", "Plot twist 😂", "Tujhe laga koi important message aaya hai... par main bas tera music buddy hoon 👋", NotificationBucket.ANYTIME),
        SuroNotification("SB_0026", "Earbuds ki shikayat ✊", "Tere earphones ne complaint ki hai ki kaafi der se koi acchi beat nahi mili unhe 🎧", NotificationBucket.ANYTIME),
        SuroNotification("SB_0027", "Bada jhoot 😅", "\"Aaj kuch naya sununga\" bolke 5 minute baad wahi purana comfort song baja dena 🔁", NotificationBucket.ANYTIME),
        SuroNotification("SB_0028", "Gym plot twist 💪", "Sabse bura tab lagta hai jab workout ke beech mein achanak koi breakup song baj jaye 😂", NotificationBucket.ANYTIME),
        SuroNotification("SB_0029", "Surprise ping ⚡", "Laga tha shaam ko message aayega? Nahi bhai, main kabhi bhi tapak sakta hoon 😎", NotificationBucket.ANYTIME),
        SuroNotification("SB_0030", "Oye VIP 👑", "Itna busy ho gaya ki apne favorite gaane ko bhi seen pe chhod diya?", NotificationBucket.ANYTIME),
        // C. Deep Care, Emotional & Dil-Se
        SuroNotification("SB_0031", "Thak gaya aaj? 🤍", "Koi baat nahi yaar. 5 minute sab side rakh, aankhein band kar aur bas ek halka gaana chalne de 🎧", NotificationBucket.EVENING),
        SuroNotification("SB_0032", "No pressure ping 💌", "App kholne ki zaroorat nahi hai. Bas haal poochne aaya tha, sab theek na? 🫂", NotificationBucket.ANYTIME),
        SuroNotification("SB_0033", "Heavy day tha? 🌧️", "Agar mann thoda bhari lag raha hai toh kisi ko kuch explain mat kar. Bas thoda slow ho ja 🍃", NotificationBucket.EVENING),
        SuroNotification("SB_0034", "Har din 10/10 nahi hota ☁️", "Kuch din bas nikal jaate hain, aur woh bhi bilkul theek hai yaar 💛", NotificationBucket.ANYTIME),
        SuroNotification("SB_0035", "Suno yaar 🫂", "Agar aaj ka din tough tha, toh koi nahi... nikal gaya na, aaj ke liye itna kaafi hai ✨", NotificationBucket.NIGHT),
        SuroNotification("SB_0036", "Quiet company 🌙", "Kabhi-kabhi baat karne se zyada bas chup-chaap ek soft gaana sunna accha lagta hai 🎶", NotificationBucket.NIGHT),
        SuroNotification("SB_0037", "Apni speed pe chal 🧭", "Kisi aur se race nahi lagani yaar. Teri apni pace bilkul sahi hai 💛", NotificationBucket.ANYTIME),
        SuroNotification("SB_0038", "Hey 🤍", "Jo bhi chal raha hai, ek-ek karke sab sort ho jayega. Abhi zyada load mat le 🌿", NotificationBucket.ANYTIME),
        SuroNotification("SB_0039", "Dil chu jaati hain 🎶", "Ajeeb hai na, kabhi kisi gaane ki ek line wahi bol deti hai jo hum khud nahi bol paate 💭", NotificationBucket.NIGHT),
        SuroNotification("SB_0040", "Hamesha side hoon 🤝", "Koi bole ya na bole, main yahin hoon yaar. Jab mann kare aa jana 💛", NotificationBucket.ANYTIME),
        SuroNotification("SB_0041", "Energy bacha ke rakh ✨", "Har chhoti baat pe dimaag kharab mat kar. Teri peace zyada important hai 🕊️", NotificationBucket.ANYTIME),
        SuroNotification("SB_0042", "Rest le le 🛋️", "Har waqt productive rehna zaroori nahi hota. Thak gaya hai toh guilty mat feel kar, aaram kar 🤍", NotificationBucket.EVENING),
        // D. Clock-Locked Daily Vibes
        SuroNotification("SB_0043", "Good morning yaar ☀️", "Uth gaya? 2 minute aaram se stretch kar le, phir din start kar 🌱", NotificationBucket.MORNING),
        SuroNotification("SB_0044", "Subah ki chai ☕", "Fresh chai aur bilkul halka sa acoustic gaana, din ki shuruwat apne aap set ho jaati hai ✨", NotificationBucket.MORNING),
        SuroNotification("SB_0045", "Dopahar ki neend 😴", "Lunch ke baad susti aa rahi hai na? Muh dho le aur koi fresh upbeat track laga ⚡", NotificationBucket.AFTERNOON),
        SuroNotification("SB_0046", "Coffee break ☕", "Kaam se 10 minute ka break le le yaar, dimaag refresh hoga tabhi speed wapas aayegi 💻", NotificationBucket.AFTERNOON),
        SuroNotification("SB_0047", "5 baje ki chai 🫖", "Shaam ki chai bina kisi acchi baat ya gaane ke adhoori lagti hai na? 🌇", NotificationBucket.EVENING),
        SuroNotification("SB_0048", "Golden hour 🌅", "Shaam ke 5:30-6:30 ka time sabse mast hota hai. 5 minute bahar dekh aur ek pyaara gaana sun ✨", NotificationBucket.EVENING),
        SuroNotification("SB_0049", "Ghar aa gaya? 🏡", "Jootey utaar, paani pi aur ab thoda aaram se unwind kar 😌", NotificationBucket.EVENING),
        SuroNotification("SB_0050", "9:30 PM slow-down 🕯️", "Ab screen brightness kam kar aur thode slow, warm tracks pe shift ho ja 🌙", NotificationBucket.NIGHT),
        SuroNotification("SB_0051", "Sleep Timer buddy 🌌", "Sone se pehle last gaana sunna ho toh Sleep Timer laga de, Suro khud band ho jayega 😴", NotificationBucket.NIGHT, featureFlag = "sleep_timer"),
        SuroNotification("SB_0052", "Chalo main bhi chup 🦉", "11 bajne wale hain, ab main bhi shaant ho jaunga taaki tu aaram se so sake. Good night yaar! 🌙", NotificationBucket.NIGHT),
        // E. Weekday & Weekend Locked
        SuroNotification("SB_0053", "Monday survival ☕", "Monday sabko thoda heavy lagta hai. Ek accha upbeat gaana start aasaan kar deta hai 🚀", NotificationBucket.MORNING, dayMask = "MON"),
        SuroNotification("SB_0054", "Aadha hafta done 🐫", "Wednesday aa gaya bhai! Thoda sa aur, phir weekend aa hi raha hai 😄", NotificationBucket.AFTERNOON, dayMask = "WED"),
        SuroNotification("SB_0055", "Friday glow 🎉", "Hafta khatam! Ab kaam side rakh aur thoda chill karne ka mood bana 🎧", NotificationBucket.EVENING, dayMask = "FRI"),
        SuroNotification("SB_0056", "Saturday night ✨", "Chahe bahar ja ya ghar pe aaram kar, weekend ka mood solid rakhna 🍕", NotificationBucket.EVENING, dayMask = "SAT"),
        SuroNotification("SB_0057", "Sunday morning ☀️", "Aaj koi alarm nahi, koi jaldi nahi. Bas aaram se chai aur teri favorite playlist ☕", NotificationBucket.MORNING, dayMask = "SUN"),
        SuroNotification("SB_0058", "Sunday shaam 😂", "Monday ka stress aane se pehle koi mast playlist laga le bhai 🎶", NotificationBucket.EVENING, dayMask = "SUN"),
        // F. Personalized History, Features & Warm Comeback
        SuroNotification("SB_0059", "Wahi mood hai aaj? 🎧", "Pichli baar tune '{lastSong}' repeat kiya tha. Aaj bhi wahi chalayein? 🔁", NotificationBucket.RECENT_SONG),
        SuroNotification("SB_0060", "{lastArtist} vibe 🎶", "Taste toh solid hai teri, {lastArtist} ka koi aur track sunne ka mann hai aaj? ✨", NotificationBucket.ARTIST_AFFINITY),
        SuroNotification("SB_0061", "4D mein try kiya? 🎧", "'{lastSong}' ko ek baar 4D Studio pe sun ke dekh, vocals aur clean lagenge ✨", NotificationBucket.RECENT_SONG, featureFlag = "4d_studio"),
        SuroNotification("SB_0062", "Cassette nostalgia 📼", "Yaad hai pencil se cassette reel ghumate the? Suro ke Cassette mode pe aaj koi 90s track baja ke dekh 💛", NotificationBucket.DISCOVERY, featureFlag = "cassette"),
        SuroNotification("SB_0063", "Story Card worthy 💌", "'{lastSong}' ki vibe itni acchi hai ki iska ek aesthetic Story Card banta hai 📸", NotificationBucket.RECENT_SONG, featureFlag = "story_card"),
        SuroNotification("SB_0064", "Vinyl spin 💿", "Sone se pehle Vintage Vinyl par ek classic track, mast wind-down habit hai 🌙", NotificationBucket.NIGHT, featureFlag = "vinyl"),
        SuroNotification("SB_0065", "Arre bade log 👋", "Kaafi din baad! Sab badhiya chal raha hai na? Jab free ho tab milte hain 💛", NotificationBucket.COMEBACK, minInactiveDays = 3),
        SuroNotification("SB_0066", "Busy week? 🌿", "Lagta hai kaafi kaam tha pichle kuch dinon se. Koi baat nahi, jab relax karna ho Suro yahin hai 🫂", NotificationBucket.COMEBACK, minInactiveDays = 7),
        SuroNotification("SB_0067", "Hey stranger 😄", "Kaafi time ho gaya! Bas check kar raha tha sab theek hai na? Apna khayal rakhna yaar 🤍", NotificationBucket.COMEBACK, minInactiveDays = 14),
    )

    // ------------------------------------------------------------------------
    // Modular Natural Combination Pools (2,000+ Unique Natural Variations)
    // ------------------------------------------------------------------------
    private val POOL1_TITLES = listOf(
        "Oye 👀", "Sun na 👋", "Ek baat bata 🤔", "Hey yaar 💛", "Random ping ⚡",
        "Kya scene hai 😄", "Arre sun 💬", "Chhota check 🌿", "Oye hero 😎", "Bas yun hi ✨",
    )
    private val POOL1_HOOKS = listOf(
        "Paani piya aaj properly ya phir bhool gaya? 💧",
        "Khana time pe kha liya ya kaam mein atka hua hai? 🍽️",
        "2 minute screen se nazar hata ke aankhon ko aaram de de 👀",
        "Seedha baith ja bhai, kamar akad jayegi 🪑",
        "Aaj koi ek chhoti si cheez hui jispe smile aayi? 🙂",
        "Kaam bahut zyada ho gaya kya aaj? 💻",
        "Bahar ka mausam dekha aaj? Thodi fresh hawa le le 🪟",
        "Aaj ka din 1 se 10 mein kahan chal raha hai? 🎯",
        "Kisi purane dost ki yaad aayi aaj? Ek 'kaise ho' bhej de 📱",
        "Khud pe thoda kam strict reh yaar aaj 🌻",
    )
    private val POOL1_CLOSERS = listOf(
        "Baaki sab badhiya chal raha hai na? 💛",
        "Koi pressure nahi, bas yaad aa gayi toh ping kar diya 🫂",
        "Thoda break bhi zaroori hota hai bhai 🍃",
        "Apna khayal rakhna, duniya kahin nahi bhaag rahi ✨",
        "Aur haan, thoda muskura bhi le 😄",
    )

    private val POOL2_TITLES = listOf(
        "Pakda gaya 😂", "Oye DJ 🎛️", "Sach bolna 🙈", "Vibe police 🚔", "Suno ek raaz 🤫",
        "Bada jhoot 😅", "Mood audit 📋", "Plot twist ⚡", "Earphones ro rahe hain 🎧", "Ek dare 🎯",
    )
    private val POOL2_ROASTS = listOf(
        "Playlist mein 200 gaane hain par roz wahi 4 bajata hai na? 🔁",
        "Wahi 15-second ki reel 40 baar sun li, ab asli gaana sun le 📱",
        "Shuffle karke 10 gaane skip karna tera daily cardio hai 😂",
        "Sad song pe khidki se bahar dekh ke music video bana raha hai na? 🎬",
        "Bathroom mein gaate waqt full concert wali feel aati hai na? 🎤",
        "Wi-Fi full speed pe hai aur tu sannate mein baitha hai 🤨",
        "\"Aaj kuch naya sununga\" bolke phir wahi purana gaana laga diya 😅",
        "Overthinking ke 50 tabs khul gaye hain dimaag mein 🧠",
        "Lyrics bhool jaane pe 'hmmm-na-na' gaana tera secret talent hai 🌟",
        "Tere earbuds complaint kar rahe hain ki aaj koi banger nahi baja ✊",
    )
    private val POOL2_PUNCHLINES = listOf(
        "Ab phone utha hi liya hai toh ek mast track laga le 🎵",
        "3 minute ka music break kisi ka schedule nahi bigadta bhai 😎",
        "Chal ab thoda mood charge kar lete hain ⚡",
        "Koi judge nahi kar raha, jo dil kare wahi baja 🎧",
        "Aaj ka dosti tax: ek banger sun aur smile kar 😁",
    )

    private val POOL3_TITLES = listOf(
        "Thak gaya aaj? 🤍", "Dil se pooch raha hoon 💛", "Thoda ruk ja ⏳", "Bas saath hoon 🫂", "No pressure 💌",
        "Suno yaar 🌿", "Heavy day tha? 🌧️", "Sukoon ka pal 🕊️", "Apna khayal rakh 🌻", "Quiet check-in 🌙",
    )
    private val POOL3_COMFORTS = listOf(
        "Har din perfect nahi hota, kuch din bas nikal jaate hain ☁️",
        "Agar mann thoda bhari hai toh kisi ko kuch explain karne ki zaroorat nahi 🍃",
        "Poora din bhaag-daud mein nikal gaya, ab 5 minute sirf apne liye nikaal 🛋️",
        "Jo cheezein control mein nahi hain unhe aaj ke liye chhod de 🌊",
        "Tu jitna sochta hai usse kaafi better kar raha hai life mein ✨",
        "Har waqt productive rehna zaroori nahi hota yaar 💛",
        "Kisi aur se race nahi lagani, teri apni speed bilkul sahi hai 🧭",
        "Bure din hamesha nahi tikte, sab ek-ek karke sort ho jayega 🌅",
        "Aaj tune jitni bhi koshish ki, uski poori value hai 🌟",
        "Kabhi-kabhi baat karne se zyada bas ek soft gaana sunna sukoon deta hai 🎶",
    )
    private val POOL3_CLOSERS = listOf(
        "App kholna zaroori nahi, bas tera haal poochne aaya tha 🤍",
        "Aankhein band kar aur thoda aaram se saans le 🌬️",
        "Main hamesha teri side hoon yaar 🫂",
        "Aaj ka stress yahin chhod de, ab relax kar 🌙",
        "Comfortable volume pe koi apna comfort track laga le 🎧",
    )

    private val POOL4_TITLES = listOf(
        "Yaad hai yeh? 🎧", "Wahi mood hai? 🔁", "Arre bade log 👋", "{lastArtist} vibe 🎶", "Jahan chhoda tha ▶️",
        "Miss you yaar 💛", "Safe bet ✨", "Busy week? 🌿", "Classic choice 💿", "Bas hello 🤍",
    )
    private val POOL4_CONTEXTS = listOf(
        "Pichli baar tune '{lastSong}' kaafi repeat kiya tha 🎵",
        "{lastArtist} ke gaano mein kuch toh alag hi jaadu hai ✨",
        "'{lastSong}' abhi bhi teri recent list mein wait kar raha hai 🎧",
        "Kaafi din se mulakat nahi hui, lagta hai kaafi busy tha 💼",
        "Jab kuch samajh na aaye kya sunna hai, tab '{lastSong}' best lagta hai 🛋️",
        "{lastArtist} ka koi slow ya acoustic track aaj shaam fit baithega 🌇",
        "Kaafi time ho gaya saath mein koi accha gaana sune 🎶",
        "Teri playlist kaafi classy ban rahi hai yaar 🏆",
        "'{lastSong}' ki vibe itni solid hai ki kabhi purana nahi lagta 🔁",
        "Roz aana zaroori nahi hota, jab mann kare tab aa jaya kar 💛",
    )
    private val POOL4_NUDGES = listOf(
        "Aaj bhi wahi chalayein ya kuch naya try karein? 🤔",
        "Jab free time mile tab aaram se enjoy karna 🌿",
        "1 tap mein wapas apni duniya mein aa ja ✨",
        "Bas check kar raha tha sab badhiya hai na? 🫂",
        "Teri saari favorite melodies yahin safe hain 💛",
    )
}
