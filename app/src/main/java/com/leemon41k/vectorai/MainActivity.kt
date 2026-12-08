package com.leemon41k.vectorai

import android.os.Bundle
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.time.LocalTime

private var UiLanguage by mutableStateOf("ru")
private fun localized(ru: String, en: String) = if (UiLanguage == "en") en else ru
private fun accentName(label: String) = when(label) { "Красный" -> localized("Красный","Red"); "Синий" -> localized("Синий","Blue"); "Фиолетовый" -> localized("Фиолетовый","Purple"); "Зелёный" -> localized("Зелёный","Green"); "Оранжевый" -> localized("Оранжевый","Orange"); "Голубой" -> localized("Голубой","Cyan"); "Розовый" -> localized("Розовый","Pink"); else -> label }

private var Black by mutableStateOf(Color(0xFF000000))
private var Panel by mutableStateOf(Color(0xFF101010))
private var Red by mutableStateOf(Color(0xFFFF343B))
private var SoftWhite by mutableStateOf(Color(0xFFEDEDED))
private var Muted by mutableStateOf(Color(0xFF858585))

private val accentOptions = listOf(
    "Красный" to Color(0xFFFF343B),
    "Синий" to Color(0xFF438BFF),
    "Фиолетовый" to Color(0xFFAA75FF),
    "Зелёный" to Color(0xFF36C98A),
    "Оранжевый" to Color(0xFFFF9238),
    "Голубой" to Color(0xFF39C8E8),
    "Розовый" to Color(0xFFFF6FAE)
)

private fun applyPalette(theme: String, accent: String) {
    val light = theme == "light"
    Black = if (light) Color(0xFFF4F4F6) else Color(0xFF000000)
    Panel = if (light) Color(0xFFFFFFFF) else Color(0xFF101010)
    SoftWhite = if (light) Color(0xFF171719) else Color(0xFFEDEDED)
    Muted = if (light) Color(0xFF68686E) else Color(0xFF858585)
    Red = accentOptions.firstOrNull { it.first == accent }?.second ?: accentOptions.first().second
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.BLACK
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        setContent {
            MaterialTheme {
                VectorAIApp()
            }
        }
    }
}

@Composable
private fun VectorAIApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("vectorai_settings", android.content.Context.MODE_PRIVATE)
    }
    var userName by rememberSaveable {
        mutableStateOf(preferences.getString("user_name", "").orEmpty())
    }
    var setupComplete by rememberSaveable {
        mutableStateOf(preferences.getBoolean("setup_complete", false))
    }
    var backgroundAnimationEnabled by rememberSaveable {
        mutableStateOf(preferences.getBoolean("background_animation", true))
    }
    remember {
        UiLanguage = preferences.getString("app_language", "ru").orEmpty()
        applyPalette(
            preferences.getString("theme", "dark").orEmpty(),
            preferences.getString("accent", "Красный").orEmpty()
        )
        true
    }
    var currentPage by rememberSaveable { mutableStateOf("chat") }
    val chatViewModel: ChatViewModel = viewModel()
    val chatState by chatViewModel.state.collectAsState()
    val messages by chatViewModel.messages.collectAsState()
    val sessions by chatViewModel.sessions.collectAsState()
    LaunchedEffect(Unit) {
        chatViewModel.prepare()
        while (true) {
            delay(30_000)
            chatViewModel.refreshQuotaState()
        }
    }

    BackHandler(enabled = currentPage != "chat") {
        currentPage = "chat"
    }

    Box(modifier = Modifier.fillMaxSize().background(Black)) {
        AnimatedGeometryBackground(enabled = backgroundAnimationEnabled)

        if (!setupComplete) {
            OnboardingScreen(
                initialName = userName,
                onComplete = { enteredName, theme, accent, appLanguage, responseLanguage ->
                    val cleaned = enteredName.trim()
                    preferences.edit()
                        .putString("user_name", cleaned)
                        .putString("theme", theme)
                        .putString("accent", accent)
                        .putString("app_language", appLanguage)
                        .putString("response_language", responseLanguage)
                        .putBoolean("setup_complete", true)
                        .apply()
                    userName = cleaned
                    applyPalette(theme, accent)
                    setupComplete = true
                }
            )
        } else {
            MainNavigation(
                userName = userName,
                currentPage = currentPage,
                onPageChange = { currentPage = it },
                messages = messages,
                sessions = sessions,
                onUserNameChange = { userName = it },
                onBackgroundAnimationChange = { backgroundAnimationEnabled = it },
                onOpenChat = chatViewModel::openChat,
                onNewChat = chatViewModel::newChat,
                chatState = chatState,
                onSendMessage = chatViewModel::send,
            )
        }

    }
}

