package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.CardType
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Keyword
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable enum class CreatedTokenType { ANY, CREATURE, ARTIFACT }
@Serializable enum class CreatedTokenSubtype(val nativeName: String?) { ANY(null), TREASURE("Treasure"), ZOMBIE("Zombie") }
@Serializable enum class PlacementCounter(val native: CounterType) {
    PLUS_ONE_PLUS_ONE(CounterType.PLUS_ONE_PLUS_ONE), CHARGE(CounterType.CHARGE)
}
@Serializable enum class PlacementRecipient { CREATURE, ARTIFACT }
@Serializable enum class Characteristic { POWER, TOUGHNESS }
@Serializable enum class ModificationDirection { INCREASE, DECREASE }
@Serializable enum class ModificationRecipient(val controller: Controller?) {
    CONTROLLED(Controller.YOU), OPPOSING(Controller.OPPONENT), ANY(null)
}
@Serializable enum class ModificationDuration { ANY, END_OF_TURN, ONGOING }
@Serializable enum class CharacteristicStateMode { CONTRIBUTES, DEPENDS }
@Serializable enum class DeathContributionMode { GENERATES, RESPONDS, SUPPLIES }

/** Configuration describes the affected subject separately from the operation’s actor. */
@Serializable sealed interface FocusedConfiguration {
    @Serializable @SerialName("tokens")
    data class Tokens(val tokenType: CreatedTokenType, val subtype: CreatedTokenSubtype) : FocusedConfiguration

    @Serializable @SerialName("counters")
    data class Counters(val counter: PlacementCounter, val recipient: PlacementRecipient) : FocusedConfiguration

    @Serializable @SerialName("characteristics")
    data class Characteristics(
        val characteristic: Characteristic = Characteristic.POWER,
        val direction: ModificationDirection = ModificationDirection.INCREASE,
        val recipient: ModificationRecipient = ModificationRecipient.CONTROLLED,
        val duration: ModificationDuration = ModificationDuration.ANY
    ) : FocusedConfiguration

    @Serializable @SerialName("keywords")
    data class Keywords(
        val capability: Keyword = Keyword.FLYING,
        val modification: KeywordChange = KeywordChange.GRANT,
        val recipient: ModificationRecipient = ModificationRecipient.CONTROLLED,
        val duration: ModificationDuration = ModificationDuration.ANY
    ) : FocusedConfiguration {
        init { require(capability in objectiveKeywords) { "Select a supported creature keyword." } }
    }

    @Serializable @SerialName("creature-state")
    data class CreatureState(
        val characteristic: Characteristic = Characteristic.POWER,
        val threshold: Int = 4,
        val modes: Set<CharacteristicStateMode> = CharacteristicStateMode.entries.toSet()
    ) : FocusedConfiguration {
        init {
            require(threshold in 1..12) { "Choose a creature threshold between 1 and 12." }
            require(modes.isNotEmpty()) { "Select at least one contribution to the creature state." }
        }
    }

    @Serializable @SerialName("deaths")
    data class Deaths(val token: DeathToken = DeathToken.ANY,
        val modes: Set<DeathContributionMode> = DeathContributionMode.entries.toSet()) : FocusedConfiguration {
        init { require(modes.isNotEmpty()) { "Select at least one creature-death contribution." } }
    }
}

internal val FocusedConfiguration.family: FocusedObjective get() = when (this) {
    is FocusedConfiguration.Tokens -> FocusedObjective.TOKENS
    is FocusedConfiguration.Counters -> FocusedObjective.COUNTERS
    is FocusedConfiguration.Characteristics -> FocusedObjective.CHARACTERISTICS
    is FocusedConfiguration.Keywords -> FocusedObjective.KEYWORDS
    is FocusedConfiguration.CreatureState -> FocusedObjective.CREATURE_STATE
    is FocusedConfiguration.Deaths -> FocusedObjective.DEATHS
}

internal val FocusedConfiguration.key: String get() = when (this) {
    is FocusedConfiguration.Tokens ->
        if (tokenType == CreatedTokenType.CREATURE && subtype == CreatedTokenSubtype.ANY) family.id
        else "tokens:${tokenType.name}:${subtype.name}"
    is FocusedConfiguration.Counters ->
        if (counter == PlacementCounter.PLUS_ONE_PLUS_ONE && recipient == PlacementRecipient.CREATURE) family.id
        else "counters:${counter.name}:${recipient.name}"
    is FocusedConfiguration.Characteristics -> "characteristics:${characteristic.name}:${direction.name}:${recipient.name}:${duration.name}"
    is FocusedConfiguration.Keywords -> "keywords:${capability.name}:${modification.name}:${recipient.name}:${duration.name}"
    is FocusedConfiguration.CreatureState -> "creature-state:${characteristic.name}:$threshold:${modes.sorted().joinToString("+")}"
    is FocusedConfiguration.Deaths -> "deaths:${token.name}:${modes.sorted().joinToString("+")}"
}

/** Known characteristics from one native template. Null preserves an unresolved characteristic set. */
@Serializable data class CreatedTokenSubject(
    val types: Set<CardType>? = null,
    val subtypes: Set<String>? = null,
    val allCreatureTypes: Boolean = false
) {
    fun subtypeVerdict(subtype: CreatedTokenSubtype): Verdict {
        val name = subtype.nativeName ?: return Verdict.MATCH
        if (subtype == CreatedTokenSubtype.ZOMBIE && allCreatureTypes) return Verdict.MATCH
        return subtypes?.let {
            if (it.any { value -> value.equals(name, ignoreCase = true) }) Verdict.MATCH else Verdict.NO_MATCH
        } ?: Verdict.UNKNOWN
    }
}

internal fun configuredTokenFacts(extracted: PathwayExtractor, configuration: FocusedConfiguration.Tokens): List<EvaluatedFact> {
    val query = when (configuration.tokenType) {
        CreatedTokenType.CREATURE -> tokenCreationFacts(extracted.facts)
        else -> FactQuery(extracted.facts.filter { it.kind == FactKind.CREATE_TOKEN })
            .where(operationIs(FactKind.CREATE_TOKEN)).where(entersUnder(Controller.YOU)).where(quantityCanBePositive())
    }
    return query.execute().map { evaluated ->
        val subject = extracted.tokenSubjects[evaluated.fact.id] ?: CreatedTokenSubject()
        val typeDecision = if (configuration.tokenType == CreatedTokenType.ARTIFACT) {
            val verdict = subject.types?.let { if (CardType.ARTIFACT in it) Verdict.MATCH else Verdict.NO_MATCH } ?: Verdict.UNKNOWN
            Decision("created-token-type", verdict, "MECHANICAL", "Artifact required. Native token card types: ${subject.types ?: "unresolved"}.")
        } else null
        val subtypeDecision = configuration.subtype.takeUnless { it == CreatedTokenSubtype.ANY }?.let {
            Decision("created-token-subtype", subject.subtypeVerdict(it), "MECHANICAL",
                "${it.nativeName} required on this token. Native token subtypes: ${subject.subtypes ?: "unresolved"}." +
                    if (subject.allCreatureTypes) " Native changeling gives the token every creature type." else "")
        }
        evaluated.copy(decisions = evaluated.decisions + listOfNotNull(typeDecision, subtypeDecision))
    }
}
