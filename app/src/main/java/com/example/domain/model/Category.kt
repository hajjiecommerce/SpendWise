package com.example.domain.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CategoryEducationColor
import com.example.ui.theme.CategoryEntertainmentColor
import com.example.ui.theme.CategoryFoodColor
import com.example.ui.theme.CategoryHealthColor
import com.example.ui.theme.CategoryHousingColor
import com.example.ui.theme.CategoryOtherColor
import com.example.ui.theme.CategorySavingsColor
import com.example.ui.theme.CategoryShoppingColor
import com.example.ui.theme.CategoryTransportColor
import com.example.ui.theme.CategoryUtilitiesColor

/**
 * Expense category definition with localized names, Material Symbol icon, and signature hex color.
 */
data class Category(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val color: Color,
    val icon: ImageVector
) {
    /** Returns the localized category name based on RTL/Arabic preference. */
    fun localizedName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
}

/**
 * Predefined Phase 6 categories with exact icons and colors.
 */
object PredefinedCategories {
    val all: List<Category> = listOf(
        Category("food", "Food", "طعام", CategoryFoodColor, Icons.Rounded.Restaurant),
        Category("transport", "Transport", "مواصلات", CategoryTransportColor, Icons.Rounded.DirectionsCar),
        Category("shopping", "Shopping", "تسوق", CategoryShoppingColor, Icons.Rounded.ShoppingBag),
        Category("housing", "Housing", "سكن", CategoryHousingColor, Icons.Rounded.Home),
        Category("health", "Health", "صحة", CategoryHealthColor, Icons.Rounded.LocalHospital),
        Category("entertainment", "Entertainment", "ترفيه", CategoryEntertainmentColor, Icons.Rounded.Movie),
        Category("education", "Education", "تعليم", CategoryEducationColor, Icons.Rounded.School),
        Category("utilities", "Utilities", "فواتير", CategoryUtilitiesColor, Icons.Rounded.Bolt),
        Category("savings", "Savings", "مدخرات", CategorySavingsColor, Icons.Rounded.Savings),
        Category("other", "Other", "أخرى", CategoryOtherColor, Icons.Rounded.Category)
    )

    private val byId = all.associateBy { it.id }

    /** Resolves a [Category] by its [id], defaulting to `other` if unknown. */
    fun findById(id: String): Category = byId[id] ?: all.last()
}
