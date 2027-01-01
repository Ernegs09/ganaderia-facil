package com.ganaderiafacil.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.ganaderiafacil.app.data.sync.PhotoStorageHelper
import com.ganaderiafacil.app.domain.model.AnimalSex
import com.ganaderiafacil.app.domain.model.PhotoSyncStatus
import com.ganaderiafacil.app.domain.model.PricingMode
import com.ganaderiafacil.app.ui.theme.GanaderiaColors
import com.ganaderiafacil.app.ui.theme.LocalHandsBusySpecs
import java.io.File
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val mxLocale = Locale("es", "MX")
private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(mxLocale).apply {
    maximumFractionDigits = 2
    minimumFractionDigits = 0
}
private val humanDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d 'de' MMMM, yyyy", mxLocale)

fun formatMoney(amount: Double): String {
    val clean = if (amount == -0.0) 0.0 else amount
    return currencyFormat.format(clean)
}

fun formatSignedMoney(amount: Double): String {
    return when {
        amount > 0 -> "+${formatMoney(amount)}"
        amount < 0 -> "-${formatMoney(kotlin.math.abs(amount))}"
        else -> formatMoney(0.0)
    }
}

fun formatDateHuman(dateIso: String): String =
    runCatching { LocalDate.parse(dateIso).format(humanDateFormatter) }.getOrDefault(dateIso)

fun parseNumericInput(raw: String): Double? =
    raw.trim().replace(",", ".").toDoubleOrNull()

fun sanitizeDecimalInput(input: String): String {
    var hasDot = false
    return buildString {
        for (ch in input) {
            when {
                ch.isDigit() -> append(ch)
                (ch == '.' || ch == ',') && !hasDot -> {
                    hasDot = true
                    append('.')
                }
            }
        }
    }
}

