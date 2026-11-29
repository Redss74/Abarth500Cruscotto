package com.abarth595.obdtelemetry.ui

import android.bluetooth.BluetoothDevice
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.abarth595.obdtelemetry.bluetooth.AbarthTelemetryData
import kotlin.math.cos
import kotlin.math.sin

val AbarthOrange = Color(0xFFFF6A00)
val AbarthRed = Color(0xFFE61919)
val CarbonDark = Color(0xFF121212)
val CarbonPanel = Color(0xFF1A1A1A)
val SuccessGreen = Color(0xFF2ECC71)

const val DEFAULT_HEADER_TITLE = "Abarth 595 Competizione"

enum class DashboardTemplate(val title: String, val subtitle: String) {
    TEMPLATE_1("Template 1 – Completo", "3 Quadranti (RPM, Velocità digitale, Turbo 2.5 bar) + 4 Dati"),
    TEMPLATE_2("Template 2 – Focus Turbo", "Quadrante grande Turbo 2.5 bar + Griglia 2x2 Temperatura/Volt")
}

@Composable
fun AbarthDashboardScreen(
    data: AbarthTelemetryData,
    pairedDevices: List<BluetoothDevice>,
    onConnectDevice: (BluetoothDevice) -> Unit,
    onDisconnect: () -> Unit,
    onMenuOpened: () -> Unit = {},
    tankCapacityLiters: Float = 35f,
    onTankCapacityChange: (Float) -> Unit = {}
) {
    val fuelText = data.fuelPercentAvg
        ?.let { String.format("%.1f L", it / 100f * tankCapacityLiters) }
        ?: "-- L"
    var selectedTemplate by remember { mutableStateOf(DashboardTemplate.TEMPLATE_1) }
    var customHeaderTitle by remember { mutableStateOf(DEFAULT_HEADER_TITLE) }
    var isMenuOpen by remember { mutableStateOf(false) }

    var showConnectedBanner by remember { mutableStateOf(false) }
    LaunchedEffect(data.isConnected) {
        showConnectedBanner = data.isConnected
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1B1512), CarbonDark, Color(0xFF1B1512))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(
                                color = if (data.isConnected) SuccessGreen else Color.Gray,
                                shape = CircleShape
                            )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (data.isConnected) "OBD2 CONNESSO (READ-ONLY)" else "OBD2 NON CONNESSO",
                        color = if (data.isConnected) SuccessGreen else Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(AbarthRed, RoundedCornerShape(3.dp))
                            .border(1.dp, Color(0xFFFFD700), RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = customHeaderTitle.ifBlank { DEFAULT_HEADER_TITLE },
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic
                    )
                }

                Row(
                    modifier = Modifier
                        .background(CarbonPanel, RoundedCornerShape(8.dp))
                        .border(1.dp, AbarthOrange, RoundedCornerShape(8.dp))
                        .clickable {
                            onMenuOpened()
                            isMenuOpen = true
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Menu",
                        tint = AbarthOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MENU",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            AnimatedVisibility(
                visible = showConnectedBanner,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(SuccessGreen.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                        .border(1.dp, SuccessGreen, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Connessione avvenuta con successo! Lettura dati OBD2 attiva (Sola Lettura).",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "OK",
                        color = SuccessGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable { showConnectedBanner = false }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            when (selectedTemplate) {
                DashboardTemplate.TEMPLATE_1 -> {
                    MockupOneLayout(
                        data = data,
                        fuelText = fuelText,
                        modifier = Modifier.weight(1f)
                    )
                }
                DashboardTemplate.TEMPLATE_2 -> {
                    MockupTwoLayout(
                        data = data,
                        fuelText = fuelText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (isMenuOpen) {
            AppControlMenuDialog(
                isConnected = data.isConnected,
                statusMessage = data.statusMessage,
                vin = data.vin,
                tankCapacityLiters = tankCapacityLiters,
                onSaveTankCapacity = onTankCapacityChange,
                pairedDevices = pairedDevices,
                selectedTemplate = selectedTemplate,
                currentHeaderTitle = customHeaderTitle,
                onSelectTemplate = { selectedTemplate = it },
                onSaveHeaderTitle = { customHeaderTitle = it },
                onConnectDevice = onConnectDevice,
                onDisconnect = onDisconnect,
                onDismiss = { isMenuOpen = false }
            )
        }
    }
}

@Composable
fun AppControlMenuDialog(
    isConnected: Boolean,
    statusMessage: String,
    vin: String,
    tankCapacityLiters: Float,
    onSaveTankCapacity: (Float) -> Unit,
    pairedDevices: List<BluetoothDevice>,
    selectedTemplate: DashboardTemplate,
    currentHeaderTitle: String,
    onSelectTemplate: (DashboardTemplate) -> Unit,
    onSaveHeaderTitle: (String) -> Unit,
    onConnectDevice: (BluetoothDevice) -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    var showDevicePicker by remember { mutableStateOf(false) }
    var draftTitle by remember(currentHeaderTitle) { mutableStateOf(currentHeaderTitle) }
    var draftTank by remember(tankCapacityLiters) { mutableStateOf(String.format("%.0f", tankCapacityLiters)) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .background(CarbonPanel, RoundedCornerShape(14.dp))
                .border(1.5.dp, AbarthOrange, RoundedCornerShape(14.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MENU TELEMETRIA OBD2",
                    color = AbarthOrange,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Chiudi", tint = Color.White)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF222222), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connessione Adattatore OBD2",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (isConnected) "Connessione avvenuta ($statusMessage)" else statusMessage,
                            color = if (isConnected) SuccessGreen else Color.LightGray,
                            fontSize = 11.sp
                        )
                        if (isConnected) {
                            Text(
                                text = "VIN: " + vin.ifBlank { "non fornito dalla centralina" },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isConnected) {
                                onDisconnect()
                            } else {
                                showDevicePicker = !showDevicePicker
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isConnected) AbarthRed else AbarthOrange
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isConnected) "Disconnetti" else "Connetti",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                if (showDevicePicker && !isConnected) {
                    if (pairedDevices.isEmpty()) {
                        Text(
                            text = "Nessun connettore OBD2 associato. Abbinare prima il dispositivo nelle impostazioni Bluetooth (PIN 1234).",
                            color = Color(0xFFFFB74D),
                            fontSize = 11.sp
                        )
                    } else {
                        pairedDevices.forEach { device ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF2E2E2E), RoundedCornerShape(6.dp))
                                    .clickable {
                                        showDevicePicker = false
                                        onConnectDevice(device)
                                    }
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = device.name ?: "OBD-II Adapter",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Seleziona >",
                                    color = AbarthOrange,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Scegli il Template Schermata:",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardTemplate.values().forEach { template ->
                        val isSelected = selectedTemplate == template
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    if (isSelected) AbarthOrange.copy(alpha = 0.2f) else Color(0xFF222222),
                                    RoundedCornerShape(8.dp)
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) AbarthOrange else Color.DarkGray,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectTemplate(template) }
                                .padding(8.dp)
                        ) {
                            Text(
                                text = template.title,
                                color = if (isSelected) AbarthOrange else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = template.subtitle,
                                color = Color.LightGray,
                                fontSize = 10.sp,
                                lineHeight = 13.sp
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF222222), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Capacità serbatoio (litri):",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftTank,
                        onValueChange = { draftTank = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = AbarthOrange,
                            unfocusedBorderColor = Color.Gray,
                            cursorColor = AbarthOrange
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp)
                    )
                    Button(
                        onClick = {
                            draftTank.replace(',', '.').toFloatOrNull()
                                ?.coerceIn(10f, 100f)
                                ?.let { onSaveTankCapacity(it) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AbarthOrange),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Applica", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF222222), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Testo Intestazione Schermo (modificabile):",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = AbarthOrange,
                            unfocusedBorderColor = Color.Gray,
                            cursorColor = AbarthOrange
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp)
                    )

                    Button(
                        onClick = {
                            onSaveHeaderTitle(draftTitle.trim().ifBlank { DEFAULT_HEADER_TITLE })
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AbarthOrange),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Applica", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    TextButton(
                        onClick = {
                            draftTitle = DEFAULT_HEADER_TITLE
                            onSaveHeaderTitle(DEFAULT_HEADER_TITLE)
                        }
                    ) {
                        Text("Default", color = Color.LightGray, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun MockupOneLayout(data: AbarthTelemetryData, fuelText: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RpmGauge(
                rpm = data.rpm,
                modifier = Modifier
                    .weight(0.95f)
                    .aspectRatio(1f)
                    .padding(4.dp)
            )
            SpeedGauge(
                speedKmh = data.speedKmh,
                modifier = Modifier
                    .weight(1.1f)
                    .aspectRatio(1f)
                    .padding(2.dp)
            )
            TurboGauge(
                turboBar = data.turboBar,
                modifier = Modifier
                    .weight(0.95f)
                    .aspectRatio(1f)
                    .padding(4.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .background(CarbonPanel, RoundedCornerShape(8.dp))
                .border(1.dp, AbarthOrange.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DigitalReadoutItem("Temp. Acqua:", "${data.waterTempC} °C", Modifier.weight(1f))
            VerticalDivider()
            DigitalReadoutItem("Temp. Aria:", "${data.intakeTempC} °C", Modifier.weight(1f))
            VerticalDivider()
            DigitalReadoutItem("Volt. Batteria:", String.format("%.1f V", data.batteryVoltage), Modifier.weight(1f))
            VerticalDivider()
            DigitalReadoutItem("Carburante:", fuelText, Modifier.weight(1f))
        }
    }
}

@Composable
fun MockupTwoLayout(data: AbarthTelemetryData, fuelText: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            TurboGauge(
                turboBar = data.turboBar,
                modifier = Modifier
                    .fillMaxHeight(0.95f)
                    .aspectRatio(1f)
            )
        }

        Column(
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight()
                .background(CarbonPanel, RoundedCornerShape(10.dp))
                .border(1.dp, AbarthOrange.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                DigitalReadoutItem(
                    label = "Volt. Batteria:",
                    value = String.format("%.1f V", data.batteryVoltage),
                    modifier = Modifier.weight(1f),
                    large = true
                )
                VerticalDivider()
                DigitalReadoutItem(
                    label = "Carburante:",
                    value = fuelText,
                    modifier = Modifier.weight(1f),
                    large = true
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(AbarthOrange.copy(alpha = 0.5f))
            )

            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                DigitalReadoutItem(
                    label = "Temp. Acqua:",
                    value = "${data.waterTempC} °C",
                    modifier = Modifier.weight(1f),
                    large = true
                )
                VerticalDivider()
                DigitalReadoutItem(
                    label = "Temp. Aria:",
                    value = "${data.intakeTempC} °C",
                    modifier = Modifier.weight(1f),
                    large = true
                )
            }
        }
    }
}

@Composable
fun DigitalReadoutItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    large: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            color = AbarthOrange,
            fontSize = if (large) 16.sp else 12.sp,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = if (large) 34.sp else 24.sp,
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Italic
        )
    }
}

@Composable
fun VerticalDivider() {
    Box(
        modifier = Modifier
            .fillMaxHeight(0.75f)
            .width(1.dp)
            .background(AbarthOrange.copy(alpha = 0.5f))
    )
}

private fun DrawScope.drawGaugeNumber(
    measurer: TextMeasurer,
    text: String,
    center: Offset,
    distance: Float,
    angleDeg: Float,
    color: Color,
    sizePx: Float
) {
    val rad = Math.toRadians(angleDeg.toDouble())
    val layout = measurer.measure(
        text = text,
        style = TextStyle(
            color = color,
            fontSize = sizePx.toSp(),
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Italic
        )
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(
            center.x + cos(rad).toFloat() * distance - layout.size.width / 2f,
            center.y + sin(rad).toFloat() * distance - layout.size.height / 2f
        )
    )
}

@Composable
fun RpmGauge(rpm: Int, modifier: Modifier = Modifier) {
    val animatedRpm by animateFloatAsState(
        targetValue = rpm.coerceIn(0, 8000).toFloat(),
        animationSpec = tween(durationMillis = 80),
        label = "rpmAnim"
    )
    val measurer = rememberTextMeasurer()

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(color = Color(0xFF2B2B2B), radius = radius)
            drawCircle(color = Color(0xFF0E0E0E), radius = radius * 0.92f)
            drawCircle(color = Color.LightGray, radius = radius * 0.92f, style = Stroke(width = 3f))

            val startAngle = 135f
            val sweepTotal = 270f

            // Zona rossa 6000-8000 giri
            drawArc(
                color = AbarthRed,
                startAngle = startAngle + sweepTotal * 0.75f,
                sweepAngle = sweepTotal * 0.25f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.84f, center.y - radius * 0.84f),
                size = Size(radius * 1.68f, radius * 1.68f),
                style = Stroke(width = radius * 0.08f)
            )

            for (i in 0..40) {
                val angleDeg = startAngle + (i / 40f) * sweepTotal
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 5 == 0
                val innerR = radius * if (isMajor) 0.72f else 0.78f
                val outerR = radius * 0.86f
                val tickColor = if (i >= 30) AbarthRed else Color.White

                drawLine(
                    color = tickColor,
                    start = Offset(center.x + cos(angleRad).toFloat() * innerR, center.y + sin(angleRad).toFloat() * innerR),
                    end = Offset(center.x + cos(angleRad).toFloat() * outerR, center.y + sin(angleRad).toFloat() * outerR),
                    strokeWidth = if (isMajor) 4f else 2f
                )

                // Numeri: 0..8 (x1000 giri/min)
                if (isMajor) {
                    drawGaugeNumber(
                        measurer = measurer,
                        text = (i / 5).toString(),
                        center = center,
                        distance = radius * 0.57f,
                        angleDeg = angleDeg,
                        color = if (i >= 30) AbarthRed else Color.White,
                        sizePx = radius * 0.15f
                    )
                }
            }

            val needleAngle = startAngle + (animatedRpm / 8000f) * sweepTotal
            val needleRad = Math.toRadians(needleAngle.toDouble())
            drawLine(
                color = AbarthRed,
                start = center,
                end = Offset(
                    center.x + cos(needleRad).toFloat() * (radius * 0.70f),
                    center.y + sin(needleRad).toFloat() * (radius * 0.70f)
                ),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
            drawCircle(color = Color(0xFF333333), radius = radius * 0.14f, center = center)
        }

        Column(
            modifier = Modifier.offset(y = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("$rpm", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic)
            Text("Giri Motore", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
        }
    }
}

@Composable
fun SpeedGauge(speedKmh: Int, modifier: Modifier = Modifier) {
    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh.coerceIn(0, 240).toFloat(),
        animationSpec = tween(durationMillis = 80),
        label = "speedAnim"
    )
    val measurer = rememberTextMeasurer()

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(color = Color(0xFF222222), radius = radius)
            drawCircle(color = Color(0xFF0A0A0A), radius = radius * 0.93f)
            drawCircle(color = AbarthOrange, radius = radius * 0.93f, style = Stroke(width = 4f))

            val startAngle = 135f
            val sweepTotal = 270f
            for (i in 0..48) {
                val angleDeg = startAngle + (i / 48f) * sweepTotal
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 4 == 0
                val innerR = radius * if (isMajor) 0.74f else 0.80f
                val outerR = radius * 0.88f

                drawLine(
                    color = Color.White,
                    start = Offset(center.x + cos(angleRad).toFloat() * innerR, center.y + sin(angleRad).toFloat() * innerR),
                    end = Offset(center.x + cos(angleRad).toFloat() * outerR, center.y + sin(angleRad).toFloat() * outerR),
                    strokeWidth = if (isMajor) 4f else 2f
                )

                // Numeri ogni 20 km/h: 0, 20, 40 ... 240
                if (isMajor) {
                    drawGaugeNumber(
                        measurer = measurer,
                        text = (i * 5).toString(),
                        center = center,
                        distance = radius * 0.62f,
                        angleDeg = angleDeg,
                        color = Color.White,
                        sizePx = radius * 0.10f
                    )
                }
            }

            val needleAngle = startAngle + (animatedSpeed / 240f) * sweepTotal
            val needleRad = Math.toRadians(needleAngle.toDouble())
            drawLine(
                color = AbarthRed,
                start = Offset(
                    center.x + cos(needleRad).toFloat() * (radius * 0.44f),
                    center.y + sin(needleRad).toFloat() * (radius * 0.44f)
                ),
                end = Offset(
                    center.x + cos(needleRad).toFloat() * (radius * 0.84f),
                    center.y + sin(needleRad).toFloat() * (radius * 0.84f)
                ),
                strokeWidth = 8f,
                cap = StrokeCap.Round
            )

            // Disco centrale (sopra la base della lancetta)
            drawCircle(color = Color(0xFF141414), radius = radius * 0.44f, center = center)
            drawCircle(color = AbarthOrange, radius = radius * 0.44f, center = center, style = Stroke(width = 2.5f))
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$speedKmh",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic
            )
            Text(
                text = "km/h",
                color = Color.LightGray,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic
            )
        }

        Column(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Velocità", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
        }
    }
}