@Composable
private fun OnboardingScreen(
    initialName: String,
    onComplete: (String, String, String, String, String) -> Unit
) {
    var step by rememberSaveable { mutableStateOf(0) }
    var name by rememberSaveable { mutableStateOf(initialName) }
    var theme by rememberSaveable { mutableStateOf("dark") }
    var accent by rememberSaveable { mutableStateOf("Красный") }
    var appLanguage by rememberSaveable { mutableStateOf("ru") }
    var responseLanguage by rememberSaveable { mutableStateOf("ru") }

    LaunchedEffect(appLanguage) { UiLanguage = appLanguage }
    val titles = if (UiLanguage == "en") listOf("Introduction", "Appearance", "Accent colour", "App language", "Response language") else listOf("Знакомство", localized("Тема оформления","Theme"), localized("Цвет акцента","Accent colour"), localized("Язык приложения","App language"), "Язык ответов")
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("VECTORAI", color = Red, fontSize = 13.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))
        Text(localized("Настроим VectorAI","Set up VectorAI"), color = SoftWhite, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(if (UiLanguage == "en") "Step ${step + 1} of 5 · ${titles[step]}" else "Шаг ${step + 1} из 5 · ${titles[step]}", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(28.dp))
        when (step) {
            0 -> {
                Text(localized("Как мне к вам обращаться?","What should I call you?"), color = SoftWhite, fontSize = 20.sp)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(localized("Ваше имя","Your name"), color = Muted) },
                    colors = vectorFieldColors()
                )
            }
            1 -> {
                Text(localized("Выберите оформление","Choose your theme"), color = SoftWhite, fontSize = 20.sp)
                Spacer(Modifier.height(16.dp))
                listOf("dark" to "Тёмная тема", "light" to "Светлая тема").forEach { (value, label) ->
                    SetupChoice(localized(label, if (value == "dark") "Dark theme" else "Light theme"), selected = theme == value, onClick = { theme = value })
                    Spacer(Modifier.height(10.dp))
                }
            }
            2 -> {
                Text(localized("Выберите цвет акцента","Choose an accent colour"), color = SoftWhite, fontSize = 20.sp)
                Spacer(Modifier.height(16.dp))
                accentOptions.forEach { (label, color) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (accent == label) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { accent = label }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(20.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(12.dp))
                        Text(accentName(label), color = SoftWhite, fontSize = 15.sp)
                        Spacer(Modifier.weight(1f))
                        if (accent == label) Text("✓", color = color, fontSize = 18.sp)
                    }
                }
            }
            3 -> {
                Text(localized("На каком языке будет интерфейс?","Which language should the interface use?"), color = SoftWhite, fontSize = 20.sp)
                Spacer(Modifier.height(16.dp))
                SetupChoice(localized("Русский","Russian"), selected = appLanguage == "ru", onClick = { appLanguage = "ru" })
                Spacer(Modifier.height(10.dp))
                SetupChoice("English", selected = appLanguage == "en", onClick = { appLanguage = "en" })
            }
            4 -> {
                Text(localized("На каком языке отвечать?","Which language should responses use?"), color = SoftWhite, fontSize = 20.sp)
                Spacer(Modifier.height(16.dp))
                SetupChoice(localized("Русский","Russian"), selected = responseLanguage == "ru", onClick = { responseLanguage = "ru" })
                Spacer(Modifier.height(10.dp))
                SetupChoice("English", selected = responseLanguage == "en", onClick = { responseLanguage = "en" })
                Spacer(Modifier.height(12.dp))
                Text(localized("Язык ответов можно будет изменить в настройках.","You can change the response language in Settings."), color = Muted, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(30.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (step > 0) {
                Button(
                    onClick = { step-- },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = SoftWhite)
                ) { Text(localized("Назад","Back")) }
            }
            Button(
                onClick = {
                    if (step < 4) step++ else onComplete(name, theme, accent, appLanguage, responseLanguage)
                },
                enabled = step != 0 || name.trim().isNotEmpty(),
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Red)
            ) { Text(if (step == 4) localized("Завершить","Finish") else localized("Продолжить","Continue")) }
        }
    }
}