@Composable
fun rememberDoubleSubmitGuard(cooldownMs: Long = 1200L): (() -> Unit) -> Unit {
    val specs = LocalHandsBusySpecs.current
    var lastTap by remember { mutableLongStateOf(0L) }
    return { action ->
        val now = System.currentTimeMillis()
        val threshold = if (specs.isHandsBusy) cooldownMs else 450L
        if (now - lastTap >= threshold) {
            lastTap = now
            action()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutocompleteTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suggestions: List<String>,
    placeholder: String = "",
    modifier: Modifier = Modifier
) {
    val specs = LocalHandsBusySpecs.current
    var expanded by remember { mutableStateOf(false) }

    val filtered = remember(value, suggestions) {
        if (value.isBlank()) {
            suggestions.take(6)
        } else {
            suggestions.filter { it.contains(value.trim(), ignoreCase = true) }.take(6)
        }
    }

    ExposedDropdownMenuBox(
        expanded = expanded && filtered.isNotEmpty(),
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold) },
            placeholder = if (placeholder.isNotBlank()) {
                { Text(placeholder) }
            } else null,
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GanaderiaColors.InkPrimary,
                unfocusedBorderColor = specs.borderColor,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryEditable, true)
        )

        ExposedDropdownMenu(
            expanded = expanded && filtered.isNotEmpty(),
            onDismissRequest = { expanded = false }
        ) {
            filtered.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(vertical = if (specs.isHandsBusy) 8.dp else 4.dp)
                        )
                    },
                    onClick = {
                        onValueChange(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun NumericInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    prefix: String? = null,
    suffix: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val specs = LocalHandsBusySpecs.current
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(sanitizeDecimalInput(it)) },
        enabled = enabled,
        label = { Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold) },
        prefix = prefix?.let { { Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) } },
        suffix = suffix?.let { { Text(it, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold) } },
        singleLine = true,
        textStyle = MaterialTheme.typography.titleLarge,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = GanaderiaColors.InkPrimary,
            unfocusedBorderColor = specs.borderColor,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = if (enabled) Color.White else Color(0xFFE2E8F0)
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun SexSelectorRow(
    selected: AnimalSex,
    onSelect: (AnimalSex) -> Unit,
    modifier: Modifier = Modifier
) {
    val specs = LocalHandsBusySpecs.current
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Sexo",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimalSex.entries.forEach { sex ->
                val isSelected = sex == selected
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) GanaderiaColors.InkPrimary else Color.White,
                    border = BorderStroke(specs.borderWidth, if (isSelected) GanaderiaColors.InkPrimary else specs.borderColor),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = specs.minButtonHeight)
                        .clickable { onSelect(sex) }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = sex.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) Color.White else GanaderiaColors.InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PricingModeSelector(
    selected: PricingMode,
    onSelect: (PricingMode) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val specs = LocalHandsBusySpecs.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PricingMode.entries.forEach { mode ->
            val isSelected = mode == selected
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) accentColor else Color.White,
                border = BorderStroke(specs.borderWidth, if (isSelected) accentColor else specs.borderColor),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = specs.minButtonHeight)
                    .clickable { onSelect(mode) }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                    Text(
                        text = if (mode == PricingMode.BY_WEIGHT) "Por kilo (×0.93)" else "A bulto (sin pesar)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) Color.White else GanaderiaColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Direct camera capture button for animal photos (works with or without ear tag).
 */
@Composable
fun AnimalCameraButton(
    localPhotoPath: String?,
    onPhotoCaptured: (String) -> Unit,
    onRemovePhoto: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val specs = LocalHandsBusySpecs.current
    var pendingFile by remember { mutableStateOf<File?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingFile
        if (success && file != null && file.exists() && file.length() > 0L) {
            onPhotoCaptured(file.absolutePath)
        }
        pendingFile = null
    }

    fun launchCamera() {
        val photoFile = PhotoStorageHelper.createPhotoFile(context)
        pendingFile = photoFile
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
        takePictureLauncher.launch(uri)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!localPhotoPath.isNullOrBlank()) {
            AnimalThumbnail(
                localPhotoPath = localPhotoPath,
                photoSyncStatus = PhotoSyncStatus.NONE,
                size = if (specs.isHandsBusy) 84.dp else 68.dp
            )
        }
        OutlinedButton(
            onClick = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    launchCamera()
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            border = BorderStroke(specs.borderWidth, GanaderiaColors.InkPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = specs.minButtonHeight)
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (localPhotoPath.isNullOrBlank()) "Tomar foto (opcional)" else "Cambiar foto",
                style = MaterialTheme.typography.labelLarge
            )
        }
        if (!localPhotoPath.isNullOrBlank() && onRemovePhoto != null) {
            OutlinedButton(
                onClick = onRemovePhoto,
                border = BorderStroke(specs.borderWidth, GanaderiaColors.DebtRed),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GanaderiaColors.DebtRed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = specs.minButtonHeight)
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = "Quitar foto")
            }
        }
    }
}

@Composable
fun AnimalThumbnail(
    localPhotoPath: String?,
    photoSyncStatus: PhotoSyncStatus,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFE2E8F0))
            .border(1.5.dp, GanaderiaColors.BorderNormal, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (!localPhotoPath.isNullOrBlank() && File(localPhotoPath).exists()) {
            AsyncImage(
                model = File(localPhotoPath),
                contentDescription = "Foto del animal",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Pets,
                contentDescription = "Sin foto",
                tint = GanaderiaColors.InkSecondary,
                modifier = Modifier.size(size * 0.45f)
            )
        }

        // Pending photo upload camera badge
        if (photoSyncStatus == PhotoSyncStatus.PENDING || photoSyncStatus == PhotoSyncStatus.FAILED) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (photoSyncStatus == PhotoSyncStatus.FAILED) GanaderiaColors.DebtRed else GanaderiaColors.SyncAmber),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudUpload,
                    contentDescription = "Foto pendiente por subir",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun SafetyConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "Sí, continuar",
    dismissText: String = "Cancelar",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val specs = LocalHandsBusySpecs.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) GanaderiaColors.DebtRed else GanaderiaColors.PurchaseGreen
                ),
                modifier = Modifier.heightIn(min = specs.minButtonHeight)
            ) {
                Text(confirmText, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = specs.minButtonHeight)
            ) {
                Text(dismissText, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
