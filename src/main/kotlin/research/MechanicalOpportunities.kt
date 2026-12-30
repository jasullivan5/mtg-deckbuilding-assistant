package dev.mtg.assistant.research

import com.wingedsheep.engine.core.*
import com.wingedsheep.engine.legalactions.LegalAction
import com.wingedsheep.engine.state.GameState
import com.wingedsheep.engine.state.components.battlefield.CountersComponent
import com.wingedsheep.engine.state.components.identity.CardComponent
import com.wingedsheep.engine.state.components.stack.ChosenTarget
import com.wingedsheep.sdk.core.CounterType
import com.wingedsheep.sdk.core.Step
import com.wingedsheep.sdk.model.EntityId
import dev.mtg.assistant.discovery.Verdict

/** Screen types of contrast using only the current native offers, prompt and visible battlefield. */
internal class MechanicalOpportunities(private val services: EngineServices, private val scope: SacrificeRelationships,
    private val modifierCards: Set<String>) {

    fun placement(state: GameState, focal: EntityId): List<CoverageChoice> {
        val (prompt, _) = state.counterTargetPrompt(focal) ?: return emptyList()
        val modifierPresent = state.controlledBattlefield(focal).any { state.cardName(it) in modifierCards }
        val responses = NativeSampling.targetResponses(prompt, twoTargetPrompts = true)
        val roles = linkedMapOf<String, CoverageChoice>()
        for (response in responses) {
            val id = response.selectedTargets.values.flatten().singleOrNull() ?: continue
            if (!state.projectedState.isCreature(id) || state.projectedState.getController(id) != focal) continue
            val entity = state.getEntity(id) ?: continue
            val counters = entity.get<CountersComponent>() ?: CountersComponent(emptyMap())
            val count = counters.getCount(CounterType.PLUS_ONE_PLUS_ONE)
            val role = when {
                count > 0 -> "already marked"
                gainsCounterGrant(state, focal, id, counters) -> "new grant"
                entity.get<CardComponent>()?.let { services.cardRegistry.getCard(it.cardDefinitionId) }
                    ?.activatedAbilities?.any { it.isManaAbility } == true -> "printed mana"
                else -> "unmarked"
            }
            roles.putIfAbsent(role, CoverageChoice("${state.cardName(id)} ($role)", SubmitDecision(focal, response)))
        }
        if (!modifierPresent && "new grant" !in roles) return emptyList()
        val choices = (listOfNotNull(roles["new grant"]) + roles.values).distinct().take(2)
        if (choices.size == 2) return choices
        val decline = responses.firstOrNull { response -> response.selectedTargets.values.all { it.isEmpty() } }
        return if (choices.size == 1 && decline != null)
            choices + CoverageChoice("zero targets", SubmitDecision(focal, decline)) else emptyList()
    }

    // Project one positive counter, then reuse the native grant lookup and existing ablation check.
    // This is a capability check. It does not execute the placement or test future affordability.
    private fun gainsCounterGrant(state: GameState, focal: EntityId, id: EntityId, counters: CountersComponent): Boolean {
        val original = services.castPermissionUtils.getStaticGrantedAbilitiesWithGranter(id, state)
        val entity = checkNotNull(state.getEntity(id))
        val marked = state.withEntity(id, entity.with(counters.copy(counters = counters.counters + (CounterType.PLUS_ONE_PLUS_ONE to 1))))
        return services.castPermissionUtils.getStaticGrantedAbilitiesWithGranter(id, marked).any { grant ->
            grant.ability.isManaAbility && original.none { it.ability.id == grant.ability.id } &&
                marked.counterManaGrant(ActivateAbility(focal, id, grant.ability.id), services) != null
        }
    }

    fun mana(state: GameState, focal: EntityId, offers: List<LegalAction>): List<CoverageChoice> {
        if (state.activePlayerId != focal || state.step !in listOf(Step.PRECOMBAT_MAIN, Step.BEGIN_COMBAT)) return emptyList()
        val activation = offers.asSequence().filter { it.affordable && it.isManaAbility && !it.requiresTargets &&
            !it.requiresManaColorChoice && it.additionalCostInfo == null }.mapNotNull { it.action as? ActivateAbility }
            .firstOrNull { state.counterManaGrant(it, services) != null } ?: return emptyList()
        return listOf(CoverageChoice("tap ${state.cardName(activation.sourceId)}", activation), CoverageChoice("pass", PassPriority(focal)))
    }

    fun sacrifice(state: GameState, focal: EntityId, quotes: List<SacrificeQuote>): List<CoverageChoice> {
        if (quotes.isEmpty()) return emptyList()
        val board = state.controlledBattlefield(focal)
        if (board.none { state.cardName(it) in scope.deathResponseCards }) return emptyList()
        val first = quotes.firstOrNull { Verdict.MATCH in scope.responses(state, focal, it, board).values } ?: return emptyList()
        val alternate = quotes.firstOrNull {
            it.action.sourceId == first.action.sourceId && it.action.abilityId == first.action.abilityId && it.payer != first.payer
        }
        return listOfNotNull(first, alternate).map { quote ->
            val openings = quote.completions()
            val targeted = openings.firstOrNull { action -> action.targets.any { it is ChosenTarget.Player && it.playerId != focal } }
            CoverageChoice("${state.cardName(quote.action.sourceId)} pays ${state.cardName(quote.payer.entityId)}", targeted ?: openings.first())
        } + CoverageChoice("pass", PassPriority(focal))
    }
}
