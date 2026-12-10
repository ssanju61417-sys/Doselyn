package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.catalog.LocalMedicineCatalog
import com.example.data.model.MedicineLookupResult
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeContainer
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

enum class ScannerMode {
    BARCODE,
    OCR_LABEL,
    SEARCH_NAME;

    companion object {
        fun fromRaw(raw: String?): ScannerMode =
            entries.firstOrNull { it.name == raw } ?: BARCODE
    }
}

@Composable
fun ScannerScreen(
    initialMode: String = ScannerMode.BARCODE.name,
    nameSearchResults: List<MedicineLookupResult> = emptyList(),
    isSearchingNames: Boolean = false,
    onNameSearchQueryChange: (String) -> Unit = {},
    onBack: () -> Unit,
    onBarcodeDetected: (barcode: String, format: String) -> Unit,
    onOcrLabelCaptured: (lines: List<String>) -> Unit = {},
    onCatalogMedicineSelected: (MedicineLookupResult) -> Unit = {},
    onCreateManual: (customName: String) -> Unit = {}
) {
    val context = LocalContext.current
    var mode by remember(initialMode) { mutableStateOf(ScannerMode.fromRaw(initialMode)) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(mode) {
        if (mode != ScannerMode.SEARCH_NAME && !hasCameraPermission && !permissionRequestedOnce) {
            permissionRequestedOnce = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var manualBarcode by remember { mutableStateOf("") }
    var nameQuery by remember { mutableStateOf("") }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasEmittedScan by remember { mutableStateOf(false) }
    var latestOcrLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var latestOcrExpiry by remember { mutableStateOf<String?>(null) }
    var latestOcrMatchName by remember { mutableStateOf<String?>(null) }

    val isCameraMode = mode != ScannerMode.SEARCH_NAME

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isCameraMode) Color.Black else MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        when (mode) {
            ScannerMode.BARCODE -> {
                if (hasCameraPermission) {
                    CameraBarcodePreview(
                        torchEnabled = torchEnabled,
                        onBarcodeFound = { code, format ->
                            if (!hasEmittedScan && code.isNotBlank()) {
                                hasEmittedScan = true
                                onBarcodeDetected(code, format)
                            }
                        }
                    )
                    ScannerReticleOverlay()
                } else {
                    CameraPermissionFallback(
                        onRequestCamera = {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onSwitchToSearch = { mode = ScannerMode.SEARCH_NAME },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp)
                    )
                }
            }

            ScannerMode.OCR_LABEL -> {
                if (hasCameraPermission) {
                    CameraOcrPreview(
                        torchEnabled = torchEnabled,
                        onTextRecognized = { lines, fullText ->
                            latestOcrLines = lines
                            latestOcrExpiry = LocalMedicineCatalog.extractExpiryDateFromText(fullText)
                            val catalogMatch = LocalMedicineCatalog.matchFromOcrLines(lines)
                            latestOcrMatchName = catalogMatch?.name
                                ?: LocalMedicineCatalog.extractBestMedicineNameCandidate(lines)
                        }
                    )
                    ScannerReticleOverlay()
                } else {
                    CameraPermissionFallback(
                        onRequestCamera = {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onSwitchToSearch = { mode = ScannerMode.SEARCH_NAME },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp)
                    )
                }
            }

            ScannerMode.SEARCH_NAME -> {
                SearchNamePane(
                    query = nameQuery,
                    onQueryChange = { q ->
                        nameQuery = q
                        onNameSearchQueryChange(q)
                    },
                    results = nameSearchResults,
                    isSearching = isSearchingNames,
                    onSelectResult = onCatalogMedicineSelected,
                    onCreateManual = { onCreateManual(nameQuery.trim()) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 112.dp)
                )
            }
        }

        // Top Bar Controls + Mode Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isCameraMode) Color.Black.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("scanner_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to cabinet",
                            tint = if (isCameraMode) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isCameraMode) Color.Black.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when (mode) {
                                ScannerMode.BARCODE -> Icons.Rounded.QrCodeScanner
                                ScannerMode.OCR_LABEL -> Icons.Rounded.DocumentScanner
                                ScannerMode.SEARCH_NAME -> Icons.Rounded.Search
                            },
                            contentDescription = null,
                            tint = if (isCameraMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when (mode) {
                                ScannerMode.BARCODE -> "Point at medicine barcode"
                                ScannerMode.OCR_LABEL -> "Point at box or strip label"
                                ScannerMode.SEARCH_NAME -> "Search medicine database"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isCameraMode) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (isCameraMode && hasCameraPermission) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        IconButton(
                            onClick = { torchEnabled = !torchEnabled },
                            modifier = Modifier.testTag("toggle_torch_button")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                                contentDescription = if (torchEnabled) "Turn off flashlight" else "Turn on flashlight",
                                tint = Color.White
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            // Segmented Mode Chips: Barcode | Read Label | Search Name
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                ModeChip(
                    selected = mode == ScannerMode.BARCODE,
                    label = stringResource(R.string.scan_mode_barcode),
                    onCameraOverlay = isCameraMode,
                    onClick = { mode = ScannerMode.BARCODE },
                    modifier = Modifier.testTag("mode_barcode_chip")
                )
                ModeChip(
                    selected = mode == ScannerMode.OCR_LABEL,
                    label = stringResource(R.string.scan_mode_ocr),
                    onCameraOverlay = isCameraMode,
                    onClick = { mode = ScannerMode.OCR_LABEL },
                    modifier = Modifier.testTag("mode_ocr_chip")
                )
                ModeChip(
                    selected = mode == ScannerMode.SEARCH_NAME,
                    label = stringResource(R.string.scan_mode_search),
                    onCameraOverlay = isCameraMode,
                    onClick = { mode = ScannerMode.SEARCH_NAME },
                    modifier = Modifier.testTag("mode_search_chip")
                )
            }
        }

        // Bottom Controls for BARCODE or OCR_LABEL
        if (mode == ScannerMode.BARCODE) {
            Card(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Enter barcode manually or add without barcode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualBarcode,
                            onValueChange = { manualBarcode = it },
                            placeholder = { Text(stringResource(R.string.manual_barcode_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (manualBarcode.isNotBlank()) {
                                        onBarcodeDetected(manualBarcode.trim(), "MANUAL")
                                    }
                                }
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_barcode_input")
                        )
                        Button(
                            onClick = {
                                if (manualBarcode.isNotBlank()) {
                                    onBarcodeDetected(manualBarcode.trim(), "MANUAL")
                                }
                            },
                            enabled = manualBarcode.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("lookup_barcode_button")
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.lookup_barcode))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { mode = ScannerMode.OCR_LABEL },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Read Label")
                        }
                        OutlinedButton(
                            onClick = { mode = ScannerMode.SEARCH_NAME },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Search Name")
                        }
                    }
                }
            }
        } else if (mode == ScannerMode.OCR_LABEL) {
            Card(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "No barcode? Scan printed medicine label",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = latestOcrMatchName?.let { "Detected: $it" }
                                    ?: "Hold steady over the brand name & EXP date on strip or box.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (latestOcrExpiry != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = StatusSafeContainer
                                ) {
                                    Text(
                                        text = "Expiry spotted: $latestOcrExpiry",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StatusSafe,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onOcrLabelCaptured(latestOcrLines) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("capture_ocr_label_button")
                        ) {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.capture_read_label))
                        }
                        OutlinedButton(
                            onClick = { mode = ScannerMode.SEARCH_NAME },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text("Search")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    selected: Boolean,
    label: String,
    onCameraOverlay: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = if (onCameraOverlay) {
            FilterChipDefaults.filterChipColors(
                containerColor = Color.Black.copy(alpha = 0.55f),
                labelColor = Color.White,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            FilterChipDefaults.filterChipColors()
        },
        modifier = modifier
    )
}

