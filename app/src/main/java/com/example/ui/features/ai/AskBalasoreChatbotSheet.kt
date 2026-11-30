package com.example.ui.features.ai

import android.app.Activity
import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.remote.ChatMessage
import com.example.data.remote.ChatRolePersona
import com.example.data.remote.ChatRolePersonas
import com.example.data.remote.GeminiChatModel
import com.example.data.remote.MessageSender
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
    val isOdia = language == AppLanguage.ODIA
    var inputText by remember { mutableStateOf("") }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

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
                inputText = spoken
                onSendMessage(spoken)
                inputText = ""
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
                        text = if (isOdia) "Firebase AI Logic (Gemini) • ଓଡ଼ିଆ ଓ ଇଂରାଜୀ ଭଏସ୍ ଗାଇଡ୍" else "Powered by Firebase AI Logic (Gemini) • Bilingual Odia + English TTS",
                        fontSize = 11.5.sp,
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

        // Model selector pills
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
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                            text = if (isOdia) "ବାଲେଶ୍ୱର କନସିଅର୍ଜ ଉତ୍ତର ପ୍ରସ୍ତୁତ କରୁଛନ୍ତି..." else "Planning your Balasore response with Gemini...",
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
    }
}
