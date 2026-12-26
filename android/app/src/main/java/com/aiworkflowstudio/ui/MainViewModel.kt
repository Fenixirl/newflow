package com.aiworkflowstudio.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aiworkflowstudio.core.data.StudioRepository
import com.aiworkflowstudio.core.model.AIProviderCreateRequest
import com.aiworkflowstudio.core.model.AIProviderDto
import com.aiworkflowstudio.core.model.DashboardSummaryDto
import com.aiworkflowstudio.core.model.DiscoveredModelDto
import com.aiworkflowstudio.core.model.ExecutionSummaryDto
import com.aiworkflowstudio.core.model.HealthResponse
import com.aiworkflowstudio.core.model.NodeCatalogItemDto
import com.aiworkflowstudio.core.model.StarterTemplate
import com.aiworkflowstudio.core.model.WorkflowDocumentV1
import com.aiworkflowstudio.core.model.WorkflowSummaryDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudioUiState(
    val isAuthenticated: Boolean = false,
    val backendUrl: String = "",
    val darkTheme: Boolean = true,
    val userEmail: String? = null,
    val userName: String? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val health: HealthResponse? = null,
    val dashboard: DashboardSummaryDto? = null,
    val workflows: List<WorkflowSummaryDto> = emptyList(),
    val executions: List<ExecutionSummaryDto> = emptyList(),
    val providers: List<AIProviderDto> = emptyList(),
    val discoveredModels: Map<String, List<DiscoveredModelDto>> = emptyMap(),
    val nodeCatalog: List<NodeCatalogItemDto> = emptyList(),
    val templates: List<StarterTemplate> = emptyList(),
)

