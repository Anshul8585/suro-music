package com.metrolist.android.suro.pass

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object SuroPassV2Repository {
    const val OWNER_EMAIL = "arlegend887@gmail.com"
    const val SUPPORT_INSTAGRAM_HANDLE = "@suro.labs"
    const val SUPPORT_INSTAGRAM_URL = "https://instagram.com/suro.labs"

    fun isOwnerEmail(email: String?): Boolean =
        email?.trim()?.equals(OWNER_EMAIL, ignoreCase = true) == true

    suspend fun isDuplicateUtr(utr: String): Boolean =
        withContext(Dispatchers.IO) {
            val clean = utr.trim().uppercase()
            if (clean.isBlank()) return@withContext false
            runCatching {
                !FirebaseFirestore
                    .getInstance()
                    .collection("orders")
                    .whereEqualTo("utr", clean)
                    .limit(1)
                    .get()
                    .await()
                    .isEmpty
            }.getOrDefault(false)
        }

    suspend fun submitSupportTicket(
        email: String,
        message: String,
        utr: String = "",
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: error("Please sign in first.")
                SuroRateLimiter.requireAllowed("submit_support", 30_000L)
                val data =
                    mapOf(
                        "uid" to uid,
                        "email" to email.trim(),
                        "message" to message.trim(),
                        "utr" to utr.trim().uppercase(),
                        "status" to "open",
                        "createdAtMs" to SuroExactExpiryClock.nowMs(),
                    )
                FirebaseFirestore.getInstance().collection("support_messages").add(data).await()
                Unit
            }
        }

    suspend fun fetchSupportTickets(): List<SuroSupportTicket> =
        withContext(Dispatchers.IO) {
            runCatching {
                val snap =
                    FirebaseFirestore
                        .getInstance()
                        .collection("support_messages")
                        .orderBy("createdAtMs", Query.Direction.DESCENDING)
                        .limit(50)
                        .get()
                        .await()
                snap.documents.filter { it.getString("kind") != "feedback" }.map { doc ->
                    SuroSupportTicket(
                        id = doc.id,
                        uid = doc.getString("uid").orEmpty(),
                        email = doc.getString("email").orEmpty(),
                        message = doc.getString("message").orEmpty(),
                        utr = doc.getString("utr").orEmpty(),
                        status = doc.getString("status") ?: "open",
                        createdAtMs = doc.getLong("createdAtMs") ?: 0L,
                    )
                }
            }.getOrDefault(emptyList())
        }
    suspend fun fetchSupportTicketsResult(): Result<List<SuroSupportTicket>> = withContext(Dispatchers.IO) { runCatching { val snap = FirebaseFirestore.getInstance().collection("support_messages").orderBy("createdAtMs", Query.Direction.DESCENDING).limit(50).get().await(); snap.documents.filter { it.getString("kind") != "feedback" }.map { doc -> SuroSupportTicket(id = doc.id, uid = doc.getString("uid").orEmpty(), email = doc.getString("email").orEmpty(), message = doc.getString("message").orEmpty(), utr = doc.getString("utr").orEmpty(), status = doc.getString("status") ?: "open", createdAtMs = doc.getLong("createdAtMs") ?: 0L) } } }

    suspend fun markTicketResolved(ticketId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                FirebaseFirestore
                    .getInstance()
                    .collection("support_messages")
                    .document(ticketId)
                    .set(mapOf("status" to "resolved"), SetOptions.merge())
                    .await()
                Unit
            }
        }

    suspend fun fetchOwnerAlertSummary(email: String?): SuroOwnerAlertSummary =
        withContext(Dispatchers.IO) {
            if (!isOwnerEmail(email)) return@withContext SuroOwnerAlertSummary()
            runCatching {
                val db = FirebaseFirestore.getInstance()
                val pendingOrders =
                    db.collection("orders").whereEqualTo("status", "PENDING").count().get(AggregateSource.SERVER).await().count.toInt()
                val openMsgs =
                    db.collection("support_messages").whereEqualTo("status", "open").count().get(AggregateSource.SERVER).await().count.toInt()
                SuroOwnerAlertSummary(pendingOrdersCount = pendingOrders, openMessagesCount = openMsgs)
            }.getOrDefault(SuroOwnerAlertSummary())
        }

    suspend fun fetchPendingActivation(uid: String): SuroPendingActivation =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = FirebaseFirestore.getInstance().collection("users").document(uid).get().await()
                SuroPendingActivation(
                    pendingDays = (doc.getLong("pendingPassDays") ?: 0L).toInt(),
                    planLabel = doc.getString("pendingPlanLabel") ?: "Suro Pass",
                    approvedAtMs = doc.getLong("approvedAtMs") ?: 0L,
                    activatedAtMs = doc.getLong("activatedAtMs") ?: 0L,
                    expiresAtMs = doc.getLong("passExpiresAtMs") ?: 0L,
                    celebrationSeen = doc.getBoolean("celebrationSeen") ?: true,
                )
            }.getOrDefault(SuroPendingActivation())
        }

    suspend fun claimPendingActivation(uid: String): SuroPendingActivation? =
        withContext(Dispatchers.IO) {
            runCatching {
                val current = fetchPendingActivation(uid)
                if (current.pendingDays <= 0) return@runCatching null
                val startMs = SuroExactExpiryClock.nowMs()
                val expiresMs = SuroExactExpiryClock.computeExpiryMs(startMs, current.pendingDays)
                val update =
                    mapOf(
                        "activatedAtMs" to startMs,
                        "passExpiresAtMs" to expiresMs,
                        "pendingPassDays" to 0,
                        "celebrationSeen" to true,
                        "tier" to "ACTIVE_PASS",
                    )
                FirebaseFirestore
                    .getInstance()
                    .collection("users")
                    .document(uid)
                    .set(update, SetOptions.merge())
                    .await()
                current.copy(
                    pendingDays = 0,
                    activatedAtMs = startMs,
                    expiresAtMs = expiresMs,
                    celebrationSeen = true,
                )
            }.getOrNull()
        }

    suspend fun publishBroadcast(
        title: String,
        body: String,
        target: String = "all",
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val payload =
                    mapOf(
                        "id" to "bc_$now",
                        "title" to title.trim(),
                        "body" to body.trim(),
                        "target" to target,
                        "sentAtMs" to now,
                    )
                FirebaseFirestore
                    .getInstance()
                    .collection("suro_config")
                    .document("broadcast")
                    .set(payload, SetOptions.merge())
                    .await()
                Unit
            }
        }

    suspend fun fetchLatestBroadcast(): SuroBroadcastMessage? =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc =
                    FirebaseFirestore
                        .getInstance()
                        .collection("suro_config")
                        .document("broadcast")
                        .get()
                        .await()
                val id = doc.getString("id") ?: return@runCatching null
                SuroBroadcastMessage(
                    id = id,
                    title = doc.getString("title").orEmpty(),
                    body = doc.getString("body").orEmpty(),
                    target = doc.getString("target") ?: "all",
                    sentAtMs = doc.getLong("sentAtMs") ?: 0L,
                )
            }.getOrNull()
        }

    suspend fun saveLiveUpiConfig(
        upiId: String,
        payeeName: String,
        monthlyInr: Int,
        quarterlyInr: Int,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val data =
                    mapOf(
                        "upiId" to upiId.trim(),
                        "upiPayeeName" to payeeName.trim(),
                        "monthlyPriceInr" to monthlyInr,
                        "quarterlyPriceInr" to quarterlyInr,
                    )
                FirebaseFirestore
                    .getInstance()
                    .collection("suro_config")
                    .document("pass")
                    .set(data, SetOptions.merge())
                    .await()
                Unit
            }
        }
}
