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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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

class MainActivity : ComponentActivity() {

    private var selectedBitmap by mutableStateOf<Bitmap?>(null)
    private var extractedText by mutableStateOf("")
    private var parsedRideData by mutableStateOf<RideData?>(null)
    private var rideEvaluation by mutableStateOf<RideEvaluation?>(null)
    private var statusText by mutableStateOf("Pornește butonul și apoi sesiunea")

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
    val fareRon: Double?,
    val pickupMinutes: Int?,
    val pickupKm: Double?,
    val tripMinutes: Int?,
    val tripKm: Double?
)

data class RideEvaluation(
    val totalKm: Double,
    val totalMinutes: Int,
    val leiPerKm: Double,
    val leiPerHour: Double,
    val decision: String
)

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
        ?.toDoubleOrNull()

    val pickupMatch = pickupRegex.find(normalized)
    val pickupMinutes = pickupMatch?.groupValues?.getOrNull(1)
        ?.let { cleanOcrNumber(it) }
        ?.toIntOrNull()

    val pickupKm = pickupMatch?.groupValues?.getOrNull(2)
        ?.let { cleanOcrNumber(it) }
        ?.toDoubleOrNull()

    val tripMatch = tripRegex.find(normalized)
    val tripMinutes = tripMatch?.groupValues?.getOrNull(1)
        ?.let { cleanOcrNumber(it) }
        ?.toIntOrNull()

    val tripKm = tripMatch?.groupValues?.getOrNull(2)
        ?.let { cleanOcrNumber(it) }
        ?.toDoubleOrNull()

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

    val totalKm = pickupKm + tripKm
    val totalMinutes = pickupMinutes + tripMinutes

    if (totalKm <= 0 || totalMinutes <= 0) return null

    val leiPerKm = fare / totalKm
    val leiPerHour = fare / (totalMinutes / 60.0)

    val minLeiPerKm = 3.5
    val minLeiPerHour = 50.0

    val decision = if (leiPerKm >= minLeiPerKm && leiPerHour >= minLeiPerHour) {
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

fun formatDouble(value: Double): String {
    return String.format("%.2f", value)
}

@androidx.compose.runtime.Composable
fun MainScreen(
    innerPadding: PaddingValues,
    bitmap: Bitmap?,
    extractedText: String,
    parsedRideData: RideData?,
    rideEvaluation: RideEvaluation?,
    statusText: String,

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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Ride Profit App",
            style = MaterialTheme.typography.headlineSmall
        )

//        Button(
//            onClick = onPickImage,
//            modifier = Modifier.fillMaxWidth()
//        ) {
//            Text("Alege imagine din galerie")
//        }

//        Button(
//            onClick = onRequestOverlayPermission,
//            modifier = Modifier.fillMaxWidth()
//        ) {
//            Text("Acordă permisiune overlay")
//        }



        Button(
            onClick = onStartOverlay,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF407A42) // verde
            )
        ) {
            Text("1. Pornește buton")
        }

        Button(
            onClick = onStopOverlay,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF6E0E0E) //rosu
            )
        ) {
            Text("Oprește buton")
        }

        Button(
            onClick = onStartCaptureSession,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF407A42) // verde
            )
        ) {
            Text("2. Pornește sesiunea")
        }

        Button(
            onClick = onStopCaptureSession,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF6E0E0E) //rosu
            )
        ) {
            Text("Oprește sesiunea")
        }

        /*
        Button(
            onClick = onRefreshLogs,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Încarcă logurile Uber")
        }

        Button(
            onClick = onClearLogs,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Șterge logurile Uber")
        }

        Button(
            onClick = onCopyLogs,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Copiază logurile")
        }

        Button(
            onClick = onShareLogs,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Trimite logurile")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Loguri Uber Driver",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    text = serviceStatusText,
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
                )

                if (eventLogLines.isEmpty()) {
                    Text("Nu există evenimente încă.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(220.dp)
                    ) {
                        items(eventLogLines) { line ->
                            Text(
                                text = line,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }
                }
            }
        }
        */

        Text(text = statusText)

        bitmap?.let {
            Card(modifier = Modifier.fillMaxWidth()) {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = "Selected screenshot",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(500.dp)
                )
            }
        }

//        Card(modifier = Modifier.fillMaxWidth()) {
//            Column(modifier = Modifier.padding(16.dp)) {
//                Text(
//                    text = "Date extrase",
//                    style = MaterialTheme.typography.titleMedium
//                )
//
//                Text("Sumă: ${parsedRideData?.fareRon ?: "-"} RON")
//                Text("Până la client: ${parsedRideData?.pickupMinutes ?: "-"} min")
//                Text("Până la client: ${parsedRideData?.pickupKm ?: "-"} km")
//                Text("Cursă: ${parsedRideData?.tripMinutes ?: "-"} min")
//                Text("Cursă: ${parsedRideData?.tripKm ?: "-"} km")
//            }
//        }

//        Card(modifier = Modifier.fillMaxWidth()) {
//            Column(modifier = Modifier.padding(16.dp)) {
//                Text(
//                    text = "Evaluare cursă",
//                    style = MaterialTheme.typography.titleMedium
//                )
//
//                if (rideEvaluation == null) {
//                    Text("Nu s-a putut calcula verdictul.")
//                } else {
//                    Text("Verdict: ${rideEvaluation.decision}")
//                    Text("Total km: ${formatDouble(rideEvaluation.totalKm)}")
//                    Text("Total minute: ${rideEvaluation.totalMinutes}")
//                    Text("Lei/km: ${formatDouble(rideEvaluation.leiPerKm)}")
//                    Text("Lei/oră: ${formatDouble(rideEvaluation.leiPerHour)}")
//                }
//            }
//        }
//
//        Card(modifier = Modifier.fillMaxWidth()) {
//            Column(modifier = Modifier.padding(16.dp)) {
//                Text(
//                    text = "Text OCR brut",
//                    style = MaterialTheme.typography.titleMedium
//                )
//                Text(extractedText.ifBlank { "-" })
//            }
//        }
    }
}