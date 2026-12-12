package com.duo.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duo.app.data.DuoAuthSession
import com.duo.app.data.DuoOfflineQueue
import com.duo.app.data.SupabaseClient
import kotlinx.coroutines.launch

private enum class SignInMethod { EMAIL, PHONE }

@Composable
internal fun AuthScreen(store: LocalStore, onAuthenticated: () -> Unit, initialStatus: String = "") {
    var method by remember { mutableStateOf(SignInMethod.EMAIL) }
    var isRegistration by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var smsCode by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var status by remember(initialStatus) { mutableStateOf(initialStatus) }
    var statusIsError by remember(initialStatus) { mutableStateOf(initialStatus.isNotBlank()) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val normalizedPhone = phone.trim().replace(Regex("[\\s()-]"), "")
    val phoneIsValid = Regex("^\\+[1-9][0-9]{7,14}$").matches(normalizedPhone)

    fun showError(message: String) {
        status = message
        statusIsError = true
    }

    fun saveSession(session: DuoAuthSession) {
        val access = session.accessToken
        if (access.isNullOrBlank()) {
            showError("Сессия не получена. Подтвердите почту и повторите вход.")
            return
        }
        val sessionUserId = session.userId
        if (sessionUserId.isNullOrBlank()) {
            showError("Supabase не вернул идентификатор аккаунта. Повторите вход.")
            return
        }
        val previousOwner = store.readText("local_store_owner_user_id")
            .ifBlank { store.readText("supabase_user_id") }
        if (previousOwner.isNotBlank() && previousOwner != sessionUserId) {
            store.clearUserContent()
        }
        store.writeText("local_store_owner_user_id", sessionUserId)
        store.writeText("supabase_oauth_code_verifier", "")
        store.writeText("supabase_oauth_flow_type", "")
        store.writeText("supabase_access_token", access)
        session.refreshToken?.let { store.writeText("supabase_refresh_token", it) }
        sessionUserId?.let { store.writeText("supabase_user_id", it) }
        if (!session.userId.isNullOrBlank()) DuoOfflineQueue.schedule(context)
        onAuthenticated()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                Modifier.size(78.dp),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Favorite,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "anna",
                fontSize = 38.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.5.sp
            )
            Text("Вместе — лучше", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Ваше общее пространство начинается здесь",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(24.dp))

            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 9.dp)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isRegistration) {
                            Button(
                                onClick = { status = ""; statusIsError = false },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(15.dp)
                            ) { Text("Регистрация") }
                            OutlinedButton(
                                onClick = { isRegistration = false; codeSent = false; smsCode = ""; status = ""; statusIsError = false },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(15.dp)
                            ) { Text("Войти") }
                        } else {
                            OutlinedButton(
                                onClick = { isRegistration = true; codeSent = false; smsCode = ""; status = ""; statusIsError = false },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(15.dp)
                            ) { Text("Регистрация") }
                            Button(
                                onClick = { status = ""; statusIsError = false },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(15.dp)
                            ) { Text("Войти") }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val pkce = SupabaseClient.createPkceChallenge()
                                store.writeText("supabase_oauth_code_verifier", pkce.verifier)
                                store.writeText("supabase_oauth_flow_type", "oauth")
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(SupabaseClient.googleOAuthUrl(pkce.challenge)))
                                )
                            }.onFailure {
                                store.writeText("supabase_oauth_code_verifier", "")
                                store.writeText("supabase_oauth_flow_type", "")
                                showError(it.message ?: "Не удалось открыть авторизацию Google.")
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("G", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Text("Продолжить с Google", fontWeight = FontWeight.SemiBold)
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = method == SignInMethod.EMAIL,
                            onClick = { method = SignInMethod.EMAIL; status = ""; statusIsError = false },
                            label = { Text("Email") },
                            leadingIcon = { Icon(Icons.Rounded.MailOutline, null) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = method == SignInMethod.PHONE,
                            onClick = { method = SignInMethod.PHONE; status = ""; statusIsError = false },
                            label = { Text("Телефон") },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, null) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (method == SignInMethod.EMAIL) {
                        Text(
                            if (isRegistration) "Создать аккаунт" else "С возвращением!",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it.trimStart() },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Электронная почта") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                                autoCorrect = false
                            )
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Пароль") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            )
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    status = ""
                                    statusIsError = false
                                    try {
                                        val cleanEmail = email.trim().lowercase()
                                        if (!Regex("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", RegexOption.IGNORE_CASE).matches(cleanEmail)) {
                                            throw IllegalArgumentException("Введите корректный адрес электронной почты.")
                                        }
                                        if (password.length < 8) throw IllegalArgumentException("Пароль должен содержать не менее 8 символов.")
                                        val signupPkce = if (isRegistration) SupabaseClient.createPkceChallenge() else null
                                        if (signupPkce != null) {
                                            store.writeText("supabase_oauth_code_verifier", signupPkce.verifier)
                                            store.writeText("supabase_oauth_flow_type", "signup")
                                        }
                                        val session = if (isRegistration) {
                                            SupabaseClient.signUp(cleanEmail, password, signupPkce!!.challenge)
                                        } else {
                                            SupabaseClient.signIn(cleanEmail, password)
                                        }
                                        if (session.accessToken.isNullOrBlank() && isRegistration) {
                                            status = "Аккаунт создан. Подтвердите почту по ссылке из письма, затем войдите."
                                        } else {
                                            saveSession(session)
                                            if (isRegistration) status = "Аккаунт создан. Добро пожаловать!"
                                        }
                                    } catch (error: Exception) {
                                        showError(error.message ?: "Не удалось выполнить запрос.")
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading && email.contains("@") && password.length >= 8,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(if (loading) "Подождите…" else if (isRegistration) "Зарегистрироваться" else "Войти")
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    status = ""
                                    statusIsError = false
                                    try {
                                        val pkce = SupabaseClient.createPkceChallenge()
                                        store.writeText("supabase_oauth_code_verifier", pkce.verifier)
                                        store.writeText("supabase_oauth_flow_type", "recovery")
                                        SupabaseClient.requestPasswordReset(email.trim().lowercase(), pkce.challenge)
                                        status = "Письмо для восстановления отправлено, если такой аккаунт существует."
                                    } catch (error: Exception) {
                                        showError(error.message ?: "Не удалось отправить письмо.")
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading && email.contains("@"),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) { Text("Забыли пароль?") }
                    } else {
                        Text(
                            if (codeSent) "Введите код из SMS" else "Вход по номеру телефона",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = {
                                phone = it.filterIndexed { index, ch -> ch.isDigit() || (ch == '+' && index == 0) }.take(16)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Номер в международном формате") },
                            placeholder = { Text("+372… или +7…") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            )
                        )
                        if (codeSent) {
                            OutlinedTextField(
                                value = smsCode,
                                onValueChange = { smsCode = it.filter(Char::isDigit).take(8) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Код подтверждения") },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Number,
                                    imeAction = ImeAction.Done
                                )
                            )
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    status = ""
                                    statusIsError = false
                                    try {
                                        if (!codeSent) {
                                            SupabaseClient.requestPhoneOtp(normalizedPhone, createUser = isRegistration)
                                            codeSent = true
                                            status = if (isRegistration) "Код отправлен. Завершите регистрацию кодом из SMS." else "Код отправлен. Проверьте SMS."
                                        } else {
                                            saveSession(SupabaseClient.verifyPhoneOtp(normalizedPhone, smsCode))
                                        }
                                    } catch (error: Exception) {
                                        showError(error.message ?: "Не удалось выполнить вход по телефону.")
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading && phoneIsValid && (!codeSent || smsCode.length >= 4),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(if (loading) "Подождите…" else if (codeSent) "Подтвердить код" else "Получить SMS-код")
                        }
                        if (codeSent) {
                            TextButton(onClick = { codeSent = false; smsCode = ""; status = ""; statusIsError = false }) {
                                Text("Изменить номер")
                            }
                        }
                        Text(
                            "Введите номер в формате +код страны и номер. Например, +372…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (status.isNotBlank()) {
                        Text(
                            status,
                            color = if (statusIsError) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Личное пространство для двоих · Ваши данные защищены",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}
