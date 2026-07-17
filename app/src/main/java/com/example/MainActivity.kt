package com.example

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.*
import java.util.Locale

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {


    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                // Permission granted
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        
        tts = TextToSpeech(this, this)
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        setContent {
            MyApplicationTheme {
                val viewModel: VoiceAssistantViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsState()
                val message by viewModel.message.collectAsState()
                val responseToSpeak by viewModel.responseToSpeak.collectAsState()

                LaunchedEffect(responseToSpeak) {
                    responseToSpeak?.let { text ->
                        if (isTtsReady) {
                            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "TTS_ID")
                        }
                    }
                }

                VoiceAssistantScreen(
                    uiState = uiState,
                    message = message,
                    onTap = {
                        if (uiState == AppState.IDLE || uiState == AppState.ERROR || uiState == AppState.SPEAKING) {
                            if (uiState == AppState.SPEAKING) {
                                tts?.stop()
                            }
                            startListening(viewModel)
                        }
                    }
                )
            }
        }
        
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                // Just keep state or switch to IDLE if needed
            }
            override fun onError(utteranceId: String?) {}
        })
    }
    
    private fun startListening(viewModel: VoiceAssistantViewModel) {
        viewModel.startListening()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "صحبت کنید...")
        }
        
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                viewModel.onSpeechError("خطای تشخیص صدا: $error")
            }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    viewModel.onSpeechResult(matches[0])
                } else {
                    viewModel.onSpeechError("چیزی متوجه نشدم.")
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        speechRecognizer?.startListening(intent)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("fa", "IR"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale("fa"))
            }
            isTtsReady = true
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        speechRecognizer?.destroy()
        if (tts != null) {
            tts?.stop()
            tts?.shutdown()
        }
    }
}

@Composable
fun VoiceAssistantScreen(
    uiState: AppState,
    message: String,
    onTap: () -> Unit
) {
    val statusText = when(uiState) {
        AppState.IDLE -> "آماده برای شنیدن"
        AppState.LISTENING -> "در حال گوش دادن..."
        AppState.THINKING -> "در حال فکر کردن..."
        AppState.SPEAKING -> "در حال صحبت..."
        AppState.ERROR -> "خطا رخ داد"
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = BackgroundDark,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(SurfaceVariantDark, shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = "منو",
                            tint = PrimaryDark
                        )
                    }
                    Text(
                        text = "گویا",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = OnSurfaceDark
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(SurfaceVariantDark, shape = CircleShape),
                        contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "تنظیمات",
                        tint = PrimaryDark
                    )
                }
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .background(SurfaceDark)
                    .drawBehind {
                        val strokeWidth = 1.dp.toPx()
                        drawLine(
                            color = SurfaceVariantDark,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, 0f),
                            strokeWidth = strokeWidth
                        )
                    },
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(0.6f)) {
                    Icon(Icons.Outlined.Home, contentDescription = "خانه", tint = OnSurfaceDark)
                    Spacer(Modifier.height(4.dp))
                    Text("خانه", fontSize = 12.sp, color = OnSurfaceDark)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .background(SurfaceVariantDark, shape = CircleShape)
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Outlined.RecordVoiceOver, contentDescription = "دستیار", tint = PrimaryDark)
                    Spacer(Modifier.height(4.dp))
                    Text("دستیار", fontSize = 12.sp, color = PrimaryDark, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(0.6f)) {
                    Icon(Icons.Outlined.BookmarkBorder, contentDescription = "ذخیره", tint = OnSurfaceDark)
                    Spacer(Modifier.height(4.dp))
                    Text("ذخیره", fontSize = 12.sp, color = OnSurfaceDark)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .background(SurfaceDark, shape = CircleShape)
                            .border(1.dp, SurfaceVariantDark, CircleShape)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        val dotColor = when(uiState) {
                            AppState.LISTENING -> ErrorDark
                            AppState.THINKING -> PrimaryDark
                            AppState.SPEAKING -> PrimaryDark
                            AppState.ERROR -> ErrorDark
                            else -> OnSurfaceVariantDark
                        }
                        Box(modifier = Modifier
                            .size(8.dp)
                            .background(dotColor, CircleShape))
                        Text(text = statusText, fontSize = 14.sp, color = PrimaryDark, fontWeight = FontWeight.Medium)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(SurfaceDark, shape = RoundedCornerShape(32.dp))
                        .border(1.dp, SurfaceVariantDark, RoundedCornerShape(32.dp))
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "نتیجه آخرین درخواست",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurfaceVariantDark,
                            letterSpacing = 2.sp
                        )
                        Icon(
                            imageVector = Icons.Outlined.VolumeUp,
                            contentDescription = "پخش صدا",
                            tint = PrimaryDark
                        )
                    }
                    
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (message.isEmpty()) "بزن و صحبت کن" else message,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            lineHeight = 32.sp
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                            .drawBehind {
                                val strokeWidth = 1.dp.toPx()
                                drawLine(
                                    color = SurfaceVariantDark,
                                    start = Offset(0f, 0f),
                                    end = Offset(size.width, 0f),
                                    strokeWidth = strokeWidth
                                )
                            }
                            .padding(top = 16.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { }) {
                            Icon(Icons.Outlined.History, contentDescription = "تاریخچه", tint = PrimaryDark, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(4.dp))
                            Text("تاریخچه", fontSize = 10.sp, color = OnSurfaceVariantDark)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { }) {
                            Icon(Icons.Outlined.Share, contentDescription = "ارسال", tint = PrimaryDark, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(4.dp))
                            Text("ارسال", fontSize = 10.sp, color = OnSurfaceVariantDark)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { }) {
                            Icon(Icons.Outlined.CopyAll, contentDescription = "کپی", tint = PrimaryDark, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(4.dp))
                            Text("کپی", fontSize = 10.sp, color = OnSurfaceVariantDark)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .background(PrimaryDark, shape = RoundedCornerShape(40.dp))
                            .clickable(onClick = onTap)
                            .semantics {
                                contentDescription = "دکمه اصلی. وضعیت فعلی: $statusText. برای صحبت کردن دو بار ضربه بزنید."
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = null,
                            tint = OnPrimaryDark,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "برای صحبت ضربه بزنید",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryDark
                    )
                }
            }
        }
    }
}
