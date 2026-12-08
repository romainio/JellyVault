package tv.jellyvault.app.ui.preferences

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.tv.material3.surfaceColorAtElevation
import coil3.SingletonImageLoader
import coil3.imageLoader
import kotlinx.coroutines.launch
import timber.log.Timber
import tv.jellyvault.app.R
import tv.jellyvault.app.catalog.arr.ArrService
import tv.jellyvault.app.preferences.AppPreference
import tv.jellyvault.app.preferences.AppPreferences
import tv.jellyvault.app.preferences.AppSwitchPreference
import tv.jellyvault.app.preferences.ExoPlayerPreferences
import tv.jellyvault.app.preferences.ExperimentalPreference
import tv.jellyvault.app.preferences.MpvPreferences
import tv.jellyvault.app.preferences.PlayerBackend
import tv.jellyvault.app.preferences.ScreensaverPreference
import tv.jellyvault.app.preferences.SkipSegmentPreferences
import tv.jellyvault.app.preferences.advancedPreferences
import tv.jellyvault.app.preferences.basicPreferences
import tv.jellyvault.app.preferences.experimentalPreferences
import tv.jellyvault.app.preferences.lazyListWrapScrolling
import tv.jellyvault.app.preferences.screensaverPreferences
import tv.jellyvault.app.preferences.updatePlaybackPreferences
import tv.jellyvault.app.services.Release
import tv.jellyvault.app.services.UpdateChecker
import tv.jellyvault.app.ui.components.ConfirmDialog
import tv.jellyvault.app.ui.components.ErrorMessage
import tv.jellyvault.app.ui.components.LoadingPage
import tv.jellyvault.app.ui.components.ScrollableDialog
import tv.jellyvault.app.ui.ifElse
import tv.jellyvault.app.ui.indexOfFirstOrNull
import tv.jellyvault.app.ui.nav.Destination
import tv.jellyvault.app.ui.playOnClickSound
import tv.jellyvault.app.ui.playSoundOnFocus
import tv.jellyvault.app.ui.preferences.external.ExternalKeyPreference
import tv.jellyvault.app.ui.preferences.external.ExternalSource
import tv.jellyvault.app.ui.preferences.subtitle.SubtitleSettings
import tv.jellyvault.app.ui.setup.ReleaseNotes
import tv.jellyvault.app.ui.setup.UpdateViewModel
import tv.jellyvault.app.ui.showToast
import tv.jellyvault.app.ui.theme.jv.JvColors
import tv.jellyvault.app.ui.theme.jv.JvShapes
import tv.jellyvault.app.ui.theme.jv.profileBrush
import tv.jellyvault.app.ui.theme.jv.profileColor
import tv.jellyvault.app.ui.tryRequestFocus
import tv.jellyvault.app.util.DataLoadingState
import tv.jellyvault.app.util.ExceptionHandler
import tv.jellyvault.app.util.LoadingState
import java.util.Locale

