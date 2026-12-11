package com.example.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ChromeReaderMode
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.ThemeMode
import com.example.model.appStringsFor
import com.example.ui.components.AddTextSheet
import com.example.ui.components.ReaderTopBar
import com.example.ui.components.WordAnalysisSheet
import com.example.ui.screens.DictionaryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.theme.InteractiveReaderTheme

const val ROUTE_READER = "reader"
const val ROUTE_DICTIONARY = "dictionary"

@Composable
fun InteractiveReaderApp(viewModel: ReaderViewModel) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val vocabulary by viewModel.vocabulary.collectAsStateWithLifecycle()
    val filteredVocabulary by viewModel.filteredVocabulary.collectAsStateWithLifecycle()
    val tokenizedDoc by viewModel.tokenizedDoc.collectAsStateWithLifecycle()
    val isPhraseMode by viewModel.isPhraseMode.collectAsStateWithLifecycle()
    val selectionRange by viewModel.selectionRange.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val isCurrentSaved by viewModel.isCurrentAnalysisSaved.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isAddSheetOpen by viewModel.isAddTextSheetOpen.collectAsStateWithLifecycle()
    val pendingManualText by viewModel.pendingManualText.collectAsStateWithLifecycle()
    val pendingSourceLanguage by viewModel.pendingSourceLanguage.collectAsStateWithLifecycle()
    val ocrState by viewModel.ocrState.collectAsStateWithLifecycle()
    val dictSearch by viewModel.dictionarySearchQuery.collectAsStateWithLifecycle()
    val dictLangFilter by viewModel.dictionaryLangFilter.collectAsStateWithLifecycle()

    val isDark = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val strings = remember(prefs.uiLanguage) { appStringsFor(prefs.uiLanguage) }
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_READER

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun navigateToRoute(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    InteractiveReaderTheme(darkTheme = isDark) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    ReaderTopBar(
                        title = if (currentRoute == ROUTE_DICTIONARY) {
                            strings.dictionaryTitle
                        } else {
                            strings.appTitle
                        },
                        strings = strings,
                        uiLanguage = prefs.uiLanguage,
                        targetLanguage = prefs.targetLanguage,
                        isDarkTheme = isDark,
                        onTargetLanguageSelected = viewModel::setTargetLanguage,
                        onToggleTheme = { viewModel.toggleDarkTheme(isDark) },
                        onUiLanguageSelected = viewModel::setUiLanguage
                    )
                },
                floatingActionButton = {
                    if (currentRoute == ROUTE_READER && !isPhraseMode && tokenizedDoc.tokens.isNotEmpty()) {
                        FloatingActionButton(
                            onClick = viewModel::openAddTextSheet,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("fab_add_text")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = strings.addTextButton
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_READER,
                                onClick = { navigateToRoute(ROUTE_READER) },
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_READER) {
                                            Icons.AutoMirrored.Filled.ChromeReaderMode
                                        } else {
                                            Icons.AutoMirrored.Outlined.ChromeReaderMode
                                        },
                                        contentDescription = strings.navReader
                                    )
                                },
                                label = { Text(strings.navReader) },
                                modifier = Modifier.testTag("nav_reader")
                            )
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_DICTIONARY,
                                onClick = { navigateToRoute(ROUTE_DICTIONARY) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (vocabulary.isNotEmpty()) {
                                                Badge { Text(vocabulary.size.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (currentRoute == ROUTE_DICTIONARY) {
                                                Icons.Filled.Bookmarks
                                            } else {
                                                Icons.Outlined.Bookmarks
                                            },
                                            contentDescription = strings.navDictionary
                                        )
                                    }
                                },
                                label = { Text(strings.navDictionary) },
                                modifier = Modifier.testTag("nav_dictionary")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .navigationBarsPadding()
                        ) {
                            NavigationRailItem(
                                selected = currentRoute == ROUTE_READER,
                                onClick = { navigateToRoute(ROUTE_READER) },
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_READER) {
                                            Icons.AutoMirrored.Filled.ChromeReaderMode
                                        } else {
                                            Icons.AutoMirrored.Outlined.ChromeReaderMode
                                        },
                                        contentDescription = strings.navReader
                                    )
                                },
                                label = { Text(strings.navReader) },
                                modifier = Modifier.testTag("rail_reader")
                            )
                            NavigationRailItem(
                                selected = currentRoute == ROUTE_DICTIONARY,
                                onClick = { navigateToRoute(ROUTE_DICTIONARY) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (vocabulary.isNotEmpty()) {
                                                Badge { Text(vocabulary.size.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (currentRoute == ROUTE_DICTIONARY) {
                                                Icons.Filled.Bookmarks
                                            } else {
                                                Icons.Outlined.Bookmarks
                                            },
                                            contentDescription = strings.navDictionary
                                        )
                                    }
                                },
                                label = { Text(strings.navDictionary) },
                                modifier = Modifier.testTag("rail_dictionary")
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_READER
                        ) {
                            composable(ROUTE_READER) {
                                ReaderScreen(
                                    strings = strings,
                                    uiLanguage = prefs.uiLanguage,
                                    tokenizedDoc = tokenizedDoc,
                                    sourceLanguage = prefs.sourceLanguage,
                                    detectedSourceCode = prefs.detectedSourceCode,
                                    isPhraseMode = isPhraseMode,
                                    selectionRange = selectionRange,
                                    onOpenAddText = viewModel::openAddTextSheet,
                                    onClearText = viewModel::clearReaderText,
                                    onTogglePhraseMode = viewModel::togglePhraseSelectionMode,
                                    onTokenTapped = viewModel::onTokenTapped,
                                    onTokenLongPressed = viewModel::onTokenLongPressed,
                                    onAnalyzeSelection = viewModel::analyzeCurrentSelection,
                                    onClearSelection = viewModel::clearSelection
                                )
                            }
                            composable(ROUTE_DICTIONARY) {
                                DictionaryScreen(
                                    strings = strings,
                                    allEntries = vocabulary,
                                    filteredEntries = filteredVocabulary,
                                    searchQuery = dictSearch,
                                    selectedLangFilter = dictLangFilter,
                                    onSearchQueryChange = viewModel::setDictionarySearchQuery,
                                    onLangFilterSelected = viewModel::setDictionaryLangFilter,
                                    onCopyDictionary = viewModel::copyFilteredDictionaryToClipboard,
                                    onSpeakWord = viewModel::speakText,
                                    onDeleteWord = viewModel::deleteVocabularyEntry
                                )
                            }
                        }
                    }
                }
            }

            if (isAddSheetOpen) {
                AddTextSheet(
                    strings = strings,
                    uiLanguage = prefs.uiLanguage,
                    manualText = pendingManualText,
                    selectedSourceLanguage = pendingSourceLanguage,
                    ocrState = ocrState,
                    onManualTextChange = viewModel::setPendingManualText,
                    onSourceLanguageSelected = viewModel::setPendingSourceLanguage,
                    onImageCapturedOrPicked = viewModel::recognizeImageFromUri,
                    onPermissionDenied = {
                        viewModel.notifyMessage(strings.cameraPermissionRequired)
                    },
                    onConfirmManualText = viewModel::applyManualText,
                    onDismiss = viewModel::closeAddTextSheet
                )
            }

            WordAnalysisSheet(
                analysisState = analysisState,
                strings = strings,
                isSaved = isCurrentSaved,
                isSpeaking = isSpeaking,
                onSpeak = viewModel::speakText,
                onToggleSave = viewModel::toggleSaveCurrentWord,
                onRetry = viewModel::retryLastAnalysis,
                onDismiss = viewModel::dismissAnalysisSheet
            )
        }
    }
}
