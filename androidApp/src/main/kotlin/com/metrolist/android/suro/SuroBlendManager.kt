package com.metrolist.android.suro

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

data class SuroTasteSong(
    val id: String,
    val title: String,
    val artist: String,
)

data class SuroUserTaste(
    val uid: String = "",
    val name: String = "",
    val songs: List<SuroTasteSong> = emptyList(),
    val timeBuckets: List<Int> = listOf(0, 0, 0, 0), // Morning, Afternoon, Evening, LateNight
)

data class SuroBlendResult(
    val code: String,
    val friendAName: String,
    val friendBName: String,
    val isLocked: Boolean,
    val songsNeeded: Int,
    val totalMatchPercent: Int,
    val commonSongsPercent: Int,
    val sharedArtistsPercent: Int,
    val timingMatchPercent: Int,
    val blendedSongs: List<SuroTasteSong>,
)

object SuroBlendManager {
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    private const val MIN_SONGS_FOR_MATCH = 10

    private var lastTasteUploadMs = 0L
    suspend fun recordSongPlay(song: SuroTasteSong) {
        val user = auth.currentUser ?: return; val now = System.currentTimeMillis(); if (lastTasteUploadMs > 0L && now - lastTasteUploadMs < 1_800_000L) return
        val docRef = firestore.collection("user_taste").document(user.uid)
        val snap = runCatching { docRef.get().await() }.getOrNull() ?: return
        val existing = parseTaste(user.uid, snap?.data)

        val updatedSongs =
            (listOf(song) + existing.songs.filterNot { it.id == song.id }).take(50)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val bucketIdx =
            when (hour) {
                in 5..11 -> 0
                in 12..16 -> 1
                in 17..21 -> 2
                else -> 3
            }
        val buckets = existing.timeBuckets.toMutableList()
        while (buckets.size < 4) buckets.add(0)
        buckets[bucketIdx] = buckets[bucketIdx] + 1

        val payload =
            mapOf(
                "uid" to user.uid,
                "name" to (user.displayName?.ifBlank { null } ?: user.email.orEmpty().substringBefore("@")),
                "songs" to updatedSongs.map { mapOf("id" to it.id, "title" to it.title, "artist" to it.artist) },
                "timeBuckets" to buckets,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        docRef.set(payload, SetOptions.merge()).await(); lastTasteUploadMs = now
    }

    suspend fun createBlendInvite(): String {
        val user = auth.currentUser ?: error("Please sign in first")
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        val code = "SURO-$suffix"
        val name = user.displayName?.ifBlank { null } ?: user.email.orEmpty().substringBefore("@")

        val payload =
            mapOf(
                "code" to code,
                "creatorUid" to user.uid,
                "creatorName" to name,
                "partnerUid" to "",
                "partnerName" to "",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        firestore.collection("blends").document(code).set(payload).await()
        return code
    }

    suspend fun joinAndComputeBlend(rawCode: String): SuroBlendResult {
        val user = auth.currentUser ?: error("Please sign in first")
        val code = rawCode.trim().uppercase()
        val blendRef = firestore.collection("blends").document(code)
        val blendDoc = blendRef.get().await()
        require(blendDoc.exists()) { "Blend code $code not found." }

        val creatorUid = blendDoc.getString("creatorUid").orEmpty()
        val creatorName = blendDoc.getString("creatorName").orEmpty().ifBlank { "Friend" }
        var partnerUid = blendDoc.getString("partnerUid").orEmpty()
        var partnerName = blendDoc.getString("partnerName").orEmpty()
        require(creatorUid != user.uid) { "Use a friend's Blend code." }

        if (partnerUid.isBlank() && creatorUid != user.uid) {
            partnerUid = user.uid
            partnerName = user.displayName?.ifBlank { null } ?: user.email.orEmpty().substringBefore("@")
            blendRef
                .update(
                    mapOf(
                        "partnerUid" to partnerUid,
                        "partnerName" to partnerName,
                    ),
                ).await()
        }

        val uidA = creatorUid
        val uidB = partnerUid.ifBlank { user.uid }
        val tasteA = fetchTaste(uidA, creatorName)
        val tasteB = fetchTaste(uidB, partnerName.ifBlank { "You" })

        val minCount = min(tasteA.songs.size, tasteB.songs.size)
        val isLocked = minCount < MIN_SONGS_FOR_MATCH
        val needed = (MIN_SONGS_FOR_MATCH - minCount).coerceAtLeast(0)

        val idsA = tasteA.songs.map { it.id }.toSet()
        val idsB = tasteB.songs.map { it.id }.toSet()
        val songUnion = (idsA + idsB).size.coerceAtLeast(1)
        val commonSongsPct = ((idsA.intersect(idsB).size.toDouble() / songUnion) * 100.0).roundToInt()

        val artistsA = tasteA.songs.map { it.artist.lowercase().trim() }.filter { it.isNotBlank() }.toSet()
        val artistsB = tasteB.songs.map { it.artist.lowercase().trim() }.filter { it.isNotBlank() }.toSet()
        val artistUnion = (artistsA + artistsB).size.coerceAtLeast(1)
        val sharedArtistsPct = ((artistsA.intersect(artistsB).size.toDouble() / artistUnion) * 100.0).roundToInt()

        val timingPct = (cosineSimilarity(tasteA.timeBuckets, tasteB.timeBuckets) * 100.0).roundToInt()

        val totalMatch =
            if (isLocked) {
                0
            } else {
                (commonSongsPct * 0.40 + sharedArtistsPct * 0.35 + timingPct * 0.25)
                    .roundToInt()
                    .coerceIn(0, 100)
            }

        val interleaved = mutableListOf<SuroTasteSong>()
        val seen = mutableSetOf<String>()
        val maxLen = maxOf(tasteA.songs.size, tasteB.songs.size)
        for (i in 0 until maxLen) {
            tasteA.songs.getOrNull(i)?.let { if (seen.add(it.id)) interleaved.add(it) }
            tasteB.songs.getOrNull(i)?.let { if (seen.add(it.id)) interleaved.add(it) }
        }

        return SuroBlendResult(
            code = code,
            friendAName = tasteA.name.ifBlank { creatorName },
            friendBName = tasteB.name.ifBlank { partnerName.ifBlank { "You" } },
            isLocked = isLocked,
            songsNeeded = needed,
            totalMatchPercent = totalMatch,
            commonSongsPercent = commonSongsPct,
            sharedArtistsPercent = sharedArtistsPct,
            timingMatchPercent = timingPct,
            blendedSongs = interleaved.take(40),
        )
    }

    private suspend fun fetchTaste(
        uid: String,
        fallbackName: String,
    ): SuroUserTaste {
        if (uid.isBlank()) return SuroUserTaste(name = fallbackName)
        val snap = runCatching { firestore.collection("user_taste").document(uid).get().await() }.getOrNull()
        val parsed = parseTaste(uid, snap?.data)
        return if (parsed.name.isBlank()) parsed.copy(name = fallbackName) else parsed
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseTaste(
        uid: String,
        data: Map<String, Any>?,
    ): SuroUserTaste {
        if (data == null) return SuroUserTaste(uid = uid)
        val name = data["name"] as? String ?: ""
        val rawSongs = data["songs"] as? List<Map<String, Any>> ?: emptyList()
        val songs =
            rawSongs.mapNotNull { m ->
                val id = m["id"] as? String ?: return@mapNotNull null
                SuroTasteSong(
                    id = id,
                    title = m["title"] as? String ?: "",
                    artist = m["artist"] as? String ?: "",
                )
            }
        val rawBuckets = data["timeBuckets"] as? List<Number> ?: emptyList()
        val buckets = (0 until 4).map { idx -> rawBuckets.getOrNull(idx)?.toInt() ?: 0 }
        return SuroUserTaste(uid = uid, name = name, songs = songs, timeBuckets = buckets)
    }

    private fun cosineSimilarity(
        a: List<Int>,
        b: List<Int>,
    ): Double {
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in 0 until min(a.size, b.size)) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        if (magA == 0.0 || magB == 0.0) return 0.0
        return (dot / (sqrt(magA) * sqrt(magB))).coerceIn(0.0, 1.0)
    }
}
