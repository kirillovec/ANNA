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
internal fun MemoriesScreen(store: LocalStore) {
    var items by remember { mutableStateOf(store.read("memories")) }
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Наш мир", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Воспоминания хранятся локально. Полная облачная версия — в ROADMAP.", color = muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Новое воспоминание") },
                singleLine = true
            )
            IconButton(onClick = {
                val t = draft.trim()
                if (t.isEmpty()) return@IconButton
                store.add("memories", t)
                items = store.read("memories")
                draft = ""
            }) { Icon(Icons.Rounded.Add, contentDescription = "Добавить") }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(items) { index, body ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(body, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            items = items.filterIndexed { i, _ -> i != index }
                            store.write("memories", items)
                        }) { Icon(Icons.Rounded.Delete, contentDescription = "Удалить") }
                    }
                }
            }
        }
    }
}
