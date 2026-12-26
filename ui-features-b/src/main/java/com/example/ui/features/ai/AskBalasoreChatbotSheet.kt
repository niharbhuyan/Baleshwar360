package com.example.ui.features.ai

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.remote.ChatMessage
import com.example.data.remote.ChatRolePersona
import com.example.data.remote.ChatRolePersonas
import com.example.data.remote.GeminiChatModel
import com.example.data.remote.GeminiChatService
import com.example.data.remote.MessageSender
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AskBalasoreChatbotSheet(
    chatMessages: List<ChatMessage>,
    isLoading: Boolean,
    selectedModel: GeminiChatModel,
    selectedRole: ChatRolePersona,
    isSearchGroundingEnabled: Boolean,
    isMapsGroundingEnabled: Boolean,
    language: AppLanguage,
    onSendMessage: (String) -> Unit,
    onSelectModel: (GeminiChatModel) -> Unit,
    onSelectRole: (ChatRolePersona) -> Unit,
    onToggleSearchGrounding: () -> Unit,
    onToggleMapsGrounding: () -> Unit,
    onClearChat: () -> Unit,
    onGenerateMusic: (String) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Multi-turn Chat, 1 = Sort, Score & Decide Rubric
    var inputText by remember { mutableStateOf("") }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    // Sort, Score & Decide state
    val decisionPresets = remember(isOdia) {
        listOf(
            if (isOdia) {
                "ୱାର୍ଡ ୧୨ ବାଲେଶ୍ୱର ରେଳ ଷ୍ଟେସନ ଗେଟ୍ ନିକଟରେ ଭଙ୍ଗା ଡ୍ରେନ୍ ସ୍ଲାବ୍ ଓ ଜଳବନ୍ଦୀ ସମସ୍ୟା"
            } else {
                "Ward 12 broken storm drain RCC slab & waterlogging near Balasore Railway Station entry gate"
            },
            if (isOdia) {
                "ଅପରାହ୍ନ ୦୩:୪୫ ଚାନ୍ଦିପୁର ଭଟ୍ଟା ସମୟରେ (୪.୪ କି.ମି. ବାଲିଶଯ୍ୟା) ପର୍ଯ୍ୟଟକଙ୍କ ସମୁଦ୍ର ଭ୍ରମଣ"
            } else {
                "Chandipur low-tide seabed walk at 03:45 PM with 4.4 km sea recession and calm 30°C coastal breeze"
            },
            if (isOdia) {
                "ରାତି ସମୟରେ ସୁବର୍ଣ୍ଣରେଖା ରାଜଘାଟ ଉଚ୍ଚ ବନ୍ୟା ସତର୍କତା ଓ ଜୁଆର ସମୟରେ ଚାନ୍ଦିପୁର ପ୍ରବେଶ"
            } else {
                "Night-time entry at Chandipur estuary during incoming high tide and Subarnarekha flood surge alert"
            },
            if (isOdia) {
                "ସମ୍ବାଦ ଓ ପ୍ରଗତିବାଦୀରୁ ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର ଓ ନୀଳଗିରି ହସ୍ତଶିଳ୍ପ ଖବର ସତ୍ୟାପନ"
            } else {
                "Regional news curation: Remuna Khirachora Gopinatha heritage corridor & Nilagiri stone artisan cluster update"
            }
        )
    }
    var decisionInput by remember { mutableStateOf(decisionPresets.first()) }
    var isDecisionEvaluating by remember { mutableStateOf(false) }
    var decisionResult by remember {
        mutableStateOf<GeminiChatService.DecisionEvaluationResult?>(null)
    }

    LaunchedEffect(activeTab) {
        if (activeTab == 1 && decisionResult == null && !isDecisionEvaluating) {
            isDecisionEvaluating = true
            decisionResult = GeminiChatService.getInstance().evaluateDecisionRubric(decisionInput)
            isDecisionEvaluating = false
        }
    }

    DisposableEffect(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val targetLocale = if (isOdia) Locale.forLanguageTag("or-IN") else Locale.forLanguageTag("en-IN")
                val res = instance?.setLanguage(targetLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale.US)
                }
            }
        }
        ttsEngine = instance
        onDispose {
            instance?.stop()
            instance?.shutdown()
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                if (activeTab == 0) {
                    inputText = spoken
                    onSendMessage(spoken)
                    inputText = ""
                } else {
                    decisionInput = spoken
                    coroutineScope.launch {
                        isDecisionEvaluating = true
                        decisionResult = GeminiChatService.getInstance().evaluateDecisionRubric(spoken)
                        isDecisionEvaluating = false
                    }
                }
            }
        }
    }

    val quickPrompts = remember(isOdia) {
        if (isOdia) {
            listOf(
                "🌊 ଚାନ୍ଦିପୁର ଭଟ୍ଟା ଅନୁଯାୟୀ ଆଜିର ୧-ଦିନିଆ ଭ୍ରମଣ ଯୋଜନା କରନ୍ତୁ",
                "🛕 ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ଓ ନୀଳଗିରି ରାଜବାଟୀ ଗାଇଡ୍",
                "📰 ଆଜିର ବାଲେଶ୍ୱର ମୁଖ୍ୟ ଖବର ଓ ପାଣିପାଗ ସାରାଂଶ କୁହନ୍ତୁ",
                "🚨 ସୁବର୍ଣ୍ଣରେଖା ବନ୍ୟା ଓ ବାତ୍ୟା ସୁରକ୍ଷା ପରାମର୍ଶ"
            )
        } else {
            listOf(
                "🌊 Plan a 1-day trip around today's Chandipur low-tide window",
                "🛕 Guide me through Remuna Khira Gaja & Nilagiri stone crafts",
                "📰 Summarize today's Balasore district news & coastal weather in Odia & English",
                "🚨 Subarnarekha flood & cyclone shelter readiness checklist"
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("ai_balasore_concierge_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0284C7).copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Concierge",
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = if (isOdia) "AI ବାଲେଶ୍ୱର କନସିଅର୍ଜ ଓ ଓଡ଼ିଆ ଭଏସ୍ ସହାୟକ" else "AI Balasore Concierge & Odia Voice Assistant",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.5.sp
                    )
                    Text(
                        text = if (isOdia) {
                            "Firebase AI Logic • Search & Maps Grounding • Rubric Triage"
                        } else {
                            "Firebase AI Logic (Gemini) • Search & Maps Grounding • Rubric Decision Engine"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row {
                IconButton(onClick = onClearChat, modifier = Modifier.testTag("ai_concierge_clear_btn")) {
                    Icon(Icons.Default.Delete, contentDescription = "Clear conversation")
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("ai_concierge_close_btn")) {
                    Icon(Icons.Default.Close, contentDescription = "Close concierge")
                }
            }
        }

        // Top Mode Switcher: Multi-Turn Gemini Chatbot vs Sort, Score & Decide
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (activeTab == 0) Color(0xFF0284C7) else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { activeTab = 0 }
                    .testTag("ai_tab_multiturn_chat")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = "Multi-turn Chatbot",
                        tint = if (activeTab == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "💬 ବହୁ-ପର୍ଯ୍ୟାୟ ଚାଟ୍" else "💬 Multi-Turn Chat",
                        color = if (activeTab == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (activeTab == 1) Color(0xFF0F766E) else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { activeTab = 1 }
                    .testTag("ai_tab_sort_score_decide")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FactCheck,
                        contentDescription = "Sort Score and Decide",
                        tint = if (activeTab == 1) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "⚖️ ସ୍କୋର ଓ ନିଷ୍ପତ୍ତି" else "⚖️ Sort, Score & Decide",
                        color = if (activeTab == 1) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (activeTab == 0) {
            // Persona Switcher Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatRolePersonas.all.forEach { persona ->
                    val selected = persona.title == selectedRole.title
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRole(persona) },
                        label = {
                            Text(
                                text = "${persona.iconEmoji} ${if (isOdia) persona.odiaTitle else persona.title}",
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            // Model selector pills + Search Grounding & Maps Grounding toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GeminiChatModel.entries.forEach { model ->
                    val isCurrent = model == selectedModel
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isCurrent) Color(0xFF0284C7) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onSelectModel(model) }
                    ) {
                        Text(
                            text = model.displayName,
                            color = if (isCurrent) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Google Search Grounding Toggle Pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSearchGroundingEnabled) Color(0xFF0D9488) else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleSearchGrounding() }
                        .testTag("toggle_search_grounding_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = "Google Search Grounding",
                            tint = if (isSearchGroundingEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isOdia) "Google ସର୍ଚ୍ଚ ଗ୍ରାଉଣ୍ଡିଂ" else "Google Search Grounding",
                            color = if (isSearchGroundingEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Google Maps Grounding Toggle Pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isMapsGroundingEnabled) Color(0xFF2563EB) else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleMapsGrounding() }
                        .testTag("toggle_maps_grounding_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Map,
                            contentDescription = "Google Maps Grounding",
                            tint = if (isMapsGroundingEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isOdia) "Google ମ୍ୟାପ୍ସ ଗ୍ରାଉଣ୍ଡିଂ" else "Google Maps Grounding",
                            color = if (isMapsGroundingEnabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Quick Prompt Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEach { prompt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF0F9FF),
                        border = BorderStroke(1.dp, Color(0xFFBAE6FD)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isLoading) { onSendMessage(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            color = Color(0xFF0369A1),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Messages List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chatMessages, key = { it.id }) { msg ->
                    val isUser = msg.sender == MessageSender.USER
                    val isSpeakingThis = speakingMessageId == msg.id
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUser) {
                                Color(0xFF0284C7)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (isUser) {
                                            if (isOdia) "ଆପଣ" else "You"
                                        } else {
                                            "${selectedRole.iconEmoji} ${if (isOdia) "ବାଲେଶ୍ୱର ୩୬୦ କନସିଅର୍ଜ" else "Baleshwar 360 AI Concierge"}"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUser) Color.White.copy(alpha = 0.85f) else Color(0xFF0284C7)
                                    )
                                    val usedModel = msg.modelUsed
                                    if (!isUser && !usedModel.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFF0284C7).copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = usedModel,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF0284C7),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (!isUser) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isSpeakingThis) Color(0xFFDC2626) else Color(0xFF0284C7).copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                val tts = ttsEngine ?: return@clickable
                                                if (isSpeakingThis) {
                                                    tts.stop()
                                                    speakingMessageId = null
                                                } else {
                                                    val hasOdiaChars = msg.text.any { it in '\u0B00'..'\u0B7F' }
                                                    val loc = if (hasOdiaChars || isOdia) {
                                                        Locale.forLanguageTag("or-IN")
                                                    } else {
                                                        Locale.forLanguageTag("en-IN")
                                                    }
                                                    tts.setLanguage(loc)
                                                    tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
                                                    speakingMessageId = msg.id
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isSpeakingThis) Icons.Default.Stop else Icons.Default.VolumeUp,
                                                contentDescription = "Read aloud in Odia or English",
                                                tint = if (isSpeakingThis) Color.White else Color(0xFF0284C7),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (isSpeakingThis) {
                                                    if (isOdia) "ବନ୍ଦ କରନ୍ତୁ" else "Stop"
                                                } else {
                                                    if (isOdia) "ଓଡ଼ିଆ ଭଏସ୍" else "Listen"
                                                },
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSpeakingThis) Color.White else Color(0xFF0284C7)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = msg.text,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                            )

                            // Google Search Grounding Citations Section
                            if (!isUser && (msg.webCitations.isNotEmpty() || msg.searchQueries.isNotEmpty())) {
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Public,
                                        contentDescription = "Google Search Grounded",
                                        tint = Color(0xFF0D9488),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isOdia) "Google Search ସତ୍ୟାପିତ ସୂତ୍ର" else "Grounded with Google Search",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0D9488)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                msg.webCitations.take(3).forEach { citation ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF0FDFA),
                                        border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .clickable {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(citation.uri))
                                                    )
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "🔗 ${citation.title}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF0F766E),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = if (isOdia) "ଖୋଲନ୍ତୁ ↗" else "Source ↗",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0D9488)
                                            )
                                        }
                                    }
                                }
                            }

                            // Google Maps Grounding Places Section
                            if (!isUser && msg.mapPlaces.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Map,
                                        contentDescription = "Google Maps Grounded",
                                        tint = Color(0xFF2563EB),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isOdia) "Google Maps ବାଲେଶ୍ୱର ସ୍ଥାନ" else "Grounded with Google Maps Data",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF2563EB)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                msg.mapPlaces.take(3).forEach { place ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFEFF6FF),
                                        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .clickable {
                                                val targetUri = place.uri?.takeIf { it.isNotBlank() }
                                                    ?: "https://www.google.com/maps/search/?api=1&query=${Uri.encode(place.name + " Balasore")}"
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(targetUri))
                                                    )
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "📍 ${place.name}",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF1D4ED8)
                                                )
                                                place.address?.takeIf { it.isNotBlank() }?.let { addr ->
                                                    Text(
                                                        text = addr,
                                                        fontSize = 10.sp,
                                                        color = Color(0xFF1E40AF),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFF2563EB)
                                            ) {
                                                Text(
                                                    text = if (isOdia) "ମ୍ୟାପ୍ ↗" else "Maps ↗",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (isLoading) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର କନସିଅର୍ଜ ଉତ୍ତର ପ୍ରସ୍ତୁତ କରୁଛନ୍ତି..." else "Planning your grounded Balasore response with Gemini...",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Input Row with Voice Dictation & Send
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isOdia) "or-IN" else "en-IN")
                            putExtra(
                                RecognizerIntent.EXTRA_PROMPT,
                                if (isOdia) "ଓଡ଼ିଆ କିମ୍ବା ଇଂରାଜୀରେ ବାଲେଶ୍ୱର ବିଷୟରେ ପଚାରନ୍ତୁ..." else "Speak in Odia or English about Balasore..."
                            )
                        }
                        runCatching { speechLauncher.launch(intent) }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0284C7).copy(alpha = 0.12f))
                        .testTag("ai_concierge_voice_mic_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Voice input in Odia or English",
                        tint = Color(0xFF0284C7)
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = if (isOdia) "ଚାନ୍ଦିପୁର ଜୁଆର, ମନ୍ଦିର, ହାଟ କିମ୍ବା ଟ୍ରେନ୍ ବିଷୟରେ ପଚାରନ୍ତୁ..." else "Ask in Odia or English about tides, temples, haats...",
                            fontSize = 13.sp
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_concierge_input_field"),
                    singleLine = true
                )

                Button(
                    enabled = !isLoading && inputText.isNotBlank(),
                    onClick = {
                        onSendMessage(inputText.trim())
                        inputText = ""
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ai_concierge_send_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            // TAB 1: Sort, Score & Decide (`gemini-decision-1` Calibrated Rubric Engine)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isOdia) {
                        "⚖️ Sort, Score & Decide (gemini-decision-1): ଦ୍ରୁତ ହଁ/ନା ନିଷ୍ପତ୍ତି, ବର୍ଗୀକରଣ ଏବଂ ୦-୧୦୦ ରୁବ୍ରିକ୍ ସ୍କୋରିଂ"
                    } else {
                        "⚖️ Sort, Score & Decide (gemini-decision-1): Fast calibrated Yes/No checks, categorization & 0–100 rubric scoring"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Preset Scenario Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    decisionPresets.forEachIndexed { idx, preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (decisionInput == preset) Color(0xFF0F766E) else Color(0xFFF0FDFA),
                            border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !isDecisionEvaluating) {
                                    decisionInput = preset
                                    coroutineScope.launch {
                                        isDecisionEvaluating = true
                                        decisionResult = GeminiChatService.getInstance().evaluateDecisionRubric(preset)
                                        isDecisionEvaluating = false
                                    }
                                }
                                .testTag("decision_preset_chip_$idx")
                        ) {
                            Text(
                                text = preset,
                                color = if (decisionInput == preset) Color.White else Color(0xFF0F766E),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .width(220.dp)
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Custom Scenario Input + Evaluate Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = decisionInput,
                        onValueChange = { decisionInput = it },
                        placeholder = {
                            Text(
                                text = if (isOdia) "ସିଭିକ୍ ରିପୋର୍ଟ, ଜୁଆର କିମ୍ବା ଖବର ପରିସ୍ଥିତି ଲେଖନ୍ତୁ..." else "Enter civic report, tide safety, or news item to score...",
                                fontSize = 12.5.sp
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("decision_rubric_input"),
                        maxLines = 2
                    )
                    Button(
                        enabled = !isDecisionEvaluating && decisionInput.isNotBlank(),
                        onClick = {
                            coroutineScope.launch {
                                isDecisionEvaluating = true
                                decisionResult = GeminiChatService.getInstance().evaluateDecisionRubric(decisionInput)
                                isDecisionEvaluating = false
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("decision_rubric_evaluate_btn")
                    ) {
                        Text(
                            text = if (isOdia) "ସ୍କୋର କରନ୍ତୁ" else "Score & Decide",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isDecisionEvaluating) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isOdia) "ରୁବ୍ରିକ୍ ସ୍କୋର ଓ ନିଷ୍ପତ୍ତି ଗଣନା ଚାଲିଛି..." else "Running calibrated rubric evaluation...",
                            fontSize = 12.sp
                        )
                    }
                }

                decisionResult?.let { res ->
                    val isYes = res.verdictYesNo == "YES"
                    val verdictColor = if (isYes) Color(0xFF059669) else Color(0xFFDC2626)

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        border = BorderStroke(1.5.dp, verdictColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("decision_rubric_result_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Top Row: Calibrated YES/NO Verdict + Category + Total Score Badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = verdictColor
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isYes) Icons.Default.CheckCircle else Icons.Default.Warning,
                                            contentDescription = res.verdictYesNo,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "${res.verdictYesNo} • ${res.confidencePercent}% CONFIDENCE",
                                            color = Color.White,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF0284C7).copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${res.totalRubricScore} / 100",
                                        color = Color(0xFF0284C7),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // Category Classification Chip
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF0F9FF),
                                border = BorderStroke(1.dp, Color(0xFFBAE6FD))
                            ) {
                                Text(
                                    text = "🏷️ ${if (isOdia) res.categoryLabelOd else res.categoryLabelEn} (${res.categoryCode})",
                                    color = Color(0xFF0369A1),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }

                            // Decision Summary
                            Text(
                                text = if (isOdia) res.decisionSummaryOd else res.decisionSummaryEn,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 18.sp
                            )

                            HorizontalDivider()

                            // 4-Dimension Calibrated Rubric Breakdown
                            Text(
                                text = if (isOdia) "📊 ୪-ସ୍ତରୀୟ ରୁବ୍ରିକ୍ ସ୍କୋର ବିଶ୍ଳେଷଣ" else "📊 4-Dimension Calibrated Rubric Breakdown",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            res.criteria.forEach { criterion ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isOdia) criterion.labelOd else criterion.labelEn,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${criterion.score}/${criterion.maxScore}",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF0F766E)
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (criterion.score.toFloat() / criterion.maxScore.toFloat()).coerceIn(0f, 1f) },
                                        color = Color(0xFF0F766E),
                                        trackColor = Color(0xFFCCFBF1),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                    Text(
                                        text = if (isOdia) criterion.noteOd else criterion.noteEn,
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            HorizontalDivider()

                            // Recommended District Action
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFECFDF5),
                                border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = if (isOdia) "✅ ପରବର୍ତ୍ତୀ ପଦକ୍ଷେପ (Recommended Action)" else "✅ Recommended Balasore Action",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF065F46)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (isOdia) res.recommendedActionOd else res.recommendedActionEn,
                                        fontSize = 12.sp,
                                        color = Color(0xFF047857)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
