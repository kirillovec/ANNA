package com.duo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import com.duo.app.data.DuoAnswer
import com.duo.app.data.SupabaseClient
import kotlinx.coroutines.launch

private data class CouplePrompt(val category: String, val question: String)
private data class CoupleActivity(val category: String, val title: String, val steps: String, val duration: String)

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

private val coupleActivities = listOf(
    CoupleActivity("Дома", "Ужин из трёх сюрпризов", "Каждый выбирает по одному блюду или ингредиенту, не раскрывая выбор. Вместе соберите необычный ужин и оцените его по десятибалльной шкале.", "60–90 минут"),
    CoupleActivity("Дома", "Кино без спойлеров", "Каждый предлагает по одному фильму. Подбросьте монету, выберите победителя и устройте просмотр с любимыми закусками.", "2 часа"),
    CoupleActivity("Дома", "Домашний квест", "Спрячьте друг для друга по три записки-подсказки. Финальная подсказка ведёт к маленькому подарку или совместному желанию.", "30–45 минут"),
    CoupleActivity("Дома", "Кулинарный баттл", "Возьмите одинаковые ингредиенты и приготовьте две версии одного блюда. Затем устройте дегустацию и выберите победителя.", "60 минут"),
    CoupleActivity("Дома", "Музыкальная машина времени", "По очереди включайте песни, которые напоминают о разных периодах вашей жизни. Расскажите, почему выбрали каждую.", "40 минут"),
    CoupleActivity("Дома", "Вечер без телефонов", "Уберите телефоны на час, приготовьте чай и задайте друг другу пять вопросов, которые давно откладывали.", "60 минут"),
    CoupleActivity("На улице", "Прогулка по очереди", "Первые 15 минут маршрут выбирает один, следующие 15 — второй. Покажите друг другу любимые места по пути.", "30–60 минут"),
    CoupleActivity("На улице", "Фотоохота", "Выберите тему — отражения, красный цвет, смешные вывески или уютные окна. Сделайте по пять кадров и выберите лучший.", "45 минут"),
    CoupleActivity("На улице", "Новое место рядом", "Найдите кафе, парк или улицу, где вы ещё не были. Дойдите туда без привычного маршрута и придумайте название вашей прогулке.", "1–2 часа"),
    CoupleActivity("На улице", "Мини-пикник", "Возьмите напитки и простой перекус. Найдите спокойное место и обсудите, каким хотите видеть следующий совместный месяц.", "1 час"),
    CoupleActivity("Романтика", "Свидание-сюрприз по очереди", "Один планирует первые 30 минут вечера, второй — следующие 30. Не раскрывайте детали заранее, но учитывайте комфорт и предпочтения друг друга.", "1–2 часа"),
    CoupleActivity("Романтика", "Письмо, которое откроем позже", "Напишите друг другу короткое письмо о том, что цените сейчас и чего желаете вашей паре. Назначьте дату, когда перечитаете его.", "30 минут"),
    CoupleActivity("Романтика", "Обмен комплиментами", "По очереди назовите пять качеств партнёра, которыми восхищаетесь. К каждому добавьте конкретный пример.", "20 минут"),
    CoupleActivity("Романтика", "Танец на кухне", "Выберите три песни: медленную, весёлую и вашу общую. Потанцуйте так, как хочется, без оценок и правильных движений.", "15 минут"),
    CoupleActivity("Команда", "План идеального выходного", "У каждого по пять минут, чтобы предложить идеальный день. Объедините идеи в один план и сохраните его в общие желания.", "25 минут"),
    CoupleActivity("Команда", "Карта мечты", "Нарисуйте или запишите по три личные и три общие цели. Выберите одну маленькую цель, которую реально начать на этой неделе.", "40 минут"),
    CoupleActivity("Команда", "Угадай мой выбор", "Один задаёт пять вопросов с вариантами ответа о себе. Второй угадывает, затем поменяйтесь ролями и сравните ответы.", "20 минут"),
    CoupleActivity("Команда", "Общее дело за 20 минут", "Выберите маленькую задачу, которую давно откладывали: разобрать полку, приготовить завтрак или навести порядок. Сделайте её вместе и отметьте победу.", "20 минут"),
    CoupleActivity("Челлендж", "Семь дней внимания", "День 1 — искренний комплимент; 2 — любимый напиток; 3 — прогулка; 4 — благодарность; 5 — общее фото; 6 — маленький сюрприз; 7 — разговор о лучшем моменте недели.", "7 дней"),
    CoupleActivity("Челлендж", "Неделя новых впечатлений", "Каждый день пробуйте что-то небольшое новое: блюдо, маршрут, музыку, игру, рецепт, место или совместное занятие. В конце выберите любимое.", "7 дней"),
    CoupleActivity("Челлендж", "Двадцать минут близости", "Каждый день выделяйте 20 минут только друг для друга: разговор, объятия, прогулка или совместное занятие — без обязательств и давления.", "7 дней"),
    CoupleActivity("Челлендж", "Банка маленьких радостей", "Напишите по пять идей приятных совместных дел на отдельных бумажках. Складывайте их в банку и вытягивайте по одной, когда не знаете, чем заняться.", "20 минут на подготовку")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CoupleGamesScreen(store: LocalStore) {
    val categories = listOf("Знакомство", "Отношения", "Тайны", "Флирт", "Близость 18+", "Мечты")
    val activityCategories = listOf("Любое", "Дома", "На улице", "Романтика", "Команда", "Челлендж")
    var mode by remember { mutableStateOf("Вопросы") }
    var category by remember { mutableStateOf("Отношения") }
    var index by remember { mutableIntStateOf(0) }
    var answer by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var adultConfirmed by remember { mutableStateOf(store.readText("adult_content_confirmed") == "yes") }
    var firstAdultConfirmed by remember { mutableStateOf(false) }
    var secondAdultConfirmed by remember { mutableStateOf(false) }
    var showAdultNotice by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var activityCategory by remember { mutableStateOf("Любое") }
    var activityIndex by remember { mutableIntStateOf(0) }
    var savingActivity by remember { mutableStateOf(false) }
    var sharedAnswers by remember { mutableStateOf<List<DuoAnswer>>(emptyList()) }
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

    val deck = remember(category) { couplePrompts.filter { it.category == category } }
    val question = deck.getOrNull(index)
    val questionKey = question?.let { "$category:${it.question.hashCode()}" }.orEmpty()
    val activityDeck = remember(activityCategory) {
        if (activityCategory == "Любое") coupleActivities
        else coupleActivities.filter { it.category == activityCategory }
    }
    val activity = activityDeck.getOrNull(activityIndex.coerceIn(0, (activityDeck.size - 1).coerceAtLeast(0)))

    LaunchedEffect(pairId, questionKey) {
        if (pairId.isNotBlank()) {
            runCatching { sharedAnswers = SupabaseClient.loadAnswers(pairId, activeToken()) }
                .onFailure { status = "Общие ответы пока недоступны: ${it.message ?: "ошибка синхронизации"}" }
        }
    }

    fun nextQuestion() {
        index = if (deck.isEmpty()) 0 else (index + 1) % deck.size
        answer = ""
        status = ""
    }

    fun nextActivity() {
        if (activityDeck.size > 1) {
            activityIndex = (activityIndex + 1 until activityDeck.size).randomOrNull()
                ?: (activityIndex + 1) % activityDeck.size
        }
        status = ""
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Время вдвоём", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Не только вопросы — идеи, свидания и маленькие приключения.", color = Color(0xFF817579), fontSize = 12.sp)
            }
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == "Вопросы", onClick = { mode = "Вопросы"; status = "" }, label = { Text("Вопросы") })
            FilterChip(selected = mode == "Занятия", onClick = { mode = "Занятия"; status = "" }, label = { Text("Чем заняться") })
        }

        if (mode == "Вопросы") {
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
                                if (pairId.isNotBlank() && userId.isNotBlank()) {
                                    scope.launch {
                                        try {
                                            SupabaseClient.createAnswer(pairId, userId, questionKey, value, activeToken())
                                            sharedAnswers = SupabaseClient.loadAnswers(pairId, activeToken())
                                            status = "Ответ сохранён в общем пространстве пары."
                                        } catch (error: Exception) {
                                            status = "Сохранено локально. Синхронизация не удалась: ${error.message ?: "нет связи"}"
                                        }
                                    }
                                } else {
                                    status = "Ответ сохранён на этом устройстве. Подключите второго участника для синхронизации."
                                }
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
            sharedAnswers.filter { it.questionKey == questionKey }.forEach { entry ->
                Text("${if (entry.userId == userId) "Вы" else "Партнёр"}: ${entry.answer}", color = Color(0xFF6F6267), fontSize = 12.sp)
            }
        } else {
            Text("Выберите настроение свидания", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                activityCategories.forEach { item ->
                    FilterChip(
                        selected = activityCategory == item,
                        onClick = { activityCategory = item; activityIndex = 0; status = "" },
                        label = { Text(item, fontSize = 11.sp) }
                    )
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEAE5)), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(activity?.category?.uppercase().orEmpty(), color = MaterialTheme.colorScheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(activity?.duration.orEmpty(), color = Color(0xFF817579), fontSize = 11.sp)
                    }
                    Text(activity?.title.orEmpty(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(activity?.steps.orEmpty(), color = Color(0xFF6F6267), fontSize = 14.sp)
                    Button(onClick = ::nextActivity, modifier = Modifier.fillMaxWidth()) { Text("Предложи другое занятие") }
                    OutlinedButton(
                        onClick = {
                            val selectedActivity = activity ?: return@OutlinedButton
                            val wishTitle = "${selectedActivity.title}: ${selectedActivity.steps}"
                            if (pairId.isNotBlank() && userId.isNotBlank()) {
                                scope.launch {
                                    savingActivity = true
                                    try {
                                        SupabaseClient.createWish(pairId, userId, wishTitle, activeToken())
                                        status = "Добавлено в общие желания — найдёте его во вкладке «Ближе»."
                                    } catch (error: Exception) {
                                        store.add("wishes", wishTitle)
                                        status = "Сохранено на этом устройстве: ${error.message ?: "нет связи"}"
                                    } finally { savingActivity = false }
                                }
                            } else {
                                store.add("wishes", wishTitle)
                                status = "Добавлено в локальные желания. Подключите пару, чтобы поделиться."
                            }
                        },
                        enabled = !savingActivity,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (savingActivity) "Сохраняю…" else "Добавить в наши желания") }
                }
            }
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Мини-челлендж на сегодня", fontWeight = FontWeight.SemiBold)
                    Text("Каждый предлагает по одной приятной мелочи для партнёра. Выберите одну идею и выполните её сегодня — без соревнования и обязательств.", color = Color(0xFF817579), fontSize = 12.sp)
                }
            }
        }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
        if (mode == "Вопросы") {
            Text(
                if (pairId.isNotBlank()) "Ответы синхронизируются между участниками пары. Личные темы можно не сохранять."
                else "Пока нет облачной пары: ответы сохраняются только на этом устройстве.",
                color = Color(0xFF817579), fontSize = 10.sp
            )
        } else {
            Text("Сохранённые идеи появятся во вкладке «Ближе» → «Список желаний».", color = Color(0xFF817579), fontSize = 10.sp)
        }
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
