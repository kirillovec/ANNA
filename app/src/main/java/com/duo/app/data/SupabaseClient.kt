package com.duo.app.data

import com.duo.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class DuoAuthSession(
    val accessToken: String?,
    val refreshToken: String?,
    val userId: String?
)

data class DuoInvite(
    val pairId: String,
    val code: String,
    val expiresAt: String
)

data class DuoMessage(
    val id: String,
    val senderId: String,
    val body: String,
    val createdAt: String
)

data class DuoMemory(val id: String, val title: String, val note: String, val mediaPath: String?, val createdAt: String)
data class DuoTask(val id: String, val title: String, val details: String, val done: Boolean, val createdAt: String)
data class DuoWish(val id: String, val title: String, val done: Boolean, val createdAt: String)
data class DuoMood(val id: String, val userId: String, val mood: Int, val note: String, val createdAt: String)
data class DuoShoppingItem(val id: String, val title: String, val quantity: String, val bought: Boolean, val createdAt: String)
data class DuoAnswer(val id: String, val questionKey: String, val userId: String, val answer: String, val createdAt: String)
data class DuoEvent(val id: String, val title: String, val details: String, val startsAt: String, val createdAt: String)
data class DuoExpense(val id: String, val title: String, val amountMinor: Long, val currency: String, val spentAt: String)
data class DuoDiaryEntry(val id: String, val entryDate: String, val body: String, val photoPath: String?, val createdAt: String)

