package com.example.data.sheets

import android.accounts.Account
import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class GoogleAccountProfile(
    val email: String,
    val displayName: String
)

sealed interface GoogleAuthStepResult {
    data class Authorized(
        val accessToken: String,
        val prefilledProfile: GoogleAccountProfile? = null
    ) : GoogleAuthStepResult

    data class NeedsConsent(
        val pendingIntent: PendingIntent,
        val prefilledProfile: GoogleAccountProfile? = null
    ) : GoogleAuthStepResult

    data class Error(val message: String) : GoogleAuthStepResult
}

/**
 * Coordinates Android Credential Manager (authentication / account selection)
 * and Google Identity Services AuthorizationClient (minimal read-only Sheets OAuth scope).
 *
 * Security invariants:
 * - No Firebase dependency.
 * - No hardcoded client secrets or OAuth tokens.
 * - Never logs access tokens or ID tokens.
 * - Requests strictly minimal scope: `spreadsheets.readonly` only.
 *   Intentionally omits `openid`, `email`, `profile`, `drive.readonly`, and `drive.file`.
 */
object GoogleSheetsAuthManager {

    const val SCOPE_SHEETS_READONLY = "https://www.googleapis.com/auth/spreadsheets.readonly"
    const val APP_PACKAGE_NAME = "com.aistudio.resonteng.kmvxqp"
    const val DEBUG_SHA1_FINGERPRINT = "C3:45:D4:0B:B1:5D:18:56:F5:CC:D3:C5:0E:CE:BE:F6:3F:CE:AF:70"

    private val REQUESTED_SCOPES = listOf(
        Scope(SCOPE_SHEETS_READONLY)
    )

