package com.metrolist.android.suro.pass

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object SuroAuthManager {
    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isFirebaseAvailable(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context.applicationContext).isNotEmpty() }.getOrDefault(false)

    fun currentUserOrNull(context: Context): FirebaseUser? =
        if (!isFirebaseAvailable(context)) {
            null
        } else {
            runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        }

    fun validateEmail(
        rawEmail: String,
        requireGmailOnly: Boolean = true,
    ): String? {
        val email = rawEmail.trim().lowercase()
        if (email.isEmpty()) return "Enter your Gmail address."
        if (!emailRegex.matches(email)) return "Enter a valid email address."
        if (requireGmailOnly && !email.endsWith("@gmail.com")) {
            return "Please sign in with a @gmail.com account."
        }
        return null
    }

    /**
     * Launches Google 1-Tap / Credential Manager sign-in and exchanges the ID token with Firebase Auth.
     * Gracefully degrades on FOSS builds or devices without Google Play Services.
     */
    suspend fun signInWithGoogle(activityContext: Context): SuroAuthResult {
        if (!isFirebaseAvailable(activityContext)) {
            return SuroAuthResult.Unavailable("Google Sign-In is unavailable in this build. Use Gmail + Password instead.")
        }
        val webClientId = resolveWebClientId(activityContext)
        if (webClientId.isNullOrBlank()) {
            return SuroAuthResult.Unavailable("Google 1-Tap is not configured on this build. Use Gmail + Password instead.")
        }
        return runCatching {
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
            val credentialManager = CredentialManager.create(activityContext)
            val response = credentialManager.getCredential(context = activityContext, request = request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = withContext(Dispatchers.IO) { FirebaseAuth.getInstance().signInWithCredential(firebaseCred).await() }
                val user = authResult.user
                    ?: return SuroAuthResult.Failure("Signed in, but account details could not be loaded.")
                SuroAuthResult.Success(
                    uid = user.uid,
                    email = user.email,
                    displayName = user.displayName,
                )
            } else {
                SuroAuthResult.Failure("Unsupported sign-in credential returned.")
            }
        }.getOrElse { error ->
            when (error) {
                is GetCredentialCancellationException -> SuroAuthResult.Cancelled
                is NoCredentialException -> SuroAuthResult.Unavailable("No Google account found on this device. Use Gmail + Password instead.")
                is GetCredentialException -> SuroAuthResult.Unavailable("Google 1-Tap is unavailable on this device. Use Gmail + Password instead.")
                else -> SuroAuthResult.Failure(mapAuthError(error))
            }
        }
    }

    suspend fun signInWithEmailPassword(
        context: Context,
        rawEmail: String,
        password: String,
        requireGmailOnly: Boolean = true,
    ): SuroAuthResult {
        if (!isFirebaseAvailable(context)) {
            return SuroAuthResult.Unavailable("Account sign-in is unavailable in this build.")
        }
        val emailError = validateEmail(rawEmail, requireGmailOnly)
        if (emailError != null) return SuroAuthResult.Failure(emailError)
        if (password.length < MIN_PASSWORD_LENGTH) {
            return SuroAuthResult.Failure("Password must be at least $MIN_PASSWORD_LENGTH characters.")
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val result = FirebaseAuth.getInstance().signInWithEmailAndPassword(rawEmail.trim(), password).await()
                val user = result.user ?: return@runCatching SuroAuthResult.Failure("Unable to load signed-in account.")
                SuroAuthResult.Success(
                    uid = user.uid,
                    email = user.email,
                    displayName = user.displayName,
                )
            }.getOrElse { error -> SuroAuthResult.Failure(mapAuthError(error)) }
        }
    }

    suspend fun signUpWithEmailPassword(
        context: Context,
        rawEmail: String,
        password: String,
        requireGmailOnly: Boolean = true,
    ): SuroAuthResult {
        if (!isFirebaseAvailable(context)) {
            return SuroAuthResult.Unavailable("Account creation is unavailable in this build.")
        }
        val emailError = validateEmail(rawEmail, requireGmailOnly)
        if (emailError != null) return SuroAuthResult.Failure(emailError)
        if (password.length < MIN_PASSWORD_LENGTH) {
            return SuroAuthResult.Failure("Password must be at least $MIN_PASSWORD_LENGTH characters.")
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val result = FirebaseAuth.getInstance().createUserWithEmailAndPassword(rawEmail.trim(), password).await()
                val user = result.user ?: return@runCatching SuroAuthResult.Failure("Account created, but session could not start.")
                SuroAuthResult.Success(
                    uid = user.uid,
                    email = user.email,
                    displayName = user.displayName,
                )
            }.getOrElse { error -> SuroAuthResult.Failure(mapAuthError(error)) }
        }
    }

    suspend fun sendPasswordReset(
        context: Context,
        rawEmail: String,
        requireGmailOnly: Boolean = true,
    ): Result<Unit> {
        if (!isFirebaseAvailable(context)) {
            return Result.failure(IllegalStateException("Account services are unavailable in this build."))
        }
        val emailError = validateEmail(rawEmail, requireGmailOnly)
        if (emailError != null) return Result.failure(IllegalArgumentException(emailError))
        return withContext(Dispatchers.IO) {
            runCatching {
                FirebaseAuth.getInstance().sendPasswordResetEmail(rawEmail.trim()).await()
                Unit
            }.recoverCatching { error ->
                throw IllegalStateException(mapAuthError(error), error)
            }
        }
    }

    fun signOut(context: Context) {
        if (!isFirebaseAvailable(context)) return
        runCatching { FirebaseAuth.getInstance().signOut() }
        runCatching { SuroPassLocalCache(context).clearSnapshot() }
        runCatching { SuroCustomizationStore.resetToDefault(context) }
    }

    fun resolveWebClientId(context: Context): String? {
        return runCatching { context.getString(com.metrolist.android.R.string.default_web_client_id) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun mapAuthError(error: Throwable): String =
        when (error) {
            is FirebaseNetworkException -> "No internet connection. Check your network and try again."
            is FirebaseAuthInvalidUserException -> "No Suro account found for this Gmail. Try creating an account first."
            is FirebaseAuthInvalidCredentialsException -> "Incorrect email or password. Please check and try again."
            is FirebaseAuthUserCollisionException -> "An account with this Gmail already exists. Sign in instead."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Authentication failed. Please try again."
        }

    private const val MIN_PASSWORD_LENGTH = 6
}