@Composable
private fun SearchNamePane(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<MedicineLookupResult>,
    isSearching: Boolean,
    onSelectResult: (MedicineLookupResult) -> Unit,
    onCreateManual: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_medicine_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear query")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("name_search_input")
        )

        if (isSearching) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        OutlinedButton(
            onClick = onCreateManual,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("create_custom_medicine_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (query.isBlank()) {
                    stringResource(R.string.create_custom_medicine)
                } else {
                    "Add \"${query.trim()}\" manually"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = if (query.isBlank()) {
                "Built-in Medicine Catalog (${results.size} shown) • Live NIH RxTerms & OpenFDA"
            } else {
                "Matches (${results.size})"
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(
                items = results,
                key = { "${it.name}_${it.strength.orEmpty()}_${it.lookupSource}_${it.barcode}" }
            ) { item ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectResult(item) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Medication,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOfNotNull(
                                item.genericName?.takeIf { it.isNotBlank() && !it.equals(item.name, true) },
                                item.strength?.takeIf { it.isNotBlank() },
                                item.dosageForm?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!item.manufacturer.isNullOrBlank()) {
                                Text(
                                    text = item.manufacturer,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = item.lookupSource.replace("Doselyn ", "").replace("MediTrack ", ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraBarcodePreview(
    torchEnabled: Boolean,
    onBarcodeFound: (String, String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_QR_CODE
            )
            .build()
        BarcodeScanning.getClient(options)
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    LaunchedEffect(torchEnabled) {
        runCatching { cameraController.enableTorch(torchEnabled) }
    }

    DisposableEffect(lifecycleOwner, cameraController) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        cameraController.setImageAnalysisAnalyzer(
            mainExecutor,
            MlKitAnalyzer(
                listOf(barcodeScanner),
                CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                mainExecutor
            ) { result ->
                val barcodes = result.getValue(barcodeScanner)
                val match = barcodes?.firstOrNull { !it.rawValue.isNullOrBlank() }
                if (match != null) {
                    val value = match.rawValue.orEmpty()
                    val formatName = barcodeFormatLabel(match.format)
                    onBarcodeFound(value, formatName)
                }
            }
        )
        runCatching { cameraController.bindToLifecycle(lifecycleOwner) }

        onDispose {
            runCatching {
                cameraController.clearImageAnalysisAnalyzer()
                cameraController.unbind()
                barcodeScanner.close()
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                controller = cameraController
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun CameraOcrPreview(
    torchEnabled: Boolean,
    onTextRecognized: (lines: List<String>, fullText: String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val textRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
            cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        }
    }

    LaunchedEffect(torchEnabled) {
        runCatching { cameraController.enableTorch(torchEnabled) }
    }

    DisposableEffect(lifecycleOwner, cameraController) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        cameraController.setImageAnalysisAnalyzer(
            mainExecutor,
            MlKitAnalyzer(
                listOf(textRecognizer),
                CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                mainExecutor
            ) { result ->
                val visionText = result.getValue(textRecognizer)
                if (visionText != null && visionText.text.isNotBlank()) {
                    val lines = visionText.textBlocks
                        .flatMap { block -> block.lines.map { it.text.trim() } }
                        .filter { it.isNotBlank() }
                    onTextRecognized(lines, visionText.text)
                }
            }
        )
        runCatching { cameraController.bindToLifecycle(lifecycleOwner) }

        onDispose {
            runCatching {
                cameraController.clearImageAnalysisAnalyzer()
                cameraController.unbind()
                textRecognizer.close()
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                controller = cameraController
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun ScannerReticleOverlay() {
    val infiniteTransition = rememberInfiniteTransition(label = "scanBeam")
    val beamProgress by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beamOffset"
    )
    val accentColor = MaterialTheme.colorScheme.primaryContainer

    Canvas(modifier = Modifier.fillMaxSize()) {
        val boxWidth = size.width * 0.78f
        val boxHeight = boxWidth * 0.54f
        val left = (size.width - boxWidth) / 2f
        val top = (size.height - boxHeight) * 0.40f

        drawRect(color = Color.Black.copy(alpha = 0.45f))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(boxWidth, boxHeight),
            cornerRadius = CornerRadius(28f, 28f),
            blendMode = BlendMode.Clear
        )
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(left, top),
            size = Size(boxWidth, boxHeight),
            cornerRadius = CornerRadius(28f, 28f),
            style = Stroke(width = 5f)
        )

        val beamY = top + boxHeight * beamProgress
        drawLine(
            color = accentColor,
            start = Offset(left + 20f, beamY),
            end = Offset(left + boxWidth - 20f, beamY),
            strokeWidth = 4f
        )
    }
}

@Composable
private fun CameraPermissionFallback(
    onRequestCamera: () -> Unit,
    onSwitchToSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.camera_permission_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(R.string.camera_permission_rationale),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onRequestCamera,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("grant_camera_button")
            ) {
                Text(stringResource(R.string.grant_camera_permission))
            }
            OutlinedButton(
                onClick = onSwitchToSearch,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Search Medicine by Name")
            }
        }
    }
}

private fun barcodeFormatLabel(format: Int): String = when (format) {
    Barcode.FORMAT_EAN_13 -> "EAN_13"
    Barcode.FORMAT_EAN_8 -> "EAN_8"
    Barcode.FORMAT_UPC_A -> "UPC_A"
    Barcode.FORMAT_UPC_E -> "UPC_E"
    Barcode.FORMAT_CODE_128 -> "CODE_128"
    Barcode.FORMAT_CODE_39 -> "CODE_39"
    Barcode.FORMAT_DATA_MATRIX -> "DATA_MATRIX"
    Barcode.FORMAT_QR_CODE -> "QR_CODE"
    else -> "BARCODE"
}
