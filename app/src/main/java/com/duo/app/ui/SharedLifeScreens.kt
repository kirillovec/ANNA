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
internal fun PlansScreen(store: LocalStore) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Наша жизнь", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Задачи и покупки", color = muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        TasksScreen(store, Modifier.weight(1f))
        Spacer(Modifier.height(12.dp))
        ShoppingScreen(store, Modifier.weight(1f))
    }
}

@Composable
internal fun TasksScreen(store: LocalStore, modifier: Modifier = Modifier) {
    var items by remember { mutableStateOf(store.read("tasks")) }
    var draft by remember { mutableStateOf("") }
    Column(modifier) {
        Text("Задачи", fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f), placeholder = { Text("Новая задача") }, singleLine = true)
            IconButton(onClick = {
                val t = draft.trim(); if (t.isEmpty()) return@IconButton
                store.add("tasks", t); items = store.read("tasks"); draft = ""
            }) { Icon(Icons.Rounded.Add, null) }
        }
        LazyColumn {
            itemsIndexed(items) { index, body ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(body, modifier = Modifier.weight(1f).padding(8.dp))
                    IconButton(onClick = {
                        items = items.filterIndexed { i, _ -> i != index }
                        store.write("tasks", items)
                    }) { Icon(Icons.Rounded.Delete, null) }
                }
            }
        }
    }
}

@Composable
internal fun ShoppingScreen(store: LocalStore, modifier: Modifier = Modifier) {
    var items by remember { mutableStateOf(store.read("shopping")) }
    var draft by remember { mutableStateOf("") }
    Column(modifier) {
        Text("Покупки", fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f), placeholder = { Text("Новая покупка") }, singleLine = true)
            IconButton(onClick = {
                val t = draft.trim(); if (t.isEmpty()) return@IconButton
                store.add("shopping", t); items = store.read("shopping"); draft = ""
            }) { Icon(Icons.Rounded.Add, null) }
        }
        LazyColumn {
            itemsIndexed(items) { index, body ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(body, modifier = Modifier.weight(1f).padding(8.dp))
                    IconButton(onClick = {
                        items = items.filterIndexed { i, _ -> i != index }
                        store.write("shopping", items)
                    }) { Icon(Icons.Rounded.Delete, null) }
                }
            }
        }
    }
}
