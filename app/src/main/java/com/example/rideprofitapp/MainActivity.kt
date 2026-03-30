package com.example.rideprofitapp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import android.content.Intent
import android.provider.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import java.math.BigDecimal
import java.math.RoundingMode



class MainActivity : ComponentActivity() {

    private var selectedBitmap by mutableStateOf<Bitmap?>(null)
    private var extractedText by mutableStateOf("")
    private var parsedRideData by mutableStateOf<RideData?>(null)
    private var rideEvaluation by mutableStateOf<RideEvaluation?>(null)
    private var statusText by mutableStateOf("Pornește butonul și apoi sesiunea")

    private var thresholds by mutableStateOf(RideThresholds())
    private var rideScore by mutableStateOf<RideScore?>(null)

    /*
    private var eventLogLines by mutableStateOf<List<String>>(emptyList())
    private var serviceStatusText by mutableStateOf("Logurile Uber nu au fost încă încărcate")
    */

    private val imagePickerLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri == null) {
                statusText = "Nu ai ales nicio imagine"
                return@registerForActivityResult
            }

            processImageUri(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        thresholds = ThresholdsRepository.load(this)

        handleIncomingShare(intent)

        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MainScreen(
                        innerPadding = innerPadding,
                        bitmap = selectedBitmap,
                        extractedText = extractedText,
                        parsedRideData = parsedRideData,
                        rideEvaluation = rideEvaluation,
                        statusText = statusText,
                        thresholds = thresholds,
                        onThresholdsChanged = { newThresholds ->
                            thresholds = newThresholds
                            ThresholdsRepository.save(this, newThresholds)
                            rideScore = parsedRideData?.let { RideProfitCalculator.evaluate(it, newThresholds) }
                        },

                        /*
                        eventLogLines = eventLogLines,
                        serviceStatusText = serviceStatusText,
                        */

                        onRequestScreenCapturePermission = { requestScreenCapturePermission() },
                        onPickImage = {
                            imagePickerLauncher.launch("image/*")
                        },

                        /*
                        onRefreshLogs = {
                            val lines =
                                UberEventStore.getEvents().map { UberEventStore.formatEvent(it) }
                            eventLogLines = lines
                            serviceStatusText = if (lines.isEmpty()) {
                                "Nu există loguri"
                            } else {
                                "Au fost încărcate ${lines.size} evenimente"
                            }
                        },
                        onClearLogs = {
                            UberEventStore.clear()
                            eventLogLines = emptyList()
                            serviceStatusText = "Logurile au fost șterse"
                        },
                        */

                        onRequestOverlayPermission = { requestOverlayPermission() },
                        onStartOverlay = { startOverlayService() },
                        onStopOverlay = { stopOverlayService() },
                        onStartCaptureSession = { startCaptureSession() },
                        onStopCaptureSession = { stopCaptureSession() }

                        /*
                        ,
                        onCopyLogs = {
                            val logs = UberEventStore.getEvents()
                                .joinToString("\n") { UberEventStore.formatEvent(it) }

                            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("uber_logs", logs)
                            clipboard.setPrimaryClip(clip)

                            statusText = "Logurile au fost copiate"
                        },
                        onShareLogs = {
                            val logs = UberEventStore.getEvents()
                                .joinToString("\n") { UberEventStore.formatEvent(it) }

                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, logs)
                            }

                            startActivity(Intent.createChooser(shareIntent, "Trimite logurile"))
                        }
                        */
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShare(intent)
    }

    private fun handleIncomingShare(intent: Intent?) {
        if (intent == null) return

        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            val imageUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (imageUri != null) {
                processImageUri(imageUri)
            }
        }
    }

    private fun processImageUri(uri: Uri) {
        val bitmap = loadBitmapFromUri(uri)
        if (bitmap == null) {
            statusText = "Nu am putut încărca imaginea"
            return
        }

        selectedBitmap = bitmap
        runOcr(bitmap)
    }

    private fun loadBitmapFromUri(uri: Uri): Bitmap? {
        return try {
            contentResolver.openInputStream(uri)?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun runOcr(bitmap: Bitmap) {
        statusText = "Procesez imaginea..."
        extractedText = ""
        parsedRideData = null
        rideEvaluation = null

        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                extractedText = visionText.text
                parsedRideData = parseRideData(visionText.text)
                rideEvaluation = parsedRideData?.let { evaluateRide(it) }
                rideScore = parsedRideData?.let { RideProfitCalculator.evaluate(it, thresholds) }
                statusText = "OCR finalizat"
                recognizer.close()
            }
            .addOnFailureListener { e ->
                statusText = "Eroare OCR: ${e.message}"
                recognizer.close()
            }
    }

    private fun requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    private fun startOverlayService() {
        if (!Settings.canDrawOverlays(this)) {
            statusText = "Permisiunea pentru overlay nu este acordată"
            return
        }

        val intent = Intent(this, OverlayService::class.java)
        startService(intent)
        statusText = "Overlay pornit"
    }

    private fun stopOverlayService() {
        val intent = Intent(this, OverlayService::class.java)
        stopService(intent)
        statusText = "Overlay oprit"
    }

    private fun requestScreenCapturePermission() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE)
                as android.media.projection.MediaProjectionManager
        capturePermissionLauncher.launch(manager.createScreenCaptureIntent())
    }

    private val capturePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && result.data != null) {
                ProjectionSessionHolder.resultCode = result.resultCode
                ProjectionSessionHolder.resultData = result.data
                statusText = "Captura a fost autorizată"
            } else {
                statusText = "Captura nu a fost autorizată"
            }
        }

    private val captureSessionPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && result.data != null) {
                ScreenCaptureService.startSession(
                    this,
                    result.resultCode,
                    result.data!!
                )
                statusText = "Cererea de sesiune a fost trimisă"
            } else {
                statusText = "Autorizarea capturii a fost refuzată"
            }
        }

    private fun startCaptureSession() {
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE)
                as android.media.projection.MediaProjectionManager

        captureSessionPermissionLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun stopCaptureSession() {
        ScreenCaptureService.stopSession(this)
        statusText = "Sesiunea de captură a fost oprită"
    }
}

