package dev.mtg.assistant.discovery

import dev.mtg.assistant.Catalog
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable data class ManaCensusCount(val cards: Int, val actions: Int, val paths: Int)
@Serializable data class ManaProductionCensus(
    val application: String, val engine: String, val physicalCards: Int,
    val nativeFamilies: Map<String, ManaCensusCount>, val nativeContexts: Map<String, ManaCensusCount>,
    val nativeVariants: Map<String, ManaCensusCount>, val interpreted: Map<String, ManaCensusCount>,
    val defaultVerdicts: Map<Verdict, ManaCensusCount>,
    val declarationsWithoutDirectFact: Map<String, ManaCensusCount>
)

internal fun manaProductionCensus(catalog: Catalog, revision: String): ManaProductionCensus {
    val types = setOf("AddMana", "AddColorlessMana", "AddManaOfChoice", "AddDynamicMana", "AddOneManaOfEachColorAmong",
        "AdditionalManaOnTap", "AdditionalManaOnSourceTap", "LoseUnspentMana")
    class Count {
        val cards = mutableSetOf<String>()
        val actions = mutableSetOf<String>()
        var paths = 0
        fun add(card: String, action: String) { cards += card; actions += action; paths++ }
        fun result() = ManaCensusCount(cards.size, actions.size, paths)
    }
    fun <K> MutableMap<K, Count>.add(key: K, card: String, action: String) =
        getOrPut(key, ::Count).add(card, action)
    val families = sortedMapOf<String, Count>()
    val contexts = sortedMapOf<String, Count>()
    val variants = sortedMapOf<String, Count>()
    val interpreted = sortedMapOf<String, Count>()
    val verdicts = sortedMapOf<Verdict, Count>()
    val without = sortedMapOf<String, Count>()
    val definitions = physicalCards(catalog.cards)
    val walker = PathwayExtractor(inspectManaProduction = true)
    fun JsonObject.label(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
    val default = FocusedConfiguration.Mana()
    for (card in definitions) {
        walker.extract(listOf(card))
        val facts = walker.facts.filter { it.manaProduction != null }.associateBy { it.actionId to it.path }
        for (fact in facts.values) {
            val mana = checkNotNull(fact.manaProduction)
            interpreted.add(mana.family, fact.card, fact.actionId)
            verdicts.add(all(mana.decisions(fact.confidence, default).map { it.verdict }), fact.card, fact.actionId)
        }
        for (action in walker.actions) {
            fun scan(value: JsonElement, path: String) {
                when (value) {
                    is JsonObject -> {
                        val type = value.label("type")
                        if (type != null && type in types && (type != "LoseUnspentMana" || value["transferTo"]?.let { it != JsonNull } == true)) {
                            families.add(type, action.card, action.id)
                            contexts.add(action.path.substringBefore('['), action.card, action.id)
                            val amount = (value["amount"] ?: value["amountSource"]) as? JsonObject
                            if (amount != null && amount.label("type") != "Fixed") variants.add("variable-amount", action.card, action.id)
                            if (value["restriction"]?.let { it != JsonNull } == true) variants.add("spending-restriction", action.card, action.id)
                            if (path.contains(".ability.")) variants.add("nested-ability", action.card, action.id)
                            val choice = (value["colorSet"] as? JsonObject)?.label("type")
                            if (choice != null) variants.add(choice, action.card, action.id)
                            if ((action.id to path) !in facts) without.add(type, action.card, action.id)
                        }
                        value.forEach { (key, child) -> scan(child, "$path.$key") }
                    }
                    is JsonArray -> value.forEachIndexed { i, child -> scan(child, "$path[$i]") }
                    else -> Unit
                }
            }
            if (action.path == "script") continue
            if (action.path == "script.spell") (action.native as? JsonObject)?.get("spellEffect")?.let { scan(it, "script.spellEffect") }
            else scan(action.native, action.path)
        }
    }
    return ManaProductionCensus(revision, ARGENTUM_SHA, definitions.size, families.mapValues { it.value.result() },
        contexts.mapValues { it.value.result() }, variants.mapValues { it.value.result() }, interpreted.mapValues { it.value.result() },
        verdicts.mapValues { it.value.result() }, without.mapValues { it.value.result() })
}
