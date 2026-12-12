package com.duo.app.ui

import java.io.IOException
import java.util.UUID
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.Image
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import com.duo.app.data.DuoMessage
import com.duo.app.data.DuoOfflineQueue
import com.duo.app.data.DuoMemory
import com.duo.app.data.DuoDiaryEntry
import com.duo.app.data.DuoTask
import com.duo.app.data.DuoWish
import com.duo.app.data.DuoMood
import com.duo.app.data.DuoAnswer
import com.duo.app.data.DuoShoppingItem
import com.duo.app.data.SupabaseClient
import kotlinx.coroutines.launch
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

private enum class Tab(val title: String) {
    HOME("Главная"), CHAT("Чат"), MEMORIES("Дневник"),
    PLANS("Наша жизнь"), CLOSER("Ближе"), GAMES("Игры")
}

private val panel = Color(0xFFFFE7E1)
private val muted = Color(0xFF817579)

private fun extractWebLinks(text: String): List<String> =
    Regex("""https?://[^\s<>()]+""", RegexOption.IGNORE_CASE)
        .findAll(text)
        .map { it.value.trimEnd('.', ',', '!', '?', ';', ':') }
        .filter { it.length > 8 }
        .distinct()
        .toList()

@Composable
fun DuoApp(
    oauthCallback: Uri? = null,
    onOAuthCallbackConsumed: () -> Unit = {},
    pairInviteCode: String? = null,
    onPairInviteConsumed: () -> Unit = {}
) {
    var selected by remember { mutableStateOf(Tab.HOME) }
    var showPairing by remember { mutableStateOf(!pairInviteCode.isNullOrBlank()) }
    var showSettings by remember { mutableStateOf(false) }
    var showPasswordRecovery by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val store = remember { LocalStore(context) }
    var authenticated by remember {
        mutableStateOf(
            store.readText("supabase_access_token").isNotBlank() ||
                store.readText("supabase_refresh_token").isNotBlank()
        )
    }

    LaunchedEffect(pairInviteCode) {
        if (!pairInviteCode.isNullOrBlank()) showPairing = true
    }

    var oauthCallbackError by remember { mutableStateOf("") }

    LaunchedEffect(oauthCallback) {
        if (oauthCallback != null) {
            val expectedCallback = oauthCallback.scheme == "anna" &&
                oauthCallback.host == "auth" &&
                oauthCallback.path == "/callback"
            if (!expectedCallback) {
                oauthCallbackError = "Некорректная ссылка авторизации."
                store.writeText("supabase_oauth_code_verifier", "")
                store.writeText("supabase_oauth_flow_type", "")
            } else {
                val fragment = oauthCallback.fragment.orEmpty()
                val callbackData = Uri.parse("https://anna.local/?$fragment")
                val callbackError = oauthCallback.getQueryParameter("error")
                    ?: callbackData.getQueryParameter("error")
                val callbackErrorDescription = oauthCallback.getQueryParameter("error_description")
                    ?: callbackData.getQueryParameter("error_description")
                val callbackType = oauthCallback.getQueryParameter("type")
                    ?: callbackData.getQueryParameter("type")
                val storedFlowType = store.readText("supabase_oauth_flow_type")
                val code = oauthCallback.getQueryParameter("code")

                if (!callbackError.isNullOrBlank()) {
                    oauthCallbackError = callbackErrorDescription
                        ?.takeIf { it.isNotBlank() }
                        ?: "Авторизация отменена или отклонена провайдером."
                    store.writeText("supabase_oauth_code_verifier", "")
                store.writeText("supabase_oauth_flow_type", "")
                } else if (!code.isNullOrBlank()) {
                    val verifier = store.readText("supabase_oauth_code_verifier")
                    try {
                        if (verifier.isBlank()) throw IOException("Ключ проверки PKCE не найден. Начните вход заново.")
                        val session = SupabaseClient.exchangeCodeForSession(code, verifier)
                        val access = session.accessToken
                            ?: throw IOException("Supabase не вернул токен доступа.")
                        val verifiedUserId = SupabaseClient.getUserId(access)
                        val previousOwner = store.readText("local_store_owner_user_id")
                            .ifBlank { store.readText("supabase_user_id") }
                        if (previousOwner.isNotBlank() && previousOwner != verifiedUserId) {
                            store.clearUserContent()
                        }
                        store.writeText("local_store_owner_user_id", verifiedUserId)
                        store.writeText("supabase_access_token", access)
                        store.writeText("supabase_refresh_token", session.refreshToken.orEmpty())
                        store.writeText("supabase_user_id", verifiedUserId)
                        if (callbackType == "recovery" || storedFlowType == "recovery") showPasswordRecovery = true
                        DuoOfflineQueue.schedule(context)
                        authenticated = true
                    } catch (error: Exception) {
                        oauthCallbackError = error.message ?: "Не удалось обменять код авторизации. Повторите вход."
                    } finally {
                        store.writeText("supabase_oauth_code_verifier", "")
                store.writeText("supabase_oauth_flow_type", "")
                    }
                } else {
                    // Compatibility for older confirmation/recovery links issued before PKCE was enabled.
                    val access = callbackData.getQueryParameter("access_token")
                        ?: oauthCallback.getQueryParameter("access_token")
                    val refresh = callbackData.getQueryParameter("refresh_token")
                        ?: oauthCallback.getQueryParameter("refresh_token")
                    if (!access.isNullOrBlank()) {
                        val verifiedUserId = runCatching {
                            SupabaseClient.getUserId(access)
                        }.getOrNull()
                        if (!verifiedUserId.isNullOrBlank()) {
                            val previousOwner = store.readText("local_store_owner_user_id")
                                .ifBlank { store.readText("supabase_user_id") }
                            if (previousOwner.isNotBlank() && previousOwner != verifiedUserId) {
                                store.clearUserContent()
                            }
                            store.writeText("local_store_owner_user_id", verifiedUserId)
                            store.writeText("supabase_access_token", access)
                            store.writeText("supabase_refresh_token", refresh.orEmpty())
                            store.writeText("supabase_user_id", verifiedUserId)
                            if (callbackType == "recovery" || storedFlowType == "recovery") showPasswordRecovery = true
                            DuoOfflineQueue.schedule(context)
                            authenticated = true
                        } else {
                            oauthCallbackError = "Не удалось подтвердить сессию на сервере. Повторите вход."
                        }
                    } else if (callbackType == "recovery") {
                        oauthCallbackError = "Ссылка восстановления недействительна или устарела. Запросите новую."
                    } else {
                        oauthCallbackError = "Ссылка авторизации недействительна или устарела."
                    }
                    store.writeText("supabase_oauth_code_verifier", "")
                store.writeText("supabase_oauth_flow_type", "")
                }
            }
            onOAuthCallbackConsumed()
        }
    }

    if (SupabaseClient.isConfigured && !authenticated) {
        AuthScreen(
            store = store,
            onAuthenticated = { authenticated = true },
            initialStatus = oauthCallbackError
        )
        return
    }

    if (showPasswordRecovery) {
        PasswordRecoveryScreen(
            store = store,
            onCompleted = { showPasswordRecovery = false; authenticated = true }
        )
        return
    }

    if (showPairing) {
        PairingScreen(
            store = store,
            onBack = { showPairing = false; onPairInviteConsumed() },
            onSignedOut = { authenticated = false; showPairing = false; onPairInviteConsumed() },
            initialInviteCode = pairInviteCode.orEmpty()
        )
        return
    }
    if (showSettings) {
        SettingsScreen(
            store,
            onBack = { showSettings = false },
            onCloudAccountDeleted = {
                authenticated = false
                showSettings = false
                showPairing = false
                showPasswordRecovery = false
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFFFFFDFC),
                contentColor = Color(0xFF49383E),
                tonalElevation = 8.dp
            ) {
                val icons = listOf(Icons.Rounded.Home, Icons.Rounded.ChatBubble,
                    Icons.Rounded.MenuBook, Icons.Rounded.CalendarMonth, Icons.Rounded.Favorite, Icons.Rounded.SportsEsports)
                Tab.values().forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        onClick = { selected = tab },
                        icon = { Icon(icons[index], contentDescription = tab.title) },
                        label = { Text(tab.title, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when (selected) {
                Tab.HOME -> HomeScreen(
                    onPair = { showPairing = true },
                    onSettings = { showSettings = true },
                    pairConnected = store.readText("supabase_pair_id").isNotBlank(),
                    messages = store.read("messages").size,
                    memories = store.read("memories").size,
                    tasks = store.read("tasks").size,
                    shopping = store.read("shopping").size
                )
                Tab.CHAT -> ChatScreen(store)
                Tab.MEMORIES -> DiaryScreen(store)
                Tab.PLANS -> PlansScreen(store)
                Tab.CLOSER -> CloserScreen(store)
                Tab.GAMES -> CoupleGamesScreen(store)
            }
        }
    }
}

@Suppress("DEPRECATION")
internal class LocalStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = createEncryptedPreferences(appContext)

    init {
        migrateLegacyData()
        val currentUserId = prefs.getString("supabase_user_id", "").orEmpty()
        if (prefs.getString("local_store_owner_user_id", "").isNullOrBlank() && currentUserId.isNotBlank()) {
            prefs.edit().putString("local_store_owner_user_id", currentUserId).apply()
        }
    }

    private fun createEncryptedPreferences(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            "duo_secure_v1",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun migrateLegacyData() {
        val legacy = appContext.getSharedPreferences("duo_local_v1", Context.MODE_PRIVATE)
        if (prefs.getBoolean("legacy_migrated", false)) return
        val editor = prefs.edit()
        listOf("messages", "memories", "tasks", "shopping", "events", "expenses", "mood", "wishes", "answers", "game_answers").forEach { key ->
            if (!prefs.contains(key)) legacy.getString(key, null)?.let { editor.putString(key, it) }
        }
        val migrationSaved = editor.putBoolean("legacy_migrated", true).commit()
        if (migrationSaved) legacy.edit().clear().commit()
    }

    fun read(key: String): List<String> {
        val array = runCatching { JSONArray(prefs.getString(key, "[]")) }.getOrElse { JSONArray() }
        return buildList { for (i in 0 until array.length()) add(array.optString(i)) }
    }

    fun write(key: String, values: List<String>) {
        val array = JSONArray()
        values.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
    }

    fun add(key: String, value: String) = write(key, read(key) + value)

    fun readText(key: String, defaultValue: String = ""): String =
        prefs.getString(key, defaultValue).orEmpty()

    fun writeText(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun exportData(): String = JSONObject().apply {
        listOf("messages", "memories", "tasks", "shopping", "events", "expenses", "mood", "wishes", "answers", "game_answers").forEach { key ->
            put(key, JSONArray(read(key)))
        }
        put("format", "duo-local-export-v2")
    }.toString(2)

    fun clearUserContent() {
        prefs.edit()
            .remove("messages")
            .remove("memories")
            .remove("tasks")
            .remove("shopping")
            .remove("events")
            .remove("expenses")
            .remove("mood")
            .remove("wishes")
            .remove("answers")
            .remove("game_answers")
            .remove("supabase_pair_id")
            .apply()
    }

    fun clearAll() {
        prefs.edit().clear().putBoolean("legacy_migrated", true).apply()
    }
}



@Composable
private fun PasswordRecoveryScreen(store: LocalStore, onCompleted: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeatPassword by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))
        Text("Новый пароль", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Придумайте новый пароль для вашего аккаунта «anna».", color = muted)
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(), label = { Text("Новый пароль") },
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            singleLine = true
        )
        OutlinedTextField(
            value = repeatPassword, onValueChange = { repeatPassword = it },
            modifier = Modifier.fillMaxWidth(), label = { Text("Повторите пароль") },
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
            singleLine = true
        )
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        Button(
            onClick = {
                scope.launch {
                    loading = true
                    try {
                        if (password.length < 8) throw IOException("Пароль должен содержать не менее 8 символов.")
                        if (password != repeatPassword) throw IOException("Пароли не совпадают.")
                        val token = store.readText("supabase_access_token")
                        if (token.isBlank()) throw IOException("Ссылка восстановления истекла. Запросите письмо ещё раз.")
                        SupabaseClient.updatePassword(password, token)
                        status = "Пароль изменён. Теперь можно пользоваться приложением."
                        store.writeText("supabase_refresh_token", "")
                        onCompleted()
                    } catch (error: Exception) {
                        status = error.message ?: "Не удалось изменить пароль."
                    } finally { loading = false }
                }
            },
            enabled = !loading && password.length >= 8 && password == repeatPassword,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Сохраняю…" else "Сохранить новый пароль") }
    }
}

@Composable
private fun SettingsScreen(
    store: LocalStore,
    onBack: () -> Unit,
    onCloudAccountDeleted: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmCloudDelete by remember { mutableStateOf(false) }
    var deletingCloudAccount by remember { mutableStateOf(false) }
    var cloudDeleteStatus by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasCloudAccount = SupabaseClient.isConfigured &&
        store.readText("supabase_user_id").isNotBlank()
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад") }
            Text("Настройки и данные", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        SectionCard(
            "Локальная защита",
            "Локальные записи и токены шифруются через Android Keystore. При включённом Supabase общие данные передаются по HTTPS и защищены RLS.",
            Icons.Rounded.Lock
        )
        SectionCard(
            "Синхронизация",
            "При настроенном Supabase доступны аккаунт, приглашения, чат, воспоминания, фото в закрытом хранилище, задачи, покупки, календарь, расходы и ответы. Без подключения сервера данные остаются на этом устройстве.",
            Icons.Rounded.CloudOff
        )
        OutlinedButton(
            onClick = {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Резервная копия DUO")
                    putExtra(Intent.EXTRA_TEXT, store.exportData())
                }
                context.startActivity(Intent.createChooser(share, "Экспорт данных Анны"))
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.IosShare, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Экспортировать локальные данные")
        }
        OutlinedButton(
            onClick = { confirmDelete = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Icon(Icons.Rounded.DeleteForever, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Удалить локальные данные")
        }

        if (hasCloudAccount) {
            OutlinedButton(
                onClick = { confirmCloudDelete = true },
                enabled = !deletingCloudAccount,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Удалить облачный аккаунт")
            }
            Text(
                "Удаление аккаунта удалит вашу учётную запись. Если в паре останется второй участник, общие записи сохранятся для него, а авторство будет обезличено.",
                color = muted,
                fontSize = 12.sp
            )
        }
        if (cloudDeleteStatus.isNotBlank()) {
            Text(
                cloudDeleteStatus,
                color = if (cloudDeleteStatus.startsWith("Удаление завершено")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontSize = 12.sp
            )
        }
        Text(
            "Экспорт создаёт текстовую резервную копию. Храните её в безопасном месте: в ней могут быть личные сообщения и заметки.",
            color = muted, fontSize = 12.sp
        )
    }
    if (confirmCloudDelete) {
        AlertDialog(
            onDismissRequest = { if (!deletingCloudAccount) confirmCloudDelete = false },
            title = { Text("Удалить облачный аккаунт?") },
            text = {
                Text(
                    "Это действие безвозвратно удалит ваш аккаунт. Если в паре остаётся второй участник, общие сообщения, фотографии и записи останутся у него, а сведения об авторстве будут обезличены. Если вы последний участник, пространство и его содержимое будут удалены."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !deletingCloudAccount,
                    onClick = {
                        scope.launch {
                            deletingCloudAccount = true
                            cloudDeleteStatus = ""
                            try {
                                val expectedUserId = store.readText("supabase_user_id")
                                if (expectedUserId.isBlank()) throw IOException("Не удалось определить аккаунт. Войдите снова.")
                                val refreshToken = store.readText("supabase_refresh_token")
                                val accessToken = if (refreshToken.isNotBlank()) {
                                    SupabaseClient.refreshSession(refreshToken).accessToken
                                } else {
                                    store.readText("supabase_access_token")
                                }
                                if (accessToken.isNullOrBlank()) throw IOException("Сессия истекла. Войдите снова и повторите удаление.")
                                val verifiedUserId = SupabaseClient.getUserId(accessToken)
                                if (verifiedUserId != expectedUserId) throw IOException("Текущая сессия не совпадает с аккаунтом на этом устройстве.")
                                DuoOfflineQueue.cancelSync(context)
                                SupabaseClient.deleteCloudAccount(accessToken)
                                val queueCleared = runCatching { DuoOfflineQueue.clearForUser(context, expectedUserId) }.isSuccess
                                store.clearAll()
                                confirmCloudDelete = false
                                cloudDeleteStatus = if (queueCleared) {
                                    "Удаление завершено. Аккаунт и локальные данные удалены."
                                } else {
                                    "Облачный аккаунт удалён. Локальная очередь не была очищена; она остаётся зашифрованной и не будет отправлена без входа."
                                }
                                onCloudAccountDeleted()
                            } catch (error: Exception) {
                                cloudDeleteStatus = error.message ?: "Не удалось удалить облачный аккаунт. Повторите попытку."
                            } finally {
                                deletingCloudAccount = false
                            }
                        }
                    }
                ) { Text(if (deletingCloudAccount) "Удаляем…" else "Удалить аккаунт", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    enabled = !deletingCloudAccount,
                    onClick = { confirmCloudDelete = false }
                ) { Text("Отмена") }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить все данные Анны?") },
            text = { Text("Будут удалены локальные сообщения, воспоминания, задачи, покупки, события, расходы, настроение, желания, ответы, игровые ответы и сохранённые токены входа. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { DuoOfflineQueue.clear(context) }
                        store.clearAll()
                        confirmDelete = false
                        onBack()
                    }
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun HomeScreen(onPair: () -> Unit, onSettings: () -> Unit, pairConnected: Boolean, messages: Int, memories: Int, tasks: Int, shopping: Int) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("anna", color = MaterialTheme.colorScheme.primary,
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Настройки и данные")
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("Ваш общий мир.", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Место, которое принадлежит только вам двоим.", color = muted, fontSize = 14.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEAE5)),
                shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 9.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("ВАШЕ ПРОСТРАНСТВО", color = Color(0xFFD66F75), fontSize = 11.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (pairConnected) "Ваше пространство подключено" else "Создайте ваше пространство вдвоём",
                        fontSize = 21.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (pairConnected) "Вы уже связаны. Откройте чат, игры и общие планы."
                        else "Войдите или зарегистрируйтесь, чтобы создать приглашение для второго участника.",
                        color = Color(0xFF786B70), fontSize = 13.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(onClick = onPair, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.QrCode2, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (pairConnected) "Управлять подключением" else "Подключить второго")
                    }
                }
            }
        }
        item { SectionCard("Ваши данные на устройстве", "$messages сообщений · $memories воспоминаний · $tasks дел · $shopping покупок", Icons.Rounded.Storage) }
        item { SectionCard("Приватность", "Общие данные доступны только участникам пары. Фото и короткие видео отправляются в закрытый чат; для облачной работы нужен подключённый Supabase.", Icons.Rounded.Lock) }
        item { Text("Идеи для свиданий, разговоры, совместные желания и маленькие задания ждут вас во вкладке «Игры».", color = muted, fontSize = 12.sp) }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(14.dp))
            Column { Text(title, fontWeight = FontWeight.SemiBold); Text(subtitle, color = muted, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun ChatScreen(store: LocalStore) {
    val context = LocalContext.current
    var localMessages by remember { mutableStateOf(store.read("messages")) }
    var remoteMessages by remember { mutableStateOf<List<DuoMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var syncStatus by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val pairId = store.readText("supabase_pair_id")
    val userId = store.readText("supabase_user_id")
    val scope = rememberCoroutineScope()
    suspend fun activeToken(): String {
        val refresh = store.readText("supabase_refresh_token")
        if (refresh.isNotBlank()) {
            val session = SupabaseClient.refreshSession(refresh)
            session.accessToken?.let { store.writeText("supabase_access_token", it) }
            session.refreshToken?.let { store.writeText("supabase_refresh_token", it) }
            return session.accessToken ?: store.readText("supabase_access_token")
        }
        return store.readText("supabase_access_token")
    }


    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                loading = true
                try {
                    if (pairId.isBlank() || userId.isBlank()) throw IOException("Сначала подключите второго участника.")
                    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    val supportedMediaTypes = setOf(
                        "image/jpeg", "image/png", "image/webp", "image/heic",
                        "video/mp4", "video/quicktime", "video/webm", "video/3gpp"
                    )
                    if (mime !in supportedMediaTypes) throw IOException("Формат не поддерживается. Выберите JPEG, PNG, WebP, HEIC, MP4, MOV или WebM.")
                    if (mime.startsWith("video/")) {
                        val durationMs = MediaMetadataRetriever().let { retriever ->
                            try {
                                retriever.setDataSource(context, uri)
                                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                            } finally { retriever.release() }
                        }
                        if (durationMs <= 0L || durationMs > 60_000L) throw IOException("Можно отправлять видео длительностью до 60 секунд.")
                    }
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IOException("Не удалось прочитать выбранный файл.")
                    if (bytes.size > 20 * 1024 * 1024) throw IOException("Файл больше 20 МБ. Выберите более короткое видео.")
                    val extension = when (mime) {
                        "image/png" -> ".png"
                        "image/webp" -> ".webp"
                        "image/heic" -> ".heic"
                        "video/quicktime" -> ".mov"
                        "video/webm" -> ".webm"
                        "video/3gpp" -> ".3gp"
                        "video/mp4" -> ".mp4"
                        else -> ".jpg"
                    }
                    val name = "chat-${UUID.randomUUID()}$extension"
                    val path = SupabaseClient.uploadChatMedia(pairId, userId, name, mime, bytes, activeToken())
                    val label = if (mime.startsWith("video/")) "Видео" else "Фото"
                    val body = "[[ANNA_MEDIA]]$path|$mime|$label"
                    val sent = SupabaseClient.sendMessage(pairId, userId, body, activeToken())
                    remoteMessages = (remoteMessages + sent).distinctBy { it.id }.sortedBy { it.createdAt }
                    syncStatus = "$label отправлено в защищённый чат."
                } catch (error: Exception) {
                    syncStatus = error.message ?: "Не удалось отправить файл."
                } finally { loading = false }
            }
        }
    }
    suspend fun refreshMessages() {
        if (pairId.isBlank()) {
            syncStatus = "Сначала подключите второго участника."
            return
        }
        val token = activeToken()
        if (token.isBlank()) {
            syncStatus = "Войдите в аккаунт, чтобы открыть общий чат."
            return
        }
        remoteMessages = SupabaseClient.loadMessages(pairId, token)
        syncStatus = "Синхронизировано · ${remoteMessages.size} сообщений"
    }

    LaunchedEffect(pairId) {
        if (pairId.isNotBlank()) {
            runCatching { refreshMessages() }
                .onFailure { syncStatus = it.message ?: "Не удалось загрузить переписку." }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ваш личный чат", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (pairId.isBlank()) "Локальный черновик — сообщения пока не отправляются второму человеку."
                    else "Общий чат пары. Обновляйте список, чтобы получить новые сообщения.",
                    color = muted, fontSize = 12.sp
                )
            }
            if (pairId.isNotBlank()) {
                IconButton(
                    onClick = {
                        scope.launch {
                            loading = true
                            runCatching { refreshMessages() }
                                .onFailure { syncStatus = it.message ?: "Ошибка синхронизации." }
                            loading = false
                        }
                    },
                    enabled = !loading
                ) { Icon(Icons.Rounded.Refresh, contentDescription = "Обновить чат") }
            }
        }
        if (syncStatus.isNotBlank()) Text(syncStatus, color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        if (remoteMessages.isEmpty() && localMessages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Здесь начнётся ваша переписка.", color = muted)
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(remoteMessages) { _, message ->
                    val mine = message.senderId == userId
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (mine) panel else Color(0xFFF0EAF7),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                if (message.body.startsWith("[[ANNA_MEDIA]]")) {
                                    val parts = message.body.removePrefix("[[ANNA_MEDIA]]").split("|")
                                    val path = parts.getOrNull(0).orEmpty()
                                    val label = parts.getOrNull(2).orEmpty().ifBlank { "Медиафайл" }
                                    Text("📎 $label")
                                    TextButton(onClick = {
                                        scope.launch {
                                            try {
                                                val signed = SupabaseClient.createSignedMediaUrl(path, activeToken())
                                                val mimeType = parts.getOrNull(1).orEmpty().ifBlank { "*/*" }
                                                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(signed), mimeType))
                                            } catch (error: Exception) {
                                                syncStatus = error.message ?: "Не удалось открыть файл."
                                            }
                                        }
                                    }) { Text("Открыть файл") }
                                } else {
                                    Text(message.body)
                                    extractWebLinks(message.body).forEach { link ->
                                        TextButton(onClick = {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                                .onFailure { syncStatus = "Не удалось открыть ссылку: ${it.message ?: "нет браузера"}" }
                                        }) { Text("Открыть ссылку") }
                                    }
                                }
                                Text(if (mine) "Вы" else "Второй участник", color = muted, fontSize = 9.sp)
                            }
                        }
                    }
                }
                itemsIndexed(localMessages) { _, message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(color = panel, shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(message)
                                extractWebLinks(message).forEach { link ->
                                    TextButton(onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                                            .onFailure { syncStatus = "Не удалось открыть ссылку: ${it.message ?: "нет браузера"}" }
                                    }) { Text("Открыть ссылку") }
                                }
                                Text("Сохранено на этом устройстве", color = muted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
                onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                enabled = !loading && pairId.isNotBlank()
            ) { Icon(Icons.Rounded.AttachFile, contentDescription = "Прикрепить фото или короткое видео") }
            OutlinedTextField(
                value = draft, onValueChange = { draft = it.take(1000) },
                modifier = Modifier.weight(1f), placeholder = { Text("Сообщение…") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                shape = RoundedCornerShape(18.dp)
            )
            IconButton(
                onClick = {
                    val value = draft.trim()
                    if (value.isNotEmpty()) {
                        if (pairId.isNotBlank() && userId.isNotBlank() && store.readText("supabase_access_token").isNotBlank()) {
                            scope.launch {
                                loading = true
                                try {
                                    val sent = SupabaseClient.sendMessage(pairId, userId, value, activeToken())
                                    remoteMessages = (remoteMessages + sent).distinctBy { it.id }.sortedBy { it.createdAt }
                                    draft = ""
                                    syncStatus = "Сообщение отправлено"
                                } catch (error: Exception) {
                                    localMessages = localMessages + value
                                    store.write("messages", localMessages)
                                    draft = ""
                                    syncStatus = "Нет связи с сервером. Сообщение сохранено локально."
                                } finally { loading = false }
                            }
                        } else {
                            localMessages = localMessages + value
                            store.write("messages", localMessages)
                            draft = ""
                        }
                    }
                },
                enabled = draft.isNotBlank() && !loading
            ) { Icon(Icons.Rounded.Send, contentDescription = "Отправить сообщение") }
        }
    }
}


@Composable
private fun DiaryScreen(store: LocalStore) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var entries by remember { mutableStateOf<List<DuoDiaryEntry>>(emptyList()) }
    var diaryBitmaps by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var note by remember { mutableStateOf("") }
    var selectedPhoto by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val pairId = store.readText("supabase_pair_id")
    val userId = store.readText("supabase_user_id")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> selectedPhoto = uri }

    suspend fun activeToken(): String {
        val refresh = store.readText("supabase_refresh_token")
        if (refresh.isNotBlank()) {
            val session = SupabaseClient.refreshSession(refresh)
            session.accessToken?.let { store.writeText("supabase_access_token", it) }
            session.refreshToken?.let { store.writeText("supabase_refresh_token", it) }
            return session.accessToken ?: store.readText("supabase_access_token")
        }
        return store.readText("supabase_access_token")
    }

    suspend fun refreshDiary() {
        if (pairId.isBlank()) return
        val token = activeToken()
        entries = SupabaseClient.loadDiaryEntries(pairId, token)
        val images = mutableMapOf<String, ImageBitmap>()
        entries.forEach { entry ->
            entry.photoPath?.let { path ->
                runCatching {
                    val bytes = SupabaseClient.downloadMemoryPhoto(path, token)
                    val options = BitmapFactory.Options().apply { inSampleSize = 3 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
                }.getOrNull()?.let { images[entry.id] = it }
            }
        }
        diaryBitmaps = images
    }

    LaunchedEffect(pairId) {
        if (pairId.isNotBlank()) runCatching { refreshDiary() }
            .onFailure { status = it.message ?: "Не удалось загрузить дневник." }
    }

    val daysWithEntries = remember(entries) { entries.map { it.entryDate }.toSet() }
    val firstDayOffset = month.atDay(1).dayOfWeek.value - 1
    val cells = List(firstDayOffset) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Дневник для двоих", fontSize = 25.sp, fontWeight = FontWeight.Bold,
                    color = Color(0xFF392B31))
                Text("Маленькая история вашей пары", color = muted, fontSize = 12.sp)
            }
            TextButton(onClick = { selectedDate = LocalDate.now(); month = YearMonth.now() }) {
                Text("Сегодня", color = Color(0xFF9B5368), fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = {
                scope.launch {
                    loading = true
                    runCatching { refreshDiary() }.onFailure { status = it.message ?: "Ошибка обновления." }
                    loading = false
                }
            }, enabled = pairId.isNotBlank() && !loading) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Обновить дневник")
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Предыдущий месяц") }
            Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru")).withLocale(Locale("ru")))
                .replaceFirstChar { it.uppercase(Locale("ru")) }, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Следующий месяц") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(it, color = muted, fontSize = 11.sp)
                }
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    Box(Modifier.weight(1f).height(42.dp), contentAlignment = Alignment.Center) {
                        if (day == null) Spacer(Modifier.size(34.dp)) else {
                            val isSelected = day == selectedDate
                            val hasEntry = day.toString() in daysWithEntries
                            Surface(
                                onClick = { selectedDate = day },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else if (hasEntry) Color(0xFFFFE7E1) else Color.Transparent
                            ) {
                                Column(Modifier.size(34.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center) {
                                    Text(day.dayOfMonth.toString(), fontSize = 13.sp,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onBackground)
                                    if (hasEntry && !isSelected) Box(Modifier.size(3.dp).background(Color(0xFFCE7890), RoundedCornerShape(50)))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(selectedDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru"))
                    .withLocale(Locale("ru"))).replaceFirstChar { it.uppercase(Locale("ru")) },
                    fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color(0xFF392B31))
                Text(if (selectedDate == LocalDate.now()) "Сегодня — самое время сохранить момент"
                    else "Воспоминания, которые хочется оставить", color = muted, fontSize = 11.sp)
            }
            Surface(color = Color(0xFFFFE7E1), shape = RoundedCornerShape(50)) {
                Text("${entries.count { it.entryDate == selectedDate.toString() }} записей",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    color = Color(0xFF895164), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (pairId.isBlank()) {
            Text("Чтобы вести общий дневник, сначала подключите второго участника в разделе «Главная» → «Пригласить».",
                color = muted, fontSize = 12.sp)
        } else {
            OutlinedTextField(
                value = note, onValueChange = { note = it.take(10000) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 105.dp),
                label = { Text("Что хочется сохранить об этом дне?") },
                placeholder = { Text("Наш день, мысли, планы, маленькие радости…") },
                shape = RoundedCornerShape(16.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, enabled = !loading, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (selectedPhoto == null) "Добавить фото" else "Фото выбрано")
                }
                Button(onClick = {
                    scope.launch {
                        loading = true
                        try {
                            if (note.isBlank() && selectedPhoto == null) throw IOException("Добавьте текст или фотографию.")
                            val token = activeToken()
                            var photoPath: String? = null
                            selectedPhoto?.let { uri ->
                                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                    ?: throw IOException("Не удалось прочитать фотографию.")
                                if (bytes.size > 20 * 1024 * 1024) throw IOException("Фотография больше 20 МБ.")
                                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                                val ext = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
                                photoPath = SupabaseClient.uploadMemoryPhoto(pairId, userId,
                                    "diary-${UUID.randomUUID()}.$ext", mime, bytes, token)
                            }
                            val created = SupabaseClient.createDiaryEntry(pairId, userId,
                                selectedDate.toString(), note.trim(), photoPath, token)
                            entries = (entries + created).sortedBy { it.entryDate }
                            if (selectedPhoto != null && photoPath != null) {
                                val uri = selectedPhoto!!
                                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                if (bytes != null) {
                                    val options = BitmapFactory.Options().apply { inSampleSize = 3 }
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()?.let { bitmap ->
                                        diaryBitmaps = diaryBitmaps + (created.id to bitmap)
                                    }
                                }
                            }
                            note = ""
                            selectedPhoto = null
                            status = "Запись за этот день сохранена для вас двоих."
                        } catch (error: Exception) {
                            status = error.message ?: "Не удалось сохранить запись."
                        } finally { loading = false }
                    }
                }, enabled = !loading && (note.isNotBlank() || selectedPhoto != null),
                    modifier = Modifier.weight(1f)) {
                    Text(if (loading) "Сохраняю…" else "Сохранить день")
                }
            }
            selectedPhoto?.let { Text("Выбрано фото: ${it.lastPathSegment ?: "из галереи"}", color = muted, fontSize = 11.sp) }
            val dayEntries = entries.filter { it.entryDate == selectedDate.toString() }
            if (dayEntries.isEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7F4)),
                    shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFB36B80))
                        Spacer(Modifier.width(10.dp))
                        Text("Здесь появится ваша история этого дня. Добавьте слова или фотографию.",
                            color = muted, fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(dayEntries) { _, entry ->
                        Card(colors = CardDefaults.cardColors(containerColor = panel),
                            shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                if (entry.body.isNotBlank()) Text(entry.body)
                                val diaryBitmap = diaryBitmaps[entry.id]
                                if (diaryBitmap != null) {
                                    Spacer(Modifier.height(8.dp))
                                    Image(bitmap = diaryBitmap, contentDescription = "Фото из дневника",
                                        modifier = Modifier.fillMaxWidth().height(190.dp),
                                        contentScale = ContentScale.Crop)
                                } else if (!entry.photoPath.isNullOrBlank()) {
                                    Text("📷 Фото сохранено, загрузите дневник повторно для просмотра", color = muted, fontSize = 11.sp)
                                }
                                Text("Добавлено: ${entry.createdAt.take(16).replace('T', ' ')}",
                                    color = muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
            if (status.isNotBlank()) Text(status, color = muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun MemoriesScreenLegacy(store: LocalStore) {
    var localItems by remember { mutableStateOf(store.read("memories")) }
    var remoteItems by remember { mutableStateOf<List<DuoMemory>>(emptyList()) }
    var photoBitmaps by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var title by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val pairId = store.readText("supabase_pair_id")
    val userId = store.readText("supabase_user_id")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    suspend fun activeToken(): String {
        val refresh = store.readText("supabase_refresh_token")
        if (refresh.isNotBlank()) {
            val session = SupabaseClient.refreshSession(refresh)
            session.accessToken?.let { store.writeText("supabase_access_token", it) }
            session.refreshToken?.let { store.writeText("supabase_refresh_token", it) }
            return session.accessToken ?: store.readText("supabase_access_token")
        }
        return store.readText("supabase_access_token")
    }

    suspend fun refreshMemories() {
        val token = activeToken()
        if (pairId.isBlank() || token.isBlank()) return
        val loaded = SupabaseClient.loadMemories(pairId, token)
        remoteItems = loaded
        val images = mutableMapOf<String, ImageBitmap>()
        loaded.forEach { memory ->
            memory.mediaPath?.let { path ->
                runCatching {
                    val bytes = SupabaseClient.downloadMemoryPhoto(path, token)
                    val options = BitmapFactory.Options().apply { inSampleSize = 3 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
                }.getOrNull()?.let { images[memory.id] = it }
            }
        }
        photoBitmaps = images
        status = "Обновлено · ${loaded.size} воспоминаний"
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                loading = true
                try {
                    if (pairId.isBlank() || userId.isBlank()) throw IOException("Сначала подключите второго участника.")
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IOException("Не удалось прочитать выбранное фото.")
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val extension = when (mime) {
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        else -> "jpg"
                    }
                    val token = activeToken()
                    val path = SupabaseClient.uploadMemoryPhoto(
                        pairId, userId, "${UUID.randomUUID()}.$extension", mime, bytes, token
                    )
                    val memory = SupabaseClient.createMemory(
                        pairId, userId, title.trim().ifBlank { "Фото" }, token, path
                    )
                    remoteItems = remoteItems + memory
                    val options = BitmapFactory.Options().apply { inSampleSize = 3 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()?.let { bitmap ->
                        photoBitmaps = photoBitmaps + (memory.id to bitmap)
                    }
                    title = ""
                    status = "Фото загружено в закрытое хранилище пары."
                } catch (error: Exception) {
                    status = error.message ?: "Не удалось загрузить фото."
                } finally { loading = false }
            }
        }
    }

    LaunchedEffect(pairId) {
        if (pairId.isNotBlank()) {
            runCatching { refreshMemories() }
                .onFailure { status = it.message ?: "Не удалось загрузить воспоминания." }
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Наш мир", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (pairId.isBlank()) "Личные заметки на этом устройстве."
                    else "Общие воспоминания и фото вашей пары.",
                    color = muted, fontSize = 12.sp
                )
            }
            if (pairId.isNotBlank()) {
                IconButton(onClick = {
                    scope.launch {
                        loading = true
                        runCatching { refreshMemories() }
                            .onFailure { status = it.message ?: "Ошибка синхронизации." }
                        loading = false
                    }
                }, enabled = !loading) { Icon(Icons.Rounded.Refresh, contentDescription = "Обновить") }
            }
        }
        if (status.isNotBlank()) Text(status, color = muted, fontSize = 11.sp)
        OutlinedTextField(
            title, { title = it.take(300) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Название воспоминания") },
            shape = RoundedCornerShape(16.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val value = title.trim()
                    if (value.isNotEmpty()) {
                        if (pairId.isNotBlank() && userId.isNotBlank() && store.readText("supabase_access_token").isNotBlank()) {
                            scope.launch {
                                loading = true
                                try {
                                    val item = SupabaseClient.createMemory(pairId, userId, value, activeToken())
                                    remoteItems = remoteItems + item
                                    status = "Воспоминание сохранено для вашей пары."
                                } catch (error: Exception) {
                                    localItems = localItems + value
                                    store.write("memories", localItems)
                                    status = "Нет связи. Воспоминание сохранено локально."
                                } finally { title = ""; loading = false }
                            }
                        } else {
                            localItems = localItems + value
                            store.write("memories", localItems)
                            title = ""
                        }
                    }
                },
                enabled = title.isNotBlank() && !loading,
                modifier = Modifier.weight(1f)
            ) { Text("Сохранить текст") }
            OutlinedButton(
                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = pairId.isNotBlank() && userId.isNotBlank() && !loading,
                modifier = Modifier.weight(1f)
            ) { Text(if (loading) "Загрузка…" else "Добавить фото") }
        }
        if (pairId.isBlank()) Text("Для общей фотогалереи сначала подключите второго участника.", color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        if (remoteItems.isEmpty() && localItems.isEmpty()) {
            Text("Пока нет записей. Сохраните первый важный момент.", color = muted)
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(remoteItems) { _, item ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(item.title)
                        photoBitmaps[item.id]?.let { bitmap ->
                            Spacer(Modifier.height(8.dp))
                            Image(
                                bitmap = bitmap,
                                contentDescription = item.title,
                                modifier = Modifier.fillMaxWidth().height(190.dp),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Text(if (item.mediaPath != null) "Фото в закрытом хранилище" else "Общее воспоминание", color = muted, fontSize = 10.sp)
                    }
                }
            }
            itemsIndexed(localItems) { index, item ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item)
                            Text("Только на этом устройстве", color = muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = {
                            localItems = localItems.filterIndexed { i, _ -> i != index }
                            store.write("memories", localItems)
                        }) { Icon(Icons.Rounded.Delete, contentDescription = "Удалить") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlansScreen(store: LocalStore) {
    var section by remember { mutableStateOf("tasks") }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = section == "tasks", onClick = { section = "tasks" }, label = { Text("Задачи") })
                FilterChip(selected = section == "shopping", onClick = { section = "shopping" }, label = { Text("Покупки") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = section == "calendar", onClick = { section = "calendar" }, label = { Text("Календарь") })
                FilterChip(selected = section == "budget", onClick = { section = "budget" }, label = { Text("Бюджет") })
            }
        }
        when (section) {
            "tasks" -> TasksScreen(store, Modifier.weight(1f))
            "shopping" -> ShoppingScreen(store, Modifier.weight(1f))
            "calendar" -> CalendarScreen(store, Modifier.weight(1f))
            else -> BudgetScreen(store, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ShoppingScreen(store: LocalStore, modifier: Modifier = Modifier) {
    var localItems by remember { mutableStateOf(store.read("shopping")) }
    var remoteItems by remember { mutableStateOf<List<DuoShoppingItem>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val pairId = store.readText("supabase_pair_id")
    val userId = store.readText("supabase_user_id")
    val scope = rememberCoroutineScope()

    suspend fun activeToken(): String {
        val refresh = store.readText("supabase_refresh_token")
        if (refresh.isNotBlank()) {
            val session = SupabaseClient.refreshSession(refresh)
            session.accessToken?.let { store.writeText("supabase_access_token", it) }
            session.refreshToken?.let { store.writeText("supabase_refresh_token", it) }
            return session.accessToken ?: store.readText("supabase_access_token")
        }
        return store.readText("supabase_access_token")
    }

    suspend fun refreshItems() {
        val token = activeToken()
        if (pairId.isBlank() || token.isBlank()) return
        remoteItems = SupabaseClient.loadShoppingItems(pairId, token)
        status = "Обновлено · ${remoteItems.size} покупок"
    }

    LaunchedEffect(pairId) {
        if (pairId.isNotBlank()) {
            runCatching { refreshItems() }
                .onFailure { status = it.message ?: "Не удалось загрузить покупки." }
        }
    }

    Column(modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Список покупок", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text(if (pairId.isBlank()) "Локальный список." else "Общий список вашей пары.", color = muted, fontSize = 12.sp)
            }
            if (pairId.isNotBlank()) {
                IconButton(onClick = {
                    scope.launch {
                        loading = true
                        runCatching { refreshItems() }
                            .onFailure { status = it.message ?: "Ошибка синхронизации." }
                        loading = false
                    }
                }, enabled = !loading) { Icon(Icons.Rounded.Refresh, contentDescription = "Обновить") }
            }
        }
        if (status.isNotBlank()) Text(status, color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                draft, { draft = it.take(160) },
                modifier = Modifier.weight(1f),
                label = { Text("Что купить?") },
                shape = RoundedCornerShape(16.dp)
            )
            IconButton(
                onClick = {
                    val value = draft.trim()
                    if (value.isNotEmpty()) {
                        if (pairId.isNotBlank() && userId.isNotBlank() && store.readText("supabase_access_token").isNotBlank()) {
                            scope.launch {
                                loading = true
                                try {
                                    val item = SupabaseClient.createShoppingItem(pairId, userId, value, activeToken())
                                    remoteItems = remoteItems + item
                                    status = "Добавлено в общий список."
                                } catch (error: Exception) {
                                    localItems = localItems + value
                                    store.write("shopping", localItems)
                                    status = "Нет связи. Покупка сохранена локально."
                                } finally {
                                    draft = ""
                                    loading = false
                                }
                            }
                        } else {
                            localItems = localItems + value
                            store.write("shopping", localItems)
                            draft = ""
                        }
                    }
                },
                enabled = draft.isNotBlank() && !loading
            ) { Icon(Icons.Rounded.AddCircle, contentDescription = "Добавить покупку") }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(remoteItems) { index, item ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title)
                            Text(if (item.bought) "Куплено" else "Общая покупка", color = muted, fontSize = 10.sp)
                        }
                        if (!item.bought) {
                            IconButton(onClick = {
                                scope.launch {
                                    loading = true
                                    try {
                                        SupabaseClient.setShoppingBought(item.id, true, activeToken())
                                        remoteItems = remoteItems.toMutableList().also { it[index] = item.copy(bought = true) }
                                        status = "Отмечено как купленное."
                                    } catch (error: Exception) {
                                        status = error.message ?: "Не удалось обновить покупку."
                                    } finally { loading = false }
                                }
                            }, enabled = !loading) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Отметить купленным")
                            }
                        }
                    }
                }
            }
            itemsIndexed(localItems) { index, item ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item)
                            Text("Только на этом устройстве", color = muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = {
                            localItems = localItems.filterIndexed { i, _ -> i != index }
                            store.write("shopping", localItems)
                        }) { Icon(Icons.Rounded.CheckCircle, contentDescription = "Убрать покупку") }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksScreen(store: LocalStore, modifier: Modifier = Modifier) {
    var localTasks by remember { mutableStateOf(store.read("tasks")) }
    var remoteTasks by remember { mutableStateOf<List<DuoTask>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val pairId = store.readText("supabase_pair_id")
    val userId = store.readText("supabase_user_id")
    val scope = rememberCoroutineScope()

    suspend fun activeToken(): String {
        val refresh = store.readText("supabase_refresh_token")
        if (refresh.isNotBlank()) {
            val session = SupabaseClient.refreshSession(refresh)
            session.accessToken?.let { store.writeText("supabase_access_token", it) }
            session.refreshToken?.let { store.writeText("supabase_refresh_token", it) }
            return session.accessToken ?: store.readText("supabase_access_token")
        }
        return store.readText("supabase_access_token")
    }

    suspend fun refreshTasks() {
        val token = activeToken()
        if (pairId.isBlank() || token.isBlank()) return
        remoteTasks = SupabaseClient.loadTasks(pairId, token)
        status = "Обновлено · ${remoteTasks.size} дел"
    }

    LaunchedEffect(pairId) {
        if (pairId.isNotBlank()) {
            runCatching { refreshTasks() }
                .onFailure { status = it.message ?: "Не удалось загрузить список дел." }
        }
    }

    Column(modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Наша жизнь", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (pairId.isBlank()) "Список дел на этом устройстве."
                    else "Общие задачи вашей пары.",
                    color = muted, fontSize = 12.sp
                )
            }
            if (pairId.isNotBlank()) {
                IconButton(onClick = {
                    scope.launch {
                        loading = true
                        runCatching { refreshTasks() }
                            .onFailure { status = it.message ?: "Ошибка синхронизации." }
                        loading = false
                    }
                }, enabled = !loading) { Icon(Icons.Rounded.Refresh, contentDescription = "Обновить") }
            }
        }
        if (status.isNotBlank()) Text(status, color = muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                draft, { draft = it.take(200) },
                modifier = Modifier.weight(1f),
                label = { Text("Добавить дело") },
                shape = RoundedCornerShape(16.dp)
            )
            IconButton(
                onClick = {
                    val value = draft.trim()
                    if (value.isNotEmpty()) {
                        if (pairId.isNotBlank() && userId.isNotBlank() && store.readText("supabase_access_token").isNotBlank()) {
                            scope.launch {
                                loading = true
                                try {
                                    val task = SupabaseClient.createTask(pairId, userId, value, activeToken())
                                    remoteTasks = remoteTasks + task
                                    status = "Задача добавлена в общее пространство."
                                } catch (error: Exception) {
                                    localTasks = localTasks + value
                                    store.write("tasks", localTasks)
                                    status = "Нет связи. Дело сохранено локально."
                                } finally {
                                    draft = ""
                                    loading = false
                                }
                            }
                        } else {
                            localTasks = localTasks + value
                            store.write("tasks", localTasks)
                            draft = ""
                        }
                    }
                },
                enabled = draft.isNotBlank() && !loading
            ) { Icon(Icons.Rounded.AddCircle, contentDescription = "Добавить") }
        }
        Spacer(Modifier.height(12.dp))
        if (remoteTasks.isEmpty() && localTasks.isEmpty()) Text("Добавьте первое совместное дело.", color = muted)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(remoteTasks) { index, task ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(task.title)
                            Text(if (task.done) "Выполнено" else "Общая задача", color = muted, fontSize = 10.sp)
                        }
                        if (!task.done) {
                            IconButton(onClick = {
                                scope.launch {
                                    loading = true
                                    try {
                                        SupabaseClient.setTaskDone(task.id, true, activeToken())
                                        remoteTasks = remoteTasks.toMutableList().also { it[index] = task.copy(done = true) }
                                        status = "Задача отмечена выполненной."
                                    } catch (error: Exception) {
                                        status = error.message ?: "Не удалось обновить задачу."
                                    } finally { loading = false }
                                }
                            }, enabled = !loading) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Отметить выполненным")
                            }
                        }
                    }
                }
            }
            itemsIndexed(localTasks) { index, task ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(task)
                            Text("Только на этом устройстве", color = muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = {
                            localTasks = localTasks.filterIndexed { i, _ -> i != index }
                            store.write("tasks", localTasks)
                        }) { Icon(Icons.Rounded.CheckCircle, contentDescription = "Убрать выполненное дело") }
                    }
                }
            }
        }
        Text("Календарь, покупки и бюджет — следующие разделы для синхронизации.", color = muted, fontSize = 12.sp)
    }
}

