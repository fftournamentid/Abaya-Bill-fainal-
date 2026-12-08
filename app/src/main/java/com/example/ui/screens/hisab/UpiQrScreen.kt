package com.example.ui.screens.hisab

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.prefs.UpiProfile
import com.example.ui.MainViewModel
import com.example.ui.components.FieldLabel
import com.example.ui.components.FlatCard
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.QrCodeGenerator

@Composable
fun UpiQrScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var upiId by remember(settings.upi.upiId) { mutableStateOf(settings.upi.upiId) }
    var payeeName by remember(settings.upi.payeeName, settings.business.name) {
        mutableStateOf(settings.upi.payeeName.ifBlank { settings.business.name })
    }

    val savedUpiId = settings.upi.upiId.trim()
    val savedPayee = settings.upi.payeeName.ifBlank { settings.business.name.ifBlank { "Merchant" } }
    val upiUri = remember(savedUpiId, savedPayee) {
        if (savedUpiId.isBlank()) ""
        else "upi://pay?pa=${Uri.encode(savedUpiId)}&pn=${Uri.encode(savedPayee)}&cu=INR"
    }
    val qrMatrix = remember(upiUri) {
        if (upiUri.isBlank()) null else QrCodeGenerator.encode(upiUri)
    }

    val c = LocalAppColors.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("upi_qr_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.onBackground)
                }
                Text("Receive Payment (UPI QR)", style = MaterialTheme.typography.titleLarge, color = c.onBackground)
            }
        }

        // Scannable QR Display Card (always high-contrast black on pure white for reliable scanning)
        item {
            FlatCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (qrMatrix != null) {
                        Text(
                            text = savedPayee,
                            style = MaterialTheme.typography.titleLarge,
                            color = c.onSurface,
                        )
                        Text(
                            text = savedUpiId,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            color = c.primary,
                        )
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, c.outline),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(240.dp)
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .background(Color.White)
                                        .testTag("upi_qr_canvas")
                                ) {
                                    val n = qrMatrix.size
                                    val cell = size.width / n
                                    for (y in 0 until n) {
                                        for (x in 0 until n) {
                                            if (qrMatrix.modules[y][x]) {
                                                drawRect(
                                                    color = Color.Black,
                                                    topLeft = Offset(x * cell, y * cell),
                                                    size = Size(cell + 0.5f, cell + 0.5f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Scan with GPay, PhonePe, Paytm, or any UPI app",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mutedText,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = c.mutedText,
                            modifier = Modifier.size(64.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Save your UPI ID below to generate your payment QR code",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.mutedText,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        // UPI ID Editor Card
        item {
            FlatCard {
                Text("UPI Settings", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                Spacer(Modifier.height(6.dp))
                FieldLabel("Your UPI ID *")
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    placeholder = { Text("e.g. yourname@okicici or 9876543210@ybl") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upi_id_input"),
                )
                Spacer(Modifier.height(6.dp))
                FieldLabel("Payee / Business Name")
                OutlinedTextField(
                    value = payeeName,
                    onValueChange = { payeeName = it },
                    placeholder = { Text("Shown when customer scans QR") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { viewModel.updateUpiProfile(UpiProfile(upiId, payeeName)) },
                    enabled = upiId.trim().contains("@"),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("upi_save_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.success, contentColor = c.onSuccess),
                ) {
                    Text("Save UPI QR", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
