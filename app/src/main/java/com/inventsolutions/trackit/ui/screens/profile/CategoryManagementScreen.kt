package com.inventsolutions.trackit.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.data.local.ExpenseCategory
import com.inventsolutions.trackit.ui.components.CategoryIcon

@Composable
fun CategoryManagementScreen(
    categories: List<ExpenseCategory>,
    errorMessage: String?,
    onClearError: () -> Unit,
    onCreate: (String, String, Long?) -> Unit,
    onRename: (Long, String) -> Unit,
    onDeactivate: (Long) -> Unit,
    onRestore: (Long) -> Unit
) {
    var selectedType by remember { mutableStateOf(ExpenseCategory.EXPENSE) }
    var showCreate by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var deactivatingCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var newName by remember { mutableStateOf("") }
    var parentId by remember { mutableStateOf<Long?>(null) }
    var parentMenuExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = showCreate || editingCategory != null || deactivatingCategory != null) {
        showCreate = false
        editingCategory = null
        deactivatingCategory = null
        onClearError()
    }

    val active = categories.filter { it.transactionType == selectedType && it.isActive }
    val parents = active.filter { it.parentCategoryId == null }.sortedBy { it.name.lowercase() }
    val children = active.filter { it.parentCategoryId != null }
    val inactiveCategories = categories.filter { it.transactionType == selectedType && !it.isActive }
        .sortedBy { it.name.lowercase() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp),
            color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${active.size} active", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("${inactiveCategories.size} hidden", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (selectedType == ExpenseCategory.EXPENSE) "Expense groups" else "Income sources",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(ExpenseCategory.EXPENSE to "Expenses", ExpenseCategory.INCOME to "Income").forEach { (type, label) ->
                if (selectedType == type) {
                    Button(onClick = { selectedType = type }) { Text(label) }
                } else {
                    OutlinedButton(onClick = { selectedType = type }) { Text(label) }
                }
            }
        }
        Text(
            if (selectedType == ExpenseCategory.EXPENSE)
                "Group everyday spending into main categories and optional subcategories."
            else "Keep income sources separate from everyday spending.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (parents.isEmpty()) {
            Text("No active categories yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parents.forEach { parent ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(13.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryIcon(parent.name, parent.iconKey, size = 26.dp)
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(parent.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (children.any { it.parentCategoryId == parent.id }) "Main category" else "Category",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            editingCategory = parent
                            newName = parent.name
                            onClearError()
                        }) { Text("Rename") }
                        TextButton(onClick = { deactivatingCategory = parent }) { Text("Hide") }
                    }
                    children.filter { it.parentCategoryId == parent.id }
                        .sortedBy { it.name.lowercase() }
                        .forEach { child ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryIcon(child.name, child.iconKey, size = 21.dp)
                                Spacer(Modifier.size(10.dp))
                                Text(child.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = {
                                    editingCategory = child
                                    newName = child.name
                                    onClearError()
                                }) { Text("Rename") }
                                TextButton(onClick = { deactivatingCategory = child }) { Text("Hide") }
                            }
                        }
                }
            }
        }
        if (inactiveCategories.isNotEmpty()) {
            Text("Hidden categories", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            inactiveCategories.forEach { hidden ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CategoryIcon(hidden.name, hidden.iconKey, size = 22.dp)
                    Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(hidden.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (hidden.parentCategoryId == null) "Main category" else "Subcategory",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { onRestore(hidden.id) }) { Text("Restore") }
                }
            }
            Text(
                "Hidden categories are excluded from new entries. Historical transactions remain available in reports.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!errorMessage.isNullOrBlank()) {
            Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedButton(onClick = {
            newName = ""
            parentId = null
            showCreate = true
            onClearError()
        }, modifier = Modifier.fillMaxWidth()) {
            Text("＋ Add category")
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false; onClearError() },
            title = { Text("Add ${if (selectedType == ExpenseCategory.EXPENSE) "expense" else "income"} category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Category name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (selectedType == ExpenseCategory.EXPENSE) {
                        Column {
                            OutlinedButton(onClick = { parentMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(parents.firstOrNull { it.id == parentId }?.name ?: "Main category (no parent)")
                            }
                            DropdownMenu(expanded = parentMenuExpanded, onDismissRequest = { parentMenuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("Main category (no parent)") },
                                    onClick = { parentId = null; parentMenuExpanded = false }
                                )
                                parents.forEach { parent ->
                                    DropdownMenuItem(
                                        text = { Text(parent.name) },
                                        onClick = { parentId = parent.id; parentMenuExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreate(newName, selectedType, parentId)
                    showCreate = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false; onClearError() }) { Text("Cancel") } }
        )
    }

    editingCategory?.let { category ->
        AlertDialog(
            onDismissRequest = { editingCategory = null; onClearError() },
            title = { Text("Rename category") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Category name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(category.id, newName)
                    editingCategory = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingCategory = null; onClearError() }) { Text("Cancel") } }
        )
    }

    deactivatingCategory?.let { category ->
        AlertDialog(
            onDismissRequest = { deactivatingCategory = null },
            title = { Text("Hide ${category.name}?") },
            text = {
                Text(
                    if (category.parentCategoryId == null)
                        "This category and its subcategories will no longer appear for new transactions. Existing records will remain in your history and reports."
                    else
                        "This category will no longer appear for new transactions. Existing records will remain in your history and reports."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeactivate(category.id)
                    deactivatingCategory = null
                }) { Text("Hide category") }
            },
            dismissButton = { TextButton(onClick = { deactivatingCategory = null }) { Text("Cancel") } }
        )
    }
}
