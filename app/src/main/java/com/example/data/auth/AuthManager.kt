package com.example.data.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
    trySend(firebaseAuth.currentUser)
  }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

tailrec fun Context?.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

object AuthManager {
  @SuppressLint("DiscouragedApi")
  private fun resolveWebClientId(context: Context): String? {
    val resId =
      context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName,
      )
    if (resId == 0) return null
    return context.getString(resId).takeIf { it.isNotBlank() }
  }

  suspend fun attemptAutoSignIn(context: Context, auth: FirebaseAuth): FirebaseUser? {
    if (auth.currentUser != null) return auth.currentUser
    val activity = context.findActivity() ?: return null
    val webClientId = resolveWebClientId(context) ?: return null
    val credentialManager = CredentialManager.create(context)

    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(webClientId)
        .setAutoSelectEnabled(true)
        .build()

    val request =
      GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
      val result = credentialManager.getCredential(request = request, context = activity)
      val credential = result.credential
      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCredential =
          GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        auth.signInWithCredential(firebaseCredential).await().user
      } else {
        null
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: NoCredentialException) {
      null
    } catch (_: Exception) {
      null
    }
  }

  suspend fun signInWithGoogleInteractive(
    activity: Activity,
    auth: FirebaseAuth,
  ): Result<FirebaseUser> {
    val webClientId =
      resolveWebClientId(activity)
        ?: return Result.failure(
          IllegalStateException(
            "Google Sign-In configuration is missing (google-services.json was not bundled in this build).",
          ),
        )
    val credentialManager = CredentialManager.create(activity)

    val signInOption =
      GetSignInWithGoogleOption.Builder(webClientId)
        .build()

    val request =
      GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return try {
      val result = credentialManager.getCredential(request = request, context = activity)
      val credential = result.credential
      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCredential =
          GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
        val user =
          auth.signInWithCredential(firebaseCredential).await().user
            ?: return Result.failure(IllegalStateException("Google Sign-In returned no user."))
        Result.success(user)
      } else {
        Result.failure(IllegalStateException("Unsupported credential type received."))
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In cancelled or rejected: ${e.errorMessage}", e)
      val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() }
      Result.failure(
        IllegalStateException(
          detail ?: "Sign-in cancelled. If no Google prompt appeared, ensure this APK is signed with the registered debug keystore.",
        ),
      )
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      Result.failure(e)
    }
  }
}
