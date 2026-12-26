package com.mikhaildezprofi.mobileaiagent.contracts

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Kotlin representation of contracts/v1/aurora-contracts.schema.json.
 *
 * This file defines transport records only. It deliberately contains no network,
 * persistence, credential, approval, or device-enrollment behavior.
 */
object AuroraContractCodec {
    const val SUPPORTED_MAJOR = 1

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = true
        encodeDefaults = true
    }

    fun supportsVersion(version: String): Boolean {
        val major = version.substringBefore('.').toIntOrNull() ?: return false
        val minor = version.substringAfter('.', "").toIntOrNull() ?: return false
        return major == SUPPORTED_MAJOR && minor >= 0
    }
}

@Serializable
data class AuroraEnvelope(
    @SerialName("schema_version") val schemaVersion: String,
    @SerialName("message_id") val messageId: String,
    @SerialName("correlation_id") val correlationId: String,
    @SerialName("causation_id") val causationId: String? = null,
    @SerialName("principal_id") val principalId: String,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("session_id") val sessionId: String? = null,
    @SerialName("occurred_at") val occurredAt: String,
    val source: EnvelopeSource,
    val type: String,
    val payload: JsonObject
)

@Serializable
enum class EnvelopeSource {
    @SerialName("mobile") MOBILE,
    @SerialName("cloud") CLOUD,
    @SerialName("research") RESEARCH,
    @SerialName("agent") AGENT,
    @SerialName("system") SYSTEM
}

