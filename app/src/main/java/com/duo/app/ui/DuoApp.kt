package com.duo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class Tab(val title: String) {
    HOME("Главная"), CHAT("Чат"), MEMORIES("Наш мир"),
    PLANS("Наша жизнь"), CLOSER("Ближе")
}

@Composable
fun DuoApp() {
    var selected by remember { mutableStateOf(Tab.HOME) }
    var showPairing by remember { mutableStateOf(false) }

    if (showPairing) {
        PairingScreen(onBack = { showPairing = false })
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF17141E)) {
                val icons = listOf(Icons.Rounded.Home, Icons.Rounded.ChatBubble,
                    Icons.Rounded.PhotoLibrary, Icons.Rounded.CalendarMonth, Icons.Rounded.Favorite)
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
                Tab.HOME -> HomeScreen(onPair = { showPairing = true })
                Tab.CHAT -> PlaceholderScreen("Ваш личный чат", "Сообщения, голосовые и файлы")
                Tab.MEMORIES -> PlaceholderScreen("Наш мир", "Фотографии, воспоминания и важные даты")
                Tab.PLANS -> PlaceholderScreen("Наша жизнь", "Календарь, задачи, покупки и бюджет")
                Tab.CLOSER -> PlaceholderScreen("Ближе", "Игры, желания, вопросы и настроение")
            }
        }
    }
}

@Composable
private fun HomeScreen(onPair: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text("DUO", color = MaterialTheme.colorScheme.primary,
                fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
            Spacer(Modifier.height(18.dp))
            Text("Ваш общий мир.", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("Место, которое принадлежит только вам двоим.",
                color = Color(0xFFAAA3B7), fontSize = 14.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF282139)),
                shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    Text("ВАШЕ ПРОСТРАНСТВО", color = Color(0xFFC9B7FF),
                        fontSize = 11.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Пока только вы", fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                    Text("Пригласите второго человека по коду или QR-коду.",
                        color = Color(0xFFD0C9DC))
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onPair, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.QrCode2, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Подключить второго")
                    }
                }
            }
        }
        item { SectionCard("Сегодня", "Добавьте настроение и короткую заметку дня", Icons.Rounded.WbSunny) }
        item { SectionCard("Ближайшие события", "Здесь появятся ваши даты и совместные планы", Icons.Rounded.Event) }
        item { SectionCard("Вопрос дня", "Что сегодня сделало тебя счастливее?", Icons.Rounded.Favorite) }
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Color(0xFFAAA3B7), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, subtitle: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = Color(0xFFAAA3B7))
        Spacer(Modifier.height(22.dp))
        Text("Раздел включён в структуру DUO. Подключение функций будет происходить после настройки серверной части.",
            color = Color(0xFFCEC7D8))
    }
}
