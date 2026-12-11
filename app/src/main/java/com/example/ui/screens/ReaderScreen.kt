package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppStrings
import com.example.model.TextLanguage
import com.example.model.UiLanguage
import com.example.util.TokenizedDocument

@Composable
fun ReaderScreen(
    strings: AppStrings,
    uiLanguage: UiLanguage,
    tokenizedDoc: TokenizedDocument,
    sourceLanguage: TextLanguage,
    detectedSourceCode: String,
    isPhraseMode: Boolean,
    selectionRange: IntRange?,
    onOpenAddText: () -> Unit,
    onClearText: () -> Unit,
    onTogglePhraseMode: () -> Unit,
    onTokenTapped: (Int) -> Unit,
    onTokenLongPressed: (Int) -> Unit,
    onAnalyzeSelection: () -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (tokenizedDoc.tokens.isEmpty()) {
            ReaderEmptyState(
                strings = strings,
                onOpenAddText = onOpenAddText,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            )
        } else {
            val activeSourceLang = if (sourceLanguage == TextLanguage.AUTO) {
                TextLanguage.fromCode(detectedSourceCode)
            } else {
                sourceLanguage
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "${strings.sourceLangPrefix} ${activeSourceLang.shortBadge}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        FilterChip(
                            selected = isPhraseMode,
                            onClick = onTogglePhraseMode,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.FormatColorText,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (isPhraseMode) {
                                        strings.exitSelectPhraseMode
                                    } else {
                                        strings.selectPhraseMode
                                    }
                                )
                            },
                            modifier = Modifier.testTag("phrase_mode_toggle")
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onOpenAddText,
                            modifier = Modifier.testTag("new_text_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.editTextButton)
                        }

                        IconButton(
                            onClick = onClearText,
                            modifier = Modifier.testTag("clear_reader_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = strings.clearTextButton
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isPhraseMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = strings.selectPhraseHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                InteractiveReadingBody(
                    tokenizedDoc = tokenizedDoc,
                    selectionRange = selectionRange,
                    onTokenTapped = onTokenTapped,
                    onTokenLongPressed = onTokenLongPressed,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }

            AnimatedVisibility(
                visible = isPhraseMode && selectionRange != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.widthIn(max = 520.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAnalyzeSelection,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("analyze_selection_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.analyzeSelectionButton)
                        }

                        IconButton(
                            onClick = onClearSelection,
                            modifier = Modifier.testTag("clear_selection_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.clearSelectionButton
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveReadingBody(
    tokenizedDoc: TokenizedDocument,
    selectionRange: IntRange?,
    onTokenTapped: (Int) -> Unit,
    onTokenLongPressed: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val highlightBg = MaterialTheme.colorScheme.primaryContainer
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer

    val tokenSpanBuild = remember(tokenizedDoc, selectionRange, highlightBg, highlightFg) {
        val ranges = ArrayList<IntRange>(tokenizedDoc.tokens.size)
        val annotated = buildAnnotatedString {
            tokenizedDoc.tokens.forEach { token ->
                val start = length
                val isHighlighted = selectionRange != null &&
                    token.index in selectionRange &&
                    token.isWord
                if (isHighlighted) {
                    pushStyle(
                        SpanStyle(
                            background = highlightBg,
                            color = highlightFg,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    append(token.rawText)
                    pop()
                } else {
                    append(token.rawText)
                }
                val end = length
                ranges.add(start until end)
            }
        }
        annotated to ranges
    }

    val annotatedText = tokenSpanBuild.first
    val tokenRanges = tokenSpanBuild.second
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val currentTokenRanges by rememberUpdatedState(tokenRanges)
    val currentDoc by rememberUpdatedState(tokenizedDoc)
    val currentOnTap by rememberUpdatedState(onTokenTapped)
    val currentOnLongPress by rememberUpdatedState(onTokenLongPressed)

    fun findTokenIndexAtOffset(charOffset: Int): Int? {
        val ranges = currentTokenRanges
        var low = 0
        var high = ranges.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val r = ranges[mid]
            when {
                charOffset < r.first -> high = mid - 1
                charOffset > r.last -> low = mid + 1
                else -> return mid
            }
        }
        return null
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 1.dp,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        modifier = modifier
            .padding(bottom = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Text(
                text = annotatedText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 18.sp,
                    lineHeight = 30.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                onTextLayout = { layoutResult = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("interactive_reader_text")
                    .pointerInput(tokenizedDoc) {
                        detectTapGestures(
                            onTap = { position ->
                                val layout = layoutResult ?: return@detectTapGestures
                                val charOffset = layout.getOffsetForPosition(position)
                                val tokenIdx = findTokenIndexAtOffset(charOffset) ?: return@detectTapGestures
                                if (currentDoc.tokens.getOrNull(tokenIdx)?.isWord == true) {
                                    currentOnTap(tokenIdx)
                                }
                            },
                            onLongPress = { position ->
                                val layout = layoutResult ?: return@detectTapGestures
                                val charOffset = layout.getOffsetForPosition(position)
                                val tokenIdx = findTokenIndexAtOffset(charOffset) ?: return@detectTapGestures
                                if (currentDoc.tokens.getOrNull(tokenIdx)?.isWord == true) {
                                    currentOnLongPress(tokenIdx)
                                }
                            }
                        )
                    }
            )
        }
    }
}

@Composable
private fun ReaderEmptyState(
    strings: AppStrings,
    onOpenAddText: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_reader_empty_1796970635052),
            contentDescription = strings.readerEmptyTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(24.dp))
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = strings.readerEmptyTitle,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = strings.readerEmptySubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.readerTipSingleTap,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FormatColorText,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.readerTipPhrase,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onOpenAddText,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("empty_add_text_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.addTextButton)
        }
    }
}