@Composable
private fun SetupChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (selected) Red.copy(alpha = 0.14f) else Panel)
            .clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = SoftWhite, fontSize = 15.sp)
        Spacer(Modifier.weight(1f))
        if (selected) Text("✓", color = Red, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MainNavigation(
    userName: String,
    currentPage: String,
    onPageChange: (String) -> Unit,
    messages: List<ChatMessage>,
    sessions: List<ChatSession>,
    onUserNameChange: (String) -> Unit,
    onBackgroundAnimationChange: (Boolean) -> Unit,
    onOpenChat: (String) -> Unit,
    onNewChat: () -> Unit,
    chatState: ChatUiState,
    onSendMessage: (String) -> Unit
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = 0.72f),
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(300.dp),
                drawerContainerColor = Panel,
                windowInsets = WindowInsets.navigationBars
            ) {
                Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
                    DrawerEntry(localized("＋  Новый чат","＋  New chat"), selected = currentPage == "chat" && messages.isEmpty()) {
                        onNewChat()
                        onPageChange("chat")
                        scope.launch { drawerState.close() }
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(localized("ПРИЛОЖЕНИЕ","APP"), color = Muted, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    DrawerEntry(localized("Настройки","Settings"), selected = currentPage == "settings") {
                        onPageChange("settings")
                        scope.launch { drawerState.close() }
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(localized("ИСТОРИЯ ЧАТОВ","CHAT HISTORY"), color = Muted, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    if (sessions.isEmpty()) {
                        Text(localized("История пока пуста","No chat history yet"), color = Muted, fontSize = 13.sp, modifier = Modifier.padding(start = 14.dp, top = 8.dp))
                    } else {
                        sessions.forEach { session ->
                            DrawerEntry(session.title, selected = messages == session.messages) {
                                onOpenChat(session.id)
                                onPageChange("chat")
                                scope.launch { drawerState.close() }
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Divider(color = Color.White.copy(alpha = 0.12f))
                    Spacer(Modifier.height(14.dp))
                    Text(
                        localized("Версия приложения 1.0.4","Version 1.0.4"),
                        color = Color(0xFF777777),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp)
                    )
                }
            }
        }
    ) {
        when (currentPage) {
            "settings" -> SettingsScreen(
                userName = userName,
                onUserNameChange = onUserNameChange,
                onBackgroundAnimationChange = onBackgroundAnimationChange
            )
            else -> ChatScreen(
                userName = userName,
                onMenu = { scope.launch { drawerState.open() } },
                messages = messages,
                chatState = chatState,
                onSendMessage = onSendMessage
            )
        }
    }
}

@Composable
private fun DrawerEntry(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (selected) Color.White.copy(alpha = 0.07f) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(if (selected) Red else Muted))
        Spacer(Modifier.width(12.dp))
        Text(title, color = if (selected) SoftWhite else Color(0xFFB0B0B0), fontSize = 15.sp)
    }
}

