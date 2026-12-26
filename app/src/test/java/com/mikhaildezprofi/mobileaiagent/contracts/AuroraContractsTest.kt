package com.mikhaildezprofi.mobileaiagent.contracts

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuroraContractsTest {
    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("aurora-contracts/$name")) {
            "Missing shared contract fixture: $name"
        }.readText()

    private val envelopeFixture by lazy { fixture("envelope.valid.json") }
    private val taskFixture by lazy { fixture("task.valid.json") }

    @Test
    fun cloudEnvelopeFixtureDecodesAndRoundTrips() {
        val value = AuroraContractCodec.json.decodeFromString<AuroraEnvelope>(envelopeFixture)
        assertEquals("1.0", value.schemaVersion)
        assertEquals(EnvelopeSource.MOBILE, value.source)
        assertEquals("task.created", value.type)
        val encoded = AuroraContractCodec.json.encodeToString(value)
        val decodedAgain = AuroraContractCodec.json.decodeFromString<AuroraEnvelope>(encoded)
        assertEquals(value, decodedAgain)
    }

    @Test
    fun cloudTaskFixtureDecodesWithOfflineStateAndHumanApproval() {
        val value = AuroraContractCodec.json.decodeFromString<AuroraTask>(taskFixture)
        assertEquals(TaskStatus.LOCAL_PENDING_SYNC, value.status)
        assertEquals(ApprovalRequirement.HUMAN, value.approvalRequirement)
        assertEquals("0123456789abcdef-demo", value.idempotencyKey)
    }

    @Test
    fun unknownOptionalFieldsAreIgnoredForForwardCompatibility() {
        val extended = envelopeFixture.replace(
            "\"payload\":",
            "\"future_optional_field\":\"ignored\",\"payload\":"
        )
        val value = AuroraContractCodec.json.decodeFromString<AuroraEnvelope>(extended)
        assertEquals("task.created", value.type)
    }

    @Test
    fun unknownMajorVersionIsRejected() {
        assertFalse(AuroraContractCodec.supportsVersion("2.0"))
        assertFalse(AuroraContractCodec.supportsVersion("invalid"))
        assertTrue(AuroraContractCodec.supportsVersion("1.0"))
        assertTrue(AuroraContractCodec.supportsVersion("1.9"))
    }

    @Test
    fun deviceConsentRequiresExplicitIndependentFlags() {
        val device = AuroraDevice(
            deviceId = "device-1",
            principalId = "user-1",
            platform = DevicePlatform.ANDROID,
            appVersion = "0.4.2",
            contractVersions = listOf("1.0"),
            consent = DeviceConsent(syncEnabled = true, computeEnabled = false),
            status = DeviceStatus.PENDING
        )
        assertTrue(device.consent.syncEnabled)
        assertFalse(device.consent.computeEnabled)
    }

    @Test
    fun semanticMemoryDefaultsToCandidateOnlyWhenCallerChoosesIt() {
        val memory = AuroraMemory(
            memoryId = "memory-1",
            memoryType = MemoryType.SEMANTIC,
            content = AuroraContractCodec.json.parseToJsonElement("\"new fact\""),
            provenance = MemoryProvenance(source = "agent"),
            confidence = 0.4,
            validationStatus = MemoryValidationStatus.CANDIDATE,
            createdBy = "agent-1",
            createdAt = "2026-12-26T12:00:00Z",
            visibility = MemoryVisibility.PRIVATE
        )
        assertEquals(MemoryValidationStatus.CANDIDATE, memory.validationStatus)
    }

    @Test
    fun taskResultCannotDefaultToVerified() {
        val result = AuroraTaskResult(
            resultId = "result-1",
            taskId = "task-1",
            producer = "mobile",
            createdAt = "2026-12-26T12:00:00Z"
        )
        assertEquals(VerificationState.UNVERIFIED, result.verificationState)
    }

    @Test
    fun errorRecordUsesStableMachineReadableCode() {
        val error = AuroraContractError(
            code = "RATE_LIMITED",
            message = "Retry later",
            retryable = true,
            correlationId = "22222222-2222-4222-8222-222222222222"
        )
        val encoded = AuroraContractCodec.json.encodeToString(error)
        val decoded = AuroraContractCodec.json.decodeFromString<AuroraContractError>(encoded)
        assertEquals(error, decoded)
        assertEquals("RATE_LIMITED", (AuroraContractCodec.json.parseToJsonElement(encoded) as JsonObject)["code"]?.jsonPrimitive?.content)
    }
}
