package com.duo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PairingScreen(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onBack) { Text("← Назад") }
        Text("Подключить второго", style = MaterialTheme.typography.headlineMedium)
        Card(shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Icon(Icons.Rounded.CloudOff, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(12.dp))
                Text("Сервер ещё не подключён", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Мы не показываем фиктивный код: он не смог бы подключить второе устройство. " +
                        "Сначала нужно развернуть Supabase, включить вход пользователей и подключить " +
                        "защищённые функции приглашений.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Card(shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(10.dp))
                Text("Как будет работать приглашение", style = MaterialTheme.typography.titleMedium)
                Text(
                    "1. Создаёте личное пространство.\n" +
                        "2. Получаете одноразовый код или QR на 24 часа.\n" +
                        "3. Второй участник входит в DUO и сканирует QR или вводит код.\n" +
                        "4. После подтверждения ваши данные становятся общими.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Text(
            "Схема базы данных и серверные функции уже добавлены в репозиторий. " +
                "Осталось развернуть проект и связать с ним приложение.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
