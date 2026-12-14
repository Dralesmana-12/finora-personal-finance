package com.finora.app.data.repository

import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.finora.app.BuildConfig
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.data.remote.api.FinoraApiService
import com.finora.app.data.remote.dto.ApiRequest
import com.finora.app.domain.model.FinoraUser
import com.finora.app.domain.repository.AuthRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferences: UserPreferencesDataStore,
    private val apiService: FinoraApiService
) : AuthRepository {

    private val credentialManager = CredentialManager.create(appContext)

    override val currentUser: Flow<FinoraUser?> = preferences.currentUserFlow

    override suspend fun signInWithGoogle(activity: Activity): Result<FinoraUser> {
        return runCatching {
            val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
            require(webClientId.isNotBlank()) {
                "FINORA_WEB_CLIENT_ID belum dikonfigurasi pada local.properties"
            }

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(
                request = request,
                context = activity
            )

            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val idToken = googleCred.idToken
                val fallbackUser = FinoraUser(
                    email = googleCred.id,
                    name = googleCred.displayName ?: googleCred.id,
                    pictureUrl = googleCred.profilePictureUri?.toString().orEmpty()
                )

                val gasUrl = preferences.getGasWebAppUrl()
                if (gasUrl.isNotBlank()) {
                    val verifyResp = apiService.verifyAuth(
                        fullUrl = gasUrl,
                        request = ApiRequest(
                            action = "verifyAuth",
                            idToken = idToken
                        )
                    )
                    if (!verifyResp.success) {
                        error(verifyResp.error ?: verifyResp.message)
                    }
                    val verifiedUser = verifyResp.data?.user
                    val finalUser = if (verifiedUser != null) {
                        FinoraUser(
                            email = verifiedUser.email,
                            name = verifiedUser.name,
                            pictureUrl = verifiedUser.picture
                        )
                    } else {
                        fallbackUser
                    }
                    preferences.saveUserSession(finalUser, idToken)
                    finalUser
                } else {
                    preferences.saveUserSession(fallbackUser, idToken)
                    fallbackUser
                }
            } else {
                error("Kredensial Google Sign-In tidak valid")
            }
        }
    }

    override suspend fun signOut() {
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
        preferences.clearUserSession()
    }

    override suspend fun getActiveIdToken(): String = preferences.getIdToken()

    override suspend fun handleTokenExpired() {
        preferences.clearUserSession()
    }
}
