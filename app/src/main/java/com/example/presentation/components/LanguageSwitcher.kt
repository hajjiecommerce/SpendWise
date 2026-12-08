package com.example.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AppLanguage

/**
 * Compact, accessible top-bar language toggle pill that switches the entire app UI
 * directly between English (LTR) and Arabic (RTL).
 */
@Composable
fun LanguageSwitcherChip(
    isArabic: Boolean,
    onToggle: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val nextLanguage = if (isArabic) AppLanguage.ENGLISH else AppLanguage.ARABIC
    val toggleDescription = if (isArabic) {
        stringResource(R.string.cd_switch_to_english)
    } else {
        stringResource(R.string.cd_switch_to_arabic)
    }

    val enBg by animateColorAsState(
        targetValue = if (!isArabic) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "lang_en_bg"
    )
    val arBg by animateColorAsState(
        targetValue = if (isArabic) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "lang_ar_bg"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Switch) { onToggle(nextLanguage) }
            .semantics { contentDescription = toggleDescription }
            .testTag("language_switcher_chip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(enBg)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "EN",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (!isArabic) FontWeight.Bold else FontWeight.Medium,
                    color = if (!isArabic) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(2.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(arBg)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "عربي",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isArabic) FontWeight.Bold else FontWeight.Medium,
                    color = if (isArabic) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Full segmented language selector supporting English, Arabic, and optional System Default.
 */
@Composable
fun LanguageSwitcherSelector(
    currentLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    includeSystemOption: Boolean,
    modifier: Modifier = Modifier
) {
    val options = if (includeSystemOption) {
        listOf(
            AppLanguage.SYSTEM to R.string.lang_system,
            AppLanguage.ENGLISH to R.string.lang_english,
            AppLanguage.ARABIC to R.string.lang_arabic
        )
    } else {
        listOf(
            AppLanguage.ENGLISH to R.string.lang_english,
            AppLanguage.ARABIC to R.string.lang_arabic
        )
    }

    val effectiveSelection = if (!includeSystemOption && currentLanguage == AppLanguage.SYSTEM) {
        if (java.util.Locale.getDefault().language == "ar") AppLanguage.ARABIC else AppLanguage.ENGLISH
    } else {
        currentLanguage
    }

    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("language_switcher_selector")
    ) {
        options.forEachIndexed { idx, (lang, resId) ->
            SegmentedButton(
                selected = effectiveSelection == lang,
                onClick = { onLanguageSelected(lang) },
                shape = SegmentedButtonDefaults.itemShape(idx, options.size),
                modifier = Modifier.testTag("language_option_${lang.code}")
            ) {
                Text(stringResource(resId), maxLines = 1)
            }
        }
    }
}
