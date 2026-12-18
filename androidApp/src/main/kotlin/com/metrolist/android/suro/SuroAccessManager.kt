package com.metrolist.android.suro

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.metrolist.android.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

const val SURO_ADMIN_EMAIL = "arlegend887@gmail.com"

enum class SuroAccessStatus {
    LOADING,
    SIGNED_OUT,
    PENDING,
    APPROVED,
    BLOCKED,
}

data class SuroUserRecord(
    val uid: String,
    val email: String,
    val name: String,
    val status: String,
)

data class SuroAppConfig(
    val broadcastMessage: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "Suro is undergoing quick maintenance. Please check back soon.",
    val minVersionCode: Int = 0,
    val forceUpdateUrl: String = "https://github.com/Anshul8585/suro-releases/releases/latest",
)

data class SuroGateState(
    val status: SuroAccessStatus = SuroAccessStatus.LOADING,
    val isAdmin: Boolean = false,
    val userEmail: String = "",
    val userName: String = "",
    val errorMessage: String? = null,
    val appConfig: SuroAppConfig = SuroAppConfig(),
    val allUsers: List<SuroUserRecord> = emptyList(),
)

class SuroAccessManager(
    private val context: Context,
) {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val prefs = context.getSharedPreferences("suro_access_cache", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(SuroGateState())
    val state: StateFlow<SuroGateState> = _state.asStateFlow()

    private var userListener: ListenerRegistration? = null
    private var configListener: ListenerRegistration? = null
    private var adminUsersListener: ListenerRegistration? = null

    fun start() {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            _state.value = SuroGateState(status = SuroAccessStatus.SIGNED_OUT)
            return
        }
        val email = currentUser.email.orEmpty()
        val isAdmin = email.equals(SURO_ADMIN_EMAIL, ignoreCase = true)
        val cachedApproved =
            prefs.getBoolean("approved_${currentUser.uid}", false) || isAdmin

        _state.value =
            _state.value.copy(
                status = if (cachedApproved) SuroAccessStatus.APPROVED else SuroAccessStatus.LOADING,
                isAdmin = isAdmin,
                userEmail = email,
                userName = currentUser.displayName.orEmpty(),
                errorMessage = null,
            )

        attachUserListener(currentUser.uid, email, currentUser.displayName.orEmpty(), isAdmin)
        attachConfigListener()
        if (isAdmin) {
            attachAdminUsersListener()
        }
    }

    suspend fun signInWithGoogle(activity: Activity) {
        _state.value = _state.value.copy(errorMessage = null)
        try {
            val webClientId =
                BuildConfig.SURO_WEB_CLIENT_ID.ifBlank {
                    val webClientIdRes =
                        context.resources.getIdentifier(
                            "default_web_client_id",
                            "string",
                            context.packageName,
                        )
                    if (webClientIdRes != 0) context.getString(webClientIdRes) else ""
                }
            require(webClientId.isNotBlank()) { "Missing Google Web Client ID in google-services.json" }

            val googleIdOption =
                GetGoogleIdOption
                    .Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()

            val request =
                GetCredentialRequest
                    .Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(activity, request)
            val googleCred = GoogleIdTokenCredential.createFrom(result.credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            auth.signInWithCredential(firebaseCred).await()
            start()
        } catch (e: Exception) {
            _state.value =
                _state.value.copy(
                    status = SuroAccessStatus.SIGNED_OUT,
                    errorMessage = e.localizedMessage ?: "Sign-in cancelled or failed.",
                )
        }
    }

    fun signOut() {
        stopListeners()
        auth.signOut()
        _state.value = SuroGateState(status = SuroAccessStatus.SIGNED_OUT)
    }

    private fun attachUserListener(
        uid: String,
        email: String,
        name: String,
        isAdmin: Boolean,
    ) {
        userListener?.remove()
        val docRef = firestore.collection("users").document(uid)
        userListener =
            docRef.addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                if (snapshot == null || !snapshot.exists()) {
                    val initialStatus = if (isAdmin) "approved" else "pending"
                    val payload =
                        mapOf(
                            "uid" to uid,
                            "email" to email,
                            "name" to name.ifBlank { email.substringBefore("@") },
                            "status" to initialStatus,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    docRef.set(payload, SetOptions.merge())
                    return@addSnapshotListener
                }

                val rawStatus = snapshot.getString("status").orEmpty().lowercase()
                val mapped =
                    when {
                        isAdmin || rawStatus == "approved" -> SuroAccessStatus.APPROVED
                        rawStatus == "blocked" -> SuroAccessStatus.BLOCKED
                        else -> SuroAccessStatus.PENDING
                    }
                prefs.edit().putBoolean("approved_$uid", mapped == SuroAccessStatus.APPROVED).apply()
                _state.value =
                    _state.value.copy(
                        status = mapped,
                        isAdmin = isAdmin,
                        userEmail = email,
                        userName = name,
                    )
            }
    }

    private fun attachConfigListener() {
        configListener?.remove()
        configListener =
            firestore
                .collection("app_config")
                .document("global")
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    _state.value =
                        _state.value.copy(
                            appConfig =
                                SuroAppConfig(
                                    broadcastMessage = snapshot.getString("broadcastMessage").orEmpty(),
                                    maintenanceMode = snapshot.getBoolean("maintenanceMode") ?: false,
                                    maintenanceMessage =
                                        snapshot
                                            .getString("maintenanceMessage")
                                            .orEmpty()
                                            .ifBlank { "Suro is undergoing quick maintenance." },
                                    minVersionCode = (snapshot.getLong("minVersionCode") ?: 0L).toInt(),
                                    forceUpdateUrl =
                                        snapshot
                                            .getString("forceUpdateUrl")
                                            .orEmpty()
                                            .ifBlank { "https://github.com/Anshul8585/suro-releases/releases/latest" },
                                ),
                        )
                }
    }

    private fun attachAdminUsersListener() {
        adminUsersListener?.remove()
        adminUsersListener =
            firestore.collection("users").addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener
                val list =
                    snapshot.documents
                        .map { doc ->
                            SuroUserRecord(
                                uid = doc.id,
                                email = doc.getString("email").orEmpty(),
                                name = doc.getString("name").orEmpty(),
                                status = doc.getString("status").orEmpty().ifBlank { "pending" },
                            )
                        }.sortedBy { it.email.lowercase() }
                _state.value = _state.value.copy(allUsers = list)
            }
    }

    fun setUserStatus(
        uid: String,
        newStatus: String,
    ) {
        firestore
            .collection("users")
            .document(uid)
            .update("status", newStatus)
    }

    fun updateAppConfig(config: SuroAppConfig) {
        val payload =
            mapOf(
                "broadcastMessage" to config.broadcastMessage.trim(),
                "maintenanceMode" to config.maintenanceMode,
                "maintenanceMessage" to config.maintenanceMessage.trim(),
                "minVersionCode" to config.minVersionCode,
                "forceUpdateUrl" to config.forceUpdateUrl.trim(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        firestore
            .collection("app_config")
            .document("global")
            .set(payload, SetOptions.merge())
    }

    fun stopListeners() {
        userListener?.remove()
        configListener?.remove()
        adminUsersListener?.remove()
    }
}
