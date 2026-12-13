package dev.mtg.assistant.discovery

import com.wingedsheep.mtg.sets.tokens.PredefinedTokens
import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.Color
import com.wingedsheep.sdk.core.Subtype
import com.wingedsheep.sdk.model.CardDefinition
import com.wingedsheep.sdk.scripting.GameObjectFilter
import com.wingedsheep.sdk.scripting.predicates.CardPredicate
import com.wingedsheep.sdk.scripting.predicates.ControllerPredicate
import java.util.concurrent.ConcurrentHashMap

internal enum class RecipientKind(val creature: Boolean, val artifact: Boolean) {
    CREATURE(true, false), ARTIFACT(false, true), ARTIFACT_CREATURE(true, true)
}

/** One object and one owner/controller assignment must satisfy the complete native filter. */
internal class CreatureRecipientCompatibility(cards: List<CardDefinition>) {
    private data class Subject(
        val creature: Boolean?, val artifact: Boolean?, val token: Boolean?,
        val name: String? = null, val types: Set<CardType>? = null,
        val subtypes: Set<Subtype>? = null, val colors: Set<Color>? = null,
        val base: CreatureCharacteristicBase? = null, val legendary: Boolean? = null
    ) {
        fun fits(kind: RecipientKind, constraints: SubjectConstraints = SubjectConstraints()): Verdict = all(listOf(
            if (kind.creature) truth(creature) else Verdict.MATCH,
            if (kind.artifact) truth(artifact) else Verdict.MATCH,
            when (constraints.artifact) {
                ArtifactConstraint.ANY -> Verdict.MATCH
                ArtifactConstraint.ARTIFACT -> truth(artifact)
                ArtifactConstraint.NONARTIFACT -> truth(artifact?.not())
            },
            when (constraints.token) {
                TokenConstraint.ANY -> Verdict.MATCH
                TokenConstraint.TOKEN -> truth(token)
                TokenConstraint.NONTOKEN -> truth(token?.not())
            }
        ))
    }

    private data class Request(val scope: ObjectScope, val controller: Controller?, val excludedSource: String?,
        val kind: RecipientKind, val constraints: SubjectConstraints)
    private data class Players(val controller: Controller, val owner: Controller, val binding: Verdict)

    private fun subjects(definitions: List<CardDefinition>, token: Boolean) = definitions.asSequence()
        .filter { it.isCreature || CardType.ARTIFACT in it.typeLine.cardTypes }
        .map { Subject(it.isCreature, CardType.ARTIFACT in it.typeLine.cardTypes, token, it.name,
            it.typeLine.cardTypes, it.typeLine.subtypes, it.colors, it.fixedCreatureBase(), it.typeLine.isLegendary) }.toList()

    private val printed = subjects(cards, token = false)
    private val tokens by lazy { subjects(PredefinedTokens.allTokens, token = true) }
    private val witnesses by lazy {
        RecipientKind.entries.associateWith { kind -> (tokens + printed).filter { it.fits(kind) == Verdict.MATCH } }
    }
    private val fixedCreatures by lazy { printed.filter { it.base?.toughness?.let { value -> value > 0 } == true } }
    private val fixedByName by lazy { fixedCreatures.associateBy { it.name } }
    private val fixedByCharacteristic by lazy {
        Characteristic.entries.associateWith { characteristic -> fixedCreatures
            .mapNotNull { creature -> creature.base?.value(characteristic)?.let { it to creature } }
            .groupBy({ it.first }, { it.second }).toSortedMap()
        }
    }
    private val compatibility = ConcurrentHashMap<Request, Verdict>()

    /** Threshold crossing has its own fixed printed starting-value requirement. */
    fun characteristicWitness(scope: ObjectScope, characteristic: Characteristic, values: IntRange,
        exactSource: String? = null, excludesSource: String? = null): CreatureStateWitness? {
        if (values.isEmpty() || !scope.battlefield || !scope.possible || scope.unresolved != null ||
            scope.printedSelfCreature == false) return null
        val players = assignments(scope, Controller.YOU).filter { it.binding == Verdict.MATCH }
        if (players.isEmpty()) return null
        val candidates = if (exactSource != null) listOfNotNull(fixedByName[exactSource]).asSequence()
        else fixedByCharacteristic.getValue(characteristic).asSequence()
            .filter { (value, _) -> value in values }.flatMap { it.value.asSequence() }
        return candidates.firstNotNullOfOrNull { creature ->
            val base = creature.base?.value(characteristic)
            if (base != null && base in values && creature.name != excludesSource &&
                players.any { matches(scope.filter, it, creature) == Verdict.MATCH })
                CreatureStateWitness(checkNotNull(creature.name), base) else null
        }
    }

