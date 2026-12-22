package com.inventsolutions.trackit.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.inventsolutions.trackit.R

/**
 * Maps user-facing category names and seeded icon keys to a recognizable Lucide icon.
 * The mapping is deliberately name-based so existing and custom categories gain an
 * appropriate icon without a database migration or changing stored transactions.
 */
fun categoryIconResource(categoryName: String, iconKey: String? = null): Int {
    val value = "$categoryName $iconKey".lowercase().replace('_', ' ').replace('-', ' ')
    return when {
        listOf("data", "internet", "wi fi", "wifi", "communication").any { value.contains(it) } -> R.drawable.ic_lucide_wifi
        value.contains("airtime") || value.contains("phone") -> R.drawable.ic_lucide_smartphone
        value.contains("public transport") || value.contains("bus") || value.contains("matatu") -> R.drawable.ic_lucide_bus
        listOf("repair", "maintenance").any { value.contains(it) } -> R.drawable.ic_lucide_wrench
        listOf("transport", "taxi", "fuel", "vehicle", "travel", "fare", "car").any { value.contains(it) } -> R.drawable.ic_lucide_car_front
        listOf("food", "dining", "restaurant", "grocer", "meal").any { value.contains(it) } -> R.drawable.ic_lucide_utensils
        value.contains("snack") -> R.drawable.ic_lucide_cookie
        listOf("shopping", "household", "supplies", "market").any { value.contains(it) } -> R.drawable.ic_lucide_shopping_bag
        listOf("electric", "power", "utility").any { value.contains(it) } -> R.drawable.ic_lucide_zap
        value.contains("water") -> R.drawable.ic_lucide_droplet
        listOf("rent", "housing", "home", "house", "rental").any { value.contains(it) } -> R.drawable.ic_lucide_house
        value.contains("insurance") -> R.drawable.ic_lucide_shield_check
        listOf("health", "medical", "hospital").any { value.contains(it) } -> R.drawable.ic_lucide_heart_pulse
        value.contains("medication") || value.contains("medicine") || value.contains("pharmacy") -> R.drawable.ic_lucide_pill
        listOf("education", "school", "training", "tuition").any { value.contains(it) } -> R.drawable.ic_lucide_graduation_cap
        value.contains("book") -> R.drawable.ic_lucide_book_open
        listOf("personal", "lifestyle").any { value.contains(it) } -> R.drawable.ic_lucide_sparkles
        listOf("clothing", "apparel", "fashion").any { value.contains(it) } -> R.drawable.ic_lucide_shirt
        listOf("beauty", "hair", "salon").any { value.contains(it) } -> R.drawable.ic_lucide_sparkles
        listOf("entertainment", "electronics", "technology", "device").any { value.contains(it) } -> R.drawable.ic_lucide_monitor
        listOf("furniture", "sofa").any { value.contains(it) } -> R.drawable.ic_lucide_sofa
        listOf("financial", "loan", "debt", "fuliza", "okoa", "bank charge").any { value.contains(it) } -> R.drawable.ic_lucide_landmark
        listOf("family", "social", "support").any { value.contains(it) } -> R.drawable.ic_lucide_users
        listOf("gift", "donation").any { value.contains(it) } -> R.drawable.ic_lucide_gift
        listOf("salary", "income", "wallet").any { value.contains(it) } -> R.drawable.ic_lucide_wallet
        listOf("business", "freelance", "work").any { value.contains(it) } -> R.drawable.ic_lucide_briefcase_business
        listOf("investment", "return").any { value.contains(it) } -> R.drawable.ic_lucide_chart
        listOf("saving", "savings").any { value.contains(it) } -> R.drawable.ic_lucide_piggy_bank
        listOf("transfer").any { value.contains(it) } -> R.drawable.ic_lucide_repeat
        else -> R.drawable.ic_lucide_receipt
    }
}

@Composable
fun CategoryIcon(
    categoryName: String,
    iconKey: String? = null,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: androidx.compose.ui.unit.Dp = 24.dp
) {
    TrackItIcon(
        iconRes = categoryIconResource(categoryName, iconKey),
        contentDescription = "$categoryName icon",
        modifier = modifier,
        tint = tint,
        size = size
    )
}