object SupabaseClient {
    // Supabase rotates refresh tokens. Reuse a refresh result briefly when two
    // UI screens race with the same persisted token.
    private val refreshMutex = Mutex()
    private var lastRefreshInput: String? = null
    private var lastRefreshSession: DuoAuthSession? = null
    private var lastRefreshAtMs: Long = 0L

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    suspend fun checkAuthHealth(): String = withContext(Dispatchers.IO) {
        if (!isConfigured) throw IOException("В APK отсутствуют SUPABASE_URL или SUPABASE_PUBLISHABLE_KEY.")
        val base = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        if (!base.startsWith("https://")) throw IOException("Адрес Supabase должен начинаться с https://.")
        val connection = (URL("$base/auth/v1/health").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim())
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw IOException(authErrorMessage(body, status))
            "Связь с Supabase установлена. HTTP $status"
        } finally { connection.disconnect() }
    }

    private fun authErrorMessage(body: String, status: Int): String {
        val json = runCatching { JSONObject(body) }.getOrNull()
        val message = listOf("msg", "message", "error_description", "error", "error_code", "code")
            .asSequence()
            .mapNotNull { key -> json?.optString(key)?.takeIf { it.isNotBlank() && it != "null" } }
            .firstOrNull()
        return message ?: "Ошибка Supabase: HTTP $status"
    }

    suspend fun signUp(email: String, password: String): DuoAuthSession {
        val redirect = java.net.URLEncoder.encode("anna://auth/callback", "UTF-8")
        return authRequest(
            "signup?redirect_to=$redirect",
            JSONObject().put("email", email).put("password", password)
        )
    }

    suspend fun signIn(email: String, password: String): DuoAuthSession =
        authRequest("token?grant_type=password", JSONObject().put("email", email).put("password", password))

    fun googleOAuthUrl(): String {
        if (!isConfigured) throw IOException("Supabase не настроен.")
        val redirect = java.net.URLEncoder.encode("anna://auth/callback", "UTF-8")
        val key = java.net.URLEncoder.encode(BuildConfig.SUPABASE_PUBLISHABLE_KEY, "UTF-8")
        return "${BuildConfig.SUPABASE_URL.trimEnd('/')}/auth/v1/authorize?provider=google&redirect_to=$redirect&apikey=$key"
    }

    suspend fun requestPhoneOtp(phone: String) {
        request("/auth/v1/otp", JSONObject().put("phone", phone).put("create_user", true), null)
    }

    suspend fun verifyPhoneOtp(phone: String, token: String): DuoAuthSession =
        authRequest("verify", JSONObject().put("phone", phone).put("token", token).put("type", "sms"))

    suspend fun requestPasswordReset(email: String) {
        val redirect = java.net.URLEncoder.encode("anna://auth/callback", "UTF-8")
        request("/auth/v1/recover?redirect_to=$redirect", JSONObject().put("email", email), null)
    }

    suspend fun updatePassword(newPassword: String, accessToken: String) {
        withContext(Dispatchers.IO) {
            if (!isConfigured) throw IOException("Supabase не настроен.")
            if (newPassword.length < 8) throw IOException("Новый пароль должен содержать не менее 8 символов.")
            val endpoint = BuildConfig.SUPABASE_URL.trimEnd('/') + "/auth/v1/user"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            try {
                connection.outputStream.use {
                    it.write(JSONObject().put("password", newPassword).toString().toByteArray(Charsets.UTF_8))
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    throw IOException(authErrorMessage(response, status))
                }
            } finally { connection.disconnect() }
        }
    }

    suspend fun getUserId(accessToken: String): String {
        val user = JSONObject(getRequest("/auth/v1/user", accessToken))
        return user.optString("id").takeIf { it.isNotBlank() }
            ?: throw IOException("Supabase не вернул идентификатор пользователя.")
    }

    suspend fun refreshSession(refreshToken: String): DuoAuthSession = refreshMutex.withLock {
        val now = System.currentTimeMillis()
        if (refreshToken == lastRefreshInput && now - lastRefreshAtMs < 10_000L) {
            lastRefreshSession?.let { return@withLock it }
        }

        val refreshed = authRequest(
            "token?grant_type=refresh_token",
            JSONObject().put("refresh_token", refreshToken)
        )
        lastRefreshInput = refreshToken
        lastRefreshSession = refreshed
        lastRefreshAtMs = System.currentTimeMillis()
        refreshed
    }

    suspend fun signOut(accessToken: String) {
        try {
            request("/auth/v1/logout", JSONObject(), accessToken)
        } finally {
            refreshMutex.withLock {
                lastRefreshInput = null
                lastRefreshSession = null
                lastRefreshAtMs = 0L
            }
        }
    }

    suspend fun loadMessages(pairId: String, accessToken: String): List<DuoMessage> {
        val raw = getRequest(
            "/rest/v1/duo_messages?select=id,sender_id,body,created_at&pair_id=eq.$pairId&order=created_at.asc",
            accessToken
        )
        val rows = JSONArray(raw)
        return buildList {
            for (index in 0 until rows.length()) {
                val row = rows.getJSONObject(index)
                add(
                    DuoMessage(
                        id = row.getString("id"),
                        senderId = row.getString("sender_id"),
                        body = row.getString("body"),
                        createdAt = row.getString("created_at")
                    )
                )
            }
        }
    }

    suspend fun sendMessage(pairId: String, senderId: String, body: String, accessToken: String): DuoMessage {
        val raw = request(
            "/rest/v1/duo_messages?select=id,sender_id,body,created_at",
            JSONObject()
                .put("pair_id", pairId)
                .put("sender_id", senderId)
                .put("body", body),
            accessToken,
            "return=representation"
        )
        val rows = JSONArray(raw)
        if (rows.length() == 0) throw IOException("Сервер не подтвердил отправку сообщения")
        val row = rows.getJSONObject(0)
        return DuoMessage(
            id = row.getString("id"),
            senderId = row.getString("sender_id"),
            body = row.getString("body"),
            createdAt = row.getString("created_at")
        )
    }

    suspend fun uploadChatMedia(pairId: String, userId: String, fileName: String, mimeType: String, bytes: ByteArray, accessToken: String): String =
        withContext(Dispatchers.IO) {
            if (!isConfigured) throw IOException("Supabase не настроен.")
            if (bytes.size > 20 * 1024 * 1024) throw IOException("Файл больше 20 МБ.")
            if (!mimeType.startsWith("image/") && !mimeType.startsWith("video/")) throw IOException("Поддерживаются только фото и видео.")
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val objectPath = "$pairId/$userId/$safeName"
            val endpoint = BuildConfig.SUPABASE_URL.trimEnd('/') + "/storage/v1/object/duo-private/$objectPath"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", mimeType)
                setRequestProperty("x-upsert", "false")
            }
            try {
                connection.outputStream.use { it.write(bytes) }
                val status = connection.responseCode
                if (status !in 200..299) {
                    val response = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw IOException(runCatching { JSONObject(response).optString("message") }.getOrDefault("Ошибка загрузки файла: HTTP $status"))
                }
                objectPath
            } finally { connection.disconnect() }
        }

    suspend fun createSignedMediaUrl(objectPath: String, accessToken: String): String {
        val raw = request(
            "/storage/v1/object/sign/duo-private/$objectPath",
            JSONObject().put("expiresIn", 600),
            accessToken
        )
        val signedPath = JSONObject(raw).optString("signedURL")
        if (signedPath.isBlank()) throw IOException("Сервер не вернул ссылку на файл.")
        return if (signedPath.startsWith("http")) signedPath
        else BuildConfig.SUPABASE_URL.trimEnd('/') + "/storage/v1" + signedPath
    }

    suspend fun uploadMemoryPhoto(pairId: String, userId: String, fileName: String, mimeType: String, bytes: ByteArray, accessToken: String): String =
        withContext(Dispatchers.IO) {
            if (!isConfigured) throw IOException("Supabase не настроен.")
            if (bytes.size > 20 * 1024 * 1024) throw IOException("Фото больше 20 МБ.")
            val objectPath = "$pairId/$userId/$fileName"
            val endpoint = BuildConfig.SUPABASE_URL.trimEnd('/') + "/storage/v1/object/duo-private/$objectPath"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", mimeType)
                setRequestProperty("x-upsert", "false")
            }
            try {
                connection.outputStream.use { it.write(bytes) }
                val status = connection.responseCode
                if (status !in 200..299) {
                    val response = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    throw IOException(runCatching { JSONObject(response).optString("message") }.getOrDefault("Ошибка загрузки фото: HTTP $status"))
                }
                objectPath
            } finally { connection.disconnect() }
        }

    suspend fun downloadMemoryPhoto(objectPath: String, accessToken: String): ByteArray =
        withContext(Dispatchers.IO) {
            if (!isConfigured) throw IOException("Supabase не настроен.")
            val endpoint = BuildConfig.SUPABASE_URL.trimEnd('/') + "/storage/v1/object/authenticated/duo-private/$objectPath"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            try {
                val status = connection.responseCode
                if (status !in 200..299) throw IOException("Не удалось загрузить фото: HTTP $status")
                connection.inputStream.use { it.readBytes() }
            } finally { connection.disconnect() }
        }

    suspend fun loadMemories(pairId: String, accessToken: String): List<DuoMemory> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_memories?select=id,title,note,media_path,created_at&pair_id=eq.$pairId&order=created_at.asc",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoMemory(row.getString("id"), row.optString("title"), row.optString("note"), row.optString("media_path").takeIf { it.isNotBlank() && it != "null" }, row.getString("created_at")))
            }
        }
    }

    suspend fun createMemory(pairId: String, userId: String, title: String, accessToken: String, mediaPath: String? = null): DuoMemory {
        val rows = JSONArray(request(
            "/rest/v1/duo_memories?select=id,title,note,media_path,created_at",
            JSONObject().put("pair_id", pairId).put("created_by", userId).put("title", title).put("note", "").apply { if (mediaPath != null) put("media_path", mediaPath) },
            accessToken,
            "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Сервер не подтвердил сохранение воспоминания")
        val row = rows.getJSONObject(0)
        return DuoMemory(row.getString("id"), row.optString("title"), row.optString("note"), row.optString("media_path").takeIf { it.isNotBlank() && it != "null" }, row.getString("created_at"))
    }


    suspend fun loadDiaryEntries(pairId: String, accessToken: String): List<DuoDiaryEntry> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_diary_entries?select=id,entry_date,body,photo_path,created_at&pair_id=eq.$pairId&order=entry_date.asc,created_at.asc",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoDiaryEntry(row.getString("id"), row.getString("entry_date"),
                    row.optString("body"), row.optString("photo_path").takeIf { it.isNotBlank() && it != "null" },
                    row.getString("created_at")))
            }
        }
    }

    suspend fun createDiaryEntry(
        pairId: String, userId: String, entryDate: String, body: String,
        photoPath: String?, accessToken: String
    ): DuoDiaryEntry {
        val payload = JSONObject().put("pair_id", pairId).put("created_by", userId)
            .put("entry_date", entryDate).put("body", body)
        if (!photoPath.isNullOrBlank()) payload.put("photo_path", photoPath)
        val rows = JSONArray(request(
            "/rest/v1/duo_diary_entries?select=id,entry_date,body,photo_path,created_at",
            payload, accessToken, "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Сервер не подтвердил сохранение записи дневника")
        val row = rows.getJSONObject(0)
        return DuoDiaryEntry(row.getString("id"), row.getString("entry_date"),
            row.optString("body"), row.optString("photo_path").takeIf { it.isNotBlank() && it != "null" },
            row.getString("created_at"))
    }

    suspend fun loadTasks(pairId: String, accessToken: String): List<DuoTask> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_tasks?select=id,title,details,is_done,created_at&pair_id=eq.$pairId&order=created_at.asc",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoTask(row.getString("id"), row.getString("title"), row.optString("details"), row.optBoolean("is_done"), row.getString("created_at")))
            }
        }
    }

    suspend fun createTask(pairId: String, userId: String, title: String, accessToken: String): DuoTask {
        val rows = JSONArray(request(
            "/rest/v1/duo_tasks?select=id,title,details,is_done,created_at",
            JSONObject().put("pair_id", pairId).put("created_by", userId).put("title", title),
            accessToken,
            "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Сервер не подтвердил создание задачи")
        val row = rows.getJSONObject(0)
        return DuoTask(row.getString("id"), row.getString("title"), row.optString("details"), row.optBoolean("is_done"), row.getString("created_at"))
    }

    suspend fun setTaskDone(taskId: String, done: Boolean, accessToken: String) {
        request(
            "/rest/v1/rpc/duo_set_task_done",
            JSONObject().put("input_task_id", taskId).put("input_is_done", done),
            accessToken
        )
    }

    suspend fun loadEvents(pairId: String, accessToken: String): List<DuoEvent> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_events?select=id,title,details,starts_at,created_at&pair_id=eq.$pairId&order=starts_at.asc",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoEvent(row.getString("id"), row.getString("title"), row.optString("details"), row.getString("starts_at"), row.getString("created_at")))
            }
        }
    }

    suspend fun createEvent(pairId: String, userId: String, title: String, startsAt: String, accessToken: String): DuoEvent {
        val rows = JSONArray(request(
            "/rest/v1/duo_events?select=id,title,details,starts_at,created_at",
            JSONObject().put("pair_id", pairId).put("created_by", userId).put("title", title).put("starts_at", startsAt),
            accessToken,
            "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Сервер не подтвердил создание события")
        val row = rows.getJSONObject(0)
        return DuoEvent(row.getString("id"), row.getString("title"), row.optString("details"), row.getString("starts_at"), row.getString("created_at"))
    }

    suspend fun loadExpenses(pairId: String, accessToken: String): List<DuoExpense> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_expenses?select=id,title,amount_minor,currency,spent_at&pair_id=eq.$pairId&order=spent_at.desc",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoExpense(row.getString("id"), row.getString("title"), row.getLong("amount_minor"), row.optString("currency", "RUB"), row.getString("spent_at")))
            }
        }
    }

    suspend fun createExpense(pairId: String, userId: String, title: String, amountMinor: Long, spentAt: String, accessToken: String): DuoExpense {
        val rows = JSONArray(request(
            "/rest/v1/duo_expenses?select=id,title,amount_minor,currency,spent_at",
            JSONObject().put("pair_id", pairId).put("created_by", userId).put("title", title)
                .put("amount_minor", amountMinor).put("currency", "RUB").put("spent_at", spentAt),
            accessToken,
            "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Сервер не подтвердил расход")
        val row = rows.getJSONObject(0)
        return DuoExpense(row.getString("id"), row.getString("title"), row.getLong("amount_minor"), row.optString("currency", "RUB"), row.getString("spent_at"))
    }

    suspend fun loadShoppingItems(pairId: String, accessToken: String): List<DuoShoppingItem> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_shopping_items?select=id,title,quantity,is_bought,created_at&pair_id=eq.$pairId&order=created_at.asc",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoShoppingItem(row.getString("id"), row.getString("title"), row.optString("quantity"), row.optBoolean("is_bought"), row.getString("created_at")))
            }
        }
    }

    suspend fun createShoppingItem(pairId: String, userId: String, title: String, accessToken: String): DuoShoppingItem {
        val rows = JSONArray(request(
            "/rest/v1/duo_shopping_items?select=id,title,quantity,is_bought,created_at",
            JSONObject().put("pair_id", pairId).put("created_by", userId).put("title", title),
            accessToken,
            "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Сервер не подтвердил добавление покупки")
        val row = rows.getJSONObject(0)
        return DuoShoppingItem(row.getString("id"), row.getString("title"), row.optString("quantity"), row.optBoolean("is_bought"), row.getString("created_at"))
    }

    suspend fun setShoppingBought(itemId: String, bought: Boolean, accessToken: String) {
        request(
            "/rest/v1/rpc/duo_set_shopping_bought",
            JSONObject().put("input_item_id", itemId).put("input_is_bought", bought),
            accessToken
        )
    }

    suspend fun loadAnswers(pairId: String, accessToken: String): List<DuoAnswer> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_answers?select=id,question_key,user_id,answer,created_at&pair_id=eq.$pairId&order=created_at.desc&limit=50",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoAnswer(row.getString("id"), row.getString("question_key"), row.getString("user_id"), row.getString("answer"), row.getString("created_at")))
            }
        }
    }

    suspend fun createAnswer(pairId: String, userId: String, questionKey: String, answer: String, accessToken: String): DuoAnswer {
        val rows = JSONArray(request(
            "/rest/v1/duo_answers?on_conflict=pair_id,user_id,question_key&select=id,question_key,user_id,answer,created_at",
            JSONObject().put("pair_id", pairId).put("user_id", userId)
                .put("question_key", questionKey).put("answer", answer),
            accessToken,
            "resolution=merge-duplicates,return=representation"
        ))
        if (rows.length() == 0) throw IOException("Сервер не подтвердил сохранение ответа")
        val row = rows.getJSONObject(0)
        return DuoAnswer(row.getString("id"), row.getString("question_key"), row.getString("user_id"), row.getString("answer"), row.getString("created_at"))
    }

    suspend fun loadMoods(pairId: String, accessToken: String): List<DuoMood> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_moods?select=id,user_id,mood,note,created_at&pair_id=eq.$pairId&order=created_at.desc&limit=10",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoMood(row.getString("id"), row.getString("user_id"), row.getInt("mood"), row.optString("note"), row.getString("created_at")))
            }
        }
    }

    suspend fun recordMood(pairId: String, userId: String, mood: Int, accessToken: String) {
        request(
            "/rest/v1/duo_moods",
            JSONObject().put("pair_id", pairId).put("user_id", userId).put("mood", mood),
            accessToken,
            "return=minimal"
        )
    }

    suspend fun loadWishes(pairId: String, accessToken: String): List<DuoWish> {
        val rows = JSONArray(getRequest(
            "/rest/v1/duo_wishes?select=id,title,is_done,created_at&pair_id=eq.$pairId&order=created_at.asc",
            accessToken
        ))
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(DuoWish(row.getString("id"), row.getString("title"), row.optBoolean("is_done"), row.getString("created_at")))
            }
        }
    }

    suspend fun createWish(pairId: String, userId: String, title: String, accessToken: String): DuoWish {
        val rows = JSONArray(request(
            "/rest/v1/duo_wishes?select=id,title,is_done,created_at",
            JSONObject().put("pair_id", pairId).put("created_by", userId).put("title", title),
            accessToken,
            "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Сервер не подтвердил сохранение желания")
        val row = rows.getJSONObject(0)
        return DuoWish(row.getString("id"), row.getString("title"), row.optBoolean("is_done"), row.getString("created_at"))
    }

    suspend fun setWishDone(wishId: String, done: Boolean, accessToken: String) {
        request(
            "/rest/v1/rpc/duo_set_wish_done",
            JSONObject().put("input_wish_id", wishId).put("input_is_done", done),
            accessToken
        )
    }

    suspend fun createInvite(accessToken: String): DuoInvite {
        val raw = request(
            "/rest/v1/rpc/duo_create_pair_invite",
            JSONObject(),
            accessToken
        )
        val rows = JSONArray(raw)
        if (rows.length() == 0) throw IOException("Сервер не вернул код приглашения")
        val row = rows.getJSONObject(0)
        return DuoInvite(
            pairId = row.getString("pair_id"),
            code = row.getString("invite_code"),
            expiresAt = row.getString("expires_at")
        )
    }

    suspend fun acceptInvite(accessToken: String, code: String): String {
        val raw = request(
            "/rest/v1/rpc/duo_accept_pair_invite",
            JSONObject().put("input_code", code.trim().uppercase()),
            accessToken
        )
        return raw.trim().removeSurrounding("\"").ifBlank {
            throw IOException("Сервер не подтвердил подключение пары")
        }
    }

    private suspend fun authRequest(path: String, body: JSONObject): DuoAuthSession {
        val response = JSONObject(request("/auth/v1/$path", body, null))
        val user = response.optJSONObject("user")
        return DuoAuthSession(
            accessToken = response.optString("access_token").takeIf { it.isNotBlank() },
            refreshToken = response.optString("refresh_token").takeIf { it.isNotBlank() },
            userId = user?.optString("id")?.takeIf { it.isNotBlank() }
        )
    }


    private suspend fun getRequest(path: String, accessToken: String): String =
        withContext(Dispatchers.IO) {
            if (!isConfigured) throw IOException("Supabase не настроен.")
            val endpoint = BuildConfig.SUPABASE_URL.trimEnd('/') + path
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }
            try {
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val message = runCatching {
                        val json = JSONObject(response)
                        json.optString("message").ifBlank { json.optString("hint").ifBlank { "HTTP $status" } }
                    }.getOrDefault("HTTP $status")
                    throw IOException(message)
                }
                response
            } finally {
                connection.disconnect()
            }
        }

    private suspend fun request(path: String, body: JSONObject, accessToken: String?, prefer: String? = null): String =
        withContext(Dispatchers.IO) {
            if (!isConfigured) throw IOException("Supabase не настроен. Добавьте URL и publishable key в настройки сборки.")
            val endpoint = BuildConfig.SUPABASE_URL.trimEnd('/') + path
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                if (!prefer.isNullOrBlank()) setRequestProperty("Prefer", prefer)
                if (!accessToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
            }

            try {
                connection.outputStream.use {
                    it.write(body.toString().toByteArray(Charsets.UTF_8))
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    throw IOException(authErrorMessage(response, status))
                }
                response
            } finally {
                connection.disconnect()
            }
        }
}
