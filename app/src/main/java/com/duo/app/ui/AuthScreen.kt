package com.duo.app.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duo.app.data.DuoAuthSession
import com.duo.app.data.SupabaseClient
import kotlinx.coroutines.launch

private enum class SignInMethod { EMAIL, PHONE }

@Composable
internal fun AuthScreen(store: LocalStore, onAuthenticated: () -> Unit, onContinueLocal: () -> Unit, initialStatus: String = "") {
    var method by remember { mutableStateOf(SignInMethod.EMAIL) }
    var isRegistration by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var smsCode by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var checkingConnection by remember { mutableStateOf(false) }
    var status by remember(initialStatus) { mutableStateOf(initialStatus) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun saveSession(session: DuoAuthSession) {
        val access = session.accessToken
        if (access.isNullOrBlank()) {
            status = "Сессия не получена. Подтвердите почту и повторите вход."
            return
        }
        store.writeText("supabase_access_token", access)
        session.refreshToken?.let { store.writeText("supabase_refresh_token", it) }
        session.userId?.let { store.writeText("supabase_user_id", it) }
        onAuthenticated()
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(Modifier.size(76.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Анна", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Вместе — лучше", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text("Ваше общее пространство начинается здесь", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            Spacer(Modifier.height(26.dp))

            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Google OAuth
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(SupabaseClient.googleOAuthUrl()))
                                )
                            }.onFailure {
                                status = it.message ?: "Не удалось открыть Google. Включите провайдер Google в Supabase Auth."
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("G", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Text("Продолжить с Google", fontWeight = FontWeight.SemiBold)
                    }

                    if (!SupabaseClient.isConfigured) {
                        Text(
                            "Облачная регистрация не подключена в этой сборке. Проверьте SUPABASE_URL и SUPABASE_PUBLISHABLE_KEY в GitHub Actions.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        TextButton(
                            enabled = !checkingConnection && !loading,
                            onClick = {
                                scope.launch {
                                    checkingConnection = true
                                    status = ""
                                    try {
                                        status = SupabaseClient.checkAuthHealth()
                                    } catch (error: Exception) {
                                        status = error.message ?: "Не удалось связаться с Supabase."
                                    } finally {
                                        checkingConnection = false
                                    }
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(if (checkingConnection) "Проверяем соединение…" else "Проверить соединение с сервером")
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = method == SignInMethod.EMAIL,
                            onClick = { method = SignInMethod.EMAIL; status = "" },
                            label = { Text("Email") },
                            leadingIcon = { Icon(Icons.Rounded.MailOutline, null) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = method == SignInMethod.PHONE,
                            onClick = { method = SignInMethod.PHONE; status = "" },
                            label = { Text("Телефон") },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, null) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (method == SignInMethod.EMAIL) {
                        Text(
                            if (isRegistration) "Создать аккаунт" else "Рады снова видеть вас!",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it.trim() },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Электронная почта") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                                autoCorrectEnabled = false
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
                                    try {
                                        val normalizedEmail = email.trim().lowercase(java.util.Locale.ROOT)
                                        val session = if (isRegistration) {
                                            SupabaseClient.signUp(normalizedEmail, password)
                                        } else {
                                            SupabaseClient.signIn(normalizedEmail, password)
                                        }
                                        if (session.accessToken.isNullOrBlank() && isRegistration) {
                                            status = "Аккаунт создан. Подтвердите почту по ссылке из письма, затем войдите."
                                        } else {
                                            saveSession(session)
                                            if (isRegistration) status = "Аккаунт создан. Добро пожаловать!"
                                        }
                                    } catch (error: Exception) {
                                        status = error.message ?: "Не удалось выполнить запрос."
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading && email.contains("@") && password.length >= 6,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                if (loading) "Подождите…"
                                else if (isRegistration) "Зарегистрироваться"
                                else "Войти"
                            )
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    status = ""
                                    try {
                                        SupabaseClient.requestPasswordReset(email)
                                        status = "Письмо для восстановления отправлено, если такой аккаунт существует."
                                    } catch (error: Exception) {
                                        status = error.message ?: "Не удалось отправить письмо."
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading && email.contains("@"),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) { Text("Забыли пароль?") }
                        TextButton(
                            onClick = { isRegistration = !isRegistration; status = "" },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                if (isRegistration) "Уже есть аккаунт? Войти"
                                else "Впервые здесь? Создать аккаунт"
                            )
                        }
                    } else {
                        Text(
                            if (codeSent) "Введите код из SMS"
                            else "Вход по номеру (Telegram / SMS)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(16) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Номер в международном формате") },
                            placeholder = { Text("+7… или +31…") },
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
                                    try {
                                        if (!codeSent) {
                                            SupabaseClient.requestPhoneOtp(phone)
                                            codeSent = true
                                            status = "Код отправлен. Проверьте SMS (или код от Telegram, если настроен провайдер)."
                                        } else {
                                            saveSession(SupabaseClient.verifyPhoneOtp(phone, smsCode))
                                        }
                                    } catch (error: Exception) {
                                        status = error.message
                                            ?: "Не удалось выполнить вход по телефону. Включите Phone Auth в Supabase."
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading &&
                                phone.startsWith("+") &&
                                phone.count { it.isDigit() } >= 8 &&
                                (!codeSent || smsCode.length >= 4),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                if (loading) "Подождите…"
                                else if (codeSent) "Подтвердить код"
                                else "Получить код"
                            )
                        }
                        if (codeSent) {
                            TextButton(onClick = { codeSent = false; smsCode = ""; status = "" }) {
                                Text("Изменить номер")
                            }
                        }
                    }
                    if (status.isNotBlank()) {
                        Text(
                            status,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            TextButton(onClick = onContinueLocal) {
                Text("Продолжить без аккаунта")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Личное пространство для двоих · Ваши данные защищены",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}
