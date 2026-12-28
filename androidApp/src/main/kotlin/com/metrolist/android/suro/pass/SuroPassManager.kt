package com.metrolist.android.suro.pass

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings as AndroidSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.metrolist.android.BuildConfig
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object SuroPassManager {
    private const val COLLECTION_CONFIG = "suro_config"
    private const val DOC_PASS_CONFIG = "pass"
    private const val COLLECTION_USERS = "users"
    private const val SUBCOLLECTION_DEVICES = "devices"
    private const val COLLECTION_TRIAL_CLAIMS = "trial_claims"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val initialized = AtomicBoolean(false)
    private val mutablePassState = MutableStateFlow(SuroPassSnapshot())

    @Volatile private var localCache: SuroPassLocalCache? = null

    @Volatile private var cachedDeviceHash: String? = null

    @Volatile private var authListener: FirebaseAuth.AuthStateListener? = null

    val passState: StateFlow<SuroPassSnapshot> = mutablePassState.asStateFlow()

    /**
     * Hydrates the cached pass snapshot immediately so offline launches never flicker back to Free,
     * then attaches a FirebaseAuth listener and kicks off a background sync when online.
     */
    fun initialize(context: Context) {
        val appContext = context.applicationContext
        val cache = localCache ?: SuroPassLocalCache(appContext).also { localCache = it }
        if (cachedDeviceHash == null) {
            cachedDeviceHash = computeDeviceHash(appContext)
        }
        if (initialized.compareAndSet(false, true)) {
            cache.loadSnapshot()?.let { cached ->
                mutablePassState.value = reevaluateCachedSnapshot(cached)
            }
            if (SuroAuthManager.isFirebaseAvailable(appContext)) {
                val listener =
                    FirebaseAuth.AuthStateListener {
                        scope.launch { refresh(appContext) }
                    }
                authListener = listener
                runCatching { FirebaseAuth.getInstance().addAuthStateListener(listener) }
            }
            scope.launch { refresh(appContext) }
        }
    }

    suspend fun refresh(context: Context): SuroPassSnapshot {
        val appContext = context.applicationContext
        val cache = localCache ?: SuroPassLocalCache(appContext).also { localCache = it }
        val deviceHash = cachedDeviceHash ?: computeDeviceHash(appContext).also { cachedDeviceHash = it }

        if (syncMutex.isLocked) return mutablePassState.value
        return withContext(Dispatchers.IO) {
            syncMutex.withLock {
                if (!SuroAuthManager.isFirebaseAvailable(appContext)) {
                    val fallback = cache.loadSnapshot()?.let(::reevaluateCachedSnapshot) ?: SuroPassSnapshot()
                    mutablePassState.value = fallback
                    return@withLock fallback
                }

                val user = SuroAuthManager.currentUserOrNull(appContext)
                val remoteConfig = fetchRemoteConfigOrDefault()
                if (user == null) {
                    val signedOut =
                        SuroPassSnapshot(
                            tier = SuroPassTier.FREE,
                            maxDevices = remoteConfig.freeMaxDevices,
                            config = remoteConfig,
                            isAdmin = false,
                            isFromCache = false,
                            lastSyncedAtMs = System.currentTimeMillis(),
                        )
                    mutablePassState.value = signedOut
                    cache.clearSnapshot()
                    return@withLock signedOut
                }

                runCatching {
                    val firestore = FirebaseFirestore.getInstance()
                    val nowMs = System.currentTimeMillis()
                    val userRef = firestore.collection(COLLECTION_USERS).document(user.uid)
                    val userSnap = userRef.get().await()

                    val email = user.email?.trim()?.lowercase()
                    val isAdmin = isSuroAdminEmail(email)
                    val isLifetimePass = isAdmin || SuroOrderRepository.isEmailLifetimeGranted(firestore, email)
                    val passExpiresAtMs = userSnap.getLong("passExpiresAtMs") ?: 0L
                    val trialExpiresAtMs = userSnap.getLong("trialExpiresAtMs") ?: 0L
                    val trialClaimed = (userSnap.getBoolean("trialClaimed") ?: false) || cache.isLocalTrialClaimed(deviceHash)
                    val userCooldownMs = userSnap.getLong("cooldownUntilMs") ?: 0L
                    val memberNumber = (userSnap.getLong("memberNumber") ?: 0L).toInt()
                    val streakMonths = (userSnap.getLong("streakMonths") ?: 0L).toInt()

                    val (tier, expiryMs) =
                        SuroTierResolver.resolveTierAndExpiry(
                            isSignedIn = true,
                            isAdmin = isAdmin || isLifetimePass,
                            passExpiresAtMs = passExpiresAtMs,
                            trialExpiresAtMs = trialExpiresAtMs,
                            trialClaimed = trialClaimed,
                            nowMs = nowMs,
                        )
                    val maxDevices = SuroDeviceSyncPolicy.maxDevicesForTier(tier, isAdmin || isLifetimePass, remoteConfig)
                    val devices = syncCurrentDevice(firestore, user.uid, deviceHash, maxDevices, nowMs)

                    val orders = SuroOrderRepository.fetchOrdersForUserInternal(firestore, user.uid)
                    val pendingOrder = orders.firstOrNull { it.status == SuroOrderStatus.PENDING }
                    val latestOrder = orders.maxByOrNull { it.createdAtMs }
                    val lastDeniedOrderMessage =
                        if (pendingOrder == null && latestOrder?.status == SuroOrderStatus.DENIED) {
                            latestOrder.denialReason?.takeIf { it.isNotBlank() }
                                ?: "Previous UTR couldn't be matched. Please verify your 12-digit UTR and submit again."
                        } else {
                            null
                        }
                    val orderCooldownMs =
                        orders
                            .filter { it.status == SuroOrderStatus.DENIED_FAKE }
                            .maxOfOrNull { order ->
                                val reviewedAt = order.reviewedAtMs.takeIf { it > 0L } ?: order.createdAtMs
                                reviewedAt + SuroOrderPolicy.FAKE_UTR_COOLDOWN_MILLIS
                            } ?: 0L

                    val snapshot =
                        SuroPassSnapshot(
                            uid = user.uid,
                            email = email,
                            displayName = user.displayName,
                            tier = tier,
                            expiryTimestampMs = expiryMs,
                            daysLeft = SuroTierResolver.computeDaysLeft(expiryMs, nowMs),
                            trialClaimed = trialClaimed,
                            activeDevicesCount = devices.size,
                            maxDevices = maxDevices,
                            devices = devices,
                            pendingOrder = pendingOrder,
                        lastDeniedOrderMessage = lastDeniedOrderMessage,
                            cooldownUntilMs = maxOf(userCooldownMs, orderCooldownMs),
                            config = remoteConfig,
                            isAdmin = isAdmin,
                            isLifetimePass = isLifetimePass,
                            memberNumber = memberNumber,
                            streakMonths = streakMonths,
                            isFromCache = false,
                            lastSyncedAtMs = nowMs,
                        )
                    mutablePassState.value = snapshot
                    cache.saveSnapshot(snapshot)
                    snapshot
                }.getOrElse {
                    // Offline-safe fallback: keep the verified cached snapshot for this user without flickering to Free.
                    val cached = cache.loadSnapshot()?.takeIf { it.uid == user.uid }?.let(::reevaluateCachedSnapshot)
                    val fallback =
                        cached ?: SuroPassSnapshot(
                            uid = user.uid,
                            email = user.email?.trim()?.lowercase(),
                            displayName = user.displayName,
                            tier = if (isSuroAdminEmail(user.email)) SuroPassTier.ACTIVE_PASS else SuroPassTier.FREE,
                            maxDevices =
                                if (isSuroAdminEmail(user.email)) remoteConfig.passMaxDevices else remoteConfig.freeMaxDevices,
                            config = remoteConfig,
                            isAdmin = isSuroAdminEmail(user.email),
                            isLifetimePass = isSuroAdminEmail(user.email),
                            isFromCache = true,
                        )
                    mutablePassState.value = fallback
                    fallback
                }
            }
        }
    }

    /**
     * Atomically verifies neither the signed-in Gmail nor the SHA-256 device hash has claimed a trial,
     * then activates a 1-time 3-day trial via Firestore transaction.
     */
    suspend fun activateFreeTrial(context: Context): SuroTrialResult {
        val appContext = context.applicationContext
        val cache = localCache ?: SuroPassLocalCache(appContext).also { localCache = it }
        val deviceHash = cachedDeviceHash ?: computeDeviceHash(appContext).also { cachedDeviceHash = it }
        val user = SuroAuthManager.currentUserOrNull(appContext)
            ?: return SuroTrialResult.NotEligible(TrialEligibility.NOT_SIGNED_IN)

        val current = passState.value
        val preCheck =
            SuroTrialPolicy.evaluateEligibility(
                isSignedIn = true,
                isAdmin = isSuroAdminEmail(user.email),
                currentTier = current.tier,
                emailTrialClaimed = current.trialClaimed,
                deviceTrialClaimed = cache.isLocalTrialClaimed(deviceHash),
            )
        if (preCheck != TrialEligibility.ELIGIBLE) {
            return SuroTrialResult.NotEligible(preCheck)
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val firestore = FirebaseFirestore.getInstance()
                val config = fetchRemoteConfigOrDefault()
                val nowMs = System.currentTimeMillis()
                val trialExpiresAtMs = SuroTrialPolicy.computeTrialExpiryMs(nowMs, config.trialDays)
                val userRef = firestore.collection(COLLECTION_USERS).document(user.uid)
                val claimRef = firestore.collection(COLLECTION_TRIAL_CLAIMS).document(deviceHash)

                val result =
                    firestore
                        .runTransaction { tx ->
                            val userSnap = tx.get(userRef)
                            val claimSnap = tx.get(claimRef)
                            val emailClaimed = userSnap.getBoolean("trialClaimed") ?: false
                            val deviceClaimed = claimSnap.exists()
                            val existingPassExpiry = userSnap.getLong("passExpiresAtMs") ?: 0L
                            val existingTrialExpiry = userSnap.getLong("trialExpiresAtMs") ?: 0L
                            val (resolvedTier, _) =
                                SuroTierResolver.resolveTierAndExpiry(
                                    isSignedIn = true,
                                    isAdmin = isSuroAdminEmail(user.email),
                                    passExpiresAtMs = existingPassExpiry,
                                    trialExpiresAtMs = existingTrialExpiry,
                                    trialClaimed = emailClaimed,
                                    nowMs = nowMs,
                                )
                            val eligibility =
                                SuroTrialPolicy.evaluateEligibility(
                                    isSignedIn = true,
                                    isAdmin = isSuroAdminEmail(user.email),
                                    currentTier = resolvedTier,
                                    emailTrialClaimed = emailClaimed,
                                    deviceTrialClaimed = deviceClaimed,
                                )
                            if (eligibility != TrialEligibility.ELIGIBLE) {
                                return@runTransaction SuroTrialResult.NotEligible(eligibility)
                            }

                            tx.set(
                                claimRef,
                                mapOf(
                                    "deviceHash" to deviceHash,
                                    "uid" to user.uid,
                                    "email" to user.email.orEmpty().trim().lowercase(),
                                    "claimedAtMs" to nowMs,
                                    "claimedAt" to FieldValue.serverTimestamp(),
                                ),
                            )
                            tx.set(
                                userRef,
                                mapOf(
                                    "uid" to user.uid,
                                    "email" to user.email.orEmpty().trim().lowercase(),
                                    "displayName" to user.displayName.orEmpty(),
                                    "trialClaimed" to true,
                                    "trialDeviceHash" to deviceHash,
                                    "trialExpiresAtMs" to trialExpiresAtMs,
                                    "trialStartedAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                ),
                                SetOptions.merge(),
                            )
                            SuroTrialResult.Activated(trialExpiresAtMs)
                        }.await()

                if (result is SuroTrialResult.Activated) {
                    cache.markLocalTrialClaimed(deviceHash)
                    refresh(appContext)
                } else if (result is SuroTrialResult.NotEligible &&
                    result.reason == TrialEligibility.DEVICE_ALREADY_CLAIMED
                ) {
                    cache.markLocalTrialClaimed(deviceHash)
                }
                result
            }.getOrElse { error ->
                SuroTrialResult.Failure(
                    error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Could not activate 3-day trial.",
                )
            }
        }
    }

    suspend fun submitUtrOrder(
        context: Context,
        plan: SuroPassPlan,
        rawUtr: String,
    ): SuroOrderSubmitResult {
        val result = SuroOrderRepository.submitUtrOrder(context, plan, rawUtr, passState.value.config)
        if (result is SuroOrderSubmitResult.Submitted) {
            refresh(context)
        }
        return result
    }

    suspend fun redeemPassKey(
        context: Context,
        rawCode: String,
    ): SuroPassKeyResult {
        val result = SuroOrderRepository.redeemPassKey(context, rawCode)
        if (result is SuroPassKeyResult.Redeemed) {
            refresh(context)
        }
        return result
    }

    internal fun applyDebugSnapshot(
        context: Context,
        snapshot: SuroPassSnapshot,
    ) {
        if (!BuildConfig.DEBUG) return
        mutablePassState.value = snapshot
        SuroPassMigration.enforceEntitlementState(context, snapshot.hasPassAccess)
    }

    fun signOut(context: Context) {
        SuroAuthManager.signOut(context)
        localCache?.clearSnapshot()
        mutablePassState.value = SuroPassSnapshot(config = passState.value.config)
    }

    private suspend fun fetchRemoteConfigOrDefault(): SuroPassConfig =
        runCatching {
            val snap =
                FirebaseFirestore
                    .getInstance()
                    .collection(COLLECTION_CONFIG)
                    .document(DOC_PASS_CONFIG)
                    .get()
                    .await()
            if (!snap.exists()) return@runCatching SuroPassConfig()
            SuroPassConfig(
                upiId = snap.getString("upiId")?.takeIf { it.isNotBlank() } ?: SuroPassConfig.DEFAULT_UPI_ID,
                upiPayeeName =
                    snap.getString("upiPayeeName")?.takeIf { it.isNotBlank() } ?: SuroPassConfig.DEFAULT_UPI_PAYEE_NAME,
                monthlyPriceInr = (snap.getLong("monthlyPriceInr") ?: SuroPassConfig.DEFAULT_MONTHLY_PRICE_INR.toLong()).toInt(),
                monthlyDays = (snap.getLong("monthlyDays") ?: SuroPassConfig.DEFAULT_MONTHLY_DAYS.toLong()).toInt(),
                quarterlyPriceInr =
                    (snap.getLong("quarterlyPriceInr") ?: SuroPassConfig.DEFAULT_QUARTERLY_PRICE_INR.toLong()).toInt(),
                quarterlyDays = (snap.getLong("quarterlyDays") ?: SuroPassConfig.DEFAULT_QUARTERLY_DAYS.toLong()).toInt(),
                trialDays = (snap.getLong("trialDays") ?: SuroPassConfig.DEFAULT_TRIAL_DAYS.toLong()).toInt(),
                freeMaxDevices = (snap.getLong("freeMaxDevices") ?: SuroPassConfig.DEFAULT_FREE_MAX_DEVICES.toLong()).toInt(),
                passMaxDevices = (snap.getLong("passMaxDevices") ?: SuroPassConfig.DEFAULT_PASS_MAX_DEVICES.toLong()).toInt(),
            )
        }.getOrDefault(SuroPassConfig())

    private suspend fun syncCurrentDevice(
        firestore: FirebaseFirestore,
        uid: String,
        deviceHash: String,
        maxAllowed: Int,
        nowMs: Long,
    ): List<SuroRegisteredDevice> {
        val devicesRef = firestore.collection(COLLECTION_USERS).document(uid).collection(SUBCOLLECTION_DEVICES)
        val existingDocs = devicesRef.get().await().documents
        val existing =
            existingDocs.map { doc ->
                SuroRegisteredDevice(
                    deviceHash = doc.getString("deviceHash").orEmpty().ifBlank { doc.id },
                    deviceName = doc.getString("deviceName").orEmpty().ifBlank { "Android Device" },
                    lastActiveAtMs = doc.getLong("lastActiveAtMs") ?: 0L,
                    isCurrentDevice = doc.id == deviceHash,
                )
            }
        if (existing.none { it.deviceHash == deviceHash } && existing.size >= maxAllowed) return existing
        val incoming =
            SuroRegisteredDevice(
                deviceHash = deviceHash,
                deviceName = currentDeviceModelName(),
                lastActiveAtMs = nowMs,
                isCurrentDevice = true,
            )
        val plan = SuroDeviceSyncPolicy.reconcileDevices(existing, incoming, maxAllowed)

        val batch = firestore.batch()
        batch.set(
            devicesRef.document(deviceHash),
            mapOf(
                "deviceHash" to deviceHash,
                "deviceName" to incoming.deviceName,
                "lastActiveAtMs" to nowMs,
                "lastActiveAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        )
        plan.evicted.forEach { oldDevice ->
            batch.delete(devicesRef.document(oldDevice.deviceHash))
        }
        batch.commit().await()
        return plan.kept
    }

    private fun reevaluateCachedSnapshot(cached: SuroPassSnapshot): SuroPassSnapshot {
        if (!cached.isSignedIn) return cached
        val wallNow = System.currentTimeMillis()
        val clockRolledBack = cached.lastSyncedAtMs > 0L && wallNow + 300_000L < cached.lastSyncedAtMs
        val nowMs = if (clockRolledBack) maxOf(cached.expiryTimestampMs + 1L, cached.lastSyncedAtMs) else maxOf(wallNow, cached.lastSyncedAtMs)
        val passExpiry = if (cached.tier == SuroPassTier.ACTIVE_PASS) cached.expiryTimestampMs else 0L
        val trialExpiry = if (cached.tier == SuroPassTier.TRIAL) cached.expiryTimestampMs else 0L
        val permanent = cached.isAdmin || cached.isLifetimePass
        val (tier, expiryMs) =
            SuroTierResolver.resolveTierAndExpiry(
                isSignedIn = true,
                isAdmin = permanent,
                passExpiresAtMs = passExpiry,
                trialExpiresAtMs = trialExpiry,
                trialClaimed = cached.trialClaimed,
                nowMs = nowMs,
            )
        return cached.copy(
            tier = tier,
            expiryTimestampMs = expiryMs,
            daysLeft = SuroTierResolver.computeDaysLeft(expiryMs, nowMs),
            maxDevices = SuroDeviceSyncPolicy.maxDevicesForTier(tier, permanent, cached.config),
            isFromCache = true,
        )
    }

    @SuppressLint("HardwareIds")
    private fun computeDeviceHash(context: Context): String {
        val rawId =
            runCatching {
                AndroidSettings.Secure.getString(context.contentResolver, AndroidSettings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty()
        return SuroDeviceFingerprint.hashDeviceId(rawId)
    }

    private fun currentDeviceModelName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return when {
            model.isEmpty() -> "Android Device"
            manufacturer.isEmpty() || model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }
    }
}
