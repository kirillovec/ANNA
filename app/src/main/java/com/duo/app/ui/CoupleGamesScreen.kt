package com.duo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

private data class CouplePrompt(val category: String, val question: String)

private val couplePrompts = listOf(
    CouplePrompt("Знакомство", "Какое первое впечатление обо мне оказалось самым точным?"),
    CouplePrompt("Знакомство", "Какую мою привычку ты сначала не понимал(а), а теперь любишь?"),
    CouplePrompt("Отношения", "В какой момент ты особенно почувствовал(а), что мы — команда?"),
    CouplePrompt("Отношения", "Чего тебе сейчас не хватает в наших отношениях?"),
    CouplePrompt("Отношения", "Как нам лучше мириться после ссоры? Что точно не помогает?"),
    CouplePrompt("Отношения", "Какой небольшой знак внимания для тебя значит больше всего?"),
    CouplePrompt("Тайны", "Есть ли мечта, о которой ты редко рассказываешь?"),
    CouplePrompt("Тайны", "О чём тебе бывает трудно попросить, хотя это важно?"),
    CouplePrompt("Тайны", "Какую часть себя ты показываешь не всем и почему?"),
    CouplePrompt("Тайны", "Есть ли тема, к которой мне стоит относиться особенно бережно?"),
    CouplePrompt("Флирт", "Какой мой взгляд, жест или фраза действует на тебя сильнее всего?"),
    CouplePrompt("Флирт", "Какое свидание заставило бы тебя снова почувствовать бабочек в животе?"),
    CouplePrompt("Близость 18+", "Что помогает тебе расслабиться и почувствовать себя желанным(ой)?"),
    CouplePrompt("Близость 18+", "Какие прикосновения тебе особенно нравятся, а какие не нравятся?"),
    CouplePrompt("Близость 18+", "Есть ли поза, которую ты хотел(а) бы попробовать или обсудить вместе? Что в ней тебе интересно?"),
    CouplePrompt("Близость 18+", "Тебе больше нравится нежная, игривая, спонтанная или заранее запланированная близость?"),
    CouplePrompt("Близость 18+", "О чём тебе хотелось бы попросить меня в интимной жизни, но ты пока стеснялся(ась)?"),
    CouplePrompt("Близость 18+", "Какие границы и стоп-сигналы нам важно проговорить заранее?"),
    CouplePrompt("Мечты", "Какое приключение нам обязательно нужно пережить вместе?"),
    CouplePrompt("Мечты", "Как выглядел бы наш идеальный обычный выходной через год?")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CoupleGamesScreen(store: LocalStore) {
    val categories = listOf("Знакомство", "Отношения", "Тайны", "Флирт", "Близость 18+", "Мечты")
    var category by remember { mutableStateOf("Отношения") }
    var index by remember { mutableIntStateOf(0) }
    var answer by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var adultConfirmed by remember { mutableStateOf(store.readText("adult_content_confirmed") == "yes") }
    var firstAdultConfirmed by remember { mutableStateOf(false) }
    var secondAdultConfirmed by remember { mutableStateOf(false) }
    var showAdultNotice by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    val deck = remember(category) { couplePrompts.filter { it.category == category } }
    val question = deck.getOrNull(index)

    fun nextQuestion() {
        index = if (deck.isEmpty()) 0 else (index + 1) % deck.size
        answer = ""
        status = ""
    }

    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Игры для двоих", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Вопросы, желания и разговоры без оценок.", color = Color(0xFF817579), fontSize = 12.sp)
            }
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Text("Выберите тему", fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            categories.forEach { item ->
                FilterChip(
                    selected = category == item,
                    onClick = {
                        if (item == "Близость 18+" && !adultConfirmed) showAdultNotice = true
                        else { category = item; index = 0; answer = ""; status = "" }
                    },
                    label = { Text(item, fontSize = 11.sp) }
                )
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEAE5)), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("ВОПРОС ${index + 1} ИЗ ${deck.size}", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(question?.question.orEmpty(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = answer, onValueChange = { answer = it.take(1200) },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Ваш ответ (можно пропустить)") }, minLines = 3
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = ::nextQuestion, modifier = Modifier.weight(1f)) { Text("Пропустить") }
                    Button(onClick = {
                        val value = answer.trim()
                        if (value.isNotBlank() && question != null) {
                            store.add("game_answers", JSONObject()
                                .put("category", category)
                                .put("question", question.question)
                                .put("answer", value)
                                .put("savedAt", System.currentTimeMillis()).toString())
                            answer = ""
                            status = "Ответ сохранён на этом устройстве. Обсудите его вместе, если оба готовы."
                        }
                    }, enabled = answer.isNotBlank()) { Text("Сохранить") }
                }
                TextButton(onClick = { showRules = !showRules }) { Text(if (showRules) "Скрыть правила" else "Как играть вдвоём?") }
                if (showRules) Text(
                    "Отвечайте по очереди или передавайте телефон. Не перебивайте друг друга. Любой вопрос можно пропустить без объяснений. Не фотографируйте и не пересылайте ответы без разрешения партнёра.",
                    color = Color(0xFF6F6267), fontSize = 12.sp
                )
            }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ещё идеи для пары", fontWeight = FontWeight.SemiBold)
                Text("• Угадай ответ партнёра — сначала запишите прогноз, затем сравните.", color = Color(0xFF817579), fontSize = 12.sp)
                Text("• Желание недели — каждый предлагает одно приятное совместное дело.", color = Color(0xFF817579), fontSize = 12.sp)
                Text("• Три благодарности — назовите три вещи, за которые цените друг друга.", color = Color(0xFF817579), fontSize = 12.sp)
                Text("• Карта границ — обсудите, что нравится, что под вопросом и что точно не подходит.", color = Color(0xFF817579), fontSize = 12.sp)
            }
        }
        Text("Ответы хранятся локально на этом устройстве. Не оставляйте открытый экран с личными ответами.", color = Color(0xFF817579), fontSize = 10.sp)
    }

    if (showAdultNotice) {
        AlertDialog(
            onDismissRequest = { showAdultNotice = false },
            title = { Text("Раздел только для взрослых") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Каждый участник отдельно подтверждает совершеннолетие. Интимные вопросы добровольны: любой может пропустить их, остановить игру или не отвечать. Обсуждайте желания и границы только при взаимном согласии.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = firstAdultConfirmed, onCheckedChange = { firstAdultConfirmed = it })
                        Text("Участник 1: мне есть 18 лет")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = secondAdultConfirmed, onCheckedChange = { secondAdultConfirmed = it })
                        Text("Участник 2: мне есть 18 лет")
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = firstAdultConfirmed && secondAdultConfirmed, onClick = {
                    adultConfirmed = true
                    store.writeText("adult_content_confirmed", "yes")
                    category = "Близость 18+"
                    index = 0
                    showAdultNotice = false
                }) { Text("Подтвердить обоим") }
            },
            dismissButton = { TextButton(onClick = { showAdultNotice = false }) { Text("Не сейчас") } }
        )
    }
}
