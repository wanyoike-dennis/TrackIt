package com.inventsolutions.trackit.ui.screens.profile

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import com.inventsolutions.trackit.ui.theme.TrackItEmerald
import com.inventsolutions.trackit.ui.theme.TrackItNavy

private const val PROFILE_PREFS = "trackit_personal_profile"

@Composable
fun ProfileScreen(
    onOpenPersonalInformation: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenMpesaImport: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val preferences = context.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE)
    val fullName = preferences.getString("full_name", "").orEmpty()
    val email = preferences.getString("email", "").orEmpty()
    val phone = preferences.getString("phone", "").orEmpty()
    val location = preferences.getString("location", "").orEmpty()
    val initials = fullName.trim().split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "P" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Brand-led header and profile identity.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        listOf(TrackItNavy, Color(0xFF174B40))
                    ),
                    shape = RoundedCornerShape(26.dp)
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    TrackItIcon(
                        R.drawable.ic_lucide_arrow_left,
                        "Back",
                        tint = Color.White
                    )
                }
                Text(
                    "Settings",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                TrackItIcon(
                    R.drawable.ic_lucide_settings,
                    "Settings",
                    tint = Color.White.copy(alpha = 0.78f),
                    size = 21.dp
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "Make TrackIt yours.",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    "Your preferences, your control.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFBFD2CC)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipIfNeeded()
                    .clickable(onClick = onOpenPersonalInformation)
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF28574D)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            initials,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        fullName.ifBlank { "Your profile" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        when {
                            email.isNotBlank() -> email
                            phone.isNotBlank() -> phone
                            else -> "Add your personal details"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFBFD2CC)
                    )
                }
                TrackItIcon(
                    R.drawable.ic_lucide_chevron_right,
                    "Edit profile",
                    tint = Color(0xFFBFD2CC),
                    size = 20.dp
                )
            }
            if (location.isNotBlank()) {
                Text(
                    location,
                    modifier = Modifier.padding(start = 61.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFBFD2CC)
                )
            }
        }

        // Preferences are grouped together in one continuous surface.
        SettingsSection(title = "PERSONALIZATION") {
            SettingsRow(
                title = "Personal information",
                subtitle = "Name, email, phone and location",
                icon = { TrackItIcon(R.drawable.ic_lucide_user, null, tint = MaterialTheme.colorScheme.primary, size = 21.dp) },
                onClick = onOpenPersonalInformation
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsRow(
                title = "Appearance",
                subtitle = "Choose light, dark or system theme",
                icon = { TrackItIcon(R.drawable.ic_lucide_settings, null, tint = MaterialTheme.colorScheme.primary, size = 21.dp) },
                onClick = onOpenAppearance
            )
        }

        // Financial data actions share a single grouped panel.
        SettingsSection(title = "FINANCIAL DATA") {
            SettingsRow(
                title = "Backup & Restore",
                subtitle = "Manage copies of your financial records",
                icon = { Text("⇅", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
                onClick = onOpenBackupRestore
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsRow(
                title = "Bank & M-Pesa SMS import",
                subtitle = "Manage supported transaction detection",
                icon = { Text("K", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                onClick = onOpenMpesaImport
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                "TRACKIT",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Your personal finance companion",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "VERSION 1.0",
                style = MaterialTheme.typography.labelSmall,
                color = TrackItEmerald
            )
        }
        Spacer(Modifier.size(4.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Box(
                modifier = Modifier.size(42.dp),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TrackItIcon(
            R.drawable.ic_lucide_chevron_right,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            size = 19.dp
        )
    }
}
