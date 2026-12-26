package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.BazarEntryEntity
import com.example.data.local.DepositEntity
import com.example.data.remote.MessHouseInfo
import com.example.domain.AppLanguage
import com.example.domain.MainTab
import com.example.domain.MessDateUtils
import com.example.export.PdfReportGenerator
import com.example.ui.components.MonthPickerDialog
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AddEditBazarSheet
import com.example.ui.screens.AddEditDepositSheet
import com.example.ui.screens.BazarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DepositsScreen
import com.example.ui.screens.HouseOnboardingScreen
import com.example.ui.screens.HouseSyncSheet
import com.example.ui.screens.MealsScreen
import com.example.ui.screens.MemberDetailScreen
import com.example.ui.screens.MemberManagementSheet
import com.example.ui.screens.ReportScreen
import com.example.ui.screens.StartFreshDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalMessColors
import com.example.ui.viewmodel.MessUiEvent
import com.example.ui.viewmodel.MessViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class NavDestination(
    val tab: MainTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun MessHisabApp(
    viewModel: MessViewModel,
    onSignOut: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = remember(uiState.language) { stringsFor(uiState.language) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Modal & detail states
    var selectedDetailMemberId by remember { mutableStateOf<Long?>(null) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var showMembersSheet by remember { mutableStateOf(false) }
    var showHouseSyncSheet by remember { mutableStateOf(false) }
    var showStartFreshDialog by remember { mutableStateOf(false) }
    var showBazarSheet by remember { mutableStateOf(false) }
    var editingBazar by remember { mutableStateOf<BazarEntryEntity?>(null) }
    var preselectedBazarShopperId by remember { mutableStateOf<Long?>(null) }
    var showDepositSheet by remember { mutableStateOf(false) }
    var editingDeposit by remember { mutableStateOf<DepositEntity?>(null) }
    var preselectedDepositMemberId by remember { mutableStateOf<Long?>(null) }

    // Collect one-shot UI snackbar events
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MessUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        // Phase 1: Waiting for initial Firestore house resolution
        if (!uiState.isHouseResolved) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            return@CompositionLocalProvider
        }

        // Phase 2: Signed in, but user has not created or joined a shared Mess House yet
        val activeHouse = uiState.activeHouse
        if (activeHouse == null) {
            HouseOnboardingScreen(
                language = uiState.language,
                userDisplayName = uiState.userDisplayName,
                userEmail = uiState.userEmail,
                isBusy = uiState.isHouseActionInProgress,
                errorMessage = uiState.houseActionError,
                onToggleLanguage = { viewModel.toggleLanguage() },
                onCreateHouse = { name, seedSample ->
                    viewModel.createHouse(name, seedSample, strings.houseCreatedSuccess)
                },
                onJoinHouse = { code ->
                    viewModel.joinHouseByCode(
                        code = code,
                        successMessage = strings.joinedHouseSuccess,
                        invalidCodeMessage = strings.invalidCodeError,
                        notFoundMessage = strings.codeNotFoundError
                    )
                },
                onSignOut = onSignOut
            )
            return@CompositionLocalProvider
        }

        // Phase 3: Active Shared Mess House — Live Real-Time Sync Across All 7 Phones
        BackHandler(enabled = selectedDetailMemberId == null && uiState.selectedTab != MainTab.DASHBOARD) {
            viewModel.selectTab(MainTab.DASHBOARD)
        }

        // SAF ActivityResultLaunchers (Zero storage permissions required per Play Policy)
        val exportJsonLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val json = viewModel.exportBackupJson()
                    val written = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(json.toByteArray(Charsets.UTF_8))
                            }
                        }.isSuccess
                    }
                    if (written) {
                        viewModel.emitMessage(strings.backupExportedSuccess)
                    }
                }
            }
        }

        val importJsonLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val content = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        }.getOrNull()
                    }
                    if (content != null) {
                        viewModel.importBackupJson(
                            json = content,
                            successMsg = strings.backupImportedSuccess,
                            errorMsg = strings.backupImportFailed
                        )
                    } else {
                        viewModel.emitMessage(strings.backupImportFailed)
                    }
                }
            }
        }

        val savePdfLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/pdf")
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    val written = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                PdfReportGenerator.writePdfToStream(uiState.summary, uiState.language, out)
                            }
                        }.isSuccess
                    }
                    if (written) {
                        viewModel.emitMessage(strings.pdfSavedSuccess)
                    }
                }
            }
        }

        val destinations = remember(strings) {
            listOf(
                NavDestination(MainTab.DASHBOARD, strings.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
                NavDestination(MainTab.MEALS, strings.navMeals, Icons.Filled.Restaurant, Icons.Outlined.Restaurant, "nav_meals"),
                NavDestination(MainTab.BAZAR, strings.navBazar, Icons.Filled.ShoppingBasket, Icons.Outlined.ShoppingBasket, "nav_bazar"),
                NavDestination(MainTab.DEPOSITS, strings.navDeposits, Icons.Filled.Savings, Icons.Outlined.Savings, "nav_deposits"),
                NavDestination(MainTab.REPORT, strings.navReport, Icons.Filled.Assessment, Icons.Outlined.Assessment, "nav_report")
            )
        }

        if (showHouseSyncSheet) {
            HouseSyncSheet(
                activeHouse = activeHouse,
                userHouses = uiState.userHouses,
                userDisplayName = uiState.userDisplayName,
                userEmail = uiState.userEmail,
                isBusy = uiState.isHouseActionInProgress,
                onSelectHouse = { viewModel.selectActiveHouse(it) },
                onJoinHouse = { code ->
                    viewModel.joinHouseByCode(
                        code = code,
                        successMessage = strings.joinedHouseSuccess,
                        invalidCodeMessage = strings.invalidCodeError,
                        notFoundMessage = strings.codeNotFoundError
                    )
                },
                onCreateHouse = { name, seedSample ->
                    viewModel.createHouse(name, seedSample, strings.houseCreatedSuccess)
                },
                onShowMessage = { viewModel.emitMessage(it) },
                onSignOut = onSignOut,
                onDismiss = { showHouseSyncSheet = false }
            )
        }

        if (showMonthPicker) {
            MonthPickerDialog(
                currentMonthKey = uiState.selectedMonthKey,
                language = uiState.language,
                onSelectMonth = { viewModel.selectMonth(it) },
                onDismiss = { showMonthPicker = false }
            )
        }

        if (showMembersSheet) {
            MemberManagementSheet(
                members = uiState.members,
                onAddMember = { name, phone -> viewModel.addMember(name, phone) },
                onUpdateMember = { viewModel.updateMember(it) },
                onDeleteMember = { viewModel.deleteMember(it) },
                onRequestStartFresh = { showStartFreshDialog = true },
                onDismiss = { showMembersSheet = false }
            )
        }

        if (showStartFreshDialog) {
            StartFreshDialog(
                onClearTransactionsOnly = { viewModel.clearTransactionsOnly(strings.sampleDataCleared) },
                onResetAllFresh = { viewModel.resetAllFresh(strings.sampleDataCleared) },
                onDismiss = { showStartFreshDialog = false }
            )
        }

        if (showBazarSheet) {
            AddEditBazarSheet(
                existing = editingBazar,
                defaultDate = MessDateUtils.defaultDateForMonth(uiState.selectedMonthKey),
                members = uiState.members,
                language = uiState.language,
                preselectedShopperId = preselectedBazarShopperId,
                onSave = { id, date, shopperId, shopperName, amount, notes, fromPocket ->
                    viewModel.saveBazar(id, date, shopperId, shopperName, amount, notes, fromPocket)
                },
                onDismiss = {
                    showBazarSheet = false
                    editingBazar = null
                    preselectedBazarShopperId = null
                }
            )
        }

        if (showDepositSheet) {
            AddEditDepositSheet(
                existing = editingDeposit,
                defaultDate = MessDateUtils.defaultDateForMonth(uiState.selectedMonthKey),
                members = uiState.members,
                language = uiState.language,
                preselectedMemberId = preselectedDepositMemberId,
                onSave = { id, date, memberId, amount, note ->
                    viewModel.saveDeposit(id, date, memberId, amount, note)
                },
                onDismiss = {
                    showDepositSheet = false
                    editingDeposit = null
                    preselectedDepositMemberId = null
                }
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    MessTopHeaderBar(
                        activeHouse = activeHouse,
                        syncError = uiState.syncError,
                        selectedMonthKey = uiState.selectedMonthKey,
                        language = uiState.language,
                        onPrevMonth = { viewModel.shiftMonth(-1) },
                        onNextMonth = { viewModel.shiftMonth(1) },
                        onOpenMonthPicker = { showMonthPicker = true },
                        onToggleLanguage = { viewModel.toggleLanguage() },
                        onOpenMembers = { showMembersSheet = true },
                        onOpenHouseSync = { showHouseSyncSheet = true }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            destinations.forEach { dest ->
                                val selected = uiState.selectedTab == dest.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        selectedDetailMemberId = null
                                        viewModel.selectTab(dest.tab)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (selectedDetailMemberId == null) {
                        when (uiState.selectedTab) {
                            MainTab.BAZAR -> {
                                FloatingActionButton(
                                    onClick = {
                                        editingBazar = null
                                        preselectedBazarShopperId = null
                                        showBazarSheet = true
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("fab_add_bazar")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = stringResource(R.string.cd_add_bazar)
                                    )
                                }
                            }
                            MainTab.DEPOSITS -> {
                                FloatingActionButton(
                                    onClick = {
                                        editingDeposit = null
                                        preselectedDepositMemberId = null
                                        showDepositSheet = true
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("fab_add_deposit")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = stringResource(R.string.cd_add_deposit)
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            destinations.forEach { dest ->
                                val selected = uiState.selectedTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        selectedDetailMemberId = null
                                        viewModel.selectTab(dest.tab)
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                        VerticalDivider(color = LocalMessColors.current.cardBorder)
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val activeDetailId = selectedDetailMemberId
                        if (activeDetailId != null) {
                            MemberDetailScreen(
                                memberId = activeDetailId,
                                uiState = uiState,
                                onSelectMember = { selectedDetailMemberId = it },
                                onBack = { selectedDetailMemberId = null },
                                onSaveMemberMeal = { date, memberId, lunch, dinner ->
                                    viewModel.updateMemberMeal(date, memberId, lunch, dinner)
                                },
                                onAddDepositForMember = { memberId ->
                                    editingDeposit = null
                                    preselectedDepositMemberId = memberId
                                    showDepositSheet = true
                                },
                                onEditDeposit = { entry ->
                                    editingDeposit = entry
                                    preselectedDepositMemberId = entry.memberId
                                    showDepositSheet = true
                                },
                                onDeleteDeposit = { viewModel.deleteDeposit(it) },
                                onAddBazarForMember = { memberId ->
                                    editingBazar = null
                                    preselectedBazarShopperId = memberId
                                    showBazarSheet = true
                                },
                                onEditBazar = { entry ->
                                    editingBazar = entry
                                    preselectedBazarShopperId = entry.shopperId
                                    showBazarSheet = true
                                },
                                onDeleteBazar = { viewModel.deleteBazar(it) },
                                onJumpToMealDate = { dateKey ->
                                    selectedDetailMemberId = null
                                    viewModel.selectMealDate(dateKey)
                                    viewModel.selectTab(MainTab.MEALS)
                                },
                                onShowMessage = { viewModel.emitMessage(it) }
                            )
                        } else {
                            when (uiState.selectedTab) {
                                MainTab.DASHBOARD -> DashboardScreen(
                                    uiState = uiState,
                                    onQuickAddBazar = {
                                        editingBazar = null
                                        preselectedBazarShopperId = null
                                        showBazarSheet = true
                                    },
                                    onQuickAddDeposit = {
                                        editingDeposit = null
                                        preselectedDepositMemberId = null
                                        showDepositSheet = true
                                    },
                                    onLogTodayMeals = { viewModel.jumpToTodayMeals() },
                                    onMemberClick = { memberId -> selectedDetailMemberId = memberId },
                                    onOpenMembersSheet = { showMembersSheet = true },
                                    onOpenStartFreshDialog = { showStartFreshDialog = true },
                                    onDismissSampleBanner = { viewModel.dismissSampleBanner() }
                                )
                                MainTab.MEALS -> MealsScreen(
                                    uiState = uiState,
                                    onSelectDate = { viewModel.selectMealDate(it) },
                                    onShiftDate = { viewModel.shiftMealDate(it) },
                                    onUpdateMeal = { date, memberId, lunch, dinner ->
                                        viewModel.updateMemberMeal(date, memberId, lunch, dinner)
                                    },
                                    onMarkAllFullDay = { date, value ->
                                        viewModel.markAllFullDay(
                                            date = date,
                                            value = value,
                                            successMessage = if (value > 0.0) strings.markedAllOneSuccess else null
                                        )
                                    }
                                )
                                MainTab.BAZAR -> BazarScreen(
                                    uiState = uiState,
                                    onQuickSaveBazar = { date, shopperId, shopperName, amount, notes, fromPocket ->
                                        viewModel.saveBazar(
                                            existingId = null,
                                            date = date,
                                            shopperId = shopperId,
                                            shopperName = shopperName,
                                            amount = amount,
                                            notes = notes,
                                            paidFromPersonalPocket = fromPocket
                                        )
                                    },
                                    onEditBazarClick = { entry ->
                                        editingBazar = entry
                                        preselectedBazarShopperId = entry.shopperId
                                        showBazarSheet = true
                                    },
                                    onDeleteBazar = { viewModel.deleteBazar(it) },
                                    onShowMessage = { viewModel.emitMessage(it) }
                                )
                                MainTab.DEPOSITS -> DepositsScreen(
                                    uiState = uiState,
                                    onAddDepositClick = {
                                        editingDeposit = null
                                        preselectedDepositMemberId = null
                                        showDepositSheet = true
                                    },
                                    onEditDepositClick = { entry ->
                                        editingDeposit = entry
                                        preselectedDepositMemberId = entry.memberId
                                        showDepositSheet = true
                                    },
                                    onDeleteDeposit = { viewModel.deleteDeposit(it) }
                                )
                                MainTab.REPORT -> ReportScreen(
                                    uiState = uiState,
                                    onMemberClick = { memberId -> selectedDetailMemberId = memberId },
                                    onExportJsonClick = {
                                        exportJsonLauncher.launch("MessHisab_Backup_${uiState.selectedMonthKey}.json")
                                    },
                                    onImportJsonClick = {
                                        importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                    },
                                    onSavePdfClick = {
                                        savePdfLauncher.launch("MessHisab_${uiState.selectedMonthKey}_Report.pdf")
                                    },
                                    onShowMessage = { viewModel.emitMessage(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessTopHeaderBar(
    activeHouse: MessHouseInfo,
    syncError: String?,
    selectedMonthKey: String,
    language: AppLanguage,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenMonthPicker: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenMembers: () -> Unit,
    onOpenHouseSync: () -> Unit
) {
    val strings = LocalStrings.current
    val messColors = LocalMessColors.current
    val syncCd = stringResource(R.string.cd_live_sync_house)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            // Row 1: Brand Title + Live Sync Code Pill + Language Toggle + Members Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeHouse.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Live Sync House Code Pill (>= 48dp touch target)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenHouseSync)
                            .semantics { contentDescription = syncCd }
                            .testTag("live_sync_pill"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (syncError == null) messColors.pabeContainer else messColors.dibeContainer,
                            border = BorderStroke(
                                1.dp,
                                (if (syncError == null) messColors.pabeText else messColors.dibeText).copy(alpha = 0.3f)
                            )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                if (syncError == null) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(messColors.pabeText)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = messColors.dibeText,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = activeHouse.joinCode,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (syncError == null) messColors.pabeText else messColors.dibeText
                                )
                            }
                        }
                    }

                    // EN | বাং Language Switcher Pill with >= 48dp touch target
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleLanguage)
                            .testTag("language_toggle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = if (language == AppLanguage.ENGLISH) "EN|বাং" else "বাং|EN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenMembers,
                        modifier = Modifier.testTag("header_members_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Group,
                            contentDescription = stringResource(R.string.cd_manage_members),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (syncError != null) {
                Surface(
                    color = messColors.dibeContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.syncErrorRetry,
                        style = MaterialTheme.typography.labelSmall,
                        color = messColors.dibeText,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            // Row 2: Month Selector Strip (< Dec 2026 >)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick = onPrevMonth,
                    modifier = Modifier.testTag("prev_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_previous_month)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = messColors.subtleSurface,
                    border = BorderStroke(1.dp, messColors.cardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenMonthPicker)
                        .testTag("month_selector_pill")
                ) {
                    Text(
                        text = MessDateUtils.formatMonthLabelShort(selectedMonthKey, language),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }

                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier.testTag("next_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_month)
                    )
                }
            }

            HorizontalDivider(color = messColors.cardBorder)
        }
    }
}
