package dev.mtg.assistant.extensions

// Original Stage 2A catalog registrations, retained for historical evidence and focused controls.
internal val retiredExtensions: List<ExtensionDefinition> by lazy { listOf(
        ExtensionDefinition(SwordOfTruthAndJustice,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/SwordOfTruthAndJustice.kt","2026-10-28"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/SwordOfTruthAndJusticeScenarioTest.kt"))),
        ExtensionDefinition(SavageConception,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/SavageConception.kt","2026-10-28"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/SavageConceptionScenarioTest.kt"))),
        ExtensionDefinition(ParadiseMantle,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/ParadiseMantle.kt","2026-10-28"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/ParadiseMantleScenarioTest.kt"))),
        ExtensionDefinition(MagusOfTheLibrary,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/MagusOfTheLibrary.kt","2026-10-28"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/MagusOfTheLibraryScenarioTest.kt"))),
        ExtensionDefinition(Momentum,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/Momentum.kt","2026-10-28"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/MomentumScenarioTest.kt"))),
        ExtensionDefinition(ExperimentTwelve,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/ExperimentTwelve.kt","2026-10-27"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/ExperimentTwelveScenarioTest.kt"))),
        ExtensionDefinition(MortalWound,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/MortalWound.kt","2026-10-27"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/MortalWoundScenarioTest.kt"))),
        ExtensionDefinition(Tatterkite,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/Tatterkite.kt","2026-10-27"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/TatterkiteScenarioTest.kt"))),
        ExtensionDefinition(LeyWeaver,Provenance("APPLICATION_EXTENSION","src/main/kotlin/extensions/LeyWeaver.kt","2026-10-27"),
            DefinitionReview(listOf("src/test/kotlin/scenarios/LeyWeaverScenarioTest.kt"))),
    ).map { it.copy(review=it.review.copy(assuranceEvidence=RecordedTranslationEvidence.find(it.definition.oracleId))) } }
