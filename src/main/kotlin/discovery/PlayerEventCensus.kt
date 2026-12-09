package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.scripting.values.DynamicAmount
import dev.mtg.assistant.Catalog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
internal data class PlayerEventCensus(
    val application: String,
    val engine: String,
    val physicalCards: Int,
    val native: Map<String, ManaCensusCount>,
    val existingTriggered: Map<String, ManaCensusCount>,
    val projected: Map<String, ManaCensusCount>,
    val unprojected: Map<String, ManaCensusCount>,
    val quantityShapes: Map<String, Int>,
    val damageSources: Map<String, ManaCensusCount>,
    val existingDamageFacts: Int,
)

internal fun playerEventCensus(catalog: Catalog, revision: String): PlayerEventCensus {
    class Count {
        val cards = mutableSetOf<String>()
        val actions = mutableSetOf<String>()
        var paths = 0
        fun summary() = ManaCensusCount(cards.size, actions.size, paths)
    }
    fun MutableMap<String, Count>.record(key: String, card: String, action: String) {
        val group = getOrPut(key, ::Count)
        group.cards += card
        group.actions += action
        group.paths++
    }
    val definitions = physicalCards(catalog.cards)
    val walker = PathwayExtractor(inspectPlayerEvents = true)
    val existing = sortedMapOf<String, Count>()
    val projected = sortedMapOf<String, Count>()
    val unprojected = sortedMapOf<String, Count>()
    val native = sortedMapOf<String, Count>()
    val quantities = sortedMapOf<String, Int>()
    val sources = sortedMapOf<String, Count>()
    var damageFacts = 0
    val types = mapOf("DrawCards" to PlayerEventKind.DRAW, "GainLife" to PlayerEventKind.GAIN_LIFE,
        "DealDamage" to PlayerEventKind.DAMAGE, "LoseLife" to PlayerEventKind.LOSE_LIFE)
    val outcomes = PlayerEventKind.entries.mapTo(hashSetOf()) { it.outcome }
    val otherOperations = setOf("DividedDamage", "DrainLife", "PayLife", "SetLifeTotal", "ExchangeLifeTotals")
    fun context(action: String) = when {
        action.contains(".activatedAbilities[") -> "activated"
        action.contains(".triggeredAbilities[") || action.contains(".stateTriggeredAbilities[") -> "triggered"
        action.endsWith("|script.spell") -> "spell"
        else -> "other"
    }
    for (card in definitions) {
        walker.extract(listOf(card))
        val byPath = walker.playerEventPaths.associateBy { it.actionId to it.path }
        damageFacts += walker.facts.count { it.kind == FactKind.DAMAGE }
        walker.eventOutcomes.filter { it.kind in outcomes }.forEach {
            existing.record("${it.kind}/${it.recipient}/${it.confidence}/${it.positiveQuantity}", card.name, it.actionId)
        }
        for (path in byPath.values) {
            val origin = if (path.outcome == null) "new" else "reused"
            val verdict = all(path.decisions(1).map { it.verdict })
            projected.record("${path.production.kind}/${context(path.actionId)}/$origin/$verdict", card.name, path.actionId)
            path.production.damageSource?.let {
                val source = if (it.target == null) "DEFAULT" else it.target.javaClass.simpleName
                sources.record("$source/${it.compatibility}", card.name, path.actionId)
            }
            val amount = path.production.amount
            val shape = if (amount is DynamicAmount.Fixed) "fixed/${amount.amount}" else "dynamic/${path.production.checkpoint}"
            val key = "${path.production.kind}/$shape"
            quantities[key] = quantities.getOrDefault(key, 0) + 1
        }
        for (action in walker.actions) {
            fun visit(node: JsonElement, path: String) {
                when (node) {
                    is JsonArray -> node.forEachIndexed { i, child -> visit(child, "$path[$i]") }
                    is JsonObject -> {
                        val type = (node["type"] as? JsonPrimitive)?.contentOrNull
                        val event = types[type]
                        if (event != null) {
                            val key = "$event/${context(action.id)}"
                            native.record(key, card.name, action.id)
                            if (action.id to path !in byPath) unprojected.record(key, card.name, action.id)
                        }
                        if (type in otherOperations) native.record("$type/${context(action.id)}", card.name, action.id)
                        node.forEach { (field, child) -> visit(child, "$path.$field") }
                    }
                    else -> Unit
                }
            }
            when (action.path) {
                "script" -> Unit
                "script.spell" -> (action.native as? JsonObject)?.get("spellEffect")?.let { visit(it, "script.spellEffect") }
                else -> visit(action.native, action.path)
            }
        }
    }
    return PlayerEventCensus(revision, ARGENTUM_SHA, definitions.size, native.mapValues { it.value.summary() },
        existing.mapValues { it.value.summary() }, projected.mapValues { it.value.summary() },
        unprojected.mapValues { it.value.summary() }, quantities, sources.mapValues { it.value.summary() }, damageFacts)
}
