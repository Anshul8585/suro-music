package com.metrolist.android.suro.pass
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
data class SuroFeedbackItem(val id: String, val email: String, val rating: Int, val message: String, val seen: Boolean, val createdAtMs: Long, val seenAtMs: Long, val hoursLeft: Long)
object SuroFeedbackController {
    private val _mode = MutableStateFlow<String?>(null)
    val mode = _mode.asStateFlow()
    fun openReportProblem() { _mode.value = "problem" }
    fun openFeedback() { _mode.value = "feedback" }
    fun dismiss() { _mode.value = null }
}
object SuroFeedbackRepository {
    private const val SEEN_TTL_MS = 24L * 60L * 60L * 1000L
    private const val UNSEEN_TTL_MS = 72L * 60L * 60L * 1000L
    suspend fun submitProblem(message: String): Result<Unit> = withContext(Dispatchers.IO) { runCatching { val u = FirebaseAuth.getInstance().currentUser ?: error("Please sign in first."); SuroRateLimiter.requireAllowed("submit_problem", 30_000L); val data = mapOf("uid" to (u.uid), "email" to ((u.email ?: "")), "kind" to "problem", "message" to message.replace(Regex("[\\u202A-\\u202E\\u2066-\\u2069\\u200E\\u200F\\uFEFF]"), "").replace(Regex("\\p{M}{3,}"), "").trim().take(1500), "utr" to "", "status" to "open", "createdAtMs" to SuroExactExpiryClock.nowMs()); FirebaseFirestore.getInstance().collection("support_messages").add(data).await(); Unit } }
    suspend fun submitFeedback(rating: Int, message: String): Result<Unit> = withContext(Dispatchers.IO) { runCatching { val u = FirebaseAuth.getInstance().currentUser ?: error("Please sign in first."); SuroRateLimiter.requireAllowed("submit_feedback", 30_000L); val data = mapOf("uid" to (u.uid), "email" to ((u.email ?: "")), "kind" to "feedback", "rating" to rating.coerceIn(1, 5), "message" to message.replace(Regex("[\\u202A-\\u202E\\u2066-\\u2069\\u200E\\u200F\\uFEFF]"), "").replace(Regex("\\p{M}{3,}"), "").trim().take(1500), "seen" to false, "seenAtMs" to 0L, "createdAtMs" to SuroExactExpiryClock.nowMs()); FirebaseFirestore.getInstance().collection("support_messages").add(data).await(); Unit } }
    suspend fun fetchAndPruneFeedback(): List<SuroFeedbackItem> = withContext(Dispatchers.IO) {
        runCatching {
            val now = SuroExactExpiryClock.nowMs()
            val snap = FirebaseFirestore.getInstance().collection("support_messages").orderBy("createdAtMs", Query.Direction.DESCENDING).limit(80).get().await()
            val live = mutableListOf<SuroFeedbackItem>()
            for (doc in snap.documents) {
                if (doc.getString("kind") != "feedback") continue
                val seen = doc.getBoolean("seen") ?: false; val created = doc.getLong("createdAtMs") ?: now; val seenAt = doc.getLong("seenAtMs") ?: 0L
                val expiryAt = if (seen && seenAt > 0L) seenAt + SEEN_TTL_MS else created + UNSEEN_TTL_MS
                if (now >= expiryAt) { runCatching { doc.reference.delete().await() }; continue }
                val hrs = ((expiryAt - now) / 3_600_000L).coerceAtLeast(1L)
                live += SuroFeedbackItem(doc.id, doc.getString("email").orEmpty().ifBlank { "Suro User" }, (doc.getLong("rating") ?: 5L).toInt().coerceIn(1, 5), doc.getString("message").orEmpty(), seen, created, seenAt, hrs)
            }
            live.sortedWith(compareBy<SuroFeedbackItem> { it.seen }.thenByDescending { it.createdAtMs })
        }.getOrDefault(emptyList())
    }
    suspend fun fetchAndPruneFeedbackResult(): Result<List<SuroFeedbackItem>> = withContext(Dispatchers.IO) { runCatching { val now = SuroExactExpiryClock.nowMs(); val snap = FirebaseFirestore.getInstance().collection("support_messages").orderBy("createdAtMs", Query.Direction.DESCENDING).limit(80).get().await(); val live = mutableListOf<SuroFeedbackItem>(); for (doc in snap.documents) { if (doc.getString("kind") != "feedback") continue; val seen = doc.getBoolean("seen") ?: false; val created = doc.getLong("createdAtMs") ?: now; val seenAt = doc.getLong("seenAtMs") ?: 0L; val expiryAt = if (seen && seenAt > 0L) seenAt + SEEN_TTL_MS else created + UNSEEN_TTL_MS; if (now >= expiryAt) { runCatching { doc.reference.delete().await() }; continue }; val hrs = ((expiryAt - now) / 3_600_000L).coerceAtLeast(1L); live += SuroFeedbackItem(doc.id, doc.getString("email").orEmpty().ifBlank { "Suro User" }, (doc.getLong("rating") ?: 5L).toInt().coerceIn(1, 5), doc.getString("message").orEmpty(), seen, created, seenAt, hrs) }; live.sortedWith(compareBy<SuroFeedbackItem> { it.seen }.thenByDescending { it.createdAtMs }) } }
    suspend fun markSeen(id: String): Result<Unit> = withContext(Dispatchers.IO) { runCatching { FirebaseFirestore.getInstance().collection("support_messages").document(id).set(mapOf("seen" to true, "seenAtMs" to SuroExactExpiryClock.nowMs()), SetOptions.merge()).await(); Unit } }
}
