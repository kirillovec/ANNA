package com.duo.app.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duo.app.data.DuoMessage
import com.duo.app.data.LocalStore
import com.duo.app.data.SupabaseClient
import kotlinx.coroutines.launch

@Composable
internal fun ChatScreen(store: LocalStore) {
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
                    color = muted,
                    fontSize = 12.sp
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
        if (syncStatus.isNotBlank()) {
            Text(syncStatus, color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            reverseLayout = true
        ) {
            if (remoteMessages.isNotEmpty()) {
                itemsIndexed(remoteMessages.asReversed()) { _, msg ->
                    val mine = msg.senderId == userId
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(msg.body)
                            Text(msg.createdAt, color = muted, fontSize = 10.sp)
                        }
                    }
                }
            } else {
                itemsIndexed(localMessages.asReversed()) { index, body ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(body, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                localMessages = localMessages.filterIndexed { i, _ -> i != (localMessages.size - 1 - index) }
                                store.write("messages", localMessages)
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Удалить")
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Сообщение") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val text = draft.trim()
                    if (text.isEmpty()) return@IconButton
                    scope.launch {
                        if (pairId.isNotBlank()) {
                            runCatching {
                                val token = activeToken()
                                SupabaseClient.sendMessage(pairId, userId, text, token)
                                draft = ""
                                refreshMessages()
                            }.onFailure {
                                syncStatus = it.message ?: "Не удалось отправить"
                                store.add("messages", text)
                                localMessages = store.read("messages")
                                draft = ""
                            }
                        } else {
                            store.add("messages", text)
                            localMessages = store.read("messages")
                            draft = ""
                        }
                    }
                }
            ) {
                Icon(Icons.Rounded.Send, contentDescription = "Отправить")
            }
        }
    }
}
