package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BazarEntryEntity
import com.example.data.local.DepositEntity
import com.example.data.local.MealEntryEntity
import com.example.data.local.MemberEntity
import com.example.data.remote.FirestoreErrorHandler
import com.example.data.remote.FirestoreMessRepository
import com.example.data.remote.HouseRosterData
import com.example.data.remote.MessHouseInfo
import com.example.data.remote.MonthLedgerData
import com.example.data.remote.OperationType
import com.example.domain.AppLanguage
import com.example.domain.MainTab
import com.example.domain.MessCalculationEngine
import com.example.domain.MessDateUtils
import com.example.domain.MonthlySummary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MessUiState(
    val isLoading: Boolean = true,
    val isHouseResolved: Boolean = false,
    val activeHouse: MessHouseInfo? = null,
    val userHouses: List<MessHouseInfo> = emptyList(),
    val userDisplayName: String = "",
    val userEmail: String? = null,
    val isHouseActionInProgress: Boolean = false,
    val houseActionError: String? = null,
    val syncError: String? = null,
    val trackedMonthKeys: List<String> = emptyList(),
    val selectedTab: MainTab = MainTab.DASHBOARD,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val selectedMonthKey: String = MessDateUtils.currentMonthKey(),
    val selectedMealDate: String = MessDateUtils.todayDateKey(),
    val isSampleBannerVisible: Boolean = false,
    val members: List<MemberEntity> = emptyList(),
    val monthMeals: List<MealEntryEntity> = emptyList(),
    val monthBazars: List<BazarEntryEntity> = emptyList(),
    val monthDeposits: List<DepositEntity> = emptyList(),
    val summary: MonthlySummary = MonthlySummary(
        monthKey = MessDateUtils.currentMonthKey(),
        totalBazarCost = 0.0,
        totalDeposits = 0.0,
        cashInHand = 0.0,
        totalMeals = 0.0,
        mealRate = 0.0,
        rawMealRate = 0.0,
        settlements = emptyList(),
        dailyBazarPoints = emptyList(),
        mealShares = emptyList()
    )
)