    /**
     * Step 1 (optional when a Google Cloud Web Client ID is configured):
     * Uses Jetpack Credential Manager (`GetSignInWithGoogleOption`) so the user can
     * pick a Google account cleanly before requesting Sheets read-only authorization.
     */
    suspend fun signInWithCredentialManagerIfConfigured(
        activity: Activity,
        webClientId: String?
    ): Result<GoogleAccountProfile?> {
        val trimmedClientId = webClientId?.trim().orEmpty()
        if (trimmedClientId.isEmpty()) {
            return Result.success(null)
        }
        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleOption = GetSignInWithGoogleOption.Builder(trimmedClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(
                    GoogleAccountProfile(
                        email = googleId.id,
                        displayName = googleId.displayName ?: googleId.id
                    )
                )
            } else {
                Result.success(null)
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("您已取消 Google 帳戶選擇。"))
        } catch (_: NoCredentialException) {
            Result.failure(
                IllegalStateException(
                    "裝置上找不到可用的 Google 帳戶，請先在系統設定中登入 Google 帳戶，或留空 Web Client ID 直接使用 Android OAuth 授權。"
                )
            )
        } catch (e: GetCredentialException) {
            Result.failure(
                IllegalStateException(
                    "Google 帳戶登入失敗：${e.errorMessage ?: "請確認 Google Cloud OAuth 用戶端與 Web Client ID 設定是否正確。"}"
                )
            )
        } catch (_: Exception) {
            Result.failure(IllegalStateException("無法啟動 Google 帳戶登入視窗，請確認裝置已安裝 Google Play 服務。"))
        }
    }

    /**
     * Step 2: Requests read-only Google Sheets OAuth authorization via Google Identity
     * Services `AuthorizationClient`. Matches the Google Cloud Android OAuth Client ID
     * automatically using this app's package name and signing SHA-1.
     */
    suspend fun requestSheetsAuthorization(
        activity: Activity,
        prefilledProfile: GoogleAccountProfile? = null
    ): GoogleAuthStepResult = suspendCancellableCoroutine { cont ->
        val requestBuilder = AuthorizationRequest.builder()
            .setRequestedScopes(REQUESTED_SCOPES)
        val prefilledEmail = prefilledProfile?.email?.trim()
        if (!prefilledEmail.isNullOrBlank() && prefilledEmail.contains("@")) {
            requestBuilder.setAccount(Account(prefilledEmail, "com.google"))
        }
        val authRequest = requestBuilder.build()

        Identity.getAuthorizationClient(activity)
            .authorize(authRequest)
            .addOnSuccessListener { result ->
                if (!cont.isActive) return@addOnSuccessListener
                if (result.hasResolution() && result.pendingIntent != null) {
                    cont.resume(
                        GoogleAuthStepResult.NeedsConsent(
                            pendingIntent = result.pendingIntent!!,
                            prefilledProfile = prefilledProfile
                        )
                    )
                } else {
                    val hasSheetsReadonly = result.grantedScopes.any { it == SCOPE_SHEETS_READONLY }
                    val token = result.accessToken
                    when {
                        !hasSheetsReadonly -> cont.resume(
                            GoogleAuthStepResult.Error(
                                "未取得 Google Sheets 唯讀權限（spreadsheets.readonly），請重新登入並勾選試算表唯讀權限。"
                            )
                        )
                        token.isNullOrBlank() -> cont.resume(
                            GoogleAuthStepResult.Error("Google 未回傳有效的存取憑證，請再試一次。")
                        )
                        else -> cont.resume(
                            GoogleAuthStepResult.Authorized(
                                accessToken = token,
                                prefilledProfile = prefilledProfile
                            )
                        )
                    }
                }
            }
            .addOnFailureListener { ex ->
                if (!cont.isActive) return@addOnFailureListener
                cont.resume(GoogleAuthStepResult.Error(mapAuthExceptionToMessage(ex)))
            }
    }

    fun extractTokenFromConsentResult(context: Context, resultCode: Int, data: Intent?): Result<String> {
        val sendIntentException = extractSendIntentException(data)
        if (sendIntentException != null) {
            val detail = sendIntentException.localizedMessage
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: sendIntentException.javaClass.simpleName
            return Result.failure(
                IllegalStateException("無法開啟 Google 授權畫面：$detail")
            )
        }

        if (data != null) {
            return try {
                val authResult = Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(data)
                if (resultCode != Activity.RESULT_OK) {
                    return Result.failure(
                        IllegalStateException("Google Sheets 授權未完成（結果碼 $resultCode），請再試一次。")
                    )
                }
                val hasSheetsReadonly = authResult.grantedScopes.any { it == SCOPE_SHEETS_READONLY }
                if (!hasSheetsReadonly) {
                    return Result.failure(
                        IllegalStateException("未取得 Google Sheets 唯讀權限（spreadsheets.readonly），請重新登入並勾選試算表唯讀權限。")
                    )
                }
                val token = authResult.accessToken
                if (token.isNullOrBlank()) {
                    Result.failure(IllegalStateException("授權完成但未取得存取憑證，請重試。"))
                } else {
                    Result.success(token)
                }
            } catch (ex: Exception) {
                Result.failure(IllegalStateException(mapAuthExceptionToMessage(ex)))
            }
        }

        return Result.failure(
            IllegalStateException(
                if (resultCode == Activity.RESULT_CANCELED) {
                    "Google Sheets 授權未完成，請再試一次。"
                } else {
                    "Google Sheets 授權未完成（結果碼 $resultCode），請再試一次。"
                }
            )
        )
    }

    @Suppress("DEPRECATION")
    private fun extractSendIntentException(data: Intent?): Throwable? {
        if (data == null) return null
        val key = ActivityResultContracts.StartIntentSenderForResult.EXTRA_SEND_INTENT_EXCEPTION
        if (!data.hasExtra(key)) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getSerializableExtra(key, Throwable::class.java)
        } else {
            data.getSerializableExtra(key) as? Throwable
        }
    }

    /**
     * Signs out locally, clears Credential Manager default account state,
     * purges cached OAuth access token, and optionally revokes Sheets scope
     * so switching to another Google account prompts the account picker cleanly.
     */
    suspend fun signOutAndClearTokens(
        context: Context,
        currentAccessToken: String?,
        currentEmail: String?,
        revokeScopeForSwitch: Boolean
    ) {
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Safe to ignore if no Credential Manager state exists
        }

        if (!currentAccessToken.isNullOrBlank()) {
            clearCachedToken(context, currentAccessToken)
        }

        if (revokeScopeForSwitch && !currentEmail.isNullOrBlank() && currentEmail.contains("@")) {
            revokeGrantedAccess(context, currentEmail)
        }
    }

    suspend fun clearCachedToken(context: Context, token: String) = suspendCancellableCoroutine { cont ->
        try {
            val req = ClearTokenRequest.builder().setToken(token).build()
            Identity.getAuthorizationClient(context)
                .clearToken(req)
                .addOnCompleteListener {
                    if (cont.isActive) cont.resume(Unit)
                }
        } catch (_: Exception) {
            if (cont.isActive) cont.resume(Unit)
        }
    }

    private suspend fun revokeGrantedAccess(context: Context, email: String) = suspendCancellableCoroutine { cont ->
        try {
            val req = RevokeAccessRequest.builder()
                .setAccount(Account(email, "com.google"))
                .setScopes(REQUESTED_SCOPES)
                .build()
            Identity.getAuthorizationClient(context)
                .revokeAccess(req)
                .addOnCompleteListener {
                    if (cont.isActive) cont.resume(Unit)
                }
        } catch (_: Exception) {
            if (cont.isActive) cont.resume(Unit)
        }
    }

    private fun mapAuthExceptionToMessage(ex: Exception): String {
        if (ex is ApiException) {
            val googleMsg = ex.status.statusMessage
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: ex.message?.trim()?.takeIf { it.isNotEmpty() }
            val detail = if (googleMsg != null) {
                "代碼 ${ex.statusCode}：$googleMsg"
            } else {
                "代碼 ${ex.statusCode}"
            }
            return when (ex.statusCode) {
                CommonStatusCodes.DEVELOPER_ERROR ->
                    "Google OAuth 用戶端設定錯誤（$detail）。請至下方「Google Cloud OAuth 設定指南」確認已建立 Android OAuth 用戶端（套件名稱 $APP_PACKAGE_NAME 與對應簽署金鑰 SHA-1）、啟用 Google Sheets API，並將您的 Gmail 加入 OAuth 測試使用者。"
                CommonStatusCodes.CANCELED, 12501 ->
                    "Google Sheets 授權未完成或已取消（$detail）。"
                CommonStatusCodes.NETWORK_ERROR ->
                    "網路連線失敗，無法完成 Google 授權（$detail），請檢查網路狀態。"
                CommonStatusCodes.SIGN_IN_REQUIRED ->
                    "裝置尚未登入 Google 帳戶（$detail），請先至系統設定新增 Google 帳戶。"
                CommonStatusCodes.RESOLUTION_REQUIRED ->
                    "需要進一步確認 Google 帳戶權限（$detail），請重新點擊登入。"
                else ->
                    "Google 授權失敗（$detail），請確認 Google Play 服務狀態與 Google Cloud OAuth 設定。"
            }
        }
        val fallbackDetail = ex.localizedMessage?.trim()?.takeIf { it.isNotEmpty() }
        return if (fallbackDetail != null) {
            "Google 授權失敗：$fallbackDetail"
        } else {
            "Google 授權失敗，請確認裝置已安裝 Google Play 服務且 Google Cloud OAuth 已完成設定。"
        }
    }
}
