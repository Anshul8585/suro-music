package com.metrolist.android.suro.pass

import android.content.Context
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object SuroOrderRepository {
    private const val COLLECTION_ORDERS = "orders"
    private const val COLLECTION_USERS = "users"
    private const val COLLECTION_PASS_KEYS = "pass_keys"
    private const val COLLECTION_LIFETIME_GRANTS = "lifetime_grants"
    private const val COLLECTION_CONFIG = "suro_config"
    private const val DOC_PASS_CONFIG = "pass"

    suspend fun submitUtrOrder(
        context: Context,
        plan: SuroPassPlan,
        rawUtr: String,
        config: SuroPassConfig,
    ): SuroOrderSubmitResult {
        val user =
            SuroAuthManager.currentUserOrNull(context)
                ?: return SuroOrderSubmitResult.Failure("Please sign in with Gmail before submitting a payment.")
        val validation = SuroUtrValidator.validate(rawUtr)
        if (validation is UtrValidationResult.Invalid) {
            return SuroOrderSubmitResult.InvalidUtr(validation.reason)
        }
        val normalizedUtr = (validation as UtrValidationResult.Valid).normalized
        return withContext(Dispatchers.IO) {
            runCatching {
                val firestore = FirebaseFirestore.getInstance()
                val nowMs = System.currentTimeMillis()
                val existingOrders = fetchOrdersForUserInternal(firestore, user.uid)
                val hasPending = existingOrders.any { it.status == SuroOrderStatus.PENDING }
                val userDoc = firestore.collection(COLLECTION_USERS).document(user.uid).get().await()
                val userCooldownMs = userDoc.getLong("cooldownUntilMs") ?: 0L
                val orderCooldownMs =
                    existingOrders
                        .filter { it.status == SuroOrderStatus.DENIED_FAKE }
                        .maxOfOrNull { order ->
                            val reviewedAt = order.reviewedAtMs.takeIf { it > 0L } ?: order.createdAtMs
                            reviewedAt + SuroOrderPolicy.FAKE_UTR_COOLDOWN_MILLIS
                        } ?: 0L
                val effectiveCooldownMs = maxOf(userCooldownMs, orderCooldownMs)

                when (SuroOrderPolicy.evaluateSubmissionGate(hasPending, effectiveCooldownMs, nowMs)) {
                    OrderSubmissionGate.PENDING_ORDER_EXISTS -> return@runCatching SuroOrderSubmitResult.PendingOrderExists
                    OrderSubmissionGate.COOLDOWN_ACTIVE -> {
                        return@runCatching SuroOrderSubmitResult.CooldownActive(effectiveCooldownMs)
                    }
                    OrderSubmissionGate.ALLOWED -> Unit
                }

                val orderRef = firestore.collection(COLLECTION_ORDERS).document(normalizedUtr)
                val existingUtrSnap = orderRef.get().await()
                if (existingUtrSnap.exists()) {
                    val prevStatus = existingUtrSnap.getString("status").orEmpty()
                    if (prevStatus == SuroOrderStatus.DENIED_FAKE.name || prevStatus == SuroOrderStatus.DENIED.name) {
                        return@runCatching SuroOrderSubmitResult.Failure("This UTR was already rejected and cannot be reused.")
                    }
                    if (prevStatus == SuroOrderStatus.APPROVED.name) {
                        return@runCatching SuroOrderSubmitResult.Failure("This UTR has already been used.")
                    }
                }
                val amount = plan.priceInr(config)
                val durationDays = plan.durationDays(config)
                val payload =
                    mapOf(
                        "orderId" to orderRef.id,
                        "uid" to user.uid,
                        "email" to user.email.orEmpty().trim().lowercase(),
                        "planId" to plan.id,
                        "amountInr" to amount,
                        "durationDays" to durationDays,
                        "utr" to normalizedUtr,
                        "status" to SuroOrderStatus.PENDING.name,
                        "createdAtMs" to nowMs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "reviewedAtMs" to 0L,
                        "reviewedBy" to "",
                        "denialReason" to "",
                    )
                orderRef.set(payload).await()
                SuroOrderSubmitResult.Submitted(
                    SuroPassOrder(
                        orderId = orderRef.id,
                        uid = user.uid,
                        email = user.email.orEmpty().trim().lowercase(),
                        planId = plan.id,
                        amountInr = amount,
                        durationDays = durationDays,
                        utr = normalizedUtr,
                        status = SuroOrderStatus.PENDING,
                        createdAtMs = nowMs,
                    ),
                )
            }.getOrElse { error ->
                val existing = runCatching { FirebaseFirestore.getInstance().collection(COLLECTION_ORDERS).document(normalizedUtr).get().await() }.getOrNull()
                if (existing != null && existing.exists() && existing.getString("uid") == user.uid) {
                    return@withContext SuroOrderSubmitResult.Submitted(parseOrder(existing))
                }
                SuroOrderSubmitResult.Failure(
                    error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Could not submit order. Please try again.",
                )
            }
        }
    }

    private fun lockPrefs(context: Context) =
        context.applicationContext.getSharedPreferences("suro_pass_key_guard", Context.MODE_PRIVATE)

    private fun recordKeyFailure(context: Context) {
        val p = lockPrefs(context)
        val nextCount = p.getInt("fail_count", 0) + 1
        if (nextCount >= 5) {
            p.edit().putInt("fail_count", 0).putLong("lock_until_ms", System.currentTimeMillis() + 300_000L).apply()
        } else {
            p.edit().putInt("fail_count", nextCount).apply()
        }
    }

    suspend fun redeemPassKey(
        context: Context,
        rawCode: String,
    ): SuroPassKeyResult {
        val user =
            SuroAuthManager.currentUserOrNull(context)
                ?: return SuroPassKeyResult.Failure("Please sign in with Gmail to redeem a Pass Key.")
        val nowMs = System.currentTimeMillis()
        val lockUntil = lockPrefs(context).getLong("lock_until_ms", 0L)
        if (nowMs < lockUntil) {
            return SuroPassKeyResult.Failure("Too many attempts. Try again in 5 minutes.")
        }
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        if (code.length < 4) {
            recordKeyFailure(context)
            return SuroPassKeyResult.InvalidKey("Enter a valid Suro Pass Key.")
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val firestore = FirebaseFirestore.getInstance()
                val keyRef = firestore.collection(COLLECTION_PASS_KEYS).document(code)
                val userRef = firestore.collection(COLLECTION_USERS).document(user.uid)
                val nowMs = System.currentTimeMillis()
                firestore
                    .runTransaction { tx ->
                        val keySnap = tx.get(keyRef)
                        if (!keySnap.exists()) {
                            recordKeyFailure(context)
                            return@runTransaction SuroPassKeyResult.InvalidKey("Pass Key not found.")
                        }
                        val active = keySnap.getBoolean("active") ?: false
                        val redeemedBy = keySnap.getString("redeemedBy").orEmpty()
                        val keyExpiresAtMs = keySnap.getLong("expiresAtMs") ?: 0L
                        if (!active || redeemedBy.isNotBlank()) {
                            recordKeyFailure(context)
                            return@runTransaction SuroPassKeyResult.InvalidKey("This Pass Key has already been used.")
                        }
                        if (keyExpiresAtMs in 1..nowMs) {
                            recordKeyFailure(context)
                            return@runTransaction SuroPassKeyResult.InvalidKey("This Pass Key has expired.")
                        }
                        val durationDays = (keySnap.getLong("durationDays") ?: SuroPassConfig.DEFAULT_MONTHLY_DAYS.toLong()).toInt()
                        val userSnap = tx.get(userRef)
                        val currentExpiry = userSnap.getLong("passExpiresAtMs") ?: 0L
                        val baseTime = maxOf(nowMs, currentExpiry)
                        val newExpiryMs = baseTime + durationDays.coerceAtLeast(1) * SuroTrialPolicy.MILLIS_PER_DAY

                        tx.update(
                            keyRef,
                            mapOf(
                                "active" to false,
                                "redeemedBy" to user.uid,
                                "redeemedByEmail" to user.email.orEmpty().trim().lowercase(),
                                "redeemedAtMs" to nowMs,
                                "redeemedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                        tx.set(
                            userRef,
                            mapOf(
                                "uid" to user.uid,
                                "email" to user.email.orEmpty().trim().lowercase(),
                                "tier" to SuroPassTier.ACTIVE_PASS.name,
                                "passExpiresAtMs" to newExpiryMs,
                                "redeemedPassKey" to code,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                            SetOptions.merge(),
                        )
                        SuroPassKeyResult.Redeemed(durationDays = durationDays, newExpiryMs = newExpiryMs)
                    }.await()
            }.getOrElse { error ->
                SuroPassKeyResult.Failure(
                    error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Could not redeem Pass Key.",
                )
            }
        }
    }

    suspend fun fetchUserOrders(
        context: Context,
        uid: String,
    ): List<SuroPassOrder> {
        if (!SuroAuthManager.isFirebaseAvailable(context)) return emptyList()
        return withContext(Dispatchers.IO) {
            runCatching { fetchOrdersForUserInternal(FirebaseFirestore.getInstance(), uid) }.getOrDefault(emptyList())
        }
    }

    suspend fun fetchPendingOrdersForAdmin(context: Context): Result<List<SuroPassOrder>> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_ORDERS)
                    .whereEqualTo("status", SuroOrderStatus.PENDING.name)
                    .limit(50)
                    .get()
                    .await()
                    .documents
                    .map(::parseOrder)
                    .sortedByDescending { it.createdAtMs }
            }
        }
    }

    suspend fun approveOrderAsAdmin(
        context: Context,
        orderId: String,
        overrideDurationDays: Int? = null,
    ): Result<Unit> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val firestore = FirebaseFirestore.getInstance()
                val orderRef = firestore.collection(COLLECTION_ORDERS).document(orderId)
                val nowMs = System.currentTimeMillis()
                firestore
                    .runTransaction { tx ->
                        val orderSnap = tx.get(orderRef)
                        check(orderSnap.exists()) { "Order not found." }
                        val order = parseOrder(orderSnap)
                        check(order.status == SuroOrderStatus.PENDING) { "Order is already ${order.status.name}." }
                        val userRef = firestore.collection(COLLECTION_USERS).document(order.uid)
                        val configRef = firestore.collection(COLLECTION_CONFIG).document(DOC_PASS_CONFIG)
                        val userSnap = tx.get(userRef)
                        val configSnap = tx.get(configRef)
                        val existingExpiry = userSnap.getLong("passExpiresAtMs") ?: 0L
                        val existingMemberNumber = (userSnap.getLong("memberNumber") ?: 0L).toInt()
                        val existingStreak = (userSnap.getLong("streakMonths") ?: 0L).toInt()
                        val baseTime = maxOf(nowMs, existingExpiry)
                        val effectiveDays = (overrideDurationDays ?: order.durationDays).coerceAtLeast(1)
                        val newExpiryMs = baseTime + effectiveDays * SuroTrialPolicy.MILLIS_PER_DAY
                        val addedMonths = ((effectiveDays + 15) / 30).coerceAtLeast(1)
                        val graceWindowMs = 7L * SuroTrialPolicy.MILLIS_PER_DAY
                        val newStreakMonths =
                            if (existingExpiry > 0L && existingExpiry >= nowMs - graceWindowMs) {
                                existingStreak + addedMonths
                            } else {
                                addedMonths
                            }
                        val assignedMemberNumber =
                            if (existingMemberNumber > 0) {
                                existingMemberNumber
                            } else {
                                ((configSnap.getLong("passMemberCounter") ?: 0L) + 1L).toInt()
                            }

                        if (existingMemberNumber <= 0) {
                            tx.set(
                                configRef,
                                mapOf("passMemberCounter" to assignedMemberNumber),
                                SetOptions.merge(),
                            )
                        }
                        tx.update(
                            orderRef,
                            mapOf(
                                "status" to SuroOrderStatus.APPROVED.name,
                                "grantedDays" to effectiveDays,
                                "reviewedAtMs" to nowMs,
                                "reviewedBy" to admin?.email.orEmpty(),
                            ),
                        )
                        tx.set(
                            userRef,
                            mapOf(
                                "uid" to order.uid,
                                "email" to order.email,
                                "tier" to SuroPassTier.ACTIVE_PASS.name,
                                "passExpiresAtMs" to newExpiryMs,
                                "memberNumber" to assignedMemberNumber,
                                "streakMonths" to newStreakMonths,
                                "cooldownUntilMs" to 0L,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                            SetOptions.merge(),
                        )
                    }.await()
                Unit
            }
        }
    }

    suspend fun denyOrderAsFakeAdmin(
        context: Context,
        orderId: String,
        reason: String = "UTR could not be verified",
    ): Result<Unit> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val firestore = FirebaseFirestore.getInstance()
                val orderRef = firestore.collection(COLLECTION_ORDERS).document(orderId)
                val nowMs = System.currentTimeMillis()
                val cooldownUntilMs = nowMs + SuroOrderPolicy.FAKE_UTR_COOLDOWN_MILLIS
                firestore
                    .runTransaction { tx ->
                        val orderSnap = tx.get(orderRef)
                        check(orderSnap.exists()) { "Order not found." }
                        val order = parseOrder(orderSnap)
                        val userRef = firestore.collection(COLLECTION_USERS).document(order.uid)
                        tx.update(
                            orderRef,
                            mapOf(
                                "status" to SuroOrderStatus.DENIED_FAKE.name,
                                "reviewedAtMs" to nowMs,
                                "reviewedBy" to admin?.email.orEmpty(),
                                "denialReason" to reason.trim(),
                            ),
                        )
                        tx.set(
                            userRef,
                            mapOf(
                                "cooldownUntilMs" to cooldownUntilMs,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                            SetOptions.merge(),
                        )
                    }.await()
                Unit
            }
        }
    }

    suspend fun updateRemotePassConfigAsAdmin(
        context: Context,
        config: SuroPassConfig,
    ): Result<Unit> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_CONFIG)
                    .document(DOC_PASS_CONFIG)
                    .set(
                        mapOf(
                            "upiId" to config.upiId.trim(),
                            "upiPayeeName" to config.upiPayeeName.trim(),
                            "monthlyPriceInr" to config.monthlyPriceInr,
                            "monthlyDays" to config.monthlyDays,
                            "quarterlyPriceInr" to config.quarterlyPriceInr,
                            "quarterlyDays" to config.quarterlyDays,
                            "trialDays" to config.trialDays,
                            "freeMaxDevices" to config.freeMaxDevices,
                            "passMaxDevices" to config.passMaxDevices,
                            "updatedBy" to admin?.email.orEmpty(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                        SetOptions.merge(),
                    ).await()
                Unit
            }
        }
    }


    data class AdminUserRecord(
        val uid: String,
        val email: String,
        val tier: String,
        val passExpiresAtMs: Long,
        val cooldownUntilMs: Long,
    )

    data class AdminPassKeyRecord(
        val key: String,
        val durationDays: Int,
        val active: Boolean,
        val redeemedByEmail: String,
        val createdAtMs: Long,
    )

    data class AdminLifetimeGrantRecord(
        val email: String,
        val grantedBy: String,
        val grantedAtMs: Long,
        val active: Boolean,
    )

    suspend fun denyOrderAsAdmin(
        context: Context,
        orderId: String,
        reason: String = "Payment not matched",
    ): Result<Unit> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val firestore = FirebaseFirestore.getInstance()
                val orderRef = firestore.collection(COLLECTION_ORDERS).document(orderId)
                orderRef
                    .update(
                        mapOf(
                            "status" to SuroOrderStatus.DENIED.name,
                            "reviewedAtMs" to System.currentTimeMillis(),
                            "reviewedBy" to admin?.email.orEmpty(),
                            "denialReason" to reason.trim(),
                        ),
                    ).await()
                Unit
            }
        }
    }

    suspend fun searchUsersAsAdmin(
        context: Context,
        emailQuery: String,
    ): Result<List<AdminUserRecord>> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        val query = emailQuery.trim().lowercase()
        return withContext(Dispatchers.IO) {
            runCatching {
                val snapshot =
                    FirebaseFirestore
                        .getInstance()
                        .collection(COLLECTION_USERS)
                        .limit(250)
                        .get()
                        .await()
                ((if (query.contains("@")) runCatching { FirebaseFirestore.getInstance().collection(COLLECTION_USERS).whereEqualTo("email", query).get().await().documents }.getOrDefault(emptyList()) else emptyList()) + snapshot.documents).distinctBy { it.id }
                    .mapNotNull { doc ->
                        val email = doc.getString("email").orEmpty()
                        if (query.isNotEmpty() && !email.lowercase().contains(query)) return@mapNotNull null
                        AdminUserRecord(
                            uid = doc.id,
                            email = email,
                            tier = doc.getString("tier") ?: SuroPassTier.FREE.name,
                            passExpiresAtMs = doc.getLong("passExpiresAtMs") ?: 0L,
                            cooldownUntilMs = doc.getLong("cooldownUntilMs") ?: 0L,
                        )
                    }.sortedByDescending { it.passExpiresAtMs }
            }
        }
    }

    suspend fun grantOrRevokeUserPassAsAdmin(
        context: Context,
        uid: String,
        grantDays: Int?,
    ): Result<Unit> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val nowMs = System.currentTimeMillis()
                val userRef = FirebaseFirestore.getInstance().collection(COLLECTION_USERS).document(uid)
                val payload =
                    if (grantDays != null && grantDays > 0) {
                        val existingExpiry = userRef.get().await().getLong("passExpiresAtMs") ?: 0L
                        val newExpiry = maxOf(nowMs, existingExpiry) + grantDays * SuroTrialPolicy.MILLIS_PER_DAY
                        mapOf(
                            "tier" to SuroPassTier.ACTIVE_PASS.name,
                            "passExpiresAtMs" to newExpiry,
                            "cooldownUntilMs" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    } else {
                        mapOf(
                            "tier" to SuroPassTier.EXPIRED.name,
                            "passExpiresAtMs" to 0L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    }
                userRef.set(payload, SetOptions.merge()).await()
                Unit
            }
        }
    }

    suspend fun fetchPassKeysAsAdmin(context: Context): Result<List<AdminPassKeyRecord>> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_PASS_KEYS)
                    .limit(40)
                    .get()
                    .await()
                    .documents
                    .map { doc ->
                        AdminPassKeyRecord(
                            key = doc.id,
                            durationDays = (doc.getLong("durationDays") ?: 30L).toInt(),
                            active = doc.getBoolean("active") ?: false,
                            redeemedByEmail = doc.getString("redeemedByEmail").orEmpty(),
                            createdAtMs = doc.getLong("createdAtMs") ?: 0L,
                        )
                    }.sortedByDescending { it.createdAtMs }
            }
        }
    }

    suspend fun generatePassKeyAsAdmin(
        context: Context,
        durationDays: Int,
    ): Result<String> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
                val rnd = java.security.SecureRandom()
                fun block() = (1..4).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
                val keyCode = "SURO-${block()}-${block()}"
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_PASS_KEYS)
                    .document(keyCode)
                    .set(
                        mapOf(
                            "active" to true,
                            "durationDays" to durationDays.coerceIn(1, 365),
                            "createdBy" to admin?.email.orEmpty(),
                            "createdAtMs" to System.currentTimeMillis(),
                            "redeemedByUid" to "",
                            "redeemedByEmail" to "",
                        ),
                    ).await()
                keyCode
            }
        }
    }

    suspend fun revokePassKeyAsAdmin(
        context: Context,
        keyCode: String,
    ): Result<Unit> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_PASS_KEYS)
                    .document(keyCode)
                    .update("active", false)
                    .await()
                Unit
            }
        }
    }

    suspend fun fetchLifetimeGrantsAsAdmin(context: Context): Result<List<AdminLifetimeGrantRecord>> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_LIFETIME_GRANTS)
                    .limit(100)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        val active = doc.getBoolean("active") ?: true
                        if (!active) return@mapNotNull null
                        AdminLifetimeGrantRecord(
                            email = doc.getString("email")?.trim()?.lowercase()?.ifBlank { doc.id } ?: doc.id,
                            grantedBy = doc.getString("grantedBy").orEmpty(),
                            grantedAtMs = doc.getLong("grantedAtMs") ?: 0L,
                            active = true,
                        )
                    }.sortedByDescending { it.grantedAtMs }
            }
        }
    }

    suspend fun grantLifetimePassByEmailAsAdmin(
        context: Context,
        rawEmail: String,
    ): Result<String> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        val normalized = rawEmail.trim().lowercase()
        if (!normalized.contains("@") || !normalized.substringAfter("@").contains(".") || normalized.length < 6) {
            return Result.failure(IllegalArgumentException("Enter a valid Gmail address."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_LIFETIME_GRANTS)
                    .document(normalized)
                    .set(
                        mapOf(
                            "email" to normalized,
                            "active" to true,
                            "grantedBy" to admin?.email.orEmpty().trim().lowercase(),
                            "grantedAtMs" to System.currentTimeMillis(),
                            "grantedAt" to FieldValue.serverTimestamp(),
                        ),
                        SetOptions.merge(),
                    ).await()
                normalized
            }
        }
    }

    suspend fun revokeLifetimePassByEmailAsAdmin(
        context: Context,
        rawEmail: String,
    ): Result<Unit> {
        val admin = SuroAuthManager.currentUserOrNull(context)
        if (!isSuroAdminEmail(admin?.email)) {
            return Result.failure(SecurityException("Admin access denied."))
        }
        val normalized = rawEmail.trim().lowercase()
        if (isSuroAdminEmail(normalized)) {
            return Result.failure(IllegalArgumentException("Owner account is permanently active."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_LIFETIME_GRANTS)
                    .document(normalized)
                    .delete()
                    .await()
                Unit
            }
        }
    }

    internal suspend fun isEmailLifetimeGranted(
        firestore: FirebaseFirestore,
        email: String?,
    ): Boolean {
        val normalized = email?.trim()?.lowercase().orEmpty()
        if (normalized.isBlank()) return false
        if (isSuroAdminEmail(normalized)) return true
        return runCatching {
            val snap =
                firestore
                    .collection(COLLECTION_LIFETIME_GRANTS)
                    .document(normalized)
                    .get()
                    .await()
            snap.exists() && (snap.getBoolean("active") ?: true)
        }.getOrDefault(false)
    }

    internal suspend fun fetchOrdersForUserInternal(
        firestore: FirebaseFirestore,
        uid: String,
    ): List<SuroPassOrder> =
        firestore
            .collection(COLLECTION_ORDERS)
            .whereEqualTo("uid", uid)
            .limit(25)
            .get()
            .await()
            .documents
            .map(::parseOrder)
            .sortedByDescending { it.createdAtMs }

    internal fun parseOrder(doc: DocumentSnapshot): SuroPassOrder {
        val statusName = doc.getString("status") ?: SuroOrderStatus.PENDING.name
        val status = SuroOrderStatus.entries.firstOrNull { it.name == statusName } ?: SuroOrderStatus.PENDING
        val createdAtMs =
            doc.getLong("createdAtMs")
                ?: (doc.get("createdAt") as? Timestamp)?.toDate()?.time
                ?: 0L
        return SuroPassOrder(
            orderId = doc.getString("orderId").orEmpty().ifBlank { doc.id },
            uid = doc.getString("uid").orEmpty(),
            email = doc.getString("email").orEmpty(),
            planId = doc.getString("planId") ?: SuroPassPlan.MONTHLY.id,
            amountInr = (doc.getLong("amountInr") ?: SuroPassConfig.DEFAULT_MONTHLY_PRICE_INR.toLong()).toInt(),
            durationDays = (doc.getLong("durationDays") ?: SuroPassConfig.DEFAULT_MONTHLY_DAYS.toLong()).toInt(),
            utr = doc.getString("utr").orEmpty(),
            status = status,
            createdAtMs = createdAtMs,
            reviewedAtMs = doc.getLong("reviewedAtMs") ?: 0L,
            reviewedBy = doc.getString("reviewedBy").orEmpty(),
            denialReason = doc.getString("denialReason").orEmpty(),
        )
    }
}