@Composable
fun PreferencesContent(
    initialPreferences: AppPreferences,
    preferenceScreenOption: PreferenceScreenOption,
    modifier: Modifier = Modifier,
    viewModel: PreferencesViewModel = hiltViewModel(),
    updateVM: UpdateViewModel = hiltViewModel(),
    onFocus: (Int, Int) -> Unit = { _, _ -> },
    /** Category picked on the left of the settings page: the list scrolls to its group */
    scrollToGroup: Int = -1,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val firstFocusRequester = remember { FocusRequester() }
    val lastFocusRequester = remember { FocusRequester() }

    var focusedIndex by rememberSaveable { mutableStateOf(Pair(0, 0)) }
    val state = rememberLazyListState()
    var preferences by remember { mutableStateOf(initialPreferences) }
    val currentUser by viewModel.currentUser.collectAsState()
    var showPinFlow by remember { mutableStateOf(false) }
    var showVersionDialog by remember { mutableStateOf(false) }
    val players by viewModel.externalPlayers.collectAsState()

    var cacheUsage by remember { mutableStateOf(CacheUsage(0, 0, 0)) }
    var showQuickConnectDialog by remember { mutableStateOf(false) }
    var showLocaleChoiceDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.preferenceDataStore.data.collect {
            preferences = it
        }
    }
    var updateCache by remember { mutableStateOf(false) }
    LaunchedEffect(updateCache) {
        val imageUsedMemory = context.imageLoader.memoryCache?.size ?: 0L
        val imageMaxMemory = context.imageLoader.memoryCache?.maxSize ?: 0L
        val imageDisk = context.imageLoader.diskCache?.size ?: 0L
        cacheUsage = CacheUsage(imageUsedMemory, imageMaxMemory, imageDisk)
        updateCache = false
    }

    val updateState by updateVM.state.collectAsState()
    val release = updateState.release
    LaunchedEffect(preferences.updateUrl, preferences.autoCheckForUpdates) {
        if (UpdateChecker.ACTIVE && preferences.autoCheckForUpdates) {
            updateVM.init()
        }
    }

    val movementSounds = false
    val installedVersion = updateVM.currentVersion
    val updateAvailable =
        remember(updateState.release) {
            updateState.release?.version?.isGreaterThan(installedVersion) ?: false
        }

    val prefList = preferenceScreenOption.groups
    val screenTitle =
        when (preferenceScreenOption) {
            PreferenceScreenOption.BASIC -> R.string.settings
            PreferenceScreenOption.ADVANCED -> R.string.advanced_settings
            PreferenceScreenOption.EXO_PLAYER -> R.string.exoplayer_options
            PreferenceScreenOption.MPV -> R.string.mpv_options
            PreferenceScreenOption.SCREENSAVER -> R.string.screensaver_settings
            PreferenceScreenOption.SKIP_SEGMENTS -> R.string.skip_behavior
            PreferenceScreenOption.EXPERIMENTAL -> R.string.experimental_settings
        }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Forces the animated to trigger
        visible = true
    }
    LaunchedEffect(scrollToGroup) {
        if (scrollToGroup in prefList.indices) {
            val before = prefList.take(scrollToGroup).sumOf { 1 + it.visiblePreferences(preferences).size }
            state.animateScrollToItem(
                before +
                    if (UpdateChecker.ACTIVE && preferenceScreenOption == PreferenceScreenOption.BASIC && preferences.autoCheckForUpdates &&
                        updateAvailable
                    ) {
                        1
                    } else {
                        0
                    },
            )
        }
    }

    LaunchedEffect(preferences.playbackPreferences.playerBackend) {
        if (preferences.playbackPreferences.playerBackend == PlayerBackend.MPV) {
            Timber.d("Checking for libmpv")
            try {
                System.loadLibrary("mpv")
                System.loadLibrary("player")
            } catch (ex: UnsatisfiedLinkError) {
                Timber.w(ex, "Could not load libmpv")
                showToast(context, context.getString(R.string.jv_mpv_unsupported))
                viewModel.preferenceDataStore.updateData {
                    it.updatePlaybackPreferences { playerBackend = PlayerBackend.EXO_PLAYER }
                }
            }
        }
    }

    val showUpdate =
        UpdateChecker.ACTIVE &&
            preferenceScreenOption == PreferenceScreenOption.BASIC &&
            preferences.autoCheckForUpdates &&
            updateAvailable

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally { it / 2 },
        exit = fadeOut() + slideOutHorizontally { it / 2 },
        modifier = modifier,
    ) {
        LaunchedEffect(Unit) {
            focusRequester.tryRequestFocus()
        }
        // A glass panel, like the rest of the Minuit design
        Column(
            modifier =
                Modifier
                    .padding(vertical = 16.dp)
                    .clip(JvShapes.Panel)
                    .background(JvColors.Surface.copy(alpha = 0.92f))
                    .border(1.dp, JvColors.Glass, JvShapes.Panel),
        ) {
            Text(
                text = stringResource(screenTitle),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, top = 20.dp, bottom = 4.dp),
            )
            LazyColumn(
                state = state,
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (showUpdate) {
                    item {
                        val updateFocusRequester = remember { FocusRequester() }
                        LaunchedEffect(Unit) {
                            if (focusedIndex.first == 0 && focusedIndex.second == 0) {
                                // Only re-focus if the user hasn't moved
                                updateFocusRequester.tryRequestFocus()
                            }
                        }
                        ClickPreference(
                            title = stringResource(R.string.install_update),
                            onClick = {
                                if (movementSounds) playOnClickSound(context)
                                viewModel.navigationManager.navigateTo(Destination.UpdateApp)
                            },
                            summary = release?.version?.toString(),
                            modifier =
                                Modifier
                                    .focusRequester(updateFocusRequester)
                                    .focusRequester(firstFocusRequester)
                                    .playSoundOnFocus(movementSounds),
                        )
                    }
                }
                prefList.forEachIndexed { groupIndex, group ->
                    item {
                        Text(
                            text = stringResource(group.title),
                            style = MaterialTheme.typography.titleSmall,
                            color = JvColors.TextMuted,
                            textAlign = TextAlign.Start,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                    val groupPreferences =
                        group.preferences +
                            group.conditionalPreferences
                                .filter { it.condition.invoke(preferences) }
                                .map { it.preferences }
                                .flatten()
                    groupPreferences.forEachIndexed { prefIndex, pref ->
                        pref as AppPreference<AppPreferences, Any>
                        val isFirst = groupIndex == 0 && prefIndex == 0 && !showUpdate
                        val isLast =
                            groupIndex == prefList.lastIndex && prefIndex == groupPreferences.lastIndex
                        item {
                            val interactionSource = remember { MutableInteractionSource() }
                            val focused = interactionSource.collectIsFocusedAsState().value
                            val focusModifier =
                                Modifier
                                    .ifElse(
                                        groupIndex == focusedIndex.first && prefIndex == focusedIndex.second,
                                        Modifier.focusRequester(focusRequester),
                                    ).lazyListWrapScrolling(
                                        state,
                                        focused,
                                        isFirst,
                                        isLast,
                                        firstFocusRequester,
                                        lastFocusRequester,
                                    )
                            LaunchedEffect(focused) {
                                if (focused) {
                                    focusedIndex = Pair(groupIndex, prefIndex)
                                    if (movementSounds) playOnClickSound(context)
                                    onFocus.invoke(groupIndex, prefIndex)
                                }
                            }
                            when (pref) {
                                AppPreference.SwitchProfile -> {
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = { viewModel.switchProfile() },
                                        summary = currentUser?.name,
                                        interactionSource = interactionSource,
                                        modifier = focusModifier,
                                    )
                                }

                                AppPreference.InstalledVersion -> {
                                    ClickPreference(
                                        title = stringResource(R.string.installed_version),
                                        onClick = {
                                            showVersionDialog = true
                                        },
                                        onLongClick = {
                                            viewModel.navigationManager.navigateTo(Destination.Debug)
                                        },
                                        summary = installedVersion.toString(),
                                        interactionSource = interactionSource,
                                        modifier = focusModifier,
                                    )
                                }

                                AppPreference.Update -> {
                                    ClickPreference(
                                        title =
                                            if (release != null && updateAvailable) {
                                                stringResource(R.string.install_update)
                                            } else if (!preferences.autoCheckForUpdates && release == null) {
                                                stringResource(R.string.check_for_updates)
                                            } else {
                                                stringResource(R.string.no_update_available)
                                            },
                                        onClick = {
                                            if (movementSounds) playOnClickSound(context)
                                            if (release != null && updateAvailable) {
                                                release?.let {
                                                    viewModel.navigationManager.navigateTo(
                                                        Destination.UpdateApp,
                                                    )
                                                }
                                            } else {
                                                updateVM.init()
                                            }
                                        },
                                        onLongClick = {
                                            if (movementSounds) playOnClickSound(context)
                                            viewModel.navigationManager.navigateTo(Destination.UpdateApp)
                                        },
                                        summary =
                                            if (updateAvailable) {
                                                release?.version?.toString()
                                            } else {
                                                null
                                            },
                                        interactionSource = interactionSource,
                                        modifier = focusModifier,
                                    )
                                }

                                AppPreference.ClearImageCache -> {
                                    val summary =
                                        remember(cacheUsage) {
                                            cacheUsage.let {
                                                val diskMB =
                                                    it.imageDiskUsed / AppPreference.MEGA_BIT
                                                val memoryUsedMB =
                                                    it.imageMemoryUsed / AppPreference.MEGA_BIT
                                                val memoryMaxMB =
                                                    it.imageMemoryMax / AppPreference.MEGA_BIT
                                                "Disk: ${diskMB}mb, Memory: ${memoryUsedMB}mb/${memoryMaxMB}mb"
                                            }
                                        }
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = {
                                            SingletonImageLoader.get(context).let {
                                                it.memoryCache?.clear()
                                                it.diskCache?.clear()
                                                updateCache = true
                                            }
                                        },
                                        modifier = focusModifier,
                                        summary = summary,
                                        onLongClick = {},
                                        interactionSource = interactionSource,
                                    )
                                }

                                AppPreference.UserPinnedNavDrawerItems -> {
                                    NavDrawerPreference(
                                        title = stringResource(pref.title),
                                        summary = pref.summary(context, null),
                                        modifier = focusModifier,
                                        interactionSource = interactionSource,
                                    )
                                }

                                AppPreference.SendAppLogs -> {
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = {
                                            viewModel.sendAppLogs()
                                        },
                                        modifier = focusModifier,
                                        summary = pref.summary(context, null),
                                        onLongClick = {},
                                        interactionSource = interactionSource,
                                    )
                                }

                                SubtitleSettings.Reset -> {
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = {
                                            viewModel.resetSubtitleSettings()
                                        },
                                        modifier = focusModifier,
                                        summary = pref.summary(context, null),
                                        onLongClick = {},
                                        interactionSource = interactionSource,
                                    )
                                }

                                AppPreference.ProtectProfilePreference -> {
                                    val summary =
                                        when {
                                            currentUser?.requireLogin == true -> R.string.require_login
                                            currentUser?.hasPin == true -> R.string.require_pin_code
                                            else -> R.string.none
                                        }
                                    ChoicePreference(
                                        title = stringResource(pref.title),
                                        summary = stringResource(summary),
                                        interactionSource = interactionSource,
                                        possibleValues =
                                            listOf(
                                                stringResource(R.string.none),
                                                stringResource(R.string.require_pin_code),
                                                stringResource(R.string.require_login),
                                            ),
                                        selectedIndex =
                                            when {
                                                currentUser?.requireLogin == true -> ProfileProtection.LOGIN
                                                currentUser?.hasPin == true -> ProfileProtection.PIN
                                                else -> ProfileProtection.NONE
                                            }.ordinal,
                                        onValueChange = {
                                            currentUser?.let { user ->
                                                when (ProfileProtection.entries[it]) {
                                                    ProfileProtection.NONE -> {
                                                        viewModel.removeLoginAndPin(user)
                                                    }

                                                    ProfileProtection.PIN -> {
                                                        showPinFlow = true
                                                    }

                                                    ProfileProtection.LOGIN -> {
                                                        viewModel.setRequireLogin(user)
                                                    }
                                                }
                                            }
                                        },
                                        modifier = focusModifier,
                                    )
                                }

                                AppPreference.RadarrSettings, AppPreference.SonarrSettings -> {
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = {
                                            viewModel.navigationManager.navigateTo(
                                                Destination.ArrSettings(
                                                    if (pref == AppPreference.RadarrSettings) ArrService.RADARR else ArrService.SONARR,
                                                ),
                                            )
                                        },
                                        modifier = focusModifier,
                                        summary = pref.summary(context, null),
                                        interactionSource = interactionSource,
                                    )
                                }

                                AppPreference.TraktKey, AppPreference.MdbListKey -> {
                                    ExternalKeyPreference(
                                        source = if (pref == AppPreference.TraktKey) ExternalSource.TRAKT else ExternalSource.MDBLIST,
                                        modifier = focusModifier,
                                        interactionSource = interactionSource,
                                    )
                                }

                                AppPreference.TmdbAccount -> {
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = { viewModel.navigationManager.navigateTo(Destination.TmdbAccount) },
                                        modifier = focusModifier,
                                        summary = pref.summary(context, null),
                                        interactionSource = interactionSource,
                                    )
                                }

                                AppPreference.QuickConnect -> {
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = {
                                            if (currentUser != null) {
                                                viewModel.resetQuickConnectStatus()
                                                showQuickConnectDialog = true
                                            }
                                        },
                                        modifier = focusModifier,
                                        summary = pref.summary(context, null),
                                        onLongClick = {},
                                        interactionSource = interactionSource,
                                    )
                                }

                                ScreensaverPreference.Start -> {
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = {
                                            viewModel.screensaverService.start()
                                        },
                                        modifier = focusModifier,
                                        summary = pref.summary(context, null),
                                        onLongClick = {},
                                        interactionSource = interactionSource,
                                    )
                                }

                                AppPreference.ExternalPlayerApp -> {
                                    val value = pref.getter.invoke(preferences).toString()
                                    val selectedIndex =
                                        remember(value, players) {
                                            players.indexOfFirstOrNull { it.identifier == value }
                                        } ?: 0
                                    ChoicePreference(
                                        title = stringResource(pref.title),
                                        summary = players[selectedIndex].name,
                                        interactionSource = interactionSource,
                                        possibleValues = players,
                                        selectedIndex = selectedIndex,
                                        onValueChange = { index ->
                                            scope.launch(ExceptionHandler()) {
                                                val newValue =
                                                    players.getOrNull(index)?.identifier ?: ""
                                                preferences =
                                                    viewModel.preferenceDataStore.updateData { prefs ->
                                                        pref.setter.invoke(prefs, newValue)
                                                    }
                                            }
                                        },
                                        valueDisplay = { index, item ->
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                if (item.icon != null) {
                                                    Image(
                                                        bitmap = item.icon,
                                                        contentDescription = null,
                                                        modifier = Modifier.width(40.dp),
                                                    )
                                                }
                                                Text(item.name)
                                            }
                                        },
                                        modifier = focusModifier,
                                    )
                                }

                                AppPreference.UserInterfaceLanguage -> {
                                    val locale =
                                        remember(currentUser?.uiLanguage) {
                                            currentUser?.uiLanguage?.let { Locale.forLanguageTag(it) }
                                                ?: Locale.getDefault()
                                        }
                                    ClickPreference(
                                        title = stringResource(pref.title),
                                        onClick = {
                                            showLocaleChoiceDialog = true
                                        },
                                        modifier = focusModifier,
                                        summary = locale.getDisplayName(locale),
                                        onLongClick = null,
                                        interactionSource = interactionSource,
                                    )
                                }

                                ExperimentalPreference.Enable -> {
                                    var showConfirm by remember { mutableStateOf(false) }
                                    pref as AppSwitchPreference<AppPreferences>
                                    val value = pref.getter.invoke(preferences)
                                    SwitchPreference(
                                        title = stringResource(pref.title),
                                        value = value,
                                        onClick = {
                                            if (value) {
                                                scope.launch(ExceptionHandler()) {
                                                    preferences =
                                                        viewModel.preferenceDataStore.updateData { prefs ->
                                                            pref.setter.invoke(prefs, false)
                                                        }
                                                }
                                            } else {
                                                showConfirm = true
                                            }
                                        },
                                        summaryOn = pref.summaryOn?.let { stringResource(pref.summaryOn) },
                                        summaryOff = pref.summaryOff?.let { stringResource(pref.summaryOff) },
                                    )
                                    if (showConfirm) {
                                        ConfirmDialog(
                                            title = stringResource(R.string.confirm_enable_experimental_title),
                                            body = stringResource(R.string.confirm_enable_experimental_body),
                                            onCancel = { showConfirm = false },
                                            onConfirm = {
                                                showConfirm = false
                                                scope.launch(ExceptionHandler()) {
                                                    preferences =
                                                        viewModel.preferenceDataStore.updateData { prefs ->
                                                            pref.setter.invoke(prefs, true)
                                                        }
                                                }
                                            },
                                        )
                                    }
                                }

                                else -> {
                                    val value = pref.getter.invoke(preferences)
                                    ComposablePreference(
                                        preference = pref,
                                        value = value,
                                        onNavigate = viewModel.navigationManager::navigateTo,
                                        onValueChange = { newValue ->
                                            val validation = pref.validate(preferences, newValue)
                                            when (validation) {
                                                is PreferenceValidation.Invalid -> {
                                                    // TODO?
                                                    Toast
                                                        .makeText(
                                                            context,
                                                            validation.message,
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                }

                                                PreferenceValidation.Valid -> {
                                                    scope.launch(ExceptionHandler()) {
                                                        preferences =
                                                            viewModel.preferenceDataStore.updateData { prefs ->
                                                                pref.setter(prefs, newValue)
                                                            }
                                                    }
                                                }
                                            }
                                        },
                                        interactionSource = interactionSource,
                                        modifier = focusModifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showPinFlow && currentUser != null) {
            currentUser?.let { user ->
                SetPinFlow(
                    currentPin = user.pin,
                    onAddPin = {
                        viewModel.setPin(user, it)
                        showPinFlow = false
                    },
                    onRemovePin = {
                        viewModel.setPin(user, null)
                        showPinFlow = false
                    },
                    onDismissRequest = { showPinFlow = false },
                )
            }
        }
    }

    if (showQuickConnectDialog) {
        val quickConnectStatus by viewModel.quickConnectStatus.collectAsState(LoadingState.Pending)
        val successMessage = stringResource(R.string.quick_connect_success)

        LaunchedEffect(quickConnectStatus) {
            when (val status = quickConnectStatus) {
                LoadingState.Success -> {
                    Toast.makeText(context, successMessage, Toast.LENGTH_SHORT).show()
                    showQuickConnectDialog = false
                }

                is LoadingState.Error -> {
                    val errorMessage = status.message ?: "Authorization failed"
                    Toast.makeText(context, errorMessage, Toast.LENGTH_SHORT).show()
                }

                else -> {}
            }
        }

        QuickConnectDialog(
            onSubmit = { code ->
                viewModel.authorizeQuickConnect(code)
            },
            onDismissRequest = {
                viewModel.resetQuickConnectStatus()
                showQuickConnectDialog = false
            },
        )
    }
    if (showVersionDialog) {
        LaunchedEffect(Unit) {
            viewModel.fetchReleaseNotes()
        }
        val release by viewModel.releaseNotes.collectAsState()
        ScrollableDialog(
            onDismissRequest = { showVersionDialog = false },
        ) {
            item {
                Text(
                    text = stringResource(R.string.tmdb_attribution),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                Text(
                    text = stringResource(R.string.based_on_wholphin),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                when (val r = release) {
                    is DataLoadingState.Error -> {
                        ErrorMessage(message = "Error", exception = r.exception)
                    }

                    DataLoadingState.Pending,
                    DataLoadingState.Loading,
                    -> {
                        LoadingPage()
                    }

                    is DataLoadingState.Success<Release> -> {
                        ReleaseNotes(r.data)
                    }
                }
            }
        }
    }
    if (showLocaleChoiceDialog) {
        LocaleChoiceDialog(
            onDismissRequest = { showLocaleChoiceDialog = false },
        )
    }
}

@Composable
fun PreferencesPage(
    initialPreferences: AppPreferences,
    preferenceScreenOption: PreferenceScreenOption,
    modifier: Modifier = Modifier,
) {
    var scrollToGroup by remember { mutableIntStateOf(-1) }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.background),
    ) {
        // A screen with several sections (main and advanced settings, screensaver): who you are and the sections on the
        // left, the list on the right. A screen with a single section shows its list centred instead of leaving half
        // of the screen empty
        val groups = preferenceScreenOption.groups
        val withSections = groups.size > 1
        if (withSections) {
            SettingsSide(
                groups = groups.map { it.title },
                onFocusGroup = { scrollToGroup = it },
                modifier =
                    Modifier
                        .fillMaxWidth(.32f)
                        .fillMaxHeight()
                        .align(Alignment.TopStart)
                        .padding(start = 32.dp, top = 24.dp),
            )
        }
        when (preferenceScreenOption) {
            PreferenceScreenOption.BASIC,
            PreferenceScreenOption.ADVANCED,
            PreferenceScreenOption.EXO_PLAYER,
            PreferenceScreenOption.MPV,
            PreferenceScreenOption.SCREENSAVER,
            PreferenceScreenOption.SKIP_SEGMENTS,
            PreferenceScreenOption.EXPERIMENTAL,
            -> {
                PreferencesContent(
                    initialPreferences,
                    preferenceScreenOption,
                    Modifier
                        .fillMaxWidth(.62f)
                        .fillMaxHeight()
                        .align(if (withSections) Alignment.TopEnd else Alignment.TopCenter)
                        .padding(end = if (withSections) 24.dp else 0.dp),
                    scrollToGroup = scrollToGroup,
                )
            }
        }
    }
}

