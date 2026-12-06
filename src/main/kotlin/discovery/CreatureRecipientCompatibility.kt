package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Subtype
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import java.util.concurrent.ConcurrentHashMap

/** One native printed creature can witness a bounded intersection. Live state predicates stay unresolved. */
internal class CreatureRecipientCompatibility(cards: List<CardDefinition>) {
    private data class Creature(
        val name: String, val types: Set<CardType>, val subtypes: Set<Subtype>?, val colors: Set<Color>?,
        val base: CreatureCharacteristicBase? = null
    )
    private data class Request(val scope: ObjectScope, val controller: Controller?, val excludedSource: String?)
    private val groupResults = ConcurrentHashMap<Request, Verdict>()
    private val creatures = cards.asSequence().filter { it.isCreature }
        .map { Creature(it.name, it.typeLine.cardTypes, it.typeLine.subtypes, it.colors, it.fixedCreatureBase()) }.toList()
    private val fixedCreatures by lazy { creatures.filter { it.base?.toughness?.let { value -> value > 0 } == true } }
    private val fixedByName by lazy { fixedCreatures.associateBy { it.name } }
    private val fixedByCharacteristic by lazy {
        Characteristic.entries.associateWith { characteristic -> fixedCreatures
            .mapNotNull { creature -> creature.base?.value(characteristic)?.let { it to creature } }
            .groupBy({ it.first }, { it.second }).toSortedMap()
        }
    }

    /** A fixed printed example and a compatible assignment for the very same recipient. */
    fun characteristicWitness(scope: ObjectScope, characteristic: Characteristic, values: IntRange,
        exactSource: String? = null, excludesSource: String? = null): CreatureStateWitness? {
        if (values.isEmpty() || !scope.battlefield || !scope.possible || scope.unresolved != null ||
            scope.printedSelfCreature == false) return null
        val owners = Controller.entries.filter { owner ->
            player(scope.actor, Controller.YOU, owner) == Verdict.MATCH && player(scope.ownerScope, owner, owner) == Verdict.MATCH &&
                matches(scope.filter, Controller.YOU, owner, null) == Verdict.MATCH
        }
        if (owners.isEmpty()) return null
        val candidates = if (exactSource != null) listOfNotNull(fixedByName[exactSource]).asSequence()
        else fixedByCharacteristic.getValue(characteristic).asSequence()
            .filter { (value, _) -> value in values }.flatMap { it.value.asSequence() }
        return candidates.firstNotNullOfOrNull { creature ->
            val base = creature.base?.value(characteristic)
            if (base != null && base in values && creature.name != excludesSource &&
                owners.any { matches(scope.filter, Controller.YOU, it, creature) == Verdict.MATCH })
                CreatureStateWitness(creature.name, base) else null
        }
    }

    fun evaluate(scope: ObjectScope, controller: Controller?, sourceTypes: Set<CardType>? = null,
        sourceBound: Boolean = false, excludedSource: String? = null): Verdict =
        if (sourceBound) evaluateWitness(scope, controller, sourceTypes, true, excludedSource)
        else groupResults.computeIfAbsent(Request(scope, controller, excludedSource)) {
            evaluateWitness(scope, controller, sourceTypes, false, excludedSource)
        }

    private fun evaluateWitness(scope: ObjectScope, controller: Controller?, sourceTypes: Set<CardType>?,
        sourceBound: Boolean, excludedSource: String?): Verdict {
        if (!scope.battlefield || !scope.possible || scope.printedSelfCreature == false ||
            sourceTypes != null && CardType.CREATURE !in sourceTypes) return Verdict.NO_MATCH
        val assignments = Controller.entries.filter { controller == null || it == controller }.flatMap { controlledBy ->
            Controller.entries.map { ownedBy ->
                controlledBy to ownedBy to all(listOf(player(scope.actor, controlledBy, ownedBy),
                    player(scope.ownerScope, ownedBy, ownedBy),
                    if (scope.unresolved == null) Verdict.MATCH else Verdict.UNKNOWN))
            }
        }.filter { it.second != Verdict.NO_MATCH }
        if (assignments.isEmpty()) return Verdict.NO_MATCH

        // A failed printed witness search says nothing about projected characteristics.
        // Only proven incompatibility in the abstract filter can give a hard negative.
        val possible = assignments.map { (pair, context) ->
            pair to all(listOf(context, matches(scope.filter, pair.first, pair.second, null)))
        }
        val abstract = any(possible.map { it.second })
        if (abstract != Verdict.MATCH) return abstract
        val viable = possible.filter { it.second == Verdict.MATCH }.map { it.first }
        val candidates = if (sourceBound) sequenceOf(Creature("", sourceTypes ?: setOf(CardType.CREATURE), null, null))
            else creatures.asSequence().filter { it.name != excludedSource }
        if (sourceBound && sourceTypes == null && scope.printedSelfCreature != true) return Verdict.UNKNOWN
        return if (candidates.any { creature -> viable.any { (controller, owner) ->
            matches(scope.filter, controller, owner, creature) == Verdict.MATCH
        } }) Verdict.MATCH else Verdict.UNKNOWN
    }