data class RideData(
    val fareRon: BigDecimal?,
    val pickupMinutes: Int?,
    val pickupKm: BigDecimal?,
    val tripMinutes: Int?,
    val tripKm: BigDecimal?
)

data class RideEvaluation(
    val totalKm: BigDecimal,
    val totalMinutes: Int,
    val leiPerKm: BigDecimal,
    val leiPerHour: BigDecimal,
    val decision: String
)

fun parseDecimal(value: String?): BigDecimal? {
    if (value == null) return null

    return try {
        BigDecimal(value.replace(",", ".")).setScale(2, RoundingMode.HALF_UP)
    } catch (_: Exception) {
        null
    }
}

fun parseRideData(text: String): RideData {
    val normalized = text
        .replace(",", ".")
        .replace(Regex("\\s+"), " ")
        .trim()

    val fareRegex = Regex("""(\d+(?:\.\d+)?)\s*RON""", RegexOption.IGNORE_CASE)

    val pickupRegex = Regex(
        """La\s*(\d+[lI|]?)\s*min\.?\s*\(([\d.lI|]+)\s*km\)""",
        RegexOption.IGNORE_CASE
    )

    val tripRegex = Regex(
        """Curs[aă]\s*:\s*([\d.lI|]+)\s*min\.?\s*\(([\d.lI|]+)\s*(?:km)?\)""",
        RegexOption.IGNORE_CASE
    )

    val fare = fareRegex.find(normalized)
        ?.groupValues?.getOrNull(1)
        ?.let { parseDecimal(it) }

    val pickupMatch = pickupRegex.find(normalized)
    val pickupMinutes = pickupMatch?.groupValues?.getOrNull(1)
        ?.let { cleanOcrNumber(it) }
        ?.toIntOrNull()

    val pickupKm = pickupMatch?.groupValues?.getOrNull(2)
        ?.let { cleanOcrNumber(it) }
        ?.let { parseDecimal(it) }

    val tripMatch = tripRegex.find(normalized)
    val tripMinutes = tripMatch?.groupValues?.getOrNull(1)
        ?.let { cleanOcrNumber(it) }
        ?.toIntOrNull()

    val tripKm = tripMatch?.groupValues?.getOrNull(2)
        ?.let { cleanOcrNumber(it) }
        ?.let { parseDecimal(it) }

    return RideData(
        fareRon = fare,
        pickupMinutes = pickupMinutes,
        pickupKm = pickupKm,
        tripMinutes = tripMinutes,
        tripKm = tripKm
    )
}

fun cleanOcrNumber(raw: String): String {
    return raw
        .replace("l", "1")
        .replace("I", "1")
        .replace("|", "1")
        .replace("O", "0")
        .replace("o", "0")
        .replace(",", ".")
        .replace(Regex("""[^\d.]"""), "")
}

