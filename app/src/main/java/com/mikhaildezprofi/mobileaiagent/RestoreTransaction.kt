package com.mikhaildezprofi.mobileaiagent

/**
 * Executes restore stages as one logical transaction. The currently executing
 * stage is included in rollback because it may fail after making partial changes.
 */
internal class RestoreTransaction(
    private val steps: List<Step>
) {
    data class Step(
        val apply: () -> Unit,
        val rollback: () -> Unit
    )

    fun execute() {
        val attempted = mutableListOf<Step>()
        try {
            steps.forEach { step ->
                attempted += step
                step.apply()
            }
        } catch (failure: Throwable) {
            attempted.asReversed().forEach { step ->
                try {
                    step.rollback()
                } catch (rollbackFailure: Throwable) {
                    failure.addSuppressed(rollbackFailure)
                }
            }
            throw failure
        }
    }
}
