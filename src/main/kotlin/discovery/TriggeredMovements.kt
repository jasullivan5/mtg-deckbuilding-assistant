package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.scripting.EventPattern
import com.wingedsheep.sdk.scripting.TriggerBinding
import com.wingedsheep.sdk.scripting.effects.MoveToZoneEffect
import com.wingedsheep.sdk.scripting.references.Player
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

@Serializable enum class MovementSubject { ORIGINAL_SOURCE, EVENT_OBJECT, CHOSEN_TARGET, UNRESOLVED, COLLECTION }
@Serializable enum class MovementCheckpoint { EVENT_ARRIVAL, CAPTURED_OBJECT, TARGET_ANNOUNCEMENT, EARLIER_MOVEMENT, RESOLUTION_COLLECTION }
@Serializable enum class MovementDestinationPlayer { OWNER, ABILITY_CONTROLLER, UNRESOLVED }

/** Links one native movement instruction to its trigger. The action supplies the exact target
 * declaration at [requirementIndex]. No battlefield control is implied by a nonbattlefield zone. */
@Serializable data class TriggeredMovement(
    val subject: MovementSubject, val checkpoint: MovementCheckpoint?,
    val sourceZone: Zone?, val requestedZone: Zone,
    val player: MovementDestinationPlayer,
    val requiresOriginalCard: Boolean,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val requirementIndex: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val linkedMovementId: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val collection: CollectionMovementBinding? = null
)

/** Both IDs refer to stages on the same action. The input can be empty. */
@Serializable data class CollectionMovementBinding(val inputStageId: String, val maximum: Int,
    val movedResultStageId: String? = null)

private val publicArrivals = setOf(Zone.BATTLEFIELD, Zone.GRAVEYARD, Zone.EXILE, Zone.STACK, Zone.COMMAND)

/** Native TriggerContext uses the new object of a public arrival, and last-known information
 * about the departure separately. An event filtered on the permanent does not filter its new card. */
internal fun EventContext.movementEventArrival(): Zone? =
    (trigger as? EventPattern.ZoneChangeEvent)?.to?.takeIf { it in publicArrivals &&
        binding in setOf(TriggerBinding.SELF, TriggerBinding.ANY, TriggerBinding.OTHER) }

internal fun MoveToZoneEffect.movementDestinationPlayer(): MovementDestinationPlayer = when {
    destination != Zone.BATTLEFIELD || controllerOverride == null -> MovementDestinationPlayer.OWNER
    controllerOverride == EffectTarget.Controller || controllerOverride == EffectTarget.PlayerRef(Player.You) ->
        MovementDestinationPlayer.ABILITY_CONTROLLER
    else -> MovementDestinationPlayer.UNRESOLVED
}
