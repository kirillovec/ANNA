package com.duo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.SecureRandom

@Composable
fun PairingScreen(onBack: () -> Unit) {
    var inviteCode by remember { mutableStateOf(createDemoCode()) }
    var enteredCode by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onBack) { Text("← Назад") }
        Text("Подключить второго", style = MaterialTheme.typography.headlineMedium)
        Text("В финальной версии здесь будет одноразовый серверный код и QR-приглашение.")
        Card(shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(12.dp))
                Text("Демо-код приглашения", style = MaterialTheme.typography.labelLarge)
                Text(inviteCode, fontSize = 26.sp)
                Text("Этот код пока демонстрационный и не соединяет два устройства.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { inviteCode = createDemoCode() }) {
                    Text("Создать другой демо-код")
                }
            }
        }
        OutlinedTextField(
            value = enteredCode,
            onValueChange = { enteredCode = it.uppercase().take(12) },
            label = { Text("Код второго участника") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {}, enabled = enteredCode.length >= 6,
            modifier = Modifier.fillMaxWidth()) {
            Text("Проверить код (сервер ещё не подключён)")
        }
    }
}

private fun createDemoCode(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val random = SecureRandom()
    return (1..8).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
}
