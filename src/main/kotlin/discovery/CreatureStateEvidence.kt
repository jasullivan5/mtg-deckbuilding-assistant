package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.model.CardLayout
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.conditions.Condition
import com.wingedsheep.sdk.scripting.conditions.Exists
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import com.wingedsheep.sdk.scripting.references.Player
import kotlinx.serialization.Serializable

@Serializable enum class CreatureStateRoute { TOKEN, GRAVEYARD_ARRIVAL, STAT_INCREASE, COUNTER_PLACEMENT, EXISTING_CREATURE, ENTERING_CREATURE }

@Serializable data class CreatureStateWitness(val example: String, val startingValue: Int, val assumedIncrease: Int? = null)

@Serializable data class CreatureStateEvidence(
    val mode: CharacteristicStateMode, val route: CreatureStateRoute, val characteristic: Characteristic,
    val threshold: Int, val checkpoint: String, val witness: CreatureStateWitness? = null,
    val requiredMinimum: Int? = null, val outcomePath: String? = null
)

internal data class CreatureCharacteristicBase(val power: Int?, val toughness: Int?) {
    fun value(characteristic: Characteristic): Int? = if (characteristic == Characteristic.POWER) power else toughness
}

internal fun CardDefinition.fixedCreatureBase(): CreatureCharacteristicBase? =
    creatureStats?.takeIf { isCreature && layout == CardLayout.NORMAL && backFace == null &&
        flipSide == null && cardFaces.isEmpty() }?.let { CreatureCharacteristicBase(it.basePower, it.baseToughness) }

internal data class CharacteristicDependency(
    val actionId: String, val path: String, val outcomePath: String, val checkpoint: PopulationCheckpoint,
    val route: CreatureStateRoute, val characteristic: Characteristic, val minimum: Int,
    val scope: ObjectScope, val support: Verdict, val prerequisites: List<String>, val excludesSource: Boolean
)

internal fun characteristicDependency(actionId: String, path: String, outcomePath: String, checkpoint: PopulationCheckpoint,
    route: CreatureStateRoute, filter: GameObjectFilter, player: Player?, zone: Zone, positive: Boolean,
    prerequisites: List<String>, context: Verdict, excludesSource: Boolean = false): CharacteristicDependency? {
    val predicates = filter.cardPredicates
    val characteristicPredicates = predicates.mapNotNull {
        when (it) {
            is CardPredicate.PowerAtLeast -> Triple(it, Characteristic.POWER, it.min)
            is CardPredicate.ToughnessAtLeast -> Triple(it, Characteristic.TOUGHNESS, it.min)
            else -> null
        }
    }
    val (predicate, characteristic, minimum) = characteristicPredicates.singleOrNull() ?: return null
    val actor = when (player) {
        Player.You, Player.ControllerOfSource -> "YOU"
        Player.AnOpponent, Player.EachOpponent -> "OPPONENT"
        null -> when (filter.controllerPredicate) {
            ControllerPredicate.ControlledByYou -> "YOU"
            ControllerPredicate.ControlledByOpponent -> "OPPONENT"
            else -> "UNKNOWN"
        }
        else -> "UNKNOWN"
    }
    val neutral = positive && zone == Zone.BATTLEFIELD
    val scope = ObjectScope(filter.copy(cardPredicates = predicates - predicate), actor = actor, battlefield = neutral,
        unresolved = "The predicate must constrain a creature.".takeIf { CardPredicate.IsCreature !in predicates })
    // Entry without an explicit controller can be caused by an opponent's creature even
    // when the same trigger could also respond to one of ours.
    val unrestrictedEntry = route == CreatureStateRoute.ENTERING_CREATURE &&
        filter.controllerPredicate in setOf(null, ControllerPredicate.ControlledByAny)
    return CharacteristicDependency(actionId, path, outcomePath, checkpoint, route, characteristic, minimum, scope,
        if (!neutral || unrestrictedEntry) Verdict.NO_MATCH else context, prerequisites, excludesSource)
}

internal fun existentialCharacteristicDependency(condition: Condition, actionId: String, path: String, outcomePath: String,
    checkpoint: PopulationCheckpoint, prerequisites: List<String>, context: Verdict): CharacteristicDependency? {
    val exists = condition as? Exists ?: return null
    return characteristicDependency(actionId, path, outcomePath, checkpoint, CreatureStateRoute.EXISTING_CREATURE,
        exists.filter, exists.player, exists.zone, !exists.negate, prerequisites, context, exists.excludeSelf)
}
