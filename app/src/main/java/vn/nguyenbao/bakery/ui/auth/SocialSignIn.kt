package vn.nguyenbao.bakery.ui.auth

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.FacebookSdk
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import vn.nguyenbao.bakery.ui.components.Divider
import vn.nguyenbao.bakery.ui.components.Ico
import vn.nguyenbao.bakery.ui.components.OutlineButton
import vn.nguyenbao.bakery.ui.components.TextLink
import vn.nguyenbao.bakery.ui.theme.Bakery

/** Mã OAuth web của Firebase (có trong google-services.json sau khi bật đăng nhập Google); null nếu chưa bật. */
fun googleWebClientId(ctx: Context): String? =
    ctx.resources.getIdentifier("default_web_client_id", "string", ctx.packageName).takeIf { it != 0 }?.let { ctx.getString(it) }

/** Mã ứng dụng Facebook (local.properties → facebook.appId); trống thì chưa bật đăng nhập Facebook. */
fun facebookAppId(ctx: Context): String? =
    ctx.resources.getIdentifier("facebook_app_id", "string", ctx.packageName).takeIf { it != 0 }?.let { ctx.getString(it) }?.takeIf { it.isNotBlank() }

/**
 * Các cách vào app nhanh: Google, Facebook (khi đã cấu hình) và chế độ khách không cần tài khoản.
 * [onGoogle]/[onFacebook] nhận token để đăng nhập Firebase; [onError] hiện lỗi dễ hiểu.
 */
@Composable
fun SocialSignIn(onGoogle: (String) -> Unit, onFacebook: (String) -> Unit, onGuest: (() -> Unit)?, onError: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val googleId = remember { googleWebClientId(ctx) }
    val fbId = remember { facebookAppId(ctx) }

    Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Divider(Modifier.weight(1f))
            Text("  hoặc  ", style = Bakery.type.muted, color = Bakery.colors.muted)
            Divider(Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton("Google", {
                if (googleId == null) { onError("Đăng nhập bằng Google hiện chưa được hỗ trợ."); return@OutlineButton }
                scope.launch {
                    runCatching {
                        val req = GetCredentialRequest.Builder().addCredentialOption(GetSignInWithGoogleOption.Builder(googleId).build()).build()
                        val cred = CredentialManager.create(ctx).getCredential(ctx as Activity, req).credential
                        if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
                            onGoogle(GoogleIdTokenCredential.createFrom(cred.data).idToken)
                        else onError("Tài khoản Google không hợp lệ.")
                    }.onFailure { if (it !is GetCredentialCancellationException) onError("Chưa đăng nhập được Google, bạn thử lại nhé.") }
                }
            }, Modifier.weight(1f), icon = Ico.User, small = true)
            if (fbId != null) FacebookButton(fbId, onFacebook, onError, Modifier.weight(1f))
        }
        if (onGuest != null) TextLink("Xem tiệm trước, không cần tài khoản ›", onGuest, Modifier.padding(top = 12.dp))
    }
}

/** Nút Facebook: chỉ dựng khi đã có App ID; khởi tạo SDK trước khi dùng LoginManager (đã tắt tự khởi tạo trong manifest). */
@Composable
private fun FacebookButton(appId: String, onFacebook: (String) -> Unit, onError: (String) -> Unit, modifier: Modifier) {
    val ctx = LocalContext.current
    remember(appId) {
        if (!FacebookSdk.isInitialized()) { FacebookSdk.setApplicationId(appId); @Suppress("DEPRECATION") FacebookSdk.sdkInitialize(ctx.applicationContext) }
    }
    val callbackManager = remember { CallbackManager.Factory.create() }
    val launcher = rememberLauncherForActivityResult(LoginManager.getInstance().createLogInActivityResultContract(callbackManager, null)) { }
    DisposableEffect(callbackManager) {
        LoginManager.getInstance().registerCallback(callbackManager, object : FacebookCallback<LoginResult> {
            override fun onSuccess(result: LoginResult) = onFacebook(result.accessToken.token)
            override fun onCancel() = Unit
            override fun onError(error: FacebookException) = onError("Chưa đăng nhập được Facebook, bạn thử lại nhé.")
        })
        onDispose { LoginManager.getInstance().unregisterCallback(callbackManager) }
    }
    OutlineButton("Facebook", { launcher.launch(listOf("email", "public_profile")) }, modifier, icon = Ico.Users, small = true)
}
