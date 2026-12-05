package com.duo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duo.app.data.LocalStore

@Composable
internal fun CloserScreen(store: LocalStore) {
    var wishes by remember { mutableStateOf(store.read("wishes")) }
    var draft by remember { mutableStateOf("") }
    val questions = listOf(
        "Что выберешь: закат на море или ночной город?",
        "Что выберешь: тихий вечер дома или спонтанную поездку?",
        "Что выберешь: долгое письмо или короткий звонок?"
    )
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Ближе", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Игры и желания для двоих", color = muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Text("Что выберешь?", fontWeight = FontWeight.SemiBold)
        questions.forEach { q ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(q, modifier = Modifier.padding(12.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Желания", fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f), placeholder = { Text("Новое желание") }, singleLine = true)
            IconButton(onClick = {
                val t = draft.trim(); if (t.isEmpty()) return@IconButton
                store.add("wishes", t); wishes = store.read("wishes"); draft = ""
            }) { Icon(Icons.Rounded.Add, null) }
        }
        LazyColumn {
            itemsIndexed(wishes) { index, body ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(body, modifier = Modifier.weight(1f).padding(8.dp))
                    IconButton(onClick = {
                        wishes = wishes.filterIndexed { i, _ -> i != index }
                        store.write("wishes", wishes)
                    }) { Icon(Icons.Rounded.Delete, null) }
                }
            }
        }
    }
}
