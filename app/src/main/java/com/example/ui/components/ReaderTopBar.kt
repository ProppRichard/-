package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppStrings
import com.example.model.TextLanguage
import com.example.model.UiLanguage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTopBar(
    title: String,
    strings: AppStrings,
    uiLanguage: UiLanguage,
    targetLanguage: TextLanguage,
    isDarkTheme: Boolean,
    onTargetLanguageSelected: (TextLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onUiLanguageSelected: (UiLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetMenuExpanded by remember { mutableStateOf(false) }
    var uiLangMenuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        ),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        actions = {
            Box {
                Surface(
                    onClick = { targetMenuExpanded = true },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("target_language_selector")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = strings.translateToLabel,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = targetLanguage.shortBadge,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = targetMenuExpanded,
                    onDismissRequest = { targetMenuExpanded = false }
                ) {
                    TextLanguage.targetLanguages.forEach { lang ->
                        DropdownMenuItem(
                            text = {
                                Text("${lang.shortBadge} · ${lang.displayName(uiLanguage)}")
                            },
                            trailingIcon = {
                                if (lang == targetLanguage) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null
                                    )
                                }
                            },
                            onClick = {
                                targetMenuExpanded = false
                                onTargetLanguageSelected(lang)
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button")
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                    contentDescription = if (isDarkTheme) strings.themeLight else strings.themeDark
                )
            }

            Box {
                IconButton(
                    onClick = { uiLangMenuExpanded = true },
                    modifier = Modifier.testTag("ui_language_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = strings.uiLanguageTitle
                    )
                }

                DropdownMenu(
                    expanded = uiLangMenuExpanded,
                    onDismissRequest = { uiLangMenuExpanded = false }
                ) {
                    UiLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text(lang.nativeLabel) },
                            trailingIcon = {
                                if (lang == uiLanguage) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null
                                    )
                                }
                            },
                            onClick = {
                                uiLangMenuExpanded = false
                                onUiLanguageSelected(lang)
                            }
                        )
                    }
                }
            }
        }
    )
}