@Serializable
data class AuroraIdentity(
    @SerialName("principal_id") val principalId: String,
    @SerialName("principal_type") val principalType: PrincipalType,
    val status: IdentityStatus,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
enum class PrincipalType { @SerialName("human") HUMAN, @SerialName("service") SERVICE, @SerialName("device") DEVICE }

@Serializable
enum class IdentityStatus { @SerialName("active") ACTIVE, @SerialName("suspended") SUSPENDED, @SerialName("revoked") REVOKED }

@Serializable
data class AuroraDevice(
    @SerialName("device_id") val deviceId: String,
    @SerialName("principal_id") val principalId: String,
    val platform: DevicePlatform,
    @SerialName("app_version") val appVersion: String,
    @SerialName("contract_versions") val contractVersions: List<String>,
    val capabilities: List<String> = emptyList(),
    val consent: DeviceConsent,
    val status: DeviceStatus,
    @SerialName("last_seen_at") val lastSeenAt: String? = null
)

@Serializable
data class DeviceConsent(
    @SerialName("sync_enabled") val syncEnabled: Boolean,
    @SerialName("compute_enabled") val computeEnabled: Boolean
)

@Serializable
enum class DevicePlatform { @SerialName("android") ANDROID, @SerialName("ios") IOS, @SerialName("desktop") DESKTOP, @SerialName("web") WEB, @SerialName("other") OTHER }

@Serializable
enum class DeviceStatus { @SerialName("pending") PENDING, @SerialName("active") ACTIVE, @SerialName("revoked") REVOKED }

@Serializable
data class AuroraTask(
    @SerialName("task_id") val taskId: String,
    @SerialName("task_type") val taskType: String,
    val title: String,
    val input: JsonObject? = null,
    @SerialName("input_ref") val inputRef: String? = null,
    @SerialName("requested_by") val requestedBy: String,
    @SerialName("assigned_to") val assignedTo: String? = null,
    val priority: Int = 50,
    @SerialName("idempotency_key") val idempotencyKey: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("deadline_at") val deadlineAt: String? = null,
    @SerialName("required_capabilities") val requiredCapabilities: List<String> = emptyList(),
    @SerialName("approval_requirement") val approvalRequirement: ApprovalRequirement = ApprovalRequirement.NONE,
    val status: TaskStatus
)

@Serializable
enum class ApprovalRequirement {
    @SerialName("none") NONE,
    @SerialName("human") HUMAN,
    @SerialName("research_human") RESEARCH_HUMAN
}

@Serializable
enum class TaskStatus {
    @SerialName("local_pending_sync") LOCAL_PENDING_SYNC,
    @SerialName("queued") QUEUED,
    @SerialName("planning") PLANNING,
    @SerialName("awaiting_approval") AWAITING_APPROVAL,
    @SerialName("running") RUNNING,
    @SerialName("succeeded") SUCCEEDED,
    @SerialName("failed") FAILED,
    @SerialName("cancelled") CANCELLED,
    @SerialName("expired") EXPIRED
}

@Serializable
data class AuroraTaskEvent(
    @SerialName("event_id") val eventId: String,
    @SerialName("task_id") val taskId: String,
    val sequence: Long,
    @SerialName("event_type") val eventType: TaskEventType,
    @SerialName("occurred_at") val occurredAt: String,
    val producer: String,
    val payload: JsonObject = JsonObject(emptyMap())
)

@Serializable
enum class TaskEventType {
    @SerialName("task_created") TASK_CREATED,
    @SerialName("task_assigned") TASK_ASSIGNED,
    @SerialName("task_started") TASK_STARTED,
    @SerialName("progress") PROGRESS,
    @SerialName("approval_requested") APPROVAL_REQUESTED,
    @SerialName("approval_decided") APPROVAL_DECIDED,
    @SerialName("task_succeeded") TASK_SUCCEEDED,
    @SerialName("task_failed") TASK_FAILED,
    @SerialName("task_cancelled") TASK_CANCELLED,
    @SerialName("sync_conflict") SYNC_CONFLICT
}

@Serializable
data class AuroraTaskResult(
    @SerialName("result_id") val resultId: String,
    @SerialName("task_id") val taskId: String,
    val output: JsonElement? = null,
    @SerialName("artifact_refs") val artifactRefs: List<String> = emptyList(),
    @SerialName("output_sha256") val outputSha256: String? = null,
    val producer: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("resource_usage") val resourceUsage: JsonObject? = null,
    @SerialName("verification_state") val verificationState: VerificationState = VerificationState.UNVERIFIED
)

@Serializable
enum class VerificationState {
    @SerialName("unverified") UNVERIFIED,
    @SerialName("pending") PENDING,
    @SerialName("verified") VERIFIED,
    @SerialName("rejected") REJECTED
}

@Serializable
data class AuroraMemory(
    @SerialName("memory_id") val memoryId: String,
    @SerialName("memory_type") val memoryType: MemoryType,
    val content: JsonElement? = null,
    @SerialName("content_ref") val contentRef: String? = null,
    val summary: String? = null,
    val provenance: MemoryProvenance,
    val confidence: Double? = null,
    @SerialName("validation_status") val validationStatus: MemoryValidationStatus,
    @SerialName("created_by") val createdBy: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String? = null,
    val visibility: MemoryVisibility,
    @SerialName("expires_at") val expiresAt: String? = null
)

@Serializable
enum class MemoryType {
    @SerialName("contextual") CONTEXTUAL,
    @SerialName("episodic") EPISODIC,
    @SerialName("semantic") SEMANTIC,
    @SerialName("procedural") PROCEDURAL,
    @SerialName("model_artifact_metadata") MODEL_ARTIFACT_METADATA
}

@Serializable
data class MemoryProvenance(
    val source: String,
    @SerialName("source_event_id") val sourceEventId: String? = null,
    @SerialName("evidence_refs") val evidenceRefs: List<String> = emptyList()
)

@Serializable
enum class MemoryValidationStatus {
    @SerialName("candidate") CANDIDATE,
    @SerialName("validated") VALIDATED,
    @SerialName("rejected") REJECTED,
    @SerialName("stale") STALE
}

@Serializable
enum class MemoryVisibility {
    @SerialName("private") PRIVATE,
    @SerialName("shared") SHARED,
    @SerialName("project") PROJECT
}

@Serializable
data class AuroraSyncBatch(
    @SerialName("batch_id") val batchId: String,
    @SerialName("device_id") val deviceId: String,
    @SerialName("after_cursor") val afterCursor: String?,
    val messages: List<AuroraEnvelope>,
    @SerialName("client_time") val clientTime: String? = null
)

@Serializable
data class AuroraSyncAck(
    @SerialName("acknowledged_message_ids") val acknowledgedMessageIds: List<String>,
    val rejected: List<RejectedMessage> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String?,
    @SerialName("server_time") val serverTime: String
)

@Serializable
data class RejectedMessage(
    @SerialName("message_id") val messageId: String,
    val code: String,
    val retryable: Boolean? = null
)

@Serializable
data class AuroraContractError(
    val code: String,
    val message: String,
    val retryable: Boolean,
    @SerialName("correlation_id") val correlationId: String,
    @SerialName("details_ref") val detailsRef: String? = null
)