/** The groups of preferences a settings screen lists, in order */
private val PreferenceScreenOption.groups: List<PreferenceGroup<AppPreferences>>
    get() =
        when (this) {
            PreferenceScreenOption.BASIC -> basicPreferences
            PreferenceScreenOption.ADVANCED -> advancedPreferences
            PreferenceScreenOption.EXO_PLAYER -> ExoPlayerPreferences
            PreferenceScreenOption.MPV -> MpvPreferences
            PreferenceScreenOption.SCREENSAVER -> screensaverPreferences
            PreferenceScreenOption.SKIP_SEGMENTS -> SkipSegmentPreferences
            PreferenceScreenOption.EXPERIMENTAL -> experimentalPreferences
        }

data class CacheUsage(
    val imageMemoryUsed: Long,
    val imageMemoryMax: Long,
    val imageDiskUsed: Long,
)

/** Preferences of a group as shown now (conditional ones included) */
private fun PreferenceGroup<AppPreferences>.visiblePreferences(prefs: AppPreferences) =
    preferences + conditionalPreferences.filter { it.condition.invoke(prefs) }.map { it.preferences }.flatten()

@Composable
private fun SettingsSide(
    groups: List<Int>,
    onFocusGroup: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PreferencesViewModel = hiltViewModel(),
) {
    val user by viewModel.currentUser.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(bottom = 16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(JvShapes.Landscape).background(profileBrush(profileColor(user?.id))),
            ) {
                Text(
                    text = user?.name?.firstOrNull()?.uppercase() ?: "",
                    style = MaterialTheme.typography.headlineSmall,
                    color = JvColors.Text,
                )
            }
            Column {
                Text(text = user?.name ?: "", style = MaterialTheme.typography.titleLarge, color = JvColors.Text)
                Text(text = stringResource(R.string.profile), style = MaterialTheme.typography.bodySmall, color = JvColors.TextMuted)
            }
        }
        groups.forEachIndexed { index, title ->
            Surface(
                onClick = { onFocusGroup(index) },
                shape = ClickableSurfaceDefaults.shape(JvShapes.Button),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
                colors =
                    ClickableSurfaceDefaults.colors(
                        containerColor = Color.Transparent,
                        contentColor = JvColors.TextSecondary,
                        focusedContainerColor = JvColors.Text,
                        focusedContentColor = JvColors.Night,
                    ),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .onFocusChanged { if (it.isFocused) onFocusGroup(index) },
            ) {
                Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    Text(text = stringResource(title), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
            }
        }
    }
}
