package seg3x02.carhms.domain

import java.time.LocalDateTime

/**
 * Technical emission adapter for state changes already specified in the
 * Livrable 1 postconditions. The team's UML/event vocabulary must be checked
 * against this implementation before submission.
 */
data class DomainStateChange(
    val aggregateId: String,
    val operation: String,
    val occurredAt: LocalDateTime,
    val subjectId: String = aggregateId,
    val previousState: String? = null,
    val newState: String? = null,
)

fun interface DomainEventEmitter {
    fun emit(event: DomainStateChange)
}