    fun evaluate(scope: ObjectScope, controller: Controller?, sourceTypes: Set<CardType>? = null,
        sourceBound: Boolean = false, excludedSource: String? = null, kind: RecipientKind = RecipientKind.CREATURE,
        constraints: SubjectConstraints = SubjectConstraints(), printedSource: Boolean = sourceTypes != null): Verdict =
        if (sourceBound) {
            val source = Subject(sourceTypes?.contains(CardType.CREATURE) ?: scope.printedSelfCreature,
                sourceTypes?.contains(CardType.ARTIFACT), token = null, types = sourceTypes)
            val broad = evaluateWitness(scope, controller, excludedSource, kind, source, SubjectConstraints())
            if (broad != Verdict.MATCH || constraints == SubjectConstraints()) broad
            else evaluateWitness(scope, controller, excludedSource, kind,
                // A known authored source witnesses its printed, nontoken form. Token-copy identity stays unresolved.
                source.copy(token = false.takeIf { printedSource && constraints.token == TokenConstraint.NONTOKEN }), constraints)
        } else compatibility.computeIfAbsent(Request(scope, controller, excludedSource, kind, constraints)) {
            evaluateWitness(scope, controller, excludedSource, kind, source = null, constraints = constraints)
        }

    private fun assignments(scope: ObjectScope, controller: Controller?) =
        Controller.entries.filter { controller == null || it == controller }.flatMap { controlledBy ->
            Controller.entries.map { ownedBy -> Players(controlledBy, ownedBy, all(listOf(
                player(scope.actor, controlledBy, ownedBy), player(scope.ownerScope, ownedBy, ownedBy),
                if (scope.unresolved == null) Verdict.MATCH else Verdict.UNKNOWN))) }
        }.filter { it.binding != Verdict.NO_MATCH }

    private fun evaluateWitness(scope: ObjectScope, controller: Controller?, excludedSource: String?,
        kind: RecipientKind, source: Subject?, constraints: SubjectConstraints): Verdict {
        if (!scope.battlefield || !scope.possible || kind.creature && scope.printedSelfCreature == false) return Verdict.NO_MATCH
        val players = assignments(scope, controller)
        val shapes = source?.let(::listOf) ?: shapesByKind.getValue(kind)
            .filter { scope.printedSelfCreature == null || scope.printedSelfCreature == it.creature }
        fun compatible(player: Players, subject: Subject) = all(listOf(player.binding, subject.fits(kind, constraints),
            matches(scope.filter, player, subject)))
        // Shape checks can disprove contradictory type/token constraints. They never supply a positive witness.
        if (players.none { pair -> shapes.any { compatible(pair, it) != Verdict.NO_MATCH } }) return Verdict.NO_MATCH
        val possible = players.filter { it.binding == Verdict.MATCH }
        if (possible.isEmpty() || scope.filter.statePredicates.isNotEmpty()) return Verdict.UNKNOWN
        if (source != null) return any(possible.map { compatible(it, source) })
        val candidates = if (constraints.token == TokenConstraint.TOKEN) tokens else witnesses.getValue(kind)
        return if (candidates.any { subject ->
            (excludedSource == null || subject.token == true || subject.name != excludedSource) &&
                (scope.printedSelfCreature == null || scope.printedSelfCreature == subject.creature) &&
                possible.any { compatible(it, subject) == Verdict.MATCH }
        }) Verdict.MATCH else Verdict.UNKNOWN
    }

    private fun matches(filter: GameObjectFilter, players: Players, subject: Subject): Verdict =
        all(filter.cardPredicates.map { predicate(it, subject) } +
            playerPredicate(filter.controllerPredicate, players) +
            (if (filter.statePredicates.isEmpty()) Verdict.MATCH else Verdict.UNKNOWN) +
            (if (filter.anyOf.isEmpty()) Verdict.MATCH else any(filter.anyOf.map { matches(it, players, subject) })))

