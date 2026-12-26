package com.aiworkflowstudio.core.network

import com.aiworkflowstudio.core.model.AIProviderCreateRequest
import com.aiworkflowstudio.core.model.AIProviderDto
import com.aiworkflowstudio.core.model.AuthResponse
import com.aiworkflowstudio.core.model.DashboardSummaryDto
import com.aiworkflowstudio.core.model.ExecutionSummaryDto
import com.aiworkflowstudio.core.model.HealthResponse
import com.aiworkflowstudio.core.model.LoginRequest
import com.aiworkflowstudio.core.model.NodeCatalogItemDto
import com.aiworkflowstudio.core.model.ProviderModelsDto
import com.aiworkflowstudio.core.model.ProviderTestDto
import com.aiworkflowstudio.core.model.RegisterRequest
import com.aiworkflowstudio.core.model.UserDto
import com.aiworkflowstudio.core.model.ValidationResultDto
import com.aiworkflowstudio.core.model.WorkflowCreateRequest
import com.aiworkflowstudio.core.model.WorkflowDetailDto
import com.aiworkflowstudio.core.model.WorkflowDocumentV1
import com.aiworkflowstudio.core.model.WorkflowSummaryDto
import com.aiworkflowstudio.core.model.WorkflowUpdateRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface StudioApiService {
    @GET("health")
    suspend fun health(): HealthResponse

    @POST("api/v1/auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @GET("api/v1/auth/me")
    suspend fun me(): UserDto

    @GET("api/v1/dashboard/summary")
    suspend fun dashboardSummary(): DashboardSummaryDto

    @GET("api/v1/workflows")
    suspend fun listWorkflows(): List<WorkflowSummaryDto>

    @GET("api/v1/workflows/{id}")
    suspend fun getWorkflow(@Path("id") id: String): WorkflowDetailDto

    @POST("api/v1/workflows")
    suspend fun createWorkflow(@Body body: WorkflowCreateRequest): WorkflowDetailDto

    @PUT("api/v1/workflows/{id}")
    suspend fun updateWorkflow(
        @Path("id") id: String,
        @Body body: WorkflowUpdateRequest,
    ): WorkflowDetailDto

    @DELETE("api/v1/workflows/{id}")
    suspend fun deleteWorkflow(@Path("id") id: String): Response<Unit>

    @POST("api/v1/workflows/{id}/duplicate")
    suspend fun duplicateWorkflow(@Path("id") id: String): WorkflowDetailDto

    @POST("api/v1/workflows/validate")
    suspend fun validateWorkflow(@Body body: WorkflowDocumentV1): ValidationResultDto

    @GET("api/v1/workflows/{id}/export")
    suspend fun exportWorkflow(@Path("id") id: String): WorkflowDocumentV1

    @POST("api/v1/workflows/import")
    suspend fun importWorkflow(@Body body: WorkflowDocumentV1): WorkflowDetailDto

    @GET("api/v1/executions")
    suspend fun listExecutions(@Query("limit") limit: Int = 50): List<ExecutionSummaryDto>

    @GET("api/v1/nodes")
    suspend fun listNodes(@Query("category") category: String? = null): List<NodeCatalogItemDto>

    @GET("api/v1/ai/providers")
    suspend fun listProviders(): List<AIProviderDto>

    @POST("api/v1/ai/providers")
    suspend fun createProvider(@Body body: AIProviderCreateRequest): AIProviderDto

    @DELETE("api/v1/ai/providers/{id}")
    suspend fun deleteProvider(@Path("id") id: String): Response<Unit>

    @POST("api/v1/ai/providers/{id}/test")
    suspend fun testProvider(@Path("id") id: String): ProviderTestDto

    @GET("api/v1/ai/providers/{id}/models")
    suspend fun discoverModels(
        @Path("id") id: String,
        @Query("ready_only") readyOnly: Boolean = false,
    ): ProviderModelsDto
}
