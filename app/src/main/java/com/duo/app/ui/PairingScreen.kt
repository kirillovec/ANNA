package com.duo.app.ui

import android.graphics.Bitmap
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duo.app.data.DuoAuthSession
import com.duo.app.data.DuoOfflineQueue
import com.duo.app.data.SupabaseClient
import kotlinx.coroutines.launch
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

@Composable
internal fun PairingScreen(store: LocalStore, onBack: () -> Unit, onSignedOut: () -> Unit = {}, initialInviteCode: String = "") {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf(initialInviteCode) }
    var createdCode by remember { mutableStateOf("") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var accessToken by remember { mutableStateOf(store.readText("supabase_access_token")) }
    var refreshToken by remember { mutableStateOf(store.readText("supabase_refresh_token")) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signedIn = accessToken.isNotBlank()

    LaunchedEffect(initialInviteCode) { if (initialInviteCode.isNotBlank()) inviteCode = initialInviteCode }

    fun saveSession(session: DuoAuthSession) {
        if (session.userId.isNullOrBlank()) {
            status = "Supabase не вернул идентификатор аккаунта. Повторите вход."
            return
        }
        store.writeText("supabase_oauth_code_verifier", "")
        store.writeText("supabase_oauth_flow_type", "")
        session.accessToken?.let {
            accessToken = it
            store.writeText("supabase_access_token", it)
        }
        session.refreshToken?.let {
            refreshToken = it
            store.writeText("supabase_refresh_token", it)
        }
        session.userId?.let { userId ->
            val previousOwner = store.readText("local_store_owner_user_id")
                .ifBlank { store.readText("supabase_user_id") }
            if (previousOwner.isNotBlank() && previousOwner != userId) store.clearUserContent()
            store.writeText("local_store_owner_user_id", userId)
            store.writeText("supabase_user_id", userId)
        }
        if (!session.userId.isNullOrBlank()) DuoOfflineQueue.schedule(context)
    }

    suspend fun currentToken(): String {
        if (refreshToken.isNotBlank()) {
            val refreshed = SupabaseClient.refreshSession(refreshToken)
            saveSession(refreshed)
            return refreshed.accessToken ?: accessToken
        }
        return accessToken
    }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("← Назад") }
        Text("Подключить второго", style = MaterialTheme.typography.headlineMedium)
        if (!SupabaseClient.isConfigured) {
            Card(shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Supabase ещё не настроен", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Добавьте SUPABASE_URL и SUPABASE_PUBLISHABLE_KEY в GitHub Actions Secrets и пересоберите APK. " +
                            "Пока эти значения пустые, регистрация и приглашения отключены.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://supabase.com/dashboard"))) }
                                .onFailure { status = "Не удалось открыть Supabase Dashboard." }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Открыть Supabase Dashboard") }
                    TextButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/kirillovec/ANNA/blob/main/SUPABASE_SETUP.md"))) }
                                .onFailure { status = "Не удалось открыть инструкцию." }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Открыть инструкцию по настройке") }
                }
            }
        } else if (!signedIn) {
            Text("Сначала создайте аккаунт или войдите в существующий.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = email, onValueChange = { email = it.trim() },
                modifier = Modifier.fillMaxWidth(), label = { Text("Электронная почта") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrect = false),
                singleLine = true
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it },
                modifier = Modifier.fillMaxWidth(), label = { Text("Пароль") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true
            )
            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        status = ""
                        try {
                            val session = SupabaseClient.signIn(email, password)
                            if (session.accessToken.isNullOrBlank()) {
                                status = "Сервер не выдал сессию. Проверьте почту и настройки Auth."
                            } else {
                                saveSession(session)
                                status = "Вы вошли. Теперь можно создать или принять приглашение."
                            }
                        } catch (error: Exception) {
                            status = error.message ?: "Не удалось войти."
                        } finally { loading = false }
                    }
                },
                enabled = !loading && email.contains("@") && password.length >= 6,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (loading) "Подождите…" else "Войти") }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        loading = true
                        status = ""
                        try {
                            val pkce = SupabaseClient.createPkceChallenge()
                            store.writeText("supabase_oauth_code_verifier", pkce.verifier)
                            store.writeText("supabase_oauth_flow_type", "signup")
                            val session = SupabaseClient.signUp(email, password, pkce.challenge)
                            if (session.accessToken.isNullOrBlank()) {
                                status = "Аккаунт создан. Подтвердите адрес электронной почты, затем войдите."
                            } else {
                                saveSession(session)
                                status = "Аккаунт создан и подключён."
                            }
                        } catch (error: Exception) {
                            status = error.message ?: "Не удалось создать аккаунт."
                        } finally { loading = false }
                    }
                },
                enabled = !loading && email.contains("@") && password.length >= 6,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Создать аккаунт") }
        } else {
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Аккаунт подключён", style = MaterialTheme.typography.titleLarge)
                    Text("Сессия хранится в зашифрованном локальном хранилище.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                loading = true
                                status = ""
                                try {
                                    val invite = SupabaseClient.createInvite(currentToken())
                                    createdCode = invite.code
                                    qrBitmap = createInviteQr("anna://pair/invite?code=${invite.code}")
                                    store.writeText("supabase_pair_id", invite.pairId)
                                    status = "Код действует до ${invite.expiresAt}."
                                } catch (error: Exception) {
                                    status = error.message ?: "Не удалось создать приглашение."
                                } finally { loading = false }
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Создать приглашение") }
                    if (createdCode.isNotBlank()) {
                        qrBitmap?.let { qr ->
                            Image(
                                bitmap = qr.asImageBitmap(),
                                contentDescription = "QR-код приглашения DUO",
                                modifier = Modifier.fillMaxWidth().height(210.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(createdCode, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { clipboard.setText(AnnotatedString(createdCode)) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Скопировать код")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val inviteLink = "anna://pair/invite?code=$createdCode"
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Приглашение в наше пространство «Анна»")
                                    putExtra(Intent.EXTRA_TEXT, "Присоединяйся к нашему пространству в приложении «Анна». Открой ссылку на телефоне с установленным приложением или введи код вручную: $createdCode\n$inviteLink")
                                }
                                context.startActivity(Intent.createChooser(share, "Отправить приглашение"))
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Отправить приглашение") }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Принять приглашение", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = { inviteCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(10) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Код из 10 символов") },
                        singleLine = true
                    )
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                loading = true
                                status = ""
                                try {
                                    val pairId = SupabaseClient.acceptInvite(currentToken(), inviteCode)
                                    store.writeText("supabase_pair_id", pairId)
                                    status = "Подключение пары подтверждено. ID пространства: $pairId"
                                    inviteCode = ""
                                } catch (error: Exception) {
                                    status = error.message ?: "Не удалось принять приглашение."
                                } finally { loading = false }
                            }
                        },
                        enabled = !loading && inviteCode.length == 10,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Подключиться по коду") }
                    TextButton(onClick = {
                        scope.launch {
                            loading = true
                            try {
                                if (accessToken.isNotBlank()) SupabaseClient.signOut(accessToken)
                            } catch (_: Exception) {
                                // Local credentials are still cleared if the network is unavailable.
                            } finally {
                                store.writeText("supabase_access_token", "")
                                store.writeText("supabase_refresh_token", "")
                                store.writeText("supabase_user_id", "")
                                store.writeText("supabase_pair_id", "")
                                accessToken = ""
                                refreshToken = ""
                                createdCode = ""
                                qrBitmap = null
                                status = "Вы вышли из аккаунта."
                                loading = false
                                onSignedOut()
                                onBack()
                            }
                        }
                    }, enabled = !loading) {
                        Icon(Icons.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Выйти")
                    }
                }
            }
        }
        if (status.isNotBlank()) {
            Text(status, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
        }
        Text(
            "Коды приглашения одноразовые и действуют 24 часа. Пароль не сохраняется в приложении.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

private fun createInviteQr(value: String): Bitmap? = runCatching {
    val matrix = MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 512, 512)
    Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until 512) {
            for (x in 0 until 512) {
                setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
    }
}.getOrNull()
