package com.example.ui.features.nextgen

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.remote.BalasoreVisionAiService
import com.example.data.remote.CivicGrievanceDraftResult
import com.example.data.remote.OdiaSignboardTranslationResult
import kotlinx.coroutines.launch
import java.util.Locale

private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }.getOrNull()
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

// ============================================================================
// FEATURE 1: AI CIVIC PHOTO & ODIA VOICE GRIEVANCE DRAFTER
// ============================================================================

@Composable
fun AiCivicGrievanceDrafterSheet(
    language: AppLanguage,
    onSaveToCivicEye: (title: String, category: String, ward: String, description: String, urgency: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val visionAi = remember { BalasoreVisionAiService.getInstance() }

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var voiceOrTextNotes by remember { mutableStateOf("") }
    var wardHint by remember { mutableStateOf("Ward 14 - OT Road / Phandi Chhak") }
    var isGenerating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var draftResult by remember { mutableStateOf<CivicGrievanceDraftResult?>(null) }
    var savedToCivicEye by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedBitmap = decodeBitmapFromUri(context, uri)
            errorMessage = null
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                voiceOrTextNotes = if (voiceOrTextNotes.isBlank()) spoken else "$voiceOrTextNotes. $spoken"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("ai_civic_grievance_drafter_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "AI ନାଗରିକ ଅଭିଯୋଗ ଓ ଓଡ଼ିଆ ଭଏସ୍ ଡ୍ରାଫ୍ଟର୍" else "AI Civic Photo & Odia Voice Drafter",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ଫଟୋ ଓ ଭଏସ୍ ରୁ Civic Eye / ଜନଶୁଣାଣି ଦରଖାସ୍ତ ପ୍ରସ୍ତୁତ କରନ୍ତୁ" else "Gemini Vision drafts formal Odia + English Janashunani & Civic Eye petitions",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("ai_grievance_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Photo Picker (Zero-permission Android Photo Picker) + Voice Input Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("ai_grievance_pick_photo_btn")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isOdia) "ଫଟୋ ବାଛନ୍ତୁ" else "Pick Defect Photo", fontSize = 12.5.sp)
            }

            OutlinedButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isOdia) "or-IN" else "en-IN")
                        putExtra(
                            RecognizerIntent.EXTRA_PROMPT,
                            if (isOdia) "ଆପଣଙ୍କ ସମସ୍ୟା କୁହନ୍ତୁ..." else "Speak your civic issue in Odia or English..."
                        )
                    }
                    runCatching { voiceLauncher.launch(intent) }.onFailure {
                        Toast.makeText(context, "Voice input unavailable on this device", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("ai_grievance_voice_btn")
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isOdia) "ଭଏସ୍ ରେ କୁହନ୍ତୁ" else "Odia/EN Voice", fontSize = 12.5.sp)
            }
        }

        selectedBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Selected civic defect photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        }

        OutlinedTextField(
            value = wardHint,
            onValueChange = { wardHint = it },
            label = { Text(if (isOdia) "ୱାର୍ଡ / ସ୍ଥାନ" else "Ward / Block / Landmark") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_grievance_ward_input")
        )

        OutlinedTextField(
            value = voiceOrTextNotes,
            onValueChange = { voiceOrTextNotes = it },
            label = { Text(if (isOdia) "ସମସ୍ୟା ବିବରଣୀ (ଓଡ଼ିଆ ବା ଇଂରାଜୀ)" else "Issue Description (Odia or English)") },
            placeholder = { Text("e.g., Waterlogged drain overflowing near Phandi Chhak...") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_grievance_notes_input")
        )

        Button(
            onClick = {
                isGenerating = true
                errorMessage = null
                savedToCivicEye = false
                scope.launch {
                    val result = visionAi.draftCivicGrievance(selectedBitmap, voiceOrTextNotes, wardHint)
                    isGenerating = false
                    result.onSuccess { draftResult = it }
                        .onFailure { errorMessage = it.localizedMessage ?: "Failed to draft petition" }
                }
            },
            enabled = !isGenerating,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("ai_grievance_generate_btn")
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isOdia) "AI ଦରଖାସ୍ତ ପ୍ରସ୍ତୁତ କରୁଛି..." else "Analyzing Photo & Drafting...")
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isOdia) "AI ଦରଖାସ୍ତ ପ୍ରସ୍ତୁତ କରନ୍ତୁ" else "Draft Formal Bilingual Petition")
            }
        }

        errorMessage?.let { err ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        draftResult?.let { draft ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${draft.category} • ${draft.severity}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = draft.recommendedDepartment,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(draft.issueTitle, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text("Ward: ${draft.suggestedWard}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Text("Odia Petition (ଓଡ଼ିଆ ଦରଖାସ୍ତ)", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Text(draft.formalOdiaPetition, fontSize = 13.sp, lineHeight = 18.sp)

                    Text("English Petition", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Text(draft.formalEnglishPetition, fontSize = 12.5.sp, lineHeight = 18.sp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val combined = "${draft.issueTitle}\n\n${draft.formalOdiaPetition}\n\n${draft.formalEnglishPetition}"
                                copyToClipboard(context, "Civic Petition", combined)
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy", fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                onSaveToCivicEye(
                                    draft.issueTitle,
                                    draft.category,
                                    draft.suggestedWard,
                                    "${draft.formalEnglishPetition}\n\n[Odia]\n${draft.formalOdiaPetition}",
                                    draft.severity
                                )
                                savedToCivicEye = true
                                Toast.makeText(context, "Saved draft to Civic Eye!", Toast.LENGTH_SHORT).show()
                            },
                            enabled = !savedToCivicEye,
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_grievance_save_civic_eye_btn")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (savedToCivicEye) "Saved ✓" else "Save to Civic Eye", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// FEATURE 3: AI ODIA SIGNBOARD, MENU & TEMPLE INSCRIPTION TRANSLATOR
// ============================================================================

@Composable
fun AiOdiaSignboardTranslatorSheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val visionAi = remember { BalasoreVisionAiService.getInstance() }

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var manualText by remember { mutableStateOf("") }
    var isTranslating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var translation by remember { mutableStateOf<OdiaSignboardTranslationResult?>(null) }
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val res = engine?.setLanguage(Locale.forLanguageTag("en-IN"))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine?.setLanguage(Locale.US)
                }
            }
        }
        ttsEngine = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedBitmap = decodeBitmapFromUri(context, uri)
            errorMessage = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("ai_odia_signboard_translator_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "AI ଓଡ଼ିଆ ସାଇନବୋର୍ଡ ଓ ମନ୍ଦିର ଶିଳାଲେଖ ଅନୁବାଦକ" else "AI Odia Signboard & Temple Translator",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ବସ୍ ବୋର୍ଡ, ମନ୍ଦିର ଶିଳାଲେଖ ବା ମେନୁ ଫଟୋ ରୁ ତୁରନ୍ତ ଅନୁବାଦ" else "Translate Odia bus boards, temple plaques & market menus with phonetic voice guide",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("ai_signboard_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        OutlinedButton(
            onClick = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("ai_signboard_pick_photo_btn")
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isOdia) "ସାଇନବୋର୍ଡ / ମେନୁ ଫଟୋ ବାଛନ୍ତୁ" else "Select Signboard, Bus Board or Plaque Photo")
        }

        selectedBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Selected Odia signboard image",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        }

        OutlinedTextField(
            value = manualText,
            onValueChange = { manualText = it },
            label = { Text(if (isOdia) "କିମ୍ବା ଓଡ଼ିଆ ପାଠ୍ୟ ଲେଖନ୍ତୁ (ଇଚ୍ଛାଧୀନ)" else "Or type / paste Odia signboard text (Optional)") },
            placeholder = { Text("e.g., ବାଲେଶ୍ୱର - ଚାନ୍ଦିପୁର OSRTC ବସ୍ / କ୍ଷୀରଚୋରା ଗୋପୀନାଥ") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_signboard_text_input")
        )

        Button(
            onClick = {
                isTranslating = true
                errorMessage = null
                scope.launch {
                    val res = visionAi.translateOdiaSignboard(selectedBitmap, manualText)
                    isTranslating = false
                    res.onSuccess { translation = it }
                        .onFailure { errorMessage = it.localizedMessage ?: "Translation failed" }
                }
            },
            enabled = !isTranslating,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("ai_signboard_translate_btn")
        ) {
            if (isTranslating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isOdia) "ଅନୁବାଦ ହେଉଛି..." else "Translating Odia Script...")
            } else {
                Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isOdia) "ଅନୁବାଦ ଓ ଉଚ୍ଚାରଣ ଦେଖନ୍ତୁ" else "Translate & Phonetic Guide")
            }
        }

        errorMessage?.let { err ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        translation?.let { item ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = item.sourceType,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    Text("Detected Script", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(item.detectedScriptText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

                    Text("English Translation", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(item.englishTranslation, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

                    Text("Phonetic Pronunciation", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(item.phoneticPronunciation, fontSize = 13.sp)

                    if (item.odiaSummary.isNotBlank()) {
                        Text("ଓଡ଼ିଆ ସାରାଂଶ", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(item.odiaSummary, fontSize = 13.sp)
                    }

                    if (item.localContextTip.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "Local Tip: ${item.localContextTip}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val tts = ttsEngine ?: return@Button
                                if (isSpeaking) {
                                    tts.stop()
                                    isSpeaking = false
                                } else {
                                    val speech = "${item.englishTranslation}. Phonetic guide: ${item.phoneticPronunciation}"
                                    tts.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "signboard_tts")
                                    isSpeaking = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSpeaking) "Stop Audio" else "Speak Guide", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Baleshwar 360 Translation:\n${item.detectedScriptText}\n-> ${item.englishTranslation}\n(${item.phoneticPronunciation})"
                                    )
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Translation"))
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
