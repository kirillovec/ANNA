package com.duo.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duo.app.data.LocalStore

@Composable
internal fun SettingsScreen(store: LocalStore, onBack: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp),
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
                context.startActivity(Intent.createChooser(share, "Экспорт данных DUO"))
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
        Text(
            "Экспорт создаёт текстовую резервную копию. Храните её в безопасном месте: в ней могут быть личные сообщения и заметки.",
            color = muted, fontSize = 12.sp
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить все данные DUO?") },
            text = { Text("Будут удалены локальные сообщения, воспоминания, задачи, покупки, события, расходы, настроение, желания, ответы и сохранённые токены входа. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    store.clearAll()
                    confirmDelete = false
                    onBack()
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            }
        )
    }
}
