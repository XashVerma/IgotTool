package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*

data class FontScalePreset(
    val nameEn: String,
    val nameHi: String,
    val scale: Float,
    val badge: String
)

val fontPresets = listOf(
    FontScalePreset("Small", "छोटा", 0.85f, "85%"),
    FontScalePreset("Normal", "सामान्य", 1.0f, "100% (Default)"),
    FontScalePreset("Large", "बड़ा", 1.15f, "115%"),
    FontScalePreset("Extra Large", "बहुत बड़ा", 1.30f, "130%")
)

@Composable
fun FontSizeDialog(
    currentScale: Float,
    onScaleChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .testTag("dialog_font_size"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(GovSky100),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatSize,
                                contentDescription = null,
                                tint = GovSky700,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Font Size Adjustment",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "फ़ॉन्ट साइज़ छोटा या बड़ा करें",
                                fontSize = 11.sp,
                                color = Slate500
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Slate500)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Current Scale percentage badge
                val currentPct = (currentScale * 100).toInt()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = GovNavy900,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Current Scaling",
                                fontSize = 11.sp,
                                color = GovSky200
                            )
                            Text(
                                text = "$currentPct%",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        // Fine tuning +/-
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledIconButton(
                                onClick = {
                                    val next = ((currentScale - 0.05f) * 100).toInt() / 100f
                                    onScaleChange(next.coerceAtLeast(0.75f))
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Slate700),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Text("A-", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }

                            FilledIconButton(
                                onClick = {
                                    val next = ((currentScale + 0.05f) * 100).toInt() / 100f
                                    onScaleChange(next.coerceAtMost(1.40f))
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = GovSky600),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Text("A+", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Presets list
                Text(
                    text = "Presets / प्रीसेट विकल्प:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Slate700
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    fontPresets.forEach { preset ->
                        val isSelected = kotlin.math.abs(currentScale - preset.scale) < 0.03f
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onScaleChange(preset.scale) },
                            color = if (isSelected) GovSky50 else Slate50,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) GovSky600 else Slate200
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { onScaleChange(preset.scale) },
                                        colors = RadioButtonDefaults.colors(selectedColor = GovSky600)
                                    )
                                    Column {
                                        Text(
                                            text = "${preset.nameEn} • ${preset.nameHi}",
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) GovSky900 else Slate800
                                        )
                                    }
                                }

                                Surface(
                                    color = if (isSelected) GovSky100 else Slate200,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = preset.badge,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) GovSky800 else Slate700,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live Preview Box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Slate100,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Slate300)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "फ़ॉन्ट प्रीव्यू / Live Preview:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Slate500
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Constable Satya Prakash Rai • UP Police, District Basti",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Slate900
                        )
                        Text(
                            text = "Course: Orientation Module on Mission LiFE • 100% Completed",
                            fontSize = 11.sp,
                            color = GovSky700
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bottom Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onScaleChange(1.0f) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset (100%)", fontSize = 12.sp)
                    }

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = GovSky600),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("OK / Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