@Composable
private fun ChatScreen(
    userName: String,
    onMenu: () -> Unit,
    messages: List<ChatMessage>,
    chatState: ChatUiState,
    onSendMessage: (String) -> Unit
) {
    var draft by rememberSaveable { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    val speechIntent = remember(UiLanguage) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (UiLanguage == "en") "en-US" else "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, localized("Говорите…", "Speak now…"))
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }
    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) draft = listOf(draft.trim(), spoken.trim()).filter { it.isNotBlank() }.joinToString(" ")
        }
    }
    val microphonePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && speechIntent.resolveActivity(context.packageManager) != null) speechLauncher.launch(speechIntent)
        else Toast.makeText(context, localized("Для голосового ввода нужен доступ к микрофону.", "Microphone access is needed for voice input."), Toast.LENGTH_SHORT).show()
    }
    val greeting = greetingForCurrentTime()
    val messageListState = rememberLazyListState()

    // Keep the newest message visible, including while Gemini streams its answer.
    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            delay(100)
            messageListState.scrollToItem(messages.size)
        }
    }

    val topGlassAlpha by animateFloatAsState(
        targetValue = if (messageListState.firstVisibleItemIndex > 0 || messageListState.firstVisibleItemScrollOffset > 0) 0.82f else 0f,
        animationSpec = tween(220),
        label = "topGlassAlpha"
    )

    Column(
        modifier = Modifier.fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 18.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = topGlassAlpha),
                        0.72f to Color.Black.copy(alpha = topGlassAlpha * 0.62f),
                        1f to Color.Transparent
                    )
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(
                    modifier = Modifier.size(46.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.07f))
                        .clickable(onClick = onMenu)
                ) {
                    drawCircle(color = Color.White.copy(alpha = 0.22f), style = Stroke(width = 1.2.dp.toPx()))
                    val left = size.width * 0.29f
                    val right = size.width * 0.71f
                    for (fraction in listOf(0.36f, 0.50f, 0.64f)) {
                        drawLine(
                            color = SoftWhite,
                            start = androidx.compose.ui.geometry.Offset(left, size.height * fraction),
                            end = androidx.compose.ui.geometry.Offset(right, size.height * fraction),
                            strokeWidth = 2.dp.toPx(),
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
            }
        }

        if (messages.isEmpty()) {
            Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
                Text(greeting, color = SoftWhite, fontSize = 27.sp, fontWeight = FontWeight.Medium, lineHeight = 34.sp)
                Text(userName, color = Red, fontSize = 29.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(14.dp))
                Text(localized("Чем займёмся сегодня?","What shall we work on today?"), color = Muted, fontSize = 15.sp)

                if (!chatState.modelReady) {
                    Spacer(Modifier.height(28.dp))
                    Text(localized("Подключаю VectorAI…","Connecting to VectorAI…"), color = Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Red,
                        trackColor = Color.White.copy(alpha = 0.12f)
                    )
                    chatState.error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = Color(0xFFFF7777), fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }
        } else {
            LazyColumn(
                state = messageListState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                reverseLayout = false
            ) {
                item {
                    Text("$greeting, $userName", color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                }
                itemsIndexed(messages) { _, message ->
                    val bubbleAlpha by animateFloatAsState(
                        targetValue = if (message.isUser) 1f else if (message.text.isBlank()) { if (chatState.isBusy) 1f else 0f } else 1f,
                        animationSpec = tween(320),
                        label = "answerBubbleAlpha"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(0.88f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (message.isUser) Color(0xFF251113) else Color(0xFF171717))
                                .alpha(if (message.isUser) 1f else bubbleAlpha)
                                .padding(14.dp)
                        ) {
                            if (!message.isUser && message.text.isBlank() && chatState.isBusy) {
                                GenerationIndicator()
                            } else {
                                CodeAwareMessage(message.text)
                            }
                        }
                    }
                }
            }
        }

        if (chatState.modelReady) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Text(if (UiLanguage == "en") "Requests this hour: ${chatState.requestsUsed}/50 · ${chatState.requestsRemaining} remaining" else "Запросы за час: ${chatState.requestsUsed}/50 · осталось ${chatState.requestsRemaining}", color = Muted, fontSize = 11.sp)
                if (chatState.limitReached) {
                    Text(localized("Достигнут лимит запросов, попробуйте позже","Request limit reached. Please try again later."), color = Color(0xFFFF7777), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }

        Row(
            // Compact composer: message field, microphone, then send.
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                enabled = chatState.modelReady && !chatState.isBusy && !chatState.limitReached,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                placeholder = { Text(localized("Сообщение…", "Message…"), color = Muted, fontSize = 13.sp, maxLines = 1) },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (draft.isNotBlank() && chatState.modelReady && !chatState.isBusy && !chatState.limitReached) {
                        onSendMessage(draft.trim())
                        draft = ""
                    }
                }),
                colors = vectorFieldColors()
            )
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape)
                    .background(Panel)
                    .clickable(enabled = chatState.modelReady && !chatState.isBusy && !chatState.limitReached) {
                        if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            if (speechIntent.resolveActivity(context.packageManager) != null) speechLauncher.launch(speechIntent)
                            else Toast.makeText(context, localized("На устройстве нет службы распознавания речи.", "No speech recognition service is available."), Toast.LENGTH_SHORT).show()
                        } else {
                            microphonePermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                MicrophoneGlyph()
            }
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Red)
                    .clickable(enabled = draft.isNotBlank() && chatState.modelReady && !chatState.isBusy && !chatState.limitReached) {
                        onSendMessage(draft.trim())
                        draft = ""
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("↑", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun MicrophoneGlyph() {
    Canvas(Modifier.size(22.dp)) {
        val cx = size.width / 2f
        val top = size.height * 0.12f
        val bottom = size.height * 0.62f
        drawRoundRect(
            color = SoftWhite,
            topLeft = androidx.compose.ui.geometry.Offset(cx - size.width * 0.13f, top),
            size = androidx.compose.ui.geometry.Size(size.width * 0.26f, bottom - top),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.14f)
        )
        drawArc(
            color = SoftWhite,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.22f, size.height * 0.27f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.54f),
            style = Stroke(width = 1.8.dp.toPx())
        )
        drawLine(
            color = SoftWhite,
            start = androidx.compose.ui.geometry.Offset(cx, size.height * 0.80f),
            end = androidx.compose.ui.geometry.Offset(cx, size.height * 0.94f),
            strokeWidth = 1.8.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = SoftWhite,
            start = androidx.compose.ui.geometry.Offset(size.width * 0.34f, size.height * 0.94f),
            end = androidx.compose.ui.geometry.Offset(size.width * 0.66f, size.height * 0.94f),
            strokeWidth = 1.8.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}

@Composable
private fun CodeAwareMessage(text: String) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val chunks = text.split("```")
    if (chunks.size < 3) { Text(text, color = SoftWhite, fontSize = 14.sp, lineHeight = 20.sp); return }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chunks.forEachIndexed { index, chunk ->
            if (index % 2 == 0) {
                if (chunk.isNotBlank()) Text(chunk, color = SoftWhite, fontSize = 14.sp, lineHeight = 20.sp)
            } else {
                val lines = chunk.trim().split("\n", limit = 2)
                val language = lines.firstOrNull().orEmpty().ifBlank { "CODE" }.uppercase()
                val code = if (lines.size > 1) lines[1].trimEnd() else chunk.trim()
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.35f)).padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(language, color = Red, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(localized("Копировать","Copy"), color = SoftWhite, fontSize = 11.sp, modifier = Modifier.clickable { clipboard.setText(androidx.compose.ui.text.AnnotatedString(code)) }.padding(4.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(code, color = SoftWhite, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
        }
    }
}
@Composable
private fun GenerationIndicator() {
    val rotations = remember { List(3) { Animatable(0f) } }

    LaunchedEffect(Unit) {
        while (true) {
            for (rotation in rotations) {
                rotation.animateTo(360f, tween(430, easing = FastOutSlowInEasing))
                rotation.animateTo(370f, tween(75, easing = FastOutSlowInEasing))
                rotation.animateTo(360f, tween(85, easing = FastOutSlowInEasing))
                rotation.snapTo(0f)
                delay(115)
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(34.dp)) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
            val length = size.minDimension * 0.43f
            val baseAngles = listOf(0f, 120f, 240f)
            for (index in 0..2) {
                rotate(
                    degrees = baseAngles[index] + rotations[index].value,
                    pivot = center
                ) {
                    drawLine(
                        color = SoftWhite,
                        start = center,
                        end = androidx.compose.ui.geometry.Offset(center.x, center.y - length),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Butt
                    )
                }
            }
        }
        Spacer(Modifier.width(11.dp))
        Text(localized("Генерация ответа","Generating response"), color = Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SettingsScreen(
    userName: String,
    onUserNameChange: (String) -> Unit,
    onBackgroundAnimationChange: (Boolean) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("vectorai_settings", android.content.Context.MODE_PRIVATE) }
    var name by rememberSaveable { mutableStateOf(userName) }
    var theme by rememberSaveable { mutableStateOf(prefs.getString("theme", "dark").orEmpty()) }
    var accent by rememberSaveable { mutableStateOf(prefs.getString("accent", "Красный").orEmpty()) }
    var appLanguage by rememberSaveable { mutableStateOf(prefs.getString("app_language", "ru").orEmpty()) }
    var responseLanguage by rememberSaveable { mutableStateOf(prefs.getString("response_language", "ru").orEmpty()) }
    var backgroundEnabled by rememberSaveable { mutableStateOf(prefs.getBoolean("background_animation", true)) }

    Column(
        modifier = Modifier.fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(localized("Настройки","Settings"), color = SoftWhite, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        Text(localized("Персонализация VectorAI","Personalize VectorAI"), color = Muted, fontSize = 13.sp)

        SettingsSection(localized("Профиль","Profile"), localized("Как VectorAI будет к вам обращаться","How VectorAI will address you")) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    prefs.edit().putString("user_name", it).apply()
                    onUserNameChange(it)
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(localized("Ваше имя","Your name"), color = Muted) },
                colors = vectorFieldColors()
            )
        }

        SettingsSection(localized("Внешний вид","Appearance"), localized("Тема и цвет интерфейса","Theme and interface colour")) {
            Text(localized("Тема оформления","Theme"), color = SoftWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            SetupChoice(localized("Тёмная","Dark"), theme == "dark") {
                theme = "dark"
                prefs.edit().putString("theme", theme).apply()
                applyPalette(theme, accent)
            }
            SetupChoice(localized("Светлая","Light"), theme == "light") {
                theme = "light"
                prefs.edit().putString("theme", theme).apply()
                applyPalette(theme, accent)
            }
            Spacer(Modifier.height(12.dp))
            Text(localized("Цвет акцента","Accent colour"), color = SoftWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            accentOptions.chunked(3).forEach { rowOptions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowOptions.forEach { (label, color) ->
                        Row(
                            modifier = Modifier.weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (accent == label) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.12f))
                                .clickable {
                                    accent = label
                                    prefs.edit().putString("accent", accent).apply()
                                    applyPalette(theme, accent)
                                }
                                .padding(horizontal = 8.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.width(6.dp))
                            Text(accentName(label), color = SoftWhite, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(7.dp))
            }
        }

        SettingsSection(localized("Языки","Languages"), localized("Язык интерфейса и язык ответов","Interface language and response language")) {
            Text(localized("Язык приложения","App language"), color = SoftWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            SetupChoice(localized("Русский","Russian"), appLanguage == "ru") {
                appLanguage = "ru"
                UiLanguage = "ru"
                prefs.edit().putString("app_language", appLanguage).apply()
            }
            SetupChoice("English", appLanguage == "en") {
                appLanguage = "en"
                UiLanguage = "en"
                prefs.edit().putString("app_language", appLanguage).apply()
            }
            Spacer(Modifier.height(10.dp))
            Text(localized("Язык ответов Gemini","Gemini response language"), color = SoftWhite, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            SetupChoice(localized("Русский","Russian"), responseLanguage == "ru") {
                responseLanguage = "ru"
                prefs.edit().putString("response_language", responseLanguage).apply()
            }
            SetupChoice("English", responseLanguage == "en") {
                responseLanguage = "en"
                prefs.edit().putString("response_language", responseLanguage).apply()
            }
        }

        SettingsSection(localized("Эффекты","Effects"), localized("Настройте оформление главного экрана","Customize the home screen")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(localized("Анимированный фон","Animated background"), color = SoftWhite, fontSize = 15.sp)
                    Text(localized("Плавающие геометрические элементы","Floating geometric elements"), color = Muted, fontSize = 12.sp)
                }
                androidx.compose.material3.Switch(
                    checked = backgroundEnabled,
                    onCheckedChange = {
                        backgroundEnabled = it
                        prefs.edit().putBoolean("background_animation", it).apply()
                        onBackgroundAnimationChange(it)
                    }
                )
            }
        }

        SettingsSection(localized("Локальные библиотеки","Offline libraries"), localized("Справочные материалы работают без отдельной загрузки","Reference materials are available without a separate download")) {
            Text(localized("Математика · программирование · природа · биология · физика · химия · география · страны и столицы · история · астрономия","Math · programming · nature · biology · physics · chemistry · geography · countries and capitals · history · astronomy"), color = SoftWhite, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(8.dp))
            Text(localized("Библиотеки дополняют ответы Gemini, но не заменяют интернет и не являются отдельной нейросетью.","The libraries supplement Gemini answers; they do not replace the internet or act as a separate AI model."), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }

        SettingsSection(localized("Лимит запросов","Request limit"), localized("50 запросов в каждом часовом интервале","50 requests per hourly window")) {
            Text(localized("Счётчик обновляется автоматически в начале следующего часа.","The counter resets automatically at the start of the next hour."), color = Muted, fontSize = 13.sp)
        }

        SettingsSection(localized("О приложении","About")) {
            Text("VectorAI", color = SoftWhite, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(localized("Версия 1.0.3","Version 1.0.4"), color = Muted, fontSize = 13.sp)
            Text(localized("Gemini Cloud · офлайн-библиотеки · история чатов · режим @deep","Gemini Cloud · offline libraries · chat history · @deep mode"), color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Panel.copy(alpha = 0.96f))
            .padding(16.dp)
    ) {
        Text(title, color = SoftWhite, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}
@Composable
private fun AnimatedGeometryBackground(enabled: Boolean) {
    if (!enabled) return
    val transition = rememberInfiniteTransition(label = "geometry")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(animation = tween(18000, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "phase"
    )

    Canvas(modifier = Modifier.fillMaxSize().alpha(0.92f)) {
        val w = size.width
        val h = size.height
        for (i in 0 until 54) {
            val baseX = ((i * 79) % 101) / 100f * w
            val baseY = ((i * 137) % 103) / 103f * h
            val drift = kotlin.math.sin(phase + i * 0.53f)
            val x = baseX + drift * 23f
            val y = baseY + kotlin.math.cos(phase * 0.7f + i) * 17f
            val length = 22f + ((i * 17) % 48)
            val angle = kotlin.math.sin(phase * 0.6f + i * 0.41f) * 0.8f
            val endX = x + kotlin.math.sin(angle) * length
            val endY = y + kotlin.math.cos(angle) * length
            val color = if (i % 3 == 0 || i % 3 == 1) Red.copy(alpha = 0.17f) else Color.White.copy(alpha = 0.13f)
            drawLine(color = color, start = androidx.compose.ui.geometry.Offset(x, y), end = androidx.compose.ui.geometry.Offset(endX, endY), strokeWidth = if (i % 5 == 0) 2.1f else 1.25f)
            if (i % 4 == 0) {
                drawCircle(color = color.copy(alpha = 0.8f), radius = 2.2f + (i % 3), center = androidx.compose.ui.geometry.Offset(endX, endY))
            }
            if (i % 9 == 0) {
                val radius = 12f + (i % 4) * 4f
                drawCircle(color = Red.copy(alpha = 0.075f), radius = radius, center = androidx.compose.ui.geometry.Offset(x + 15f, y - 10f), style = Stroke(width = 1.2f))
            }
        }

        // A few slowly morphing angular outlines give the background a geometric rhythm.
        for (i in 0 until 5) {
            val cx = w * (0.15f + i * 0.18f) + kotlin.math.sin(phase + i) * 12f
            val cy = h * (0.22f + (i % 3) * 0.25f) + kotlin.math.cos(phase + i * 0.7f) * 15f
            val r = 18f + i * 5f
            val path = Path().apply {
                moveTo(cx, cy - r)
                lineTo(cx + r, cy)
                lineTo(cx, cy + r)
                lineTo(cx - r, cy)
                close()
            }
            drawPath(path, color = if (i % 2 == 0) Red.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.07f), style = Stroke(width = 1.1f))
        }
    }
}

@Composable
private fun vectorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = SoftWhite,
    unfocusedTextColor = SoftWhite,
    focusedBorderColor = Red,
    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
    focusedLabelColor = Red,
    unfocusedLabelColor = Muted,
    cursorColor = Red,
    focusedPlaceholderColor = Muted,
    unfocusedPlaceholderColor = Muted
)

private fun greetingForCurrentTime(): String {
    val hour = LocalTime.now().hour
    return if (UiLanguage == "en") when (hour) { in 5..11 -> "Good morning"; in 12..17 -> "Good afternoon"; in 18..22 -> "Good evening"; else -> "Good night" } else when (hour) { in 5..11 -> "Доброе утро"; in 12..17 -> "Добрый день"; in 18..22 -> "Добрый вечер"; else -> "Доброй ночи" }
}
