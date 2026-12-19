package com.myanmar.voiceai

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.telephony.PhoneNumberUtils
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var txtStatus: TextView
    private lateinit var txtStatusDetail: TextView
    private lateinit var txtLog: TextView
    private lateinit var txtKeyStatus: TextView
    private lateinit var txtAccessibilityStatus: TextView
    private lateinit var txtPermissionStatus: TextView
    private lateinit var edtApiKey: TextInputEditText
    private lateinit var btnSpeak: MaterialButton
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var speechProviderPackage: String? = null
    private var isProcessing = false
    private var pendingTorchState: Boolean? = null
    private val commandExecutor = Executors.newSingleThreadExecutor()
    private val history = mutableListOf<String>()

    private val speechPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) launchSpeechRecognition() else {
            setStatus("Microphone ခွင့်ပြုချက် မရပါ", "အသံအမိန့်ပေးရန် Microphone ခွင့်ပြုချက် လိုအပ်ပါတယ်။")
        }
    }

    private val googleSpeechActivityLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (isFinishing || isDestroyed) return@registerForActivityResult
        val transcript = if (result.resultCode == RESULT_OK) {
            result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
        } else {
            ""
        }
        btnSpeak.isEnabled = true
        btnSpeak.text = "အသံနဲ့ စတင်ပြောရန်"
        if (transcript.isNotBlank()) {
            handleSpokenCommand(transcript)
        } else {
            setStatus("အသံကို မရရှိပါ", "ခွင့်ပြုချက်တောင်းလာလျှင် Allow လုပ်ပြီး မြန်မာလို ပြောပါ။")
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val requestedState = pendingTorchState
        pendingTorchState = null
        if (granted && requestedState != null) {
            toggleFlashlightNow(requestedState)
        } else if (!granted) {
            setStatus("Camera ခွင့်ပြုချက် မရပါ", "ဓာတ်မီးကို ဖွင့်ရန် Camera ခွင့်ပြုချက်ကို ခွင့်ပြုပါ။ ဓာတ်ပုံ မရိုက်ပါ။")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtStatus = findViewById(R.id.txtStatus)
        txtStatusDetail = findViewById(R.id.txtStatusDetail)
        txtLog = findViewById(R.id.txtLog)
        txtKeyStatus = findViewById(R.id.txtKeyStatus)
        txtAccessibilityStatus = findViewById(R.id.txtAccessibilityStatus)
        txtPermissionStatus = findViewById(R.id.txtPermissionStatus)
        edtApiKey = findViewById(R.id.edtApiKey)
        btnSpeak = findViewById(R.id.btnSpeak)
        tts = TextToSpeech(this, this)

        findViewById<MaterialButton>(R.id.btnSaveKey).setOnClickListener { saveApiKey() }
        findViewById<MaterialButton>(R.id.btnClearKey).setOnClickListener { confirmClearApiKey() }
        findViewById<MaterialButton>(R.id.btnAccessibility).setOnClickListener { openAccessibilitySettings() }
        findViewById<MaterialButton>(R.id.btnAppSettings).setOnClickListener { openAppSettings() }
        btnSpeak.setOnClickListener { startVoiceInput() }

        refreshKeyStatus()
        refreshAccessibilityStatus()
        refreshPermissionStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::txtAccessibilityStatus.isInitialized) refreshAccessibilityStatus()
        if (::txtPermissionStatus.isInitialized) refreshPermissionStatus()
        if (::txtKeyStatus.isInitialized) refreshKeyStatus()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val burmese = Locale("my", "MM")
            if ((tts?.isLanguageAvailable(burmese) ?: TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE) {
                tts?.language = burmese
            }
        }
    }

    override fun onDestroy() {
        commandExecutor.shutdownNow()
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    private fun saveApiKey() {
        val key = edtApiKey.text?.toString()?.trim().orEmpty()
        if (key.length !in 20..256 || key.any { it.isWhitespace() }) {
            setStatus("API key ကို စစ်ဆေးပါ", "Google AI Studio မှ ရသော key အပြည့်အစုံကို ထည့်ပါ။")
            return
        }
        runCatching { SecureKeyStore.save(this, key) }
            .onSuccess {
                edtApiKey.text?.clear()
                refreshKeyStatus()
                setStatus("API key သိမ်းပြီးပါပြီ", "Key ကို ဒီဖုန်းရဲ့ Android Keystore ဖြင့် encrypt လုပ်ထားပါတယ်။")
            }
            .onFailure {
                setStatus("API key သိမ်းမရပါ", "ဖုန်းရဲ့ လုံခြုံသော key storage ကို မရနိုင်ပါ။")
            }
    }

    private fun confirmClearApiKey() {
        AlertDialog.Builder(this)
            .setTitle("Gemini API key ဖျက်မလား?")
            .setMessage("ဒီဖုန်းထဲမှာ encrypt လုပ်ပြီးသိမ်းထားတဲ့ key ကို ဖျက်ပါမယ်။")
            .setPositiveButton("ဖျက်မည်") { _, _ ->
                SecureKeyStore.clear(this)
                edtApiKey.text?.clear()
                refreshKeyStatus()
                setStatus("API key ဖျက်ပြီးပါပြီ", "အခြေခံအမိန့်များကို key မလိုဘဲ ဆက်သုံးနိုင်ပါတယ်။")
            }
            .setNegativeButton("မဖျက်တော့ပါ", null)
            .show()
    }

    private fun startVoiceInput() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            launchSpeechRecognition()
        } else {
            speechPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun launchSpeechRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            if (launchGoogleSpeechActivity()) return
            setStatus("အသံမှတ်မိစနစ် မတွေ့ပါ", "ဖုန်းထဲမှာ အသုံးပြုနိုင်တဲ့ speech engine မရှိပါ။")
            showSpeechProviderSettingsDialog(null)
            return
        }

        val recognizer = createPreferredSpeechRecognizer()
        if (recognizer == null) {
            if (launchGoogleSpeechActivity()) return
            setStatus("အသံမှတ်မိစနစ် မဖွင့်နိုင်ပါ", "Speech engine ကို ဖုန်း Settings ထဲမှာ စစ်ဆေးပါ။")
            showSpeechProviderSettingsDialog(null)
            return
        }

        speechRecognizer = recognizer
        btnSpeak.isEnabled = false
        btnSpeak.text = "နားထောင်နေသည်…"
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                setStatus("နားထောင်နေပါတယ်", "မြန်မာလို အမိန့်ပြောပါ။")
            }

            override fun onBeginningOfSpeech() {
                setStatus("နားထောင်နေပါတယ်", "စကားပြောပြီးသွားရင် အလိုအလျောက် စစ်ဆေးပါမယ်။")
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                setStatus("အသံကို စစ်ဆေးနေပါတယ်", "ခဏစောင့်ပါ။")
            }

            override fun onError(error: Int) {
                if (isFinishing || isDestroyed) return
                val failedProvider = speechProviderPackage
                releaseSpeechRecognizer()
                btnSpeak.isEnabled = true
                btnSpeak.text = "အသံနဲ့ စတင်ပြောရန်"
                val transientRecognitionError = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                    error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS
                if (!transientRecognitionError && launchGoogleSpeechActivity()) return

                setStatus("အသံ engine အဆင်မပြေပါ", speechErrorMessage(error))
                if (!transientRecognitionError) showSpeechProviderSettingsDialog(failedProvider)
            }

            override fun onResults(results: Bundle?) {
                if (isFinishing || isDestroyed) return
                val transcript = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                releaseSpeechRecognizer()
                btnSpeak.isEnabled = true
                btnSpeak.text = "အသံနဲ့ စတင်ပြောရန်"
                if (transcript.isBlank()) {
                    setStatus("အသံကို မမှတ်မိလိုက်ပါ", "အသံခလုတ်ကို ထပ်နှိပ်ပြီး ပြောပါ။")
                } else {
                    handleSpokenCommand(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "my-MM")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "my-MM")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                val failedProvider = speechProviderPackage
                releaseSpeechRecognizer()
                btnSpeak.isEnabled = true
                btnSpeak.text = "အသံနဲ့ စတင်ပြောရန်"
                if (!launchGoogleSpeechActivity()) {
                    setStatus("အသံမှတ်မိစနစ် မစတင်နိုင်ပါ", "အသံ engine ခွင့်ပြုချက်နဲ့ အင်တာနက်ချိတ်ဆက်မှုကို စစ်ပါ။")
                    showSpeechProviderSettingsDialog(failedProvider)
                }
            }
    }

    private fun createPreferredSpeechRecognizer(): SpeechRecognizer? {
        val recognitionIntent = Intent(RecognitionService.SERVICE_INTERFACE)
        val services = runCatching {
            packageManager.queryIntentServices(recognitionIntent, 0)
        }.getOrDefault(emptyList())
        val googleService = services.firstOrNull {
            it.serviceInfo.packageName == GOOGLE_SPEECH_PACKAGE
        }?.serviceInfo

        if (googleService != null) {
            val component = ComponentName(googleService.packageName, googleService.name)
            val googleRecognizer = runCatching {
                SpeechRecognizer.createSpeechRecognizer(this, component)
            }.getOrNull()
            if (googleRecognizer != null) {
                speechProviderPackage = googleService.packageName
                return googleRecognizer
            }
        }

        speechProviderPackage = null
        return runCatching { SpeechRecognizer.createSpeechRecognizer(this) }.getOrNull()
    }

    private fun launchGoogleSpeechActivity(): Boolean {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            setPackage(GOOGLE_SPEECH_PACKAGE)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "my-MM")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "my-MM")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "ဘာလုပ်ပေးရမလဲ မြန်မာလို ပြောပါ")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        val activityAvailable = runCatching {
            packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
        }.getOrDefault(false)
        if (!activityAvailable) return false

        val launched = runCatching {
            googleSpeechActivityLauncher.launch(intent)
            true
        }.getOrDefault(false)
        if (launched) {
            setStatus("Google voice input ကို ဖွင့်နေပါတယ်", "ခွင့်ပြုချက်တောင်းလာလျှင် Allow လုပ်ပြီး မြန်မာလို ပြောပါ။")
        }
        return launched
    }

    private fun releaseSpeechRecognizer() {
        val recognizer = speechRecognizer
        speechRecognizer = null
        recognizer?.destroy()
    }

    private fun speechErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "App ရဲ့ Microphone ခွင့်ပြုချက်ရှိပေမယ့် voice engine က အသံကို အသုံးပြုခွင့်မရပါ။ Engine ဆက်တင်ကို စစ်ပါ။"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Speech engine ချိတ်ဆက်မှု မအောင်မြင်ပါ။ အင်တာနက်ကို စစ်ပါ၊ သို့မဟုတ် voice engine ဆက်တင်ကို ဖွင့်ပါ။"
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "အသံကို မမှတ်မိလိုက်ပါ။ ထပ်ကြိုးစားပါ။"
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "ဒီ voice engine မှာ မြန်မာဘာသာ မရနိုင်ပါ။ မြန်မာဘာသာကို ပံ့ပိုးတဲ့ engine ကို ရွေးပါ။"
        else -> "Speech service က error ($error) ပြန်ပို့ပါတယ်။ Voice engine ဆက်တင်ကို စစ်ပါ။"
    }

    private fun showSpeechProviderSettingsDialog(providerPackage: String?) {
        val dialog = AlertDialog.Builder(this)
            .setTitle("Voice engine ကို စစ်ဆေးပါ")
            .setMessage(
                "ဒီဖုန်းရဲ့ speech engine က Microphone ခွင့်ပြုချက်လိုနေတာ သို့မဟုတ် ဝန်ဆောင်မှုမရတာ ဖြစ်နိုင်ပါတယ်။ Google speech service ရှိရင် အဲဒါကို ဦးစားပေးသုံးပြီး၊ မရရင် ဖုန်းရဲ့ ရွေးထားတဲ့ engine ကို သုံးပါတယ်။",
            )
            .setNegativeButton("နောက်မှ", null)

        if (!providerPackage.isNullOrBlank()) {
            dialog.setPositiveButton("Engine app ခွင့်ပြုချက်များ") { _, _ ->
                openSpeechProviderSettings(providerPackage)
            }
            dialog.setNeutralButton("Voice engine ပြောင်းရန်") { _, _ ->
                openVoiceInputSettings()
            }
        } else {
            dialog.setPositiveButton("Voice engine ဆက်တင်ဖွင့်ရန်") { _, _ ->
                openVoiceInputSettings()
            }
        }
        dialog.show()
    }

    private fun openSpeechProviderSettings(providerPackage: String) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", providerPackage, null),
        )
        runCatching { startActivity(intent) }
            .onFailure {
                setStatus("Voice engine ဆက်တင် မဖွင့်နိုင်ပါ", "Android Settings ထဲက app permission ကို စစ်ပါ။")
            }
    }

    private fun openVoiceInputSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
            .onFailure {
                setStatus("Voice engine ဆက်တင် မဖွင့်နိုင်ပါ", "ဖုန်း Settings ထဲက Voice input ကို ကိုယ်တိုင်ရွေးပါ။")
            }
    }

    private fun handleSpokenCommand(heard: String) {
        if (isProcessing) return
        isProcessing = true
        btnSpeak.isEnabled = false
        btnSpeak.text = "အမိန့်ကို စစ်ဆေးနေသည်…"
        setStatus("ခဏစောင့်ပါ", "အမိန့်ကို စစ်ဆေးနေပါတယ်။")

        commandExecutor.execute {
            val outcome = try {
                val localCommand = LocalCommandParser.parse(heard)
                if (localCommand != null) {
                    CommandOutcome(localCommand)
                } else {
                    val apiKey = SecureKeyStore.read(this)
                    if (apiKey.isBlank()) {
                        CommandOutcome(
                            AiCommand(
                                "unknown",
                                reply = "ဒီအမိန့်ကို အခြေခံစနစ်က နားမလည်ပါ။ သဘာဝကျတဲ့ အမိန့်များအတွက် Gemini API key ထည့်ပါ။",
                            ),
                        )
                    } else {
                        CommandOutcome(GeminiClient.interpretCommand(apiKey, heard))
                    }
                }
            } catch (error: Exception) {
                CommandOutcome(
                    command = AiCommand("unknown", reply = "အမိန့်ကို မလုပ်ဆောင်နိုင်ပါ။"),
                    errorMessage = when (error) {
                        is SocketTimeoutException -> "AI တုံ့ပြန်မှု နောက်ကျနေပါတယ်။"
                        is IOException -> "Gemini API key၊ model သို့မဟုတ် အင်တာနက်ချိတ်ဆက်မှုကို စစ်ပါ။"
                        else -> "အမိန့်ကို စစ်ဆေးရာမှာ အမှားဖြစ်ပါတယ်။"
                    },
                )
            }

            runOnUiThread {
                isProcessing = false
                btnSpeak.isEnabled = true
                btnSpeak.text = "အသံနဲ့ စတင်ပြောရန်"
                if (isFinishing || isDestroyed) return@runOnUiThread
                outcome.errorMessage?.let { errorMessage ->
                    setStatus("AI ချိတ်ဆက်မှု အဆင်မပြေပါ", errorMessage)
                    return@runOnUiThread
                }
                handleInterpretedCommand(outcome.command, heard)
            }
        }
    }

    private fun handleInterpretedCommand(command: AiCommand, spokenText: String) {
        when (command.action) {
            "unsupported" -> {
                setStatus("ဒီအမိန့်ကို မလုပ်ဆောင်ပါ", command.reply)
                addHistory("လုံခြုံရေးအတွက် ပယ်ချခဲ့သည်။")
                speak(command.reply)
            }

            "unknown" -> {
                setStatus("အမိန့်ကို နားမလည်လိုက်ပါ", command.reply)
                addHistory("အမိန့်ကို နားမလည်ခဲ့ပါ။")
                speak(command.reply)
            }

            else -> if (requiresConfirmation(command, spokenText)) {
                showConfirmation(command)
            } else {
                executeCommand(command)
            }
        }
    }

    private fun requiresConfirmation(command: AiCommand, spokenText: String): Boolean {
        if (command.action == "send_sms" || command.action == "set_alarm") return true
        val sensitiveAppWords = listOf("kpay", "kbzpay", "wavepay", "ayapay", "cbpay", "bank", "ဘဏ်")
        if (command.action == "open_app" && containsAny(command.target.lowercase(), sensitiveAppWords)) return true
        val sensitiveWords = listOf("ငွေလွှဲ", "ပိုက်ဆံ", "transfer", "ဖျက်", "delete", "ဝယ်ပေး", "payment")
        return containsAny(spokenText.lowercase(), sensitiveWords)
    }

    private fun showConfirmation(command: AiCommand) {
        val message = if (command.action == "send_sms") {
            "နံပါတ်: ${command.target}\n\nစာသား: ${command.extra}\n\nဆက်လုပ်ပါက SMS ရေးရန် app ကိုသာ ဖွင့်မည်။ အလိုအလျောက် ပို့မည်မဟုတ်ပါ။"
        } else {
            "${command.reply}\n\nဆက်လုပ်ရန် အတည်ပြုပါ။"
        }
        AlertDialog.Builder(this)
            .setTitle("အရင်အတည်ပြုပါ")
            .setMessage(message)
            .setPositiveButton(if (command.action == "send_sms") "SMS ရေးရန်ဖွင့်မည်" else "ဆက်လုပ်မည်") { _, _ ->
                executeCommand(command)
            }
            .setNegativeButton("မလုပ်တော့ပါ") { _, _ ->
                setStatus("မလုပ်တော့ပါ", "အမိန့်ကို ပယ်ဖျက်လိုက်ပါတယ်။")
            }
            .show()
    }

    private fun executeCommand(command: AiCommand) {
        speak(command.reply)
        when (command.action) {
            "open_app" -> openAppByName(command.target)
            "youtube_search" -> openExternalUrl(
                "https://www.youtube.com/results?search_query=${Uri.encode(command.target)}",
                "YouTube ကို မဖွင့်နိုင်ပါ။",
            )
            "open_maps" -> openMaps(command.target)
            "set_alarm" -> setAlarm(command.target, command.extra)
            "media_volume" -> setMediaVolume(command.target)
            "flashlight" -> requestFlashlight(command.target.equals("on", ignoreCase = true))
            "home" -> performGlobalNavigation(home = true)
            "back" -> performGlobalNavigation(home = false)
            "send_sms" -> openSmsComposer(command.target, command.extra)
            else -> setStatus("ဒီအမိန့်ကို မလုပ်ဆောင်ပါ", "လုပ်ဆောင်နိုင်တဲ့အမိန့်ကိုသာ ပြောပါ။")
        }
    }

    private fun openAppByName(query: String) {
        val queryVariants = appNameVariants(query)
        if (queryVariants.none { it.isNotBlank() }) {
            setStatus("App နာမည်ကို နားမလည်ပါ", "ဖွင့်လိုတဲ့ app နာမည်ကို ပြောပါ။")
            return
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
        val match = apps.firstOrNull {
            normalizeAppName(it.loadLabel(packageManager).toString()) in queryVariants
        } ?: apps.firstOrNull { app ->
            val label = normalizeAppName(app.loadLabel(packageManager).toString())
            queryVariants.any { variant -> label.contains(variant) }
        }

        val launchIntent = match?.let { packageManager.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (launchIntent == null) {
            setStatus("App ကို မတွေ့ပါ", "ဖုန်းထဲမှာ $query app မရှိနိုင်ပါ။")
            addHistory("$query app ကို မတွေ့ပါ။")
            return
        }
        runCatching { startActivity(launchIntent) }
            .onSuccess {
                setStatus("App ဖွင့်လိုက်ပါပြီ", "$query ကို ဖွင့်လိုက်ပါတယ်။")
                addHistory("App တစ်ခု ဖွင့်ခဲ့သည်။")
            }
            .onFailure { setStatus("App ကို မဖွင့်နိုင်ပါ", "ဖုန်းဆက်တင်များကို စစ်ဆေးပါ။") }
    }

    private fun openMaps(query: String) {
        val encoded = Uri.encode(query)
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
        runCatching { startActivity(geoIntent) }
            .onSuccess {
                setStatus("Maps မှာ ရှာနေပါတယ်", "ရှာဖွေမှုကို Maps app ထဲမှာ ပြထားပါတယ်။")
                addHistory("Maps ရှာဖွေမှု ဖွင့်ခဲ့သည်။")
            }
            .onFailure {
                openExternalUrl(
                    "https://www.google.com/maps/search/?api=1&query=$encoded",
                    "Maps ကို မဖွင့်နိုင်ပါ။",
                )
            }
    }

    private fun openExternalUrl(url: String, errorText: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onSuccess {
                setStatus("ရှာဖွေမှုကို ဖွင့်လိုက်ပါပြီ", "ရလဒ်ကို သက်ဆိုင်ရာ app သို့မဟုတ် browser မှာ ကြည့်ပါ။")
                addHistory("ရှာဖွေမှု ဖွင့်ခဲ့သည်။")
            }
            .onFailure { setStatus("မဖွင့်နိုင်ပါ", errorText) }
    }

    private fun setAlarm(timeText: String, label: String) {
        val parts = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$").matchEntire(timeText)
        if (parts == null) {
            setStatus("Alarm အချိန် မမှန်ပါ", "ဥပမာ — မနက် ၆ နာရီခွဲ လို့ ပြောပါ။")
            return
        }
        val hour = parts.groupValues[1].toInt()
        val minute = parts.groupValues[2].toInt()
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "အသံအကူ alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        runCatching { startActivity(intent) }
            .onSuccess {
                setStatus("Clock app ကို ဖွင့်လိုက်ပါပြီ", "Alarm ကို စစ်ပြီး Clock app ထဲမှာ အတည်ပြုသိမ်းပါ။")
                addHistory("Alarm သတ်မှတ်ရန် Clock app ဖွင့်ခဲ့သည်။")
            }
            .onFailure { setStatus("Alarm မသတ်မှတ်နိုင်ပါ", "ဖုန်းရဲ့ Clock app ကို စစ်ဆေးပါ။") }
    }

    private fun setMediaVolume(value: String) {
        runCatching {
            val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            val percent = when {
                value.startsWith("+") -> (current * 100 / max + (value.drop(1).toIntOrNull() ?: 10)).coerceIn(0, 100)
                value.startsWith("-") -> (current * 100 / max - (value.drop(1).toIntOrNull() ?: 10)).coerceIn(0, 100)
                else -> (value.toIntOrNull() ?: 50).coerceIn(0, 100)
            }
            val level = (max * percent / 100f).roundToInt().coerceIn(0, max)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, AudioManager.FLAG_SHOW_UI)
            percent
        }.onSuccess { percent ->
            setStatus("အသံကို ပြောင်းလိုက်ပါပြီ", "Media volume ကို $percent% ခန့်ထားပါတယ်။")
            addHistory("Media volume ပြောင်းခဲ့သည်။")
        }.onFailure {
            setStatus("အသံကို မပြောင်းနိုင်ပါ", "ဖုန်းရဲ့ အသံဆက်တင် သို့မဟုတ် Do Not Disturb ကို စစ်ပါ။")
        }
    }

    private fun requestFlashlight(turnOn: Boolean) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            toggleFlashlightNow(turnOn)
        } else {
            pendingTorchState = turnOn
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun toggleFlashlightNow(turnOn: Boolean) {
        runCatching {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val flashCamera = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: throw IllegalStateException("Flashlight is not available")
            cameraManager.setTorchMode(flashCamera, turnOn)
        }.onSuccess {
            val state = if (turnOn) "ဖွင့်" else "ပိတ်"
            setStatus("ဓာတ်မီး $state လိုက်ပါပြီ", "Camera ကို အသုံးပြုပြီး ဓာတ်မီးကိုသာ ထိန်းချုပ်ပါတယ်။")
            addHistory("ဓာတ်မီး $state ခဲ့သည်။")
        }.onFailure {
            setStatus("ဓာတ်မီးကို မထိန်းချုပ်နိုင်ပါ", "ဖုန်းမှာ flash မရှိခြင်း သို့မဟုတ် camera ကို အခြား app သုံးနေခြင်း ဖြစ်နိုင်ပါတယ်။")
        }
    }

    private fun performGlobalNavigation(home: Boolean) {
        val service = VoiceAgentAccessibilityService.instance
        val succeeded = if (service == null) false else if (home) service.goHome() else service.goBack()
        if (succeeded) {
            setStatus(if (home) "Home ပြန်သွားပါပြီ" else "နောက်ပြန်သွားပါပြီ", "")
            addHistory(if (home) "Home သို့ ပြန်သွားခဲ့သည်။" else "Back လုပ်ခဲ့သည်။")
        } else {
            setStatus("Accessibility ကို ဖွင့်ပါ", "Home / Back အမိန့်အတွက် အပေါ်က Accessibility ဆက်တင်ကို ဖွင့်ပေးပါ။")
        }
    }

    private fun openSmsComposer(phoneNumber: String, message: String) {
        val normalizedPhone = PhoneNumberUtils.normalizeNumber(phoneNumber).ifBlank { phoneNumber }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", normalizedPhone, null)).apply {
            putExtra("sms_body", message)
        }
        runCatching { startActivity(intent) }
            .onSuccess {
                setStatus("SMS ရေးရန် app ဖွင့်လိုက်ပါပြီ", "စာကို ပြန်စစ်ပြီး ပို့မယ်ဆိုရင် သင်ကိုယ်တိုင် Send ကိုနှိပ်ပါ။")
                addHistory("SMS ရေးရန် app ဖွင့်ခဲ့သည်။ စာသားကို မသိမ်းထားပါ။")
            }
            .onFailure { setStatus("SMS app ကို မဖွင့်နိုင်ပါ", "ဖုန်းမှာ SMS app တစ်ခုရှိကြောင်း စစ်ပါ။") }
    }

    private fun speak(text: String) {
        val engine = tts ?: return
        val language = Locale("my", "MM")
        if (engine.isLanguageAvailable(language) >= TextToSpeech.LANG_AVAILABLE) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "voice_assistant_reply")
        }
    }

    private fun refreshKeyStatus() {
        txtKeyStatus.text = if (SecureKeyStore.hasKey(this)) {
            "API key: ဒီဖုန်းမှာ encrypt လုပ်ပြီး သိမ်းထားသည်"
        } else {
            "API key: မထည့်ရသေးပါ — အခြေခံ command များတော့ အသုံးပြုနိုင်သည်"
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        runCatching { startActivity(intent) }
            .onFailure { setStatus("App ဆက်တင် မဖွင့်နိုင်ပါ", "ဖုန်း Settings ထဲမှာ အသံအကူ app ကို ရှာပါ။") }
    }

    private fun openAccessibilitySettings() {
        runCatching { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            .onFailure {
                setStatus("Accessibility ဆက်တင် မဖွင့်နိုင်ပါ", "ဖုန်း Settings ထဲက Accessibility ကို ကိုယ်တိုင်ဖွင့်ပါ။")
            }
    }

    private fun refreshPermissionStatus() {
        val microphoneGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val cameraGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        val microphoneText = if (microphoneGranted) "ဖွင့်ထား" else "မဖွင့်ရသေး"
        val cameraText = if (cameraGranted) "ဖွင့်ထား" else "မဖွင့်ရသေး"
        txtPermissionStatus.text = "Microphone: $microphoneText · Camera (ဓာတ်မီးသုံးမှ): $cameraText"
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        val serviceComponent = ComponentName(this, VoiceAgentAccessibilityService::class.java)
        return enabledServices.split(':').any { ComponentName.unflattenFromString(it) == serviceComponent }
    }

    private fun refreshAccessibilityStatus() {
        txtAccessibilityStatus.text = if (isAccessibilityServiceEnabled()) {
            "ဖွင့်ထားသည် — Home / Back အတွက်သာ အသုံးပြုသည်။"
        } else {
            "မဖွင့်ရသေးပါ — Home / Back ကို မသုံးလျှင် မလိုအပ်ပါ။"
        }
    }

    private fun setStatus(title: String, detail: String) {
        if (!::txtStatus.isInitialized || isFinishing || isDestroyed) return
        txtStatus.text = title
        txtStatusDetail.text = detail
    }

    private fun addHistory(entry: String) {
        history.add(0, "• $entry")
        while (history.size > 5) history.removeAt(history.lastIndex)
        txtLog.text = history.joinToString("\n")
    }

    private fun normalizeAppName(value: String): String =
        value.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }

    private fun appNameVariants(query: String): Set<String> {
        val normalized = normalizeAppName(query)
        val aliases = when (normalized) {
            "googledrive" -> setOf("googledrive", "drive")
            "googledocs", "googledocument" -> setOf("googledocs", "googledocument", "docs", "documents")
            "googlesheets", "googlespreadsheet" -> setOf("googlesheets", "googlespreadsheet", "sheets")
            "googleslides", "googlepresentation" -> setOf("googleslides", "googlepresentation", "slides")
            "googlemaps" -> setOf("googlemaps", "maps")
            "googlecalendar" -> setOf("googlecalendar", "calendar")
            "googlephotos" -> setOf("googlephotos", "photos")
            "googlekeep" -> setOf("googlekeep", "keep")
            else -> setOf(normalized)
        }
        return aliases
    }

    private fun containsAny(value: String, words: List<String>): Boolean =
        words.any { value.contains(it, ignoreCase = true) }

    private companion object {
        const val GOOGLE_SPEECH_PACKAGE = "com.google.android.googlequicksearchbox"
    }

    private data class CommandOutcome(
        val command: AiCommand,
        val errorMessage: String? = null,
    )
}
