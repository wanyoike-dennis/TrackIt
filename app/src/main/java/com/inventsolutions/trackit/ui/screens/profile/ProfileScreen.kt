package com.inventsolutions.trackit.ui.screens.profile

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.R
import com.inventsolutions.trackit.ui.components.TrackItIcon
import com.inventsolutions.trackit.ui.theme.TrackItNavy
import com.inventsolutions.trackit.data.local.ExpenseCategory
import com.inventsolutions.trackit.data.local.FinancialAccount
import com.inventsolutions.trackit.data.local.RecurringTransaction

private const val PROFILE_PREFS = "trackit_personal_profile"

@Composable
fun ProfileScreen(
    selectedMode: String,
    onModeSelected: (String) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    autoBackupFolder: String?,
    autoBackupEnabled: Boolean,
    autoBackupStatus: String,
    onChooseAutoBackupFolder: () -> Unit,
    onAutoBackupEnabledChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    accounts: List<FinancialAccount>,
    categories: List<ExpenseCategory>,
    categoryError: String?,
    onClearCategoryError: () -> Unit,
    onCreateCategory: (String, String, Long?) -> Unit,
    onRenameCategory: (Long, String) -> Unit,
    onDeactivateCategory: (Long) -> Unit,
    onRestoreCategory: (Long) -> Unit,
    recurringTransactions: List<RecurringTransaction>,
    onAddPayday: (String, Long, String, Long, Long, String) -> Unit,
    onUpdatePayday: (RecurringTransaction) -> Unit,
    onSetPaydayActive: (RecurringTransaction, Boolean) -> Unit,
    onDeletePayday: (Long) -> Unit,
    smsImportContent: @Composable (onClose: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences(PROFILE_PREFS, Context.MODE_PRIVATE) }
    var fullName by remember { mutableStateOf(preferences.getString("full_name", "").orEmpty()) }
    var email by remember { mutableStateOf(preferences.getString("email", "").orEmpty()) }
    var phone by remember { mutableStateOf(preferences.getString("phone", "").orEmpty()) }
    var location by remember { mutableStateOf(preferences.getString("location", "").orEmpty()) }
    var expandedSection by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (expandedSection != null) expandedSection = null else onBack()
    }

    fun closePersonalInformation() {
        fullName = preferences.getString("full_name", "").orEmpty()
        email = preferences.getString("email", "").orEmpty()
        phone = preferences.getString("phone", "").orEmpty()
        location = preferences.getString("location", "").orEmpty()
        expandedSection = null
    }

    val initials = fullName.trim().split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "P" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)),
                    shape = RoundedCornerShape(26.dp)
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "Make TrackIt yours.",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    "Your preferences, your control.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        expandedSection = if (expandedSection == "profile") null else "profile"
                    }
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            initials,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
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
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        when {
                            email.isNotBlank() -> email
                            phone.isNotBlank() -> phone
                            else -> "Add your personal details"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    if (location.isNotBlank()) {
                        Text(location, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
                Text(
                    if (expandedSection == "profile") "⌃" else "⌄",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            if (expandedSection == "profile") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.08f)
                ) {
                    PersonalInformationScreen(
                        onBack = ::closePersonalInformation,
                        embedded = true
                    )
                }
            }
        }

        SettingsSection(title = "PERSONALIZATION") {
            ExpandableSettingsRow(
                title = "Appearance",
                subtitle = "Choose light, dark or system theme",
                icon = { TrackItIcon(R.drawable.ic_lucide_settings, null, tint = MaterialTheme.colorScheme.primary, size = 21.dp) },
                expanded = expandedSection == "appearance",
                onClick = { expandedSection = if (expandedSection == "appearance") null else "appearance" }
            ) {
                AppearanceScreen(
                    selectedMode = selectedMode,
                    onModeSelected = onModeSelected,
                    onBack = { expandedSection = null },
                    embedded = true
                )
            }
        }

        SettingsSection(title = "FINANCIAL DATA") {
            ExpandableSettingsRow(
                title = "Categories",
                subtitle = "Organize income and expenses into main categories and subcategories",
                icon = { Text("▦", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                expanded = expandedSection == "categories",
                onClick = { expandedSection = if (expandedSection == "categories") null else "categories" }
            ) {
                CategoryManagementScreen(
                    categories = categories,
                    errorMessage = categoryError,
                    onClearError = onClearCategoryError,
                    onCreate = onCreateCategory,
                    onRename = onRenameCategory,
                    onDeactivate = onDeactivateCategory,
                    onRestore = onRestoreCategory
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ExpandableSettingsRow(
                title = "Payday Automation",
                subtitle = "Automatically record expected salary or regular income",
                icon = { Text("↻", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                expanded = expandedSection == "payday",
                onClick = { expandedSection = if (expandedSection == "payday") null else "payday" }
            ) {
                PaydayAutomationScreen(
                    accounts = accounts,
                    schedules = recurringTransactions,
                    onAdd = onAddPayday,
                    onUpdate = onUpdatePayday,
                    onSetActive = onSetPaydayActive,
                    onDelete = onDeletePayday
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ExpandableSettingsRow(
                title = "Backup & Restore",
                subtitle = "Manage copies of your financial records",
                icon = { Text("⇅", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) },
                expanded = expandedSection == "backup",
                onClick = { expandedSection = if (expandedSection == "backup") null else "backup" }
            ) {
                BackupRestoreScreen(
                    onBack = { expandedSection = null },
                    onExportBackup = onExportBackup,
                    onRestoreBackup = onRestoreBackup,
                    autoBackupFolder = autoBackupFolder,
                    autoBackupEnabled = autoBackupEnabled,
                    autoBackupStatus = autoBackupStatus,
                    onChooseAutoBackupFolder = onChooseAutoBackupFolder,
                    onAutoBackupEnabledChanged = onAutoBackupEnabledChanged,
                    embedded = true
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ExpandableSettingsRow(
                title = "Bank & M-Pesa SMS import",
                subtitle = "Manage supported transaction detection",
                icon = { Text("K", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                expanded = expandedSection == "sms",
                onClick = { expandedSection = if (expandedSection == "sms") null else "sms" }
            ) {
                smsImportContent { expandedSection = null }
            }
        }

        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp),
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
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.size(4.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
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
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(horizontal = 15.dp), content = content)
        }
    }
}

@Composable
private fun ExpandableSettingsRow(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    expanded: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) { icon() }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                if (expanded) "⌃" else "⌄",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expanded) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}
