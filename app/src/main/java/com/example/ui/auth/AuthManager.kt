package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthManager {

    private const val TAG = "Auth"

    val AUTHORIZED_DOMAINS = listOf(
        "ais-dev-bmu6hgdofwl6e5g4spoqvj-595688240660.asia-southeast1.run.app",
        "ais-pre-bmu6hgdofwl6e5g4spoqvj-595688240660.asia-southeast1.run.app",
        "gen-lang-client-0466845126.firebaseapp.com",
        "localhost"
    )

    const val FIREBASE_PROJECT_ID = "gen-lang-client-0466845126"
    const val DEBUG_SHA1 = "78:AD:F0:A3:26:BE:BC:92:4E:61:6B:2C:67:C8:8F:1D:FC:76:6D:02"

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
        val current = FirebaseAuth.getInstance().currentUser
        if (current != null) return current

        val serverClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: return null

        val activityContext = context.findActivity() ?: context

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(serverClientId)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(activityContext, request)
            handleCredential(result.credential)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: NoCredentialException) {
            null
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent Google Sign-In cancelled or dismissed: ${e.message}", e)
            null
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Silent sign-in skipped: ${e.message}")
            null
        } catch (e: Exception) {
            Log.w(TAG, "Silent sign-in error: ${e.message}")
            null
        }
    }

    suspend fun signInWithGoogle(context: Context): Result<FirebaseUser> {
        val serverClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return Result.failure(
                IllegalStateException(
                    "Google Sign-In configuration missing (default_web_client_id). Verify google-services.json and use Fallback Admin Access below if needed."
                )
            )

        val activityContext = context.findActivity() ?: context

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = credentialManager.getCredential(activityContext, request)
            val user = handleCredential(result.credential)
                ?: return Result.failure(IllegalStateException("Google authentication returned no user."))
            Result.success(user)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            Result.failure(
                Exception(
                    "Google Sign-In was cancelled or blocked by Play Services / SHA-1 / Authorized Domain settings. Check Domain Guidance or use 1-Click Fallback Admin Access below."
                )
            )
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available: ${e.message}", e)
            Result.failure(
                Exception(
                    "No Google account found on this device/emulator. Add jobayedshikder2@gmail.com in Android Settings or use 1-Click Fallback Admin Access below."
                )
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error: ${e.type} - ${e.message}", e)
            Result.failure(
                Exception(
                    "Firebase Google Sign-In failed (${e.message ?: e.type}). Verify Authorized Domains & SHA-1 below or use 1-Click Fallback Admin Access."
                )
            )
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "FirebaseAuthException [${e.errorCode}]: ${e.message}", e)
            Result.failure(
                Exception(
                    "Firebase Auth error (${e.errorCode}): ${e.localizedMessage ?: "Check Authorized Domains & Google Sign-In provider."}"
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In error", e)
            Result.failure(
                Exception(e.localizedMessage ?: "Google Sign-In failed. Use Domain Guidance or 1-Click Fallback Admin Access.")
            )
        }
    }

    private suspend fun handleCredential(credential: androidx.credentials.Credential): FirebaseUser? {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCredential).await()
            return authResult.user
        }
        return null
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                FirebaseAuth.getInstance().signOut()
            }
        }
    }
}