@Composable
fun TurboGauge(turboBar: Float, modifier: Modifier = Modifier) {
    val animatedTurbo by animateFloatAsState(
        targetValue = turboBar.coerceIn(0f, 2.5f),
        animationSpec = tween(durationMillis = 70),
        label = "turboAnim"
    )
    val measurer = rememberTextMeasurer()

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(color = Color(0xFF282828), radius = radius)
            drawCircle(color = Color(0xFF0D0D0D), radius = radius * 0.92f)
            drawCircle(color = Color.White.copy(alpha = 0.85f), radius = radius * 0.92f, style = Stroke(width = 3f))

            val startAngle = 135f
            val sweepTotal = 270f

            // Zona rossa 2.0-2.5 bar
            drawArc(
                color = AbarthRed,
                startAngle = startAngle + sweepTotal * 0.8f,
                sweepAngle = sweepTotal * 0.2f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.84f, center.y - radius * 0.84f),
                size = Size(radius * 1.68f, radius * 1.68f),
                style = Stroke(width = radius * 0.08f)
            )

            for (i in 0..25) {
                val angleDeg = startAngle + (i / 25f) * sweepTotal
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 5 == 0
                val innerR = radius * if (isMajor) 0.72f else 0.78f
                val outerR = radius * 0.86f
                val tickColor = if (i >= 20) AbarthRed else Color.White

                drawLine(
                    color = tickColor,
                    start = Offset(center.x + cos(angleRad).toFloat() * innerR, center.y + sin(angleRad).toFloat() * innerR),
                    end = Offset(center.x + cos(angleRad).toFloat() * outerR, center.y + sin(angleRad).toFloat() * outerR),
                    strokeWidth = if (isMajor) 4f else 2f
                )

                // Numeri: 0, 0.5, 1.0, 1.5, 2.0, 2.5 bar
                if (isMajor) {
                    val bar = (i / 5) * 0.5f
                    drawGaugeNumber(
                        measurer = measurer,
                        text = if (i == 0) "0" else String.format("%.1f", bar),
                        center = center,
                        distance = radius * 0.57f,
                        angleDeg = angleDeg,
                        color = if (i >= 20) AbarthRed else Color.White,
                        sizePx = radius * 0.13f
                    )
                }
            }

            val activeLeds = ((animatedTurbo / 2.5f) * 5).toInt()
            for (ledIndex in 0 until 5) {
                val ledX = center.x + (ledIndex - 2) * (radius * 0.13f)
                val ledY = center.y - radius * 0.25f
                drawCircle(
                    color = if (ledIndex < activeLeds) AbarthRed else Color(0xFF3A1515),
                    radius = radius * 0.038f,
                    center = Offset(ledX, ledY)
                )
            }

            val needleAngle = startAngle + (animatedTurbo / 2.5f) * sweepTotal
            val needleRad = Math.toRadians(needleAngle.toDouble())
            drawLine(
                color = AbarthRed,
                start = center,
                end = Offset(
                    center.x + cos(needleRad).toFloat() * (radius * 0.70f),
                    center.y + sin(needleRad).toFloat() * (radius * 0.70f)
                ),
                strokeWidth = 7f,
                cap = StrokeCap.Round
            )
            drawCircle(color = Color(0xFF2B2B2B), radius = radius * 0.14f, center = center)
        }

        Column(
            modifier = Modifier.offset(y = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(String.format("%.2f", turboBar), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic)
            Text("Pressione", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
            Text("Turbo", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
        }
    }
}