sealed interface MessUiEvent {
    data class ShowMessage(val message: String) : MessUiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class MessViewModel(
    private val uid: String,
    private val userDisplayName: String,
    private val userEmail: String?,
    private val repository: FirestoreMessRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.DASHBOARD)
    private val _selectedMealDate = MutableStateFlow(MessDateUtils.todayDateKey())
    private val _isHouseActionInProgress = MutableStateFlow(false)
    private val _houseActionError = MutableStateFlow<String?>(null)
    private val _syncError = MutableStateFlow<String?>(null)
    private val _events = MutableSharedFlow<MessUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MessUiEvent> = _events.asSharedFlow()
    private var neutralResetChecked = false

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserProfile(user)
            }
        }
    }

    private fun <T> Flow<T>.catchFirestoreErrors(
        operationType: OperationType,
        path: String,
        fallback: T
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError != null) {
            FirestoreErrorHandler.handleFirestoreError(firestoreError, operationType, path)
            _syncError.value = firestoreError.message ?: "Cloud sync error"
            emit(fallback)
        } else if (error is CancellationException) {
            throw error
        } else {
            FirestoreErrorHandler.handleFirestoreError(error, operationType, path)
            _syncError.value = error.message ?: "Cloud sync error"
            emit(fallback)
        }
    }

    private data class HouseContext(
        val resolved: Boolean,
        val activeHouse: MessHouseInfo?,
        val userHouses: List<MessHouseInfo>
    )

    private data class HouseMonthData(
        val houseContext: HouseContext,
        val monthKey: String,
        val roster: HouseRosterData,
        val ledger: MonthLedgerData
    )

    private val houseContextFlow: Flow<HouseContext> = combine(
        repository.observeActiveHouseId(uid)
            .catchFirestoreErrors(OperationType.GET, "users/$uid", null),
        repository.observeUserHouses(uid)
            .catchFirestoreErrors(OperationType.LIST, "houses", emptyList())
    ) { activeHouseId, houses ->
        _syncError.value = null
        val resolvedActive = when {
            activeHouseId != null -> houses.firstOrNull { it.id == activeHouseId } ?: houses.firstOrNull()
            else -> houses.firstOrNull()
        }
        HouseContext(
            resolved = true,
            activeHouse = resolvedActive,
            userHouses = houses
        )
    }

    private val syncedHouseMonthData: Flow<HouseMonthData> = combine(
        houseContextFlow,
        repository.selectedMonthFlow
    ) { houseCtx, monthKey ->
        houseCtx to monthKey
    }.flatMapLatest { (houseCtx, monthKey) ->
        val house = houseCtx.activeHouse
        if (house == null) {
            flowOf(
                HouseMonthData(
                    houseContext = houseCtx,
                    monthKey = monthKey,
                    roster = HouseRosterData(emptyList(), emptyList()),
                    ledger = MonthLedgerData(monthKey, emptyList(), emptyList(), emptyList(), false)
                )
            )
        } else {
            combine(
                repository.observeRoster(house.id)
                    .catchFirestoreErrors(
                        OperationType.GET,
                        "houses/${house.id}/roster/current",
                        HouseRosterData(emptyList(), emptyList())
                    ),
                repository.observeMonthLedger(house.id, monthKey)
                    .catchFirestoreErrors(
                        OperationType.GET,
                        "houses/${house.id}/months/$monthKey",
                        MonthLedgerData(monthKey, emptyList(), emptyList(), emptyList(), false)
                    )
            ) { roster, ledger ->
                HouseMonthData(
                    houseContext = houseCtx,
                    monthKey = monthKey,
                    roster = roster,
                    ledger = ledger
                )
            }
        }
    }

    init {
        viewModelScope.launch {
            syncedHouseMonthData.collect { data ->
                val house = data.houseContext.activeHouse ?: return@collect
                if (neutralResetChecked) return@collect
                neutralResetChecked = true
                if (!repository.hasAppliedNeutralResetV1()) {
                    val hasExistingEntries = data.ledger.meals.isNotEmpty() ||
                        data.ledger.bazars.isNotEmpty() ||
                        data.ledger.deposits.isNotEmpty() ||
                        data.roster.monthKeys.isNotEmpty() ||
                        house.isSampleActive
                    if (hasExistingEntries) {
                        repository.clearSampleDataKeepMembers(
                            houseId = house.id,
                            trackedMonthKeys = data.roster.monthKeys,
                            selectedMonthKey = data.monthKey
                        )
                    }
                    repository.markNeutralResetV1Applied()
                }
            }
        }
    }

    private data class ControlState(
        val language: AppLanguage,
        val selectedTab: MainTab,
        val selectedMealDate: String,
        val isHouseActionInProgress: Boolean,
        val houseActionError: String?,
        val syncError: String?
    )

    private val controlStateFlow: Flow<ControlState> = combine(
        repository.languageFlow,
        _selectedTab,
        _selectedMealDate,
        _isHouseActionInProgress,
        combine(_houseActionError, _syncError) { hErr, sErr -> hErr to sErr }
    ) { language, tab, mealDate, houseBusy, (hErr, sErr) ->
        ControlState(
            language = language,
            selectedTab = tab,
            selectedMealDate = mealDate,
            isHouseActionInProgress = houseBusy,
            houseActionError = hErr,
            syncError = sErr
        )
    }

    val uiState: StateFlow<MessUiState> = combine(
        syncedHouseMonthData,
        controlStateFlow
    ) { data, controls ->
        val alignedMealDate = if (MessDateUtils.monthKeyFromDate(controls.selectedMealDate) == data.monthKey) {
            controls.selectedMealDate
        } else {
            MessDateUtils.defaultDateForMonth(data.monthKey)
        }
        val summary = MessCalculationEngine.calculateMonthlySummary(
            monthKey = data.monthKey,
            members = data.roster.members,
            meals = data.ledger.meals,
            bazars = data.ledger.bazars,
            deposits = data.ledger.deposits
        )
        MessUiState(
            isLoading = !data.houseContext.resolved,
            isHouseResolved = data.houseContext.resolved,
            activeHouse = data.houseContext.activeHouse,
            userHouses = data.houseContext.userHouses,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            isHouseActionInProgress = controls.isHouseActionInProgress,
            houseActionError = controls.houseActionError,
            syncError = controls.syncError,
            trackedMonthKeys = data.roster.monthKeys,
            selectedTab = controls.selectedTab,
            language = controls.language,
            selectedMonthKey = data.monthKey,
            selectedMealDate = alignedMealDate,
            isSampleBannerVisible = data.houseContext.activeHouse?.isSampleActive == true,
            members = data.roster.members,
            monthMeals = data.ledger.meals,
            monthBazars = data.ledger.bazars,
            monthDeposits = data.ledger.deposits,
            summary = summary
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MessUiState(
            userDisplayName = userDisplayName,
            userEmail = userEmail
        )
    )

    // --- House Creation, Join & Switching ---

    fun createHouse(
        name: String,
        seedSampleData: Boolean,
        successMessage: String
    ) {
        if (_isHouseActionInProgress.value) return
        viewModelScope.launch {
            _isHouseActionInProgress.value = true
            _houseActionError.value = null
            val res = repository.createHouseWithSeed(name, seedSampleData)
            _isHouseActionInProgress.value = false
            res.onSuccess {
                _events.emit(MessUiEvent.ShowMessage(successMessage))
            }.onFailure { err ->
                val msg = err.message ?: "Could not create Mess House."
                _houseActionError.value = msg
                _events.emit(MessUiEvent.ShowMessage(msg))
            }
        }
    }

    fun joinHouseByCode(
        code: String,
        successMessage: String,
        invalidCodeMessage: String,
        notFoundMessage: String
    ) {
        if (_isHouseActionInProgress.value) return
        val existingIds = uiState.value.userHouses.map { it.id }.toSet()
        viewModelScope.launch {
            _isHouseActionInProgress.value = true
            _houseActionError.value = null
            val res = repository.joinHouseByCode(code, existingIds)
            _isHouseActionInProgress.value = false
            res.onSuccess { houseName ->
                _events.emit(MessUiEvent.ShowMessage("$houseName — $successMessage"))
            }.onFailure { err ->
                val msg = when (err.message) {
                    "INVALID_CODE" -> invalidCodeMessage
                    "CODE_NOT_FOUND" -> notFoundMessage
                    else -> err.message ?: notFoundMessage
                }
                _houseActionError.value = msg
                _events.emit(MessUiEvent.ShowMessage(msg))
            }
        }
    }

    fun selectActiveHouse(houseId: String) {
        viewModelScope.launch {
            repository.setActiveHouse(houseId)
        }
    }

    // --- Navigation & Preferences ---

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun jumpToTodayMeals() {
        val today = MessDateUtils.todayDateKey()
        val todayMonth = MessDateUtils.monthKeyFromDate(today)
        viewModelScope.launch {
            if (uiState.value.selectedMonthKey != todayMonth) {
                repository.setSelectedMonth(todayMonth)
            }
            _selectedMealDate.value = today
            _selectedTab.value = MainTab.MEALS
        }
    }

    fun toggleLanguage() {
        val next = if (uiState.value.language == AppLanguage.ENGLISH) {
            AppLanguage.BANGLA
        } else {
            AppLanguage.ENGLISH
        }
        viewModelScope.launch {
            repository.setLanguage(next)
        }
    }

    fun shiftMonth(delta: Int) {
        val nextMonth = MessDateUtils.shiftMonth(uiState.value.selectedMonthKey, delta)
        selectMonth(nextMonth)
    }

    fun selectMonth(monthKey: String) {
        viewModelScope.launch {
            repository.setSelectedMonth(monthKey)
            _selectedMealDate.value = MessDateUtils.defaultDateForMonth(monthKey)
        }
    }

    fun selectMealDate(dateKey: String) {
        val targetMonth = MessDateUtils.monthKeyFromDate(dateKey)
        viewModelScope.launch {
            if (targetMonth != uiState.value.selectedMonthKey) {
                repository.setSelectedMonth(targetMonth)
            }
            _selectedMealDate.value = dateKey
        }
    }

    fun shiftMealDate(deltaDays: Int) {
        val current = uiState.value.selectedMealDate
        val shifted = MessDateUtils.shiftDate(current, deltaDays)
        selectMealDate(shifted)
    }

    // --- Live Cloud Ledger Mutations ---

    fun updateMemberMeal(date: String, memberId: Long, lunch: Double, dinner: Double) {
        val houseId = uiState.value.activeHouse?.id ?: return
        viewModelScope.launch {
            val res = repository.setMemberDailyMeal(houseId, date, memberId, lunch, dinner)
            res.onFailure { emitFailure(it) }
        }
    }

    fun markAllFullDay(date: String, value: Double, successMessage: String? = null) {
        val houseId = uiState.value.activeHouse?.id ?: return
        val memberIds = uiState.value.members.map { it.id }
        if (memberIds.isEmpty()) return
        viewModelScope.launch {
            val res = repository.markAllFullDay(houseId, date, memberIds, value)
            res.onSuccess {
                if (successMessage != null) {
                    _events.emit(MessUiEvent.ShowMessage(successMessage))
                }
            }.onFailure { emitFailure(it) }
        }
    }

    fun saveBazar(
        existingId: Long?,
        date: String,
        shopperId: Long?,
        shopperName: String,
        amount: Double,
        notes: String,
        paidFromPersonalPocket: Boolean
    ) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        val existingBazar = existingId?.let { id -> state.monthBazars.firstOrNull { it.id == id } }
        viewModelScope.launch {
            val res = repository.saveBazar(
                houseId = houseId,
                existingBazar = existingBazar,
                date = date,
                shopperId = shopperId,
                shopperName = shopperName,
                amount = amount,
                notes = notes,
                paidFromPersonalPocket = paidFromPersonalPocket
            )
            res.onSuccess {
                val targetMonth = MessDateUtils.monthKeyFromDate(date)
                if (targetMonth != uiState.value.selectedMonthKey) {
                    repository.setSelectedMonth(targetMonth)
                }
            }.onFailure { emitFailure(it) }
        }
    }

    fun deleteBazar(bazarId: Long) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        val target = state.monthBazars.firstOrNull { it.id == bazarId } ?: return
        viewModelScope.launch {
            val res = repository.deleteBazar(houseId, target)
            res.onFailure { emitFailure(it) }
        }
    }

    fun saveDeposit(
        existingId: Long?,
        date: String,
        memberId: Long,
        amount: Double,
        note: String
    ) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        val existingDep = existingId?.let { id -> state.monthDeposits.firstOrNull { it.id == id } }
        viewModelScope.launch {
            val res = repository.saveDeposit(
                houseId = houseId,
                existingDeposit = existingDep,
                date = date,
                memberId = memberId,
                amount = amount,
                note = note
            )
            res.onSuccess {
                val targetMonth = MessDateUtils.monthKeyFromDate(date)
                if (targetMonth != uiState.value.selectedMonthKey) {
                    repository.setSelectedMonth(targetMonth)
                }
            }.onFailure { emitFailure(it) }
        }
    }

    fun deleteDeposit(depositId: Long) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        val target = state.monthDeposits.firstOrNull { it.id == depositId } ?: return
        viewModelScope.launch {
            val res = repository.deleteDeposit(houseId, target, state.monthBazars)
            res.onFailure { emitFailure(it) }
        }
    }

    fun addMember(name: String, phone: String) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        viewModelScope.launch {
            val res = repository.addMember(houseId, state.members, name, phone)
            res.onFailure { emitFailure(it) }
        }
    }

    fun updateMember(member: MemberEntity) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        viewModelScope.launch {
            val res = repository.updateMember(
                houseId = houseId,
                currentMembers = state.members,
                updatedMember = member,
                currentMonthBazars = state.monthBazars,
                currentMonthKey = state.selectedMonthKey
            )
            res.onFailure { emitFailure(it) }
        }
    }

    fun deleteMember(memberId: Long) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        viewModelScope.launch {
            val res = repository.deleteMember(houseId, state.members, memberId)
            res.onFailure { emitFailure(it) }
        }
    }

    fun dismissSampleBanner() {
        val houseId = uiState.value.activeHouse?.id ?: return
        viewModelScope.launch {
            repository.dismissSampleBanner(houseId)
        }
    }

    fun clearTransactionsOnly(confirmationMessage: String) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        viewModelScope.launch {
            val res = repository.clearSampleDataKeepMembers(
                houseId = houseId,
                trackedMonthKeys = state.trackedMonthKeys,
                selectedMonthKey = state.selectedMonthKey
            )
            res.onSuccess {
                _events.emit(MessUiEvent.ShowMessage(confirmationMessage))
            }.onFailure { emitFailure(it) }
        }
    }

    fun resetAllFresh(confirmationMessage: String) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        viewModelScope.launch {
            val res = repository.startCompletelyFreshWithDefaultMembers(
                houseId = houseId,
                trackedMonthKeys = state.trackedMonthKeys,
                selectedMonthKey = state.selectedMonthKey
            )
            res.onSuccess {
                _events.emit(MessUiEvent.ShowMessage(confirmationMessage))
            }.onFailure { emitFailure(it) }
        }
    }

    suspend fun exportBackupJson(): String {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return "{}"
        return repository.exportBackupJson(
            houseId = houseId,
            members = state.members,
            trackedMonthKeys = state.trackedMonthKeys,
            selectedMonthKey = state.selectedMonthKey
        )
    }

    fun importBackupJson(json: String, successMsg: String, errorMsg: String) {
        val state = uiState.value
        val houseId = state.activeHouse?.id ?: return
        viewModelScope.launch {
            val result = repository.importBackupJson(houseId, json, state.trackedMonthKeys)
            if (result.isSuccess) {
                _events.emit(MessUiEvent.ShowMessage(successMsg))
            } else {
                _events.emit(MessUiEvent.ShowMessage(errorMsg))
            }
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(MessUiEvent.ShowMessage(message))
        }
    }

    private suspend fun emitFailure(err: Throwable) {
        _events.emit(MessUiEvent.ShowMessage(err.message ?: "Sync failed. Please retry."))
    }

    class Factory(
        private val uid: String,
        private val userDisplayName: String,
        private val userEmail: String?,
        private val repository: FirestoreMessRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MessViewModel(uid, userDisplayName, userEmail, repository) as T
        }
    }
}
