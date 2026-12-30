package com.stickbridge.app.ui.miuix

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.app.domain.model.AppThemeMode
import com.stickbridge.app.ui.settings.SettingsViewModel

/**
 * Matches the KernelSU Miuix Theme screen (side-by-side Light/Dark preview cards,
 * Follow system switch, and Enable Monet switch).
 */
@Composable
fun MiuixThemeScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isDarkSelected = settings.themeMode == AppThemeMode.DARK
    val isLightSelected = settings.themeMode == AppThemeMode.LIGHT
    val followSystem = settings.themeMode == AppThemeMode.SYSTEM

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MiuixTopBar(title = "Theme", onBack = onBack)

            // Side-by-side visual Light / Dark preview cards matching screenshot 2
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ThemePreviewCard(
                    label = "Light",
                    isDarkPreview = false,
                    selected = isLightSelected,
                    onClick = { viewModel.setThemeMode(AppThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f)
                )
                ThemePreviewCard(
                    label = "Dark",
                    isDarkPreview = true,
                    selected = isDarkSelected,
                    onClick = { viewModel.setThemeMode(AppThemeMode.DARK) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Follow system + Enable Monet card
            MiuixCard {
                MiuixPreferenceRow(
                    title = "Follow system",
                    trailing = {
                        MiuixSwitch(
                            checked = followSystem,
                            onCheckedChange = { checked ->
                                viewModel.setThemeMode(
                                    if (checked) AppThemeMode.SYSTEM else AppThemeMode.DARK
                                )
                            }
                        )
                    }
                )
                MiuixDivider()
                MiuixPreferenceRow(
                    title = "Enable Monet",
                    trailing = {
                        MiuixSwitch(
                            checked = settings.dynamicColors,
                            onCheckedChange = viewModel::setDynamicColors
                        )
                    }
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ThemePreviewCard(
    label: String,
    isDarkPreview: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradient = if (isDarkPreview) {
        Brush.verticalGradient(listOf(Color(0xFF1D4F9B), Color(0xFF42A5F5)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF3E8BFF), Color(0xFF7BC8FF)))
    }
    val mockCardColor = if (isDarkPreview) Color(0x88334E73) else Color(0x88DCEBFF)
    val mockBarColor = if (isDarkPreview) Color(0x998EAED9) else Color(0x995B87BA)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.95f)
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(22.dp),
            border = if (selected) {
                BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
            } else {
                BorderStroke(0.5.dp, Color.Transparent)
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(gradient)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(mockCardColor)
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.8f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(mockBarColor)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(mockBarColor.copy(alpha = 0.7f))
                                )
                            }
                        }
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