fun evaluateRide(rideData: RideData): RideEvaluation? {
    val fare = rideData.fareRon ?: return null
    val pickupMinutes = rideData.pickupMinutes ?: return null
    val pickupKm = rideData.pickupKm ?: return null
    val tripMinutes = rideData.tripMinutes ?: return null
    val tripKm = rideData.tripKm ?: return null

    val totalKm = pickupKm.add(tripKm)
    val totalMinutes = pickupMinutes + tripMinutes

    if (totalKm.compareTo(BigDecimal.ZERO) <= 0 || totalMinutes <= 0) return null

    val totalMinutesBd = BigDecimal(totalMinutes.toString())
    val hours = totalMinutesBd.divide(BigDecimal("60"), 2, RoundingMode.HALF_UP)

    if (hours.compareTo(BigDecimal.ZERO) <= 0) return null

    val leiPerKm = fare.divide(totalKm, 2, RoundingMode.HALF_UP)
    val leiPerHour = fare.divide(hours, 2, RoundingMode.HALF_UP)

    val minLeiPerKm = BigDecimal("3.50")
    val minLeiPerHour = BigDecimal("50.00")

    val decision = if (
        leiPerKm.compareTo(minLeiPerKm) >= 0 &&
        leiPerHour.compareTo(minLeiPerHour) >= 0
    ) {
        "DA"
    } else {
        "NU"
    }

    return RideEvaluation(
        totalKm = totalKm,
        totalMinutes = totalMinutes,
        leiPerKm = leiPerKm,
        leiPerHour = leiPerHour,
        decision = decision
    )
}

fun formatDecimal(value: BigDecimal): String {
    return value.toPlainString()
}

fun applyThresholdValue(
    textFieldValue: TextFieldValue,
    currentThresholds: RideThresholds,
    currentValue: BigDecimal,
    update: (RideThresholds, BigDecimal) -> RideThresholds,
    onThresholdsChanged: (RideThresholds) -> Unit,
    onResetText: (TextFieldValue) -> Unit
) {
    val parsedValue = try {
        BigDecimal(textFieldValue.text.replace(",", "."))
            .setScale(2, RoundingMode.HALF_UP)
    } catch (_: Exception) {
        null
    }

    if (parsedValue != null && parsedValue.compareTo(BigDecimal.ZERO) > 0) {
        onThresholdsChanged(update(currentThresholds, parsedValue))
    } else {
        onResetText(
            TextFieldValue(
                text = currentValue.toPlainString(),
                selection = TextRange(currentValue.toPlainString().length)
            )
        )
    }
}