    private fun matches(filter: GameObjectFilter, controller: Controller, owner: Controller, creature: Creature?): Verdict =
        all(filter.cardPredicates.map { predicate(it, creature) } +
            playerPredicate(filter.controllerPredicate, controller, owner) +
            (if (filter.statePredicates.isEmpty()) Verdict.MATCH else Verdict.UNKNOWN) +
            (if (filter.anyOf.isEmpty()) Verdict.MATCH else any(filter.anyOf.map { matches(it, controller, owner, creature) })))

    private fun predicate(predicate: CardPredicate, creature: Creature?): Verdict = when (predicate) {
        CardPredicate.IsCreature, CardPredicate.IsPermanent -> Verdict.MATCH
        CardPredicate.IsNoncreature, CardPredicate.IsInstant, CardPredicate.IsSorcery -> Verdict.NO_MATCH
        CardPredicate.IsNontoken -> if (creature == null || creature.name.isNotEmpty()) Verdict.MATCH else Verdict.UNKNOWN
        CardPredicate.IsArtifact -> creature?.let { truth(CardType.ARTIFACT in it.types) } ?: Verdict.MATCH
        CardPredicate.IsNonartifact -> creature?.let { truth(CardType.ARTIFACT !in it.types) } ?: Verdict.MATCH
        CardPredicate.IsEnchantment -> creature?.let { truth(CardType.ENCHANTMENT in it.types) } ?: Verdict.MATCH
        CardPredicate.IsLand -> creature?.let { truth(CardType.LAND in it.types) } ?: Verdict.MATCH
        CardPredicate.IsPlaneswalker -> creature?.let { truth(CardType.PLANESWALKER in it.types) } ?: Verdict.MATCH
        CardPredicate.IsBattle -> creature?.let { truth(CardType.BATTLE in it.types) } ?: Verdict.MATCH
        CardPredicate.IsColorless -> characteristic(creature, creature?.colors?.let { it.isEmpty() })
        is CardPredicate.HasColor -> characteristic(creature, creature?.colors?.let { predicate.color in it })
        is CardPredicate.HasSubtype -> characteristic(creature, creature?.subtypes?.let { predicate.subtype in it })
        is CardPredicate.HasAnyOfSubtypes -> characteristic(creature, creature?.subtypes?.let { types ->
            predicate.subtypes.any { it in types }
        })
        is CardPredicate.And -> all(predicate.predicates.map { predicate(it, creature) })
        is CardPredicate.Or -> any(predicate.predicates.map { predicate(it, creature) })
        else -> Verdict.UNKNOWN
    }

    private fun playerPredicate(predicate: ControllerPredicate?, controller: Controller, owner: Controller): Verdict =
        when (predicate) {
            null, ControllerPredicate.ControlledByAny -> Verdict.MATCH
            ControllerPredicate.ControlledByYou -> truth(controller == Controller.YOU)
            ControllerPredicate.ControlledByOpponent -> truth(controller == Controller.OPPONENT)
            ControllerPredicate.OwnedByYou -> truth(owner == Controller.YOU)
            ControllerPredicate.OwnedByOpponent -> truth(owner == Controller.OPPONENT)
            is ControllerPredicate.And -> all(predicate.predicates.map { playerPredicate(it, controller, owner) })
            is ControllerPredicate.Or -> any(predicate.predicates.map { playerPredicate(it, controller, owner) })
            else -> Verdict.UNKNOWN
        }

    private fun player(binding: String, player: Controller, owner: Controller): Verdict = when (binding) {
        "ANY" -> Verdict.MATCH
        "YOU", "OPPONENT" -> truth(binding == player.name)
        "OWNER" -> truth(player == owner)
        else -> Verdict.UNKNOWN
    }

    private fun characteristic(creature: Creature?, actual: Boolean?): Verdict =
        actual?.let(::truth) ?: if (creature == null) Verdict.MATCH else Verdict.UNKNOWN

    private fun truth(value: Boolean) = if (value) Verdict.MATCH else Verdict.NO_MATCH
}