    private fun predicate(predicate: CardPredicate, subject: Subject): Verdict = when (predicate) {
        CardPredicate.IsCreature -> truth(subject.creature)
        CardPredicate.IsNoncreature -> truth(subject.creature?.not())
        CardPredicate.IsArtifact -> truth(subject.artifact)
        CardPredicate.IsNonartifact -> truth(subject.artifact?.not())
        CardPredicate.IsToken -> truth(subject.token)
        CardPredicate.IsNontoken -> truth(subject.token?.not())
        CardPredicate.IsPermanent -> Verdict.MATCH
        CardPredicate.IsInstant, CardPredicate.IsSorcery -> Verdict.NO_MATCH
        CardPredicate.IsEnchantment -> truth(subject.types?.contains(CardType.ENCHANTMENT))
        CardPredicate.IsNonenchantment -> truth(subject.types?.contains(CardType.ENCHANTMENT)?.not())
        CardPredicate.IsLand -> truth(subject.types?.contains(CardType.LAND))
        CardPredicate.IsNonland -> truth(subject.types?.contains(CardType.LAND)?.not())
        CardPredicate.IsPlaneswalker -> truth(subject.types?.contains(CardType.PLANESWALKER))
        CardPredicate.IsBattle -> truth(subject.types?.contains(CardType.BATTLE))
        CardPredicate.IsColorless -> truth(subject.colors?.isEmpty())
        CardPredicate.IsLegendary -> truth(subject.legendary)
        is CardPredicate.HasColor -> truth(subject.colors?.contains(predicate.color))
        is CardPredicate.HasSubtype -> truth(subject.subtypes?.contains(predicate.subtype))
        is CardPredicate.HasAnyOfSubtypes -> truth(subject.subtypes?.any { it in predicate.subtypes })
        is CardPredicate.And -> all(predicate.predicates.map { predicate(it, subject) })
        is CardPredicate.Or -> any(predicate.predicates.map { predicate(it, subject) })
        is CardPredicate.Not -> {
            // A negated creature selector can precede a type change in the same action.
            // Preserve uncertainty for a later creature recipient without a projected-type link.
            if (predicate.predicate == CardPredicate.IsCreature && subject.creature != false) Verdict.UNKNOWN
            else negate(predicate(predicate.predicate, subject))
        }
        else -> Verdict.UNKNOWN
    }

    private fun playerPredicate(predicate: ControllerPredicate?, players: Players): Verdict = when (predicate) {
        null, ControllerPredicate.ControlledByAny -> Verdict.MATCH
        ControllerPredicate.ControlledByYou -> truth(players.controller == Controller.YOU)
        ControllerPredicate.ControlledByOpponent -> truth(players.controller == Controller.OPPONENT)
        ControllerPredicate.OwnedByYou -> truth(players.owner == Controller.YOU)
        ControllerPredicate.OwnedByOpponent -> truth(players.owner == Controller.OPPONENT)
        is ControllerPredicate.And -> all(predicate.predicates.map { playerPredicate(it, players) })
        is ControllerPredicate.Or -> any(predicate.predicates.map { playerPredicate(it, players) })
        is ControllerPredicate.Not -> negate(playerPredicate(predicate.predicate, players))
        else -> Verdict.UNKNOWN
    }

    private fun player(binding: String, player: Controller, owner: Controller): Verdict = when (binding) {
        "ANY" -> Verdict.MATCH
        "YOU", "OPPONENT" -> truth(binding == player.name)
        "OWNER" -> truth(player == owner)
        else -> Verdict.UNKNOWN
    }

    private companion object {
        fun truth(value: Boolean?): Verdict = when (value) {
            true -> Verdict.MATCH
            false -> Verdict.NO_MATCH
            null -> Verdict.UNKNOWN
        }
        fun negate(verdict: Verdict) = when (verdict) {
            Verdict.MATCH -> Verdict.NO_MATCH
            Verdict.NO_MATCH -> Verdict.MATCH
            Verdict.UNKNOWN -> Verdict.UNKNOWN
        }

        val shapesByKind = RecipientKind.entries.associateWith { kind ->
            val options = listOf(false, true)
            options.flatMap { creature -> options.flatMap { artifact -> options.map { token -> Subject(creature, artifact, token) } } }
                .filter { it.fits(kind) == Verdict.MATCH }
        }
    }
}
