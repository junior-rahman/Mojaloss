package com.mojaloss.app.feature.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.mojaloss.core.model.ApproveResult
import com.mojaloss.core.model.JoinLink
import com.mojaloss.core.ui.ForestButton
import com.mojaloss.core.ui.MojaLossColors
import com.mojaloss.core.ui.V4SectionLabel
import com.mojaloss.core.ui.V4Title
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** A join link opened from a camera app or another app; consumed by the signed-in shell. */
object PendingJoin { val link = MutableStateFlow<JoinLink?>(null) }

/** QR of the public join link only (code + server). Black modules on white for any scanner. */
@Composable
internal fun JoinQr(link: JoinLink, size: Dp = 196.dp) {
    val matrix = remember(link) {
        runCatching { QRCodeWriter().encode(link.toUri(), BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)) }.getOrNull()
    } ?: return
    Box(Modifier.size(size).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp).testTag("join-qr")
        .semantics { contentDescription = "QR code for joining with code ${link.code}. Scan it from a signed-in phone." }) {
        Canvas(Modifier.fillMaxSize()) {
            val cell = this.size.width / matrix.width
            for (y in 0 until matrix.height) for (x in 0 until matrix.width) if (matrix.get(x, y))
                drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + .5f, cell + .5f))
        }
    }
}

/**
 * Signed-in device approves another device. Scan (Google code scanner, no camera permission held by
 * this app) or type the code; ALWAYS confirm before calling the server. Never auto-approves.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApproveDeviceSheet(accountName: String?, initialCode: String?, approve: suspend (String) -> ApproveResult, onClose: () -> Unit) {
    var code by remember { mutableStateOf(initialCode.orEmpty()) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        ApproveDeviceContent(code, { code = it.filter(Char::isDigit).take(6); message = null }, busy, message, done,
            onScan = {
                runCatching {
                    val options = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                        .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE).build()
                    com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(context, options).startScan()
                        .addOnSuccessListener { b -> JoinLink.parse(b.rawValue)?.let { code = it.code; confirm = it.code } ?: run { message = "That QR code isn't a MojaLoss join code." } }
                        .addOnFailureListener { message = "Scanner unavailable. Type the code instead." }
                }.onFailure { message = "Scanner unavailable. Type the code instead." }
            },
            onApprove = { JoinLink.normalizeCode(code)?.let { confirm = it } ?: run { message = "Enter the 6-digit code shown on the other device." } },
            onClose = onClose)
    }
    confirm?.let { c -> AlertDialog(onDismissRequest = { confirm = null },
        title = { Text("Approve this device?") },
        text = { Text("Code ${c.take(3)} ${c.drop(3)} will sign in as ${accountName ?: "your account"} with its own session. Only approve a device you are holding or someone you trust is showing you.") },
        confirmButton = { TextButton(onClick = { confirm = null; busy = true; message = null
            scope.launch { when (val r = approve(c)) { ApproveResult.Approved -> { done = true; message = "Approved. The other device is signing in now." }
                is ApproveResult.Failed -> message = r.message }; busy = false } }, modifier = Modifier.heightIn(min = 48.dp).testTag("approve-confirm")) { Text("Approve") } },
        dismissButton = { TextButton(onClick = { confirm = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } }) }
}

@Composable
internal fun ApproveDeviceContent(code: String, onCode: (String) -> Unit, busy: Boolean, message: String?, done: Boolean, onScan: () -> Unit, onApprove: () -> Unit, onClose: () -> Unit) =
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp).testTag("approve-device"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        V4Title("Approve a device")
        Text("On the new phone or TV, choose Join with code. Then scan its QR code or type the 6-digit code here. It gets its own sign-in; no password or token leaves this phone.",
            style = MaterialTheme.typography.bodyMedium, color = MojaLossColors.SecondaryInk)
        ForestButton("Scan QR code", onScan, Modifier.fillMaxWidth(), enabled = !busy && !done, icon = Icons.Outlined.QrCodeScanner)
        V4SectionLabel("Or type the code")
        QuickConnectCode(code.padEnd(6, '·'))
        OutlinedTextField(code, onCode, Modifier.fillMaxWidth().testTag("approve-code"), enabled = !busy && !done, singleLine = true, label = { Text("6-digit code") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), shape = RoundedCornerShape(16.dp))
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (done) MojaLossColors.Forest else MojaLossColors.Error, modifier = Modifier.testTag("approve-message")) }
        if (done) ForestButton("Done", onClose, Modifier.fillMaxWidth())
        else ForestButton("Approve", onApprove, Modifier.fillMaxWidth(), enabled = code.length == 6 && !busy, busy = busy)
    }