class MainViewModel(
    private val repository: StudioRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        StudioUiState(
            isAuthenticated = repository.hasSession(),
            backendUrl = repository.currentBackendUrl(),
            darkTheme = repository.isDarkTheme(),
            userEmail = repository.cachedUserEmail(),
            userName = repository.cachedUserName(),
            templates = repository.starterTemplates(),
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeCachedWorkflows().collect { cached ->
                _uiState.update { it.copy(workflows = cached) }
            }
        }
        checkBackendHealth()
        if (repository.hasSession()) {
            refreshAll()
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    fun toggleTheme(dark: Boolean) {
        repository.setDarkTheme(dark)
        _uiState.update { it.copy(darkTheme = dark) }
    }

    fun saveBackendUrl(rawUrl: String) {
        repository.updateBackendUrl(rawUrl)
            .onSuccess { normalized ->
                _uiState.update {
                    it.copy(
                        backendUrl = normalized.removeSuffix("/"),
                        statusBanner = "Backend URL updated.",
                        errorMessage = null,
                    )
                }
                checkBackendHealth()
            }
            .onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message ?: "Invalid server URL.") }
            }
    }

    fun checkBackendHealth() {
        viewModelScope.launch {
            repository.checkHealth()
                .onSuccess { health -> _uiState.update { it.copy(health = health) } }
                .onFailure { _uiState.update { it.copy(health = null) } }
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter email and password.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.login(email, password)
                .onSuccess { auth ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isAuthenticated = true,
                            userEmail = auth.user.email,
                            userName = auth.user.displayName,
                            statusBanner = "Signed in as ${auth.user.displayName}.",
                        )
                    }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = readableError(err)) }
                }
        }
    }

    fun register(displayName: String, email: String, password: String) {
        if (displayName.isBlank() || email.isBlank() || password.length < 8) {
            _uiState.update {
                it.copy(errorMessage = "Provide name, valid email, and password (8+ characters).")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.register(displayName, email, password)
                .onSuccess { auth ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            isAuthenticated = true,
                            userEmail = auth.user.email,
                            userName = auth.user.displayName,
                            statusBanner = "Account created.",
                        )
                    }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = readableError(err)) }
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _uiState.update {
                it.copy(
                    isAuthenticated = false,
                    userEmail = null,
                    userName = null,
                    dashboard = null,
                    workflows = emptyList(),
                    executions = emptyList(),
                    providers = emptyList(),
                    discoveredModels = emptyMap(),
                    nodeCatalog = emptyList(),
                    statusBanner = "Signed out.",
                )
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.checkHealth().onSuccess { h -> _uiState.update { it.copy(health = h) } }
            val dashRes = repository.fetchDashboard()
            val wfRes = repository.refreshWorkflows()
            val execRes = repository.fetchExecutions()
            val provRes = repository.fetchProviders()
            val nodesRes = repository.fetchNodeCatalog()

            val firstError = listOfNotNull(
                dashRes.exceptionOrNull(),
                wfRes.exceptionOrNull(),
                execRes.exceptionOrNull(),
                provRes.exceptionOrNull(),
            ).firstOrNull()

            _uiState.update { state ->
                state.copy(
                    isBusy = false,
                    dashboard = dashRes.getOrNull() ?: state.dashboard,
                    executions = execRes.getOrNull() ?: state.executions,
                    providers = provRes.getOrNull() ?: state.providers,
                    nodeCatalog = nodesRes.getOrNull() ?: state.nodeCatalog,
                    errorMessage = firstError?.let(::readableError),
                )
            }
        }
    }

    fun createWorkflow(name: String, description: String) {
        if (name.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Workflow name is required.") }
            return
        }
        val doc = WorkflowDocumentV1(
            name = name.trim(),
            description = description.trim(),
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.createWorkflow(name.trim(), description.trim(), doc)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, statusBanner = "Created workflow '${name.trim()}'.") }
                    refreshDashboardOnly()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = readableError(err)) }
                }
        }
    }

    fun cloneTemplate(template: StarterTemplate) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.createWorkflow(template.title, template.subtitle, template.document)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusBanner = "Cloned '${template.title}' into My Workflows as a draft.",
                        )
                    }
                    refreshDashboardOnly()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = readableError(err)) }
                }
        }
    }

    fun toggleWorkflowActive(id: String, active: Boolean) {
        viewModelScope.launch {
            repository.setWorkflowActive(id, active)
                .onSuccess { refreshDashboardOnly() }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = readableError(err)) } }
        }
    }

    fun duplicateWorkflow(id: String) {
        viewModelScope.launch {
            repository.duplicateWorkflow(id)
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "Workflow duplicated.") }
                    refreshDashboardOnly()
                }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = readableError(err)) } }
        }
    }

    fun deleteWorkflow(id: String) {
        viewModelScope.launch {
            repository.deleteWorkflow(id)
                .onSuccess {
                    _uiState.update { it.copy(statusBanner = "Workflow deleted.") }
                    refreshDashboardOnly()
                }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = readableError(err)) } }
        }
    }

    fun addProvider(
        name: String,
        kind: String,
        baseUrl: String,
        apiKey: String,
        defaultModel: String,
        isPrimary: Boolean,
    ) {
        if (name.isBlank() || baseUrl.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Provider name and base URL are required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.createProvider(
                AIProviderCreateRequest(
                    name = name.trim(),
                    providerKind = kind,
                    baseUrl = baseUrl.trim(),
                    apiKey = apiKey.trim().ifBlank { null },
                    defaultModel = defaultModel.trim().ifBlank { null },
                    isPrimary = isPrimary,
                )
            ).onSuccess {
                _uiState.update { it.copy(isBusy = false, statusBanner = "AI provider saved (key encrypted on backend).") }
                refreshAll()
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, errorMessage = readableError(err)) }
            }
        }
    }

    fun testProvider(providerId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.testProvider(providerId)
                .onSuccess { res ->
                    val banner = if (res.status == "connected") {
                        "Connected (${res.latencyMs ?: 0} ms, ${res.modelCount ?: 0} models discovered)."
                    } else {
                        "Connection error: ${res.error ?: "Unknown error"}"
                    }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            statusBanner = if (res.status == "connected") banner else null,
                            errorMessage = if (res.status == "connected") null else banner,
                        )
                    }
                    refreshProvidersOnly()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = readableError(err)) }
                }
        }
    }

    fun refreshModels(providerId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.discoverModels(providerId)
                .onSuccess { res ->
                    _uiState.update { state ->
                        state.copy(
                            isBusy = false,
                            discoveredModels = state.discoveredModels + (providerId to res.models),
                            statusBanner = "Loaded ${res.models.size} live models from ${res.providerName}.",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = readableError(err)) }
                }
        }
    }

    fun deleteProvider(providerId: String) {
        viewModelScope.launch {
            repository.deleteProvider(providerId)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            discoveredModels = state.discoveredModels - providerId,
                            statusBanner = "AI provider removed.",
                        )
                    }
                    refreshProvidersOnly()
                }
                .onFailure { err -> _uiState.update { it.copy(errorMessage = readableError(err)) } }
        }
    }

    private suspend fun refreshDashboardOnly() {
        repository.fetchDashboard().onSuccess { d -> _uiState.update { it.copy(dashboard = d) } }
    }

    private suspend fun refreshProvidersOnly() {
        repository.fetchProviders().onSuccess { p -> _uiState.update { it.copy(providers = p) } }
        refreshDashboardOnly()
    }

    private fun readableError(error: Throwable): String {
        val raw = error.message ?: "Request failed."
        return raw.take(180)
    }

    companion object {
        fun factory(repository: StudioRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(repository) as T
                }
            }
    }
}
