package com.mikhaildezprofi.mobileaiagent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoreTransactionTest {
    @Test
    fun rollsBackCompletedStagesInReverseOrderWhenLaterStageFails() {
        val events = mutableListOf<String>()
        val failure = IllegalStateException("preference commit failed")

        val transaction = RestoreTransaction(
            listOf(
                RestoreTransaction.Step(
                    apply = { events += "apply-files" },
                    rollback = { events += "rollback-files" }
                ),
                RestoreTransaction.Step(
                    apply = { events += "apply-chats" },
                    rollback = { events += "rollback-chats" }
                ),
                RestoreTransaction.Step(
                    apply = { events += "apply-preferences"; throw failure },
                    rollback = { events += "rollback-preferences" }
                )
            )
        )

        try {
            transaction.execute()
            throw AssertionError("Expected restore failure")
        } catch (actual: IllegalStateException) {
            assertSame(failure, actual)
        }

        assertEquals(
            listOf(
                "apply-files",
                "apply-chats",
                "apply-preferences",
                "rollback-preferences",
                "rollback-chats",
                "rollback-files"
            ),
            events
        )
    }

    @Test
    fun preservesOriginalFailureAndAttachesRollbackFailures() {
        val failure = IllegalStateException("apply failed")
        val rollbackFailure = IllegalArgumentException("rollback failed")
        val transaction = RestoreTransaction(
            listOf(
                RestoreTransaction.Step(
                    apply = { throw failure },
                    rollback = { throw rollbackFailure }
                )
            )
        )

        try {
            transaction.execute()
            throw AssertionError("Expected restore failure")
        } catch (actual: IllegalStateException) {
            assertSame(failure, actual)
            assertEquals(1, actual.suppressed.size)
            assertSame(rollbackFailure, actual.suppressed.single())
        }
    }

    @Test
    fun doesNotRollbackWhenAllStagesSucceed() {
        val events = mutableListOf<String>()
        RestoreTransaction(
            listOf(
                RestoreTransaction.Step(
                    apply = { events += "files" },
                    rollback = { events += "rollback-files" }
                ),
                RestoreTransaction.Step(
                    apply = { events += "preferences" },
                    rollback = { events += "rollback-preferences" }
                )
            )
        ).execute()

        assertEquals(listOf("files", "preferences"), events)
        assertTrue(events.none { it.startsWith("rollback") })
    }
}
