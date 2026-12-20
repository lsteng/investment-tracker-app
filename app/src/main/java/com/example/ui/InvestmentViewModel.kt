package com.example.ui

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ImportExecutionSummary
import com.example.data.InvestmentRepository
import com.example.data.importer.CsvColumnMapping
import com.example.data.importer.CsvImportEngine
import com.example.data.importer.CsvPreviewResult
import com.example.data.importer.DuplicatePolicy
import com.example.data.local.AppDatabase
import com.example.data.local.DcaAllocationEntity
import com.example.data.local.DcaRecordEntity
import com.example.data.local.EtfHoldingEntity
import com.example.data.local.TransactionEntity
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.security.SecureApiKeyStorage
import com.example.data.sheets.GoogleAccountProfile
import com.example.data.sheets.GoogleAuthStepResult
import com.example.data.sheets.GoogleSheetsApiClient
import com.example.data.sheets.GoogleSheetsAuthExpiredException
import com.example.data.sheets.GoogleSheetsAuthManager
import com.example.data.sheets.SpreadsheetMetadata
import com.example.domain.ai.AiPortfolioEvaluation
import com.example.domain.ai.AiSummaryRepository
import com.example.domain.ai.ByokGeminiAiSummaryRepository
import com.example.domain.model.MonthlyDcaChartPoint
import com.example.domain.model.PortfolioCalculator
import com.example.domain.model.PortfolioSummary
import com.example.domain.model.currentYearMonthString
import com.example.notification.DcaNotificationScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

sealed interface AiSummaryUiState {
    data object Idle : AiSummaryUiState
    data object Loading : AiSummaryUiState
    data class Success(val evaluation: AiPortfolioEvaluation) : AiSummaryUiState
    data class Error(val message: String) : AiSummaryUiState
}

data class ApiKeyUiState(
    val hasSavedKey: Boolean = false,
    val maskedPreview: String? = null
)

data class ImportUiState(
    val sheetUrl: String = "",
    val isLoading: Boolean = false,
    val preview: CsvPreviewResult? = null,
    val duplicatePolicy: DuplicatePolicy = DuplicatePolicy.SKIP,
    val errorMessage: String? = null,
    val lastImportSummary: ImportExecutionSummary? = null
)

data class GoogleSheetsUiState(
    val isAuthorizing: Boolean = false,
    val isAuthorized: Boolean = false,
    val account: GoogleAccountProfile? = null,
    val privateSheetInput: String = "",
    val optionalWebClientId: String = "",
    val isLoadingMetadata: Boolean = false,
    val isLoadingWorksheet: Boolean = false,
    val spreadsheetMetadata: SpreadsheetMetadata? = null,
    val selectedWorksheetTitle: String? = null,
    val authErrorMessage: String? = null
)

data class AppUiState(
    val portfolio: PortfolioSummary = PortfolioSummary(),
    val rawHoldings: List<EtfHoldingEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val dcaAllocations: List<DcaAllocationEntity> = emptyList(),
    val dcaRecords: List<DcaRecordEntity> = emptyList(),
    val dcaChartPoints: List<MonthlyDcaChartPoint> = emptyList(),
    val settings: UserSettings = UserSettings(),
    val isReady: Boolean = false
)

class InvestmentViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val preferences = PreferencesRepository(application)
    private val repository = InvestmentRepository(database, preferences)
    private val apiKeyStorage = SecureApiKeyStorage(application)
    private val aiSummaryRepository: AiSummaryRepository = ByokGeminiAiSummaryRepository(apiKeyStorage)

    val appState: StateFlow<AppUiState> = combine(
        repository.holdingsFlow,
        repository.transactionsFlow,
        repository.dcaAllocationsFlow,
        repository.dcaRecordsFlow,
        repository.settingsFlow
    ) { holdings, transactions, allocations, records, settings ->
        val portfolio = PortfolioCalculator.calculate(
            holdings = holdings,
            transactions = transactions,
            hasDcaPlan = settings.hasDcaPlan,
            monthlyTargetAmount = settings.monthlyTargetAmount
        )
        val chartPoints = PortfolioCalculator.buildDcaChartPoints(
            transactions = transactions,
            dcaRecords = records,
            defaultTarget = if (settings.hasDcaPlan) settings.monthlyTargetAmount else 0.0
        )
        AppUiState(
            portfolio = portfolio,
            rawHoldings = holdings,
            transactions = transactions,
            dcaAllocations = allocations,
            dcaRecords = records,
            dcaChartPoints = chartPoints,
            settings = settings,
            isReady = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState()
    )

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _googleSheetsState = MutableStateFlow(GoogleSheetsUiState())
    val googleSheetsState: StateFlow<GoogleSheetsUiState> = _googleSheetsState.asStateFlow()

    // Short-lived OAuth access token kept strictly in memory (never persisted or logged)
    private var activeGoogleAccessToken: String? = null
    private var pendingPrefilledProfile: GoogleAccountProfile? = null

    private val _aiState = MutableStateFlow<AiSummaryUiState>(AiSummaryUiState.Idle)
    val aiState: StateFlow<AiSummaryUiState> = _aiState.asStateFlow()

    private val _apiKeyState = MutableStateFlow(
        ApiKeyUiState(
            hasSavedKey = apiKeyStorage.hasApiKey(),
            maskedPreview = apiKeyStorage.getMaskedPreview()
        )
    )
    val apiKeyState: StateFlow<ApiKeyUiState> = _apiKeyState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialSampleData()
            val savedSettings = preferences.getSettingsOnce()
            if (savedSettings.lastSheetUrl.isNotBlank()) {
                _importState.value = _importState.value.copy(sheetUrl = savedSettings.lastSheetUrl)
            }
            _googleSheetsState.value = _googleSheetsState.value.copy(
                privateSheetInput = savedSettings.lastPrivateSheetInput,
                optionalWebClientId = savedSettings.googleWebClientId
            )
            if (savedSettings.reminderEnabled) {
                DcaNotificationScheduler.scheduleMonthlyReminder(
                    context = getApplication(),
                    enabled = true,
                    dayOfMonth = savedSettings.reminderDay,
                    hour = savedSettings.reminderHour,
                    minute = savedSettings.reminderMinute,
                    monthlyTargetAmount = savedSettings.monthlyTargetAmount
                )
            }
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    private fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- Holdings & Prices ---
    fun saveHolding(symbol: String, name: String, category: String, manualPrice: Double, note: String) {
        viewModelScope.launch {
            repository.upsertHolding(symbol, name, category, manualPrice, note)
            postMessage("已儲存 ETF 持股：${symbol.uppercase()}")
        }
    }

    fun updateManualPrice(symbol: String, newPrice: Double) {
        viewModelScope.launch {
            repository.updateHoldingPrice(symbol, newPrice)
            postMessage("已更新 ${symbol.uppercase()} 手動參考價為 $newPrice")
        }
    }

    fun deleteHolding(symbol: String) {
        viewModelScope.launch {
            repository.deleteHoldingAndTransactions(symbol)
            postMessage("已刪除 ${symbol.uppercase()} 及其交易紀錄")
        }
    }

    // --- Transactions ---
    fun saveTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.saveTransaction(tx)
            val action = if (tx.id == 0L) "新增" else "更新"
            postMessage("已${action} ${tx.symbol.uppercase()} 交易紀錄")
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            postMessage("已刪除交易紀錄")
        }
    }

    // --- Sample Data Management ---
    fun clearSampleData() {
        viewModelScope.launch {
            repository.clearAllSampleData()
            _aiState.value = AiSummaryUiState.Idle
            postMessage("已清除範例資料，現在可自由建立您的投資紀錄")
        }
    }

    fun reloadSampleData() {
        viewModelScope.launch {
            repository.seedSamplePortfolio()
            _aiState.value = AiSummaryUiState.Idle
            postMessage("已重新載入台股 ETF 範例資料")
        }
    }

    // --- DCA Monthly Plan ---
    fun saveDcaPlan(monthlyTarget: Double, dayOfMonth: Int, allocations: List<DcaAllocationEntity>) {
        viewModelScope.launch {
            repository.saveDcaPlan(monthlyTarget, dayOfMonth, allocations)
            val currentSettings = appState.value.settings
            if (currentSettings.reminderEnabled) {
                DcaNotificationScheduler.scheduleMonthlyReminder(
                    context = getApplication(),
                    enabled = true,
                    dayOfMonth = currentSettings.reminderDay,
                    hour = currentSettings.reminderHour,
                    minute = currentSettings.reminderMinute,
                    monthlyTargetAmount = monthlyTarget
                )
            }
            postMessage("已儲存月投入計畫（目標 NT$${monthlyTarget.toLong()}，每月 ${dayOfMonth} 號）")
        }
    }

    fun executeCurrentMonthDca(note: String = "月投入計畫一鍵執行") {
        viewModelScope.launch {
            val state = appState.value
            val allocations = state.dcaAllocations
            val totalPct = allocations.sumOf { it.percentage }
            if (!state.settings.hasDcaPlan || state.settings.monthlyTargetAmount <= 0.0) {
                postMessage("請先設定並儲存您的每月投入目標金額與分配比例")
                return@launch
            }
            if (allocations.isEmpty() || kotlin.math.abs(totalPct - 100.0) > 0.1) {
                postMessage("請先確認月投入 ETF 分配比例合計為 100%")
                return@launch
            }
            val ym = currentYearMonthString()
            val count = repository.executeMonthlyDcaPlan(
                yearMonth = ym,
                targetAmount = state.settings.monthlyTargetAmount,
                allocations = allocations,
                note = note
            )
            postMessage("已完成 $ym 月投入紀錄，自動產生 $count 筆買進交易")
        }
    }

    fun deleteDcaRecord(yearMonth: String) {
        viewModelScope.launch {
            repository.deleteDcaRecord(yearMonth)
            postMessage("已刪除 $yearMonth 月投入紀錄")
        }
    }

    // --- CSV & Google Sheet Import ---
    fun updateSheetUrl(url: String) {
        _importState.value = _importState.value.copy(sheetUrl = url, errorMessage = null)
    }

    fun setDuplicatePolicy(policy: DuplicatePolicy) {
        _importState.value = _importState.value.copy(duplicatePolicy = policy)
    }

    fun fetchAndPreviewGoogleSheet() {
        val url = _importState.value.sheetUrl.trim()
        if (url.isEmpty()) {
            _importState.value = _importState.value.copy(errorMessage = "請先貼上 Google Sheet 已發布的 CSV 連結")
            return
        }
        viewModelScope.launch {
            _importState.value = _importState.value.copy(
                isLoading = true,
                errorMessage = null,
                lastImportSummary = null
            )
            repository.saveLastSheetUrl(url)
            val downloadResult = CsvImportEngine.downloadCsvFromUrl(url)
            downloadResult.fold(
                onSuccess = { csvText ->
                    val existingKeys = repository.getExistingTransactionKeys()
                    val previewResult = CsvImportEngine.parseCsvAndPreview(
                        csvText = csvText,
                        sourceLabel = "Google Sheet 雲端連結",
                        existingKeys = existingKeys
                    )
                    previewResult.fold(
                        onSuccess = { preview ->
                            _importState.value = _importState.value.copy(
                                isLoading = false,
                                preview = preview,
                                errorMessage = null
                            )
                        },
                        onFailure = { err ->
                            _importState.value = _importState.value.copy(
                                isLoading = false,
                                preview = null,
                                errorMessage = err.message ?: "CSV 解析失敗"
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _importState.value = _importState.value.copy(
                        isLoading = false,
                        preview = null,
                        errorMessage = err.message ?: "下載 Google Sheet 失敗"
                    )
                }
            )
        }
    }

    fun importLocalCsvUri(uri: Uri) {
        viewModelScope.launch {
            _importState.value = _importState.value.copy(
                isLoading = true,
                errorMessage = null,
                lastImportSummary = null
            )
            val textResult = withContext(Dispatchers.IO) {
                try {
                    val cr = getApplication<Application>().contentResolver
                    val content = cr.openInputStream(uri)?.use { stream ->
                        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                    }
                    if (content.isNullOrBlank()) {
                        Result.failure(IllegalArgumentException("所選取的 CSV 檔案為空或無法讀取"))
                    } else {
                        Result.success(content)
                    }
                } catch (e: Exception) {
                    Result.failure(IllegalStateException("讀取 CSV 檔案失敗：${e.localizedMessage}"))
                }
            }

            textResult.fold(
                onSuccess = { csvText ->
                    val existingKeys = repository.getExistingTransactionKeys()
                    val previewResult = CsvImportEngine.parseCsvAndPreview(
                        csvText = csvText,
                        sourceLabel = "本機 CSV 檔案",
                        existingKeys = existingKeys
                    )
                    previewResult.fold(
                        onSuccess = { preview ->
                            _importState.value = _importState.value.copy(
                                isLoading = false,
                                preview = preview,
                                errorMessage = null
                            )
                        },
                        onFailure = { err ->
                            _importState.value = _importState.value.copy(
                                isLoading = false,
                                preview = null,
                                errorMessage = err.message ?: "CSV 解析失敗"
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _importState.value = _importState.value.copy(
                        isLoading = false,
                        preview = null,
                        errorMessage = err.message ?: "無法開啟檔案"
                    )
                }
            )
        }
    }

    fun previewTemplateCsvSample() {
        viewModelScope.launch {
            val existingKeys = repository.getExistingTransactionKeys()
            val result = CsvImportEngine.parseCsvAndPreview(
                csvText = CsvImportEngine.TEMPLATE_CSV_CONTENT,
                sourceLabel = "內建範本 CSV 預覽",
                existingKeys = existingKeys
            )
            result.onSuccess { preview ->
                _importState.value = _importState.value.copy(
                    preview = preview,
                    errorMessage = null,
                    lastImportSummary = null
                )
            }
        }
    }

    fun updateCsvColumnMapping(newMapping: CsvColumnMapping) {
        val currentPreview = _importState.value.preview ?: return
        viewModelScope.launch {
            val existingKeys = repository.getExistingTransactionKeys()
            val updated = CsvImportEngine.reevaluateWithMapping(currentPreview, newMapping, existingKeys)
            _importState.value = _importState.value.copy(preview = updated)
        }
    }

    fun confirmCsvImport() {
        val current = _importState.value
        val preview = current.preview ?: return
        viewModelScope.launch {
            _importState.value = current.copy(isLoading = true)
            val summary = repository.executeCsvImport(preview.parsedRows, current.duplicatePolicy)
            _importState.value = current.copy(
                isLoading = false,
                preview = null,
                lastImportSummary = summary,
                errorMessage = null
            )
            val priceNote = if (summary.updatedPriceCount > 0) "、更新現價 ${summary.updatedPriceCount} 檔" else ""
            postMessage(
                "匯入完成：新增 ${summary.importedCount} 筆、覆寫 ${summary.overwrittenCount} 筆、略過重複 ${summary.skippedDuplicateCount} 筆$priceNote"
            )
        }
    }

    fun clearImportPreview() {
        _importState.value = _importState.value.copy(preview = null, errorMessage = null)
    }

    // --- Google Account Sign-In & Private Google Sheets API v4 ---
    fun updatePrivateSheetInput(input: String) {
        _googleSheetsState.value = _googleSheetsState.value.copy(
            privateSheetInput = input,
            authErrorMessage = null
        )
    }

    fun saveOptionalWebClientId(clientId: String) {
        val trimmed = clientId.trim()
        _googleSheetsState.value = _googleSheetsState.value.copy(optionalWebClientId = trimmed)
        viewModelScope.launch {
            preferences.saveGoogleWebClientId(trimmed)
            postMessage(if (trimmed.isBlank()) "已清除選用 Web Client ID" else "已儲存選用 Web Client ID")
        }
    }

    fun startGoogleSignInAndAuthorize(
        activity: Activity,
        onNeedsConsent: (PendingIntent) -> Unit
    ) {
        viewModelScope.launch {
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isAuthorizing = true,
                authErrorMessage = null
            )

            // Step 1: Optional Credential Manager Sign-In with Google when Web Client ID is configured
            val webClientId = _googleSheetsState.value.optionalWebClientId
            val credResult = GoogleSheetsAuthManager.signInWithCredentialManagerIfConfigured(
                activity = activity,
                webClientId = webClientId
            )
            if (credResult.isFailure) {
                _googleSheetsState.value = _googleSheetsState.value.copy(
                    isAuthorizing = false,
                    authErrorMessage = credResult.exceptionOrNull()?.message ?: "Google 帳戶登入失敗"
                )
                return@launch
            }
            val prefilled = credResult.getOrNull()
            pendingPrefilledProfile = prefilled

            // Step 2: Request minimal read-only Google Sheets OAuth authorization
            when (val authStep = GoogleSheetsAuthManager.requestSheetsAuthorization(activity, prefilled)) {
                is GoogleAuthStepResult.Authorized -> {
                    completeGoogleAuthorization(authStep.accessToken, authStep.prefilledProfile)
                }
                is GoogleAuthStepResult.NeedsConsent -> {
                    onNeedsConsent(authStep.pendingIntent)
                }
                is GoogleAuthStepResult.Error -> {
                    _googleSheetsState.value = _googleSheetsState.value.copy(
                        isAuthorizing = false,
                        authErrorMessage = authStep.message
                    )
                }
            }
        }
    }

    fun handleGoogleConsentResult(resultCode: Int, data: Intent?) {
        viewModelScope.launch {
            val tokenResult = GoogleSheetsAuthManager.extractTokenFromConsentResult(
                context = getApplication(),
                resultCode = resultCode,
                data = data
            )
            tokenResult.fold(
                onSuccess = { token ->
                    completeGoogleAuthorization(token, pendingPrefilledProfile)
                },
                onFailure = { err ->
                    pendingPrefilledProfile = null
                    _googleSheetsState.value = _googleSheetsState.value.copy(
                        isAuthorizing = false,
                        authErrorMessage = err.message ?: "Google 授權未完成"
                    )
                }
            )
        }
    }

    private suspend fun completeGoogleAuthorization(
        accessToken: String,
        prefilledProfile: GoogleAccountProfile?
    ) {
        activeGoogleAccessToken = accessToken
        val profile = prefilledProfile
            ?: GoogleAccountProfile(
                email = "已授權 Google Sheets 唯讀存取",
                displayName = "Google 帳戶"
            )
        pendingPrefilledProfile = null

        _googleSheetsState.value = _googleSheetsState.value.copy(
            isAuthorizing = false,
            isAuthorized = true,
            account = profile,
            authErrorMessage = null
        )
        val statusMsg = if (prefilledProfile != null) {
            "已完成 Google 唯讀授權：${prefilledProfile.email}"
        } else {
            "已完成 Google Sheets 唯讀授權"
        }
        postMessage(statusMsg)
    }

    fun signOutGoogleAccount(revokeForSwitch: Boolean = false) {
        viewModelScope.launch {
            val oldToken = activeGoogleAccessToken
            val oldEmail = _googleSheetsState.value.account?.email
            activeGoogleAccessToken = null
            pendingPrefilledProfile = null
            GoogleSheetsAuthManager.signOutAndClearTokens(
                context = getApplication(),
                currentAccessToken = oldToken,
                currentEmail = oldEmail,
                revokeScopeForSwitch = revokeForSwitch
            )
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isAuthorizing = false,
                isAuthorized = false,
                account = null,
                spreadsheetMetadata = null,
                selectedWorksheetTitle = null,
                authErrorMessage = null
            )
            postMessage(if (revokeForSwitch) "已清除原帳戶授權，請重新登入以切換帳戶" else "已登出 Google 帳戶")
        }
    }

    fun switchGoogleAccount(
        activity: Activity,
        onNeedsConsent: (PendingIntent) -> Unit
    ) {
        viewModelScope.launch {
            val oldToken = activeGoogleAccessToken
            val oldEmail = _googleSheetsState.value.account?.email
            activeGoogleAccessToken = null
            pendingPrefilledProfile = null
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isAuthorizing = true,
                isAuthorized = false,
                account = null,
                spreadsheetMetadata = null,
                selectedWorksheetTitle = null,
                authErrorMessage = null
            )
            GoogleSheetsAuthManager.signOutAndClearTokens(
                context = getApplication(),
                currentAccessToken = oldToken,
                currentEmail = oldEmail,
                revokeScopeForSwitch = true
            )
            startGoogleSignInAndAuthorize(activity, onNeedsConsent)
        }
    }

    fun fetchPrivateSpreadsheetMetadata() {
        val token = activeGoogleAccessToken
        if (token.isNullOrBlank()) {
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isAuthorized = false,
                authErrorMessage = "請先使用 Google 帳戶登入授權後再讀取私人試算表。"
            )
            return
        }
        val input = _googleSheetsState.value.privateSheetInput.trim()
        val spreadsheetId = GoogleSheetsApiClient.extractSpreadsheetId(input)
        if (spreadsheetId == null) {
            _googleSheetsState.value = _googleSheetsState.value.copy(
                authErrorMessage = "無法辨識 Google Sheet 網址或試算表 ID，請貼上完整試算表網址或 ID。"
            )
            return
        }

        viewModelScope.launch {
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isLoadingMetadata = true,
                authErrorMessage = null,
                spreadsheetMetadata = null,
                selectedWorksheetTitle = null
            )
            preferences.saveLastPrivateSheetInput(input)

            val result = GoogleSheetsApiClient.fetchSpreadsheetMetadata(spreadsheetId, token)
            result.fold(
                onSuccess = { meta ->
                    _googleSheetsState.value = _googleSheetsState.value.copy(
                        isLoadingMetadata = false,
                        spreadsheetMetadata = meta,
                        selectedWorksheetTitle = meta.worksheets.firstOrNull()?.title,
                        authErrorMessage = null
                    )
                    postMessage("已讀取「${meta.title}」，共 ${meta.worksheets.size} 個工作表")
                },
                onFailure = { err ->
                    handlePrivateSheetsError(err)
                }
            )
        }
    }

    fun selectWorksheet(title: String) {
        _googleSheetsState.value = _googleSheetsState.value.copy(
            selectedWorksheetTitle = title,
            authErrorMessage = null
        )
    }

    fun loadSelectedWorksheetToPreview() {
        val token = activeGoogleAccessToken
        val meta = _googleSheetsState.value.spreadsheetMetadata
        val wsTitle = _googleSheetsState.value.selectedWorksheetTitle
        if (token.isNullOrBlank()) {
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isAuthorized = false,
                authErrorMessage = "Google 授權已失效，請重新登入。"
            )
            return
        }
        if (meta == null || wsTitle.isNullOrBlank()) {
            _googleSheetsState.value = _googleSheetsState.value.copy(
                authErrorMessage = "請先讀取試算表並選擇要匯入的工作表。"
            )
            return
        }

        viewModelScope.launch {
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isLoadingWorksheet = true,
                authErrorMessage = null
            )
            _importState.value = _importState.value.copy(
                errorMessage = null,
                lastImportSummary = null
            )

            val matrixResult = GoogleSheetsApiClient.fetchWorksheetMatrix(
                spreadsheetId = meta.spreadsheetId,
                sheetTitle = wsTitle,
                accessToken = token
            )
            matrixResult.fold(
                onSuccess = { matrix ->
                    val existingKeys = repository.getExistingTransactionKeys()
                    val previewResult = CsvImportEngine.parseMatrixAndPreview(
                        matrix = matrix,
                        sourceLabel = "私人 Google Sheet：${meta.title} / $wsTitle",
                        existingKeys = existingKeys
                    )
                    previewResult.fold(
                        onSuccess = { preview ->
                            _googleSheetsState.value = _googleSheetsState.value.copy(
                                isLoadingWorksheet = false,
                                authErrorMessage = null
                            )
                            _importState.value = _importState.value.copy(
                                preview = preview,
                                errorMessage = null
                            )
                            postMessage("已載入工作表「$wsTitle」共 ${preview.parsedRows.size} 列，請確認下方預覽")
                        },
                        onFailure = { err ->
                            _googleSheetsState.value = _googleSheetsState.value.copy(
                                isLoadingWorksheet = false,
                                authErrorMessage = err.message ?: "解析工作表資料失敗"
                            )
                        }
                    )
                },
                onFailure = { err ->
                    handlePrivateSheetsError(err)
                }
            )
        }
    }

    private suspend fun handlePrivateSheetsError(err: Throwable) {
        if (err is GoogleSheetsAuthExpiredException) {
            val stale = activeGoogleAccessToken
            activeGoogleAccessToken = null
            if (!stale.isNullOrBlank()) {
                GoogleSheetsAuthManager.clearCachedToken(getApplication(), stale)
            }
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isLoadingMetadata = false,
                isLoadingWorksheet = false,
                isAuthorized = false,
                authErrorMessage = err.message ?: "Google 授權已過期，請重新登入。"
            )
        } else {
            _googleSheetsState.value = _googleSheetsState.value.copy(
                isLoadingMetadata = false,
                isLoadingWorksheet = false,
                authErrorMessage = err.message ?: "讀取私人 Google Sheet 失敗"
            )
        }
    }

    // --- Notifications ---
    fun updateReminderSettings(enabled: Boolean, day: Int, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateReminderSettings(enabled, day, hour, minute)
            val target = appState.value.settings.monthlyTargetAmount
            DcaNotificationScheduler.scheduleMonthlyReminder(
                context = getApplication(),
                enabled = enabled,
                dayOfMonth = day,
                hour = hour,
                minute = minute,
                monthlyTargetAmount = target
            )
            if (enabled) {
                postMessage("已排程每月 ${day} 號 %02d:%02d 本地提醒".format(hour, minute))
            } else {
                postMessage("已關閉每月投入提醒")
            }
        }
    }

    fun sendTestNotification(): Boolean {
        val target = appState.value.settings.monthlyTargetAmount
        val sent = DcaNotificationScheduler.showReminderNotification(
            context = getApplication(),
            monthlyTargetAmount = target,
            isTest = true
        )
        if (sent) {
            postMessage("已發送測試通知，請查看系統通知列")
        } else {
            postMessage("尚未取得通知權限，請先允許通知權限")
        }
        return sent
    }

    // --- BYOK Gemini API Key (Android Keystore encrypted locally) ---
    fun saveGeminiApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            postMessage("請輸入有效的 Gemini API Key")
            return
        }
        apiKeyStorage.saveApiKey(trimmed)
        _apiKeyState.value = ApiKeyUiState(
            hasSavedKey = apiKeyStorage.hasApiKey(),
            maskedPreview = apiKeyStorage.getMaskedPreview()
        )
        _aiState.value = AiSummaryUiState.Idle
        postMessage("已以 Android Keystore 安全加密儲存您的 Gemini API Key")
    }

    fun clearGeminiApiKey() {
        apiKeyStorage.clearApiKey()
        _apiKeyState.value = ApiKeyUiState(
            hasSavedKey = false,
            maskedPreview = null
        )
        _aiState.value = AiSummaryUiState.Idle
        postMessage("已清除本機儲存的 Gemini API Key，AI 評估摘要已停用")
    }

    // --- AI Portfolio Summary (BYOK Gemini only; disabled without key) ---
    fun generateAiSummary() {
        if (!apiKeyStorage.hasApiKey()) {
            _apiKeyState.value = ApiKeyUiState(hasSavedKey = false, maskedPreview = null)
            _aiState.value = AiSummaryUiState.Idle
            postMessage("尚未設定 Gemini API Key，請先到設定填入後才能使用 AI 評估摘要")
            return
        }
        viewModelScope.launch {
            _aiState.value = AiSummaryUiState.Loading
            try {
                val state = appState.value
                val evaluation = aiSummaryRepository.generateEvaluation(
                    portfolio = state.portfolio,
                    allocations = state.dcaAllocations,
                    dcaRecords = state.dcaRecords,
                    settings = state.settings
                )
                _aiState.value = AiSummaryUiState.Success(evaluation)
            } catch (e: Exception) {
                _aiState.value = AiSummaryUiState.Error(
                    e.message ?: "呼叫 Gemini API 失敗，請確認 API Key 或網路狀態後再試。"
                )
            }
        }
    }
}
