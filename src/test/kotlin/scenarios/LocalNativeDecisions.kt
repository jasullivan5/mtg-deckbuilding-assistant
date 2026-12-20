package dev.mtg.assistant.scenarios

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.sdk.core.Zone
import com.wingedsheep.sdk.model.EntityId
import com.wingedsheep.sdk.scripting.AdditionalCostPayment
import dev.mtg.assistant.research.*

internal data class LocalPath(val state: GameState, val rows: List<StepRecord> = emptyList()) {
    val events get() = rows.flatMap(StepRecord::events)
    val rejected get() = rows.lastOrNull()?.outcome is Outcome.Rejected
}

internal class LocalNative(private val runner: NativeGameplay, private val start: Start, private val depth: Int) {
    var submissions = 0
        private set
    var enumerations = 0
        private set

    var enumerationNs = 0L
        private set

    fun offers(state: GameState): List<LegalAction> {
        if (state.gameOver || state.pendingDecision != null || state.priorityPlayerId == null) return emptyList()
        enumerations++
        val mark = System.nanoTime()
        return runner.rootOffers(start.copy(state = state)).also { enumerationNs += System.nanoTime() - mark }
    }

    fun submit(path: LocalPath, action: GameAction): LocalPath {
        check(path.rows.size < depth)
        submissions++
        val state = path.state
        val result = runner.execute(state, action)
        val row = StepRecord(state.turnNumber, state.step, "Local native submission", null, null, 0.0, action,
            result.outcome, result.events)
        return LocalPath(result.state, path.rows + row)
    }

    fun settle(path: LocalPath): LocalPath {
        var current = path
        while (!current.rejected && current.rows.size < depth && current.state.stack.isNotEmpty() &&
            !current.state.gameOver && current.state.pendingDecision == null) {
            val actor = current.state.priorityPlayerId ?: break
            current = submit(current, PassPriority(actor))
        }
        return current
    }
}

internal fun resourceMana(offers: List<LegalAction>, resource: EntityId): ActivateAbility? =
    offers.firstNotNullOfOrNull {
        (it.action as? ActivateAbility)?.takeIf { ability ->
            it.affordable && it.isManaAbility && !it.requiresManaColorChoice && ability.sourceId == resource
        }
    }

internal fun bombardmentChoices(state: GameState, offers: List<LegalAction>, resource: EntityId): List<ActivateAbility> =
    offers.flatMap { offer ->
        val action = offer.action as? ActivateAbility ?: return@flatMap emptyList()
        val cost = offer.additionalCostInfo ?: return@flatMap emptyList()
        if (!offer.affordable || state.cardName(action.sourceId) != "Goblin Bombardment" ||
            cost.sacrificeCount != 1 || resource !in cost.validSacrificeTargets
        ) return@flatMap emptyList()
        NativeSampling.targets(state, offer).orEmpty().map {
            action.copy(targets = it, costPayment = AdditionalCostPayment(sacrificedPermanents = listOf(resource)))
        }
    }

internal fun plainCasts(state: GameState, offers: List<LegalAction>): List<CastSpell> =
    offers.flatMap { offer ->
        val cast = offer.action as? CastSpell ?: return@flatMap emptyList()
        if (state.logicalZone(cast.cardId)?.zoneType != Zone.HAND || offer.additionalCostInfo != null ||
            offer.targetRequirements != null || offer.hasXCost || offer.modalEnumeration != null ||
            offer.hasConvoke || offer.hasDelve || offer.hasTapForGeneric || offer.hasHarmonize ||
            offer.tapForPower || offer.requiresForage || offer.requiresDamageDistribution || offer.maxAdditionalManaForCounters != null
        ) return@flatMap emptyList()
        NativeSampling.targets(state, offer).orEmpty().map { cast.copy(targets = it) }
    }.distinct()

