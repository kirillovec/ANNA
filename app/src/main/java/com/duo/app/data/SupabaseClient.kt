package com.duo.app.data

import com.duo.app.BuildConfig
import kotlinx.coroutines.Dispatchers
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

object SupabaseClient {
    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    suspend fun signUp(email: String, password: String): DuoAuthSession =
        authRequest("signup", JSONObject().put("email", email).put("password", password))

    suspend fun signIn(email: String, password: String): DuoAuthSession =
        authRequest("token?grant_type=password", JSONObject().put("email", email).put("password", password))

    suspend fun refreshSession(refreshToken: String): DuoAuthSession =
        authRequest("token?grant_type=refresh_token", JSONObject().put("refresh_token", refreshToken))

    suspend fun signOut(accessToken: String) {
        request("/auth/v1/logout", JSONObject(), accessToken)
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

    private suspend fun request(path: String, body: JSONObject, accessToken: String?): String =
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
                    val message = runCatching {
                        val json = JSONObject(response)
                        json.optString("msg").ifBlank {
                            json.optString("message").ifBlank {
                                json.optString("error_description").ifBlank { "HTTP $status" }
                            }
                        }
                    }.getOrDefault("HTTP $status")
                    throw IOException(message)
                }
                response
            } finally {
                connection.disconnect()
            }
        }
}