@androidx.compose.runtime.Composable
fun MainScreen(
    innerPadding: PaddingValues,
    bitmap: Bitmap?,
    extractedText: String,
    parsedRideData: RideData?,
    rideEvaluation: RideEvaluation?,
    statusText: String,
    thresholds: RideThresholds,
    onThresholdsChanged: (RideThresholds) -> Unit,

    /*
    eventLogLines: List<String>,
    serviceStatusText: String,
    */

    onPickImage: () -> Unit,

    /*
    onRefreshLogs: () -> Unit,
    onClearLogs: () -> Unit,
    */

    onRequestOverlayPermission: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onRequestScreenCapturePermission: () -> Unit,
    onStartCaptureSession: () -> Unit,
    onStopCaptureSession: () -> Unit

    /*
    ,
    onCopyLogs: () -> Unit,
    onShareLogs: () -> Unit
    */
) {
    val focusManager = LocalFocusManager.current

    var leiPerHourGoodText by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(thresholds.leiPerHourGood.toPlainString()))
    }

    var leiPerHourMediumText by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(thresholds.leiPerHourMedium.toPlainString()))
    }

    var leiPerKmGoodText by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(thresholds.leiPerKmGood.toPlainString()))
    }

    var leiPerKmMediumText by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(thresholds.leiPerKmMedium.toPlainString()))
    }

    LaunchedEffect(thresholds) {
        leiPerHourGoodText = TextFieldValue(
            text = thresholds.leiPerHourGood.toPlainString(),
            selection = TextRange(thresholds.leiPerHourGood.toPlainString().length)
        )
        leiPerHourMediumText = TextFieldValue(
            text = thresholds.leiPerHourMedium.toPlainString(),
            selection = TextRange(thresholds.leiPerHourMedium.toPlainString().length)
        )
        leiPerKmGoodText = TextFieldValue(
            text = thresholds.leiPerKmGood.toPlainString(),
            selection = TextRange(thresholds.leiPerKmGood.toPlainString().length)
        )
        leiPerKmMediumText = TextFieldValue(
            text = thresholds.leiPerKmMedium.toPlainString(),
            selection = TextRange(thresholds.leiPerKmMedium.toPlainString().length)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Ride Profit App",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        item {
            Button(
                onClick = onRequestOverlayPermission,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Acordă permisiune overlay")
            }
        }

        item {
            Button(
                onClick = onStartOverlay,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF407A42)
                )
            ) {
                Text("1. Pornește buton")
            }
        }

        item {
            Button(
                onClick = onStopOverlay,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF6E0E0E)
                )
            ) {
                Text("Oprește buton")
            }
        }

        item {
            Button(
                onClick = onStartCaptureSession,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF407A42)
                )
            ) {
                Text("2. Pornește sesiunea")
            }
        }

        item {
            Button(
                onClick = onStopCaptureSession,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF6E0E0E)
                )
            ) {
                Text("Oprește sesiunea")
            }
        }

        item {
            Text(text = statusText)
        }

        if (bitmap != null) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Selected screenshot",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(500.dp)
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Praguri personalizabile",
                        style = MaterialTheme.typography.titleMedium
                    )

                    OutlinedTextField(
                        value = leiPerHourGoodText,
                        onValueChange = {
                            leiPerHourGoodText = it
                        },
                        label = { Text("Prag Lei/h Cursă Profitabilă") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    leiPerHourGoodText = leiPerHourGoodText.copy(
                                        selection = TextRange(0, leiPerHourGoodText.text.length)
                                    )
                                } else {
                                    applyThresholdValue(
                                        textFieldValue = leiPerHourGoodText,
                                        currentThresholds = thresholds,
                                        currentValue = thresholds.leiPerHourGood,
                                        update = { old, newValue -> old.copy(leiPerHourGood = newValue) },
                                        onThresholdsChanged = onThresholdsChanged,
                                        onResetText = { leiPerHourGoodText = it }
                                    )
                                }
                            },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        )
                    )

                    OutlinedTextField(
                        value = leiPerHourMediumText,
                        onValueChange = {
                            leiPerHourMediumText = it
                        },
                        label = { Text("Lei/h cât să nu murim de foame") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    leiPerHourMediumText = leiPerHourMediumText.copy(
                                        selection = TextRange(0, leiPerHourMediumText.text.length)
                                    )
                                } else {
                                    applyThresholdValue(
                                        textFieldValue = leiPerHourMediumText,
                                        currentThresholds = thresholds,
                                        currentValue = thresholds.leiPerHourMedium,
                                        update = { old, newValue -> old.copy(leiPerHourMedium = newValue) },
                                        onThresholdsChanged = onThresholdsChanged,
                                        onResetText = { leiPerHourMediumText = it }
                                    )
                                }
                            },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        )
                    )

                    OutlinedTextField(
                        value = leiPerKmGoodText,
                        onValueChange = {
                            leiPerKmGoodText = it
                        },
                        label = { Text("Prag Lei/km Cursă Profitabilă") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    leiPerKmGoodText = leiPerKmGoodText.copy(
                                        selection = TextRange(0, leiPerKmGoodText.text.length)
                                    )
                                } else {
                                    applyThresholdValue(
                                        textFieldValue = leiPerKmGoodText,
                                        currentThresholds = thresholds,
                                        currentValue = thresholds.leiPerKmGood,
                                        update = { old, newValue -> old.copy(leiPerKmGood = newValue) },
                                        onThresholdsChanged = onThresholdsChanged,
                                        onResetText = { leiPerKmGoodText = it }
                                    )
                                }
                            },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next
                        )
                    )

                    OutlinedTextField(
                        value = leiPerKmMediumText,
                        onValueChange = {
                            leiPerKmMediumText = it
                        },
                        label = { Text("Lei/km cât să nu murim de foame") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    leiPerKmMediumText = leiPerKmMediumText.copy(
                                        selection = TextRange(0, leiPerKmMediumText.text.length)
                                    )
                                } else {
                                    applyThresholdValue(
                                        textFieldValue = leiPerKmMediumText,
                                        currentThresholds = thresholds,
                                        currentValue = thresholds.leiPerKmMedium,
                                        update = { old, newValue -> old.copy(leiPerKmMedium = newValue) },
                                        onThresholdsChanged = onThresholdsChanged,
                                        onResetText = { leiPerKmMediumText = it }
                                    )
                                }
                            },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                applyThresholdValue(
                                    textFieldValue = leiPerKmMediumText,
                                    currentThresholds = thresholds,
                                    currentValue = thresholds.leiPerKmMedium,
                                    update = { old, newValue -> old.copy(leiPerKmMedium = newValue) },
                                    onThresholdsChanged = onThresholdsChanged,
                                    onResetText = { leiPerKmMediumText = it }
                                )
                                focusManager.clearFocus()
                            }
                        )
                    )
                }
            }
        }
    }

}