@Composable
private fun CloserScreen(store: LocalStore) {
    var mood by remember { mutableStateOf(store.read("mood").lastOrNull() ?: "🙂 Хорошо") }
    var localWishes by remember { mutableStateOf(store.read("wishes")) }
    var remoteWishes by remember { mutableStateOf<List<DuoWish>>(emptyList()) }
    var remoteMoods by remember { mutableStateOf<List<DuoMood>>(emptyList()) }
    var savedAnswers by remember { mutableStateOf(store.read("answers")) }
    var remoteAnswers by remember { mutableStateOf<List<DuoAnswer>>(emptyList()) }
    var answer by remember { mutableStateOf("") }
    val questions = listOf(
        "Какой момент вместе ты хотел(а) бы повторить?",
        "Что я делаю такого, от чего тебе становится спокойно?",
        "Куда нам стоит отправиться вдвоём?",
        "Какой маленький ритуал ты хотел(а) бы завести?",
        "За что ты сегодня благодарен(на) нашим отношениям?",
        "Как я могу поддержать тебя на этой неделе?",
        "Какое наше общее достижение тебя радует?",
        "Что нового ты хотел(а) бы попробовать вместе?"
    )
    var questionIndex by remember { mutableIntStateOf(java.time.LocalDate.now().dayOfYear % questions.size) }
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val pairId = store.readText("supabase_pair_id")
    val userId = store.readText("supabase_user_id")
    val scope = rememberCoroutineScope()

    suspend fun activeToken(): String {
        val refresh = store.readText("supabase_refresh_token")
        if (refresh.isNotBlank()) {
            val session = SupabaseClient.refreshSession(refresh)
            session.accessToken?.let { store.writeText("supabase_access_token", it) }
            session.refreshToken?.let { store.writeText("supabase_refresh_token", it) }
            return session.accessToken ?: store.readText("supabase_access_token")
        }
        return store.readText("supabase_access_token")
    }

    suspend fun refreshWishes() {
        val token = activeToken()
        if (pairId.isBlank() || token.isBlank()) return
        remoteWishes = SupabaseClient.loadWishes(pairId, token)
        remoteMoods = SupabaseClient.loadMoods(pairId, token)
        remoteAnswers = SupabaseClient.loadAnswers(pairId, token)
        status = "Обновлено · ${remoteWishes.size} желаний · ${remoteMoods.size} отметок · ${remoteAnswers.size} ответов"
    }

    LaunchedEffect(pairId) {
        if (pairId.isNotBlank()) {
            runCatching { refreshWishes() }
                .onFailure { status = it.message ?: "Не удалось загрузить общие данные." }
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ближе", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Небольшие вещи, которые помогают быть ближе.", color = muted, fontSize = 12.sp)
            }
            if (pairId.isNotBlank()) {
                IconButton(onClick = {
                    scope.launch {
                        loading = true
                        runCatching { refreshWishes() }
                            .onFailure { status = it.message ?: "Ошибка синхронизации." }
                        loading = false
                    }
                }, enabled = !loading) { Icon(Icons.Rounded.Refresh, contentDescription = "Обновить") }
            }
        }
        if (status.isNotBlank()) Text(status, color = muted, fontSize = 11.sp)
        Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("ВОПРОС ДЛЯ ДВОИХ", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(questions[questionIndex], fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    answer, { answer = it.take(1000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Ваш ответ") }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { questionIndex = (questionIndex + 1) % questions.size }) {
                        Text("Другой вопрос")
                    }
                    Button(
                        onClick = {
                            val answerValue = answer.trim()
                            if (answerValue.isNotBlank()) {
                                val question = questions[questionIndex]
                                savedAnswers = savedAnswers + "$question\n$answerValue"
                                store.write("answers", savedAnswers)
                                if (pairId.isNotBlank() && userId.isNotBlank()) {
                                    scope.launch {
                                        loading = true
                                        try {
                                            val questionKey = question
                                            val saved = SupabaseClient.createAnswer(pairId, userId, questionKey, answerValue, activeToken())
                                            remoteAnswers = listOf(saved) + remoteAnswers.filterNot { it.questionKey == saved.questionKey && it.userId == saved.userId }
                                            status = "Ответ сохранён и доступен участнику пары."
                                        } catch (error: Exception) {
                                            status = "Ответ сохранён локально: ${error.message ?: "сервер недоступен"}"
                                        } finally {
                                            answer = ""
                                            loading = false
                                        }
                                    }
                                } else {
                                    answer = ""
                                    status = "Ответ сохранён на этом устройстве."
                                }
                            }
                        },
                        enabled = answer.isNotBlank() && !loading
                    ) { Text("Сохранить ответ") }
                }
            }
        }
        val currentQuestionKey = questions[questionIndex]
        remoteAnswers.filter { it.questionKey == currentQuestionKey }.forEach { entry ->
            Text(
                "${if (entry.userId == userId) "Вы" else "Партнёр"}: ${entry.answer}",
                color = muted, fontSize = 12.sp
            )
        }
        if (savedAnswers.isNotEmpty()) {
            Text("Ваши прошлые ответы: ${savedAnswers.size}", color = muted, fontSize = 11.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text("Как вы себя чувствуете сегодня?", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("😔 Тяжело", "😐 Обычно", "🙂 Хорошо", "😍 Отлично").forEach { option ->
                FilterChip(
                    selected = mood == option,
                    onClick = {
                        mood = option
                        store.write("mood", listOf(option))
                        if (pairId.isNotBlank() && userId.isNotBlank()) {
                            scope.launch {
                                loading = true
                                try {
                                    val token = activeToken()
                                    val value = when (option) {
                                        "😔 Тяжело" -> 1
                                        "😐 Обычно" -> 2
                                        "🙂 Хорошо" -> 3
                                        else -> 4
                                    }
                                    SupabaseClient.recordMood(pairId, userId, value, token)
                                    remoteMoods = SupabaseClient.loadMoods(pairId, token)
                                    status = "Настроение сохранено для вашей пары."
                                } catch (error: Exception) {
                                    status = "Сохранено локально: ${error.message ?: "сервер недоступен"}"
                                } finally { loading = false }
                            }
                        }
                    },
                    label = { Text(option, fontSize = 10.sp) }
                )
            }
        }
        if (remoteMoods.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Настроение в паре", fontWeight = FontWeight.SemiBold)
            remoteMoods.take(2).forEach { entry ->
                val label = when (entry.mood) {
                    1 -> "😔 Тяжело"
                    2 -> "😐 Обычно"
                    3 -> "🙂 Хорошо"
                    else -> "😍 Отлично"
                }
                Text("${if (entry.userId == userId) "Вы" else "Партнёр"}: $label", color = muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Список желаний", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            draft, { draft = it.take(200) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Что хотите сделать вместе?") },
            shape = RoundedCornerShape(16.dp)
        )
        Button(
            onClick = {
                val value = draft.trim()
                if (value.isNotEmpty()) {
                    if (pairId.isNotBlank() && userId.isNotBlank() && store.readText("supabase_access_token").isNotBlank()) {
                        scope.launch {
                            loading = true
                            try {
                                val wish = SupabaseClient.createWish(pairId, userId, value, activeToken())
                                remoteWishes = remoteWishes + wish
                                status = "Желание добавлено в общий список."
                            } catch (error: Exception) {
                                localWishes = localWishes + value
                                store.write("wishes", localWishes)
                                status = "Нет связи. Желание сохранено локально."
                            } finally {
                                draft = ""
                                loading = false
                            }
                        }
                    } else {
                        localWishes = localWishes + value
                        store.write("wishes", localWishes)
                        draft = ""
                    }
                }
            },
            enabled = draft.isNotBlank() && !loading,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (loading) "Сохранение…" else "Добавить желание") }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(remoteWishes) { index, wish ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(wish.title)
                            Text(if (wish.done) "Выполнено" else "Общее желание", color = muted, fontSize = 10.sp)
                        }
                        if (!wish.done) {
                            IconButton(onClick = {
                                scope.launch {
                                    loading = true
                                    try {
                                        SupabaseClient.setWishDone(wish.id, true, activeToken())
                                        remoteWishes = remoteWishes.toMutableList().also { it[index] = wish.copy(done = true) }
                                        status = "Желание отмечено выполненным."
                                    } catch (error: Exception) {
                                        status = error.message ?: "Не удалось обновить желание."
                                    } finally { loading = false }
                                }
                            }, enabled = !loading) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Отметить выполненным")
                            }
                        }
                    }
                }
            }
            itemsIndexed(localWishes) { index, wish ->
                Card(colors = CardDefaults.cardColors(containerColor = panel), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(wish)
                            Text("Только на этом устройстве", color = muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = {
                            localWishes = localWishes.filterIndexed { i, _ -> i != index }
                            store.write("wishes", localWishes)
                        }) { Icon(Icons.Rounded.Delete, contentDescription = "Удалить желание") }
                    }
                }
            }
        }
    }
}
