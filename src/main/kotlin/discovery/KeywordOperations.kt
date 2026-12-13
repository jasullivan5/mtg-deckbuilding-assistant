package dev.mtg.assistant.discovery

import com.wingedsheep.sdk.core.AbilityFlag
import com.wingedsheep.sdk.core.Keyword
import com.wingedsheep.sdk.scripting.Duration
import com.wingedsheep.sdk.scripting.GrantKeyword
import com.wingedsheep.sdk.scripting.RemoveKeywordStatic
import com.wingedsheep.sdk.scripting.StaticAbility
import com.wingedsheep.sdk.scripting.filters.unified.GroupFilter
import com.wingedsheep.sdk.scripting.filters.unified.Scope
import com.wingedsheep.sdk.scripting.effects.Effect
import com.wingedsheep.sdk.scripting.effects.GrantKeywordEffect
import com.wingedsheep.sdk.scripting.effects.RemoveKeywordEffect
import com.wingedsheep.sdk.scripting.targets.EffectTarget
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

@Serializable enum class KeywordChange { GRANT, REMOVE }
@Serializable enum class KeywordRecipient { SOURCE, ANNOUNCED_TARGET, BATTLEFIELD_GROUP, UNRESOLVED, ATTACHED_HOST }
@Serializable enum class KeywordExpiry { TURN_CLEANUP }
@Serializable enum class KeywordCheckpoint { RESOLVING_INSTRUCTION, STATIC_WHILE_ACTIVE }

/** Paths refer to the native instruction retained by the owning ActionEvidence. */
@Serializable data class KeywordOperation(
    val path: String,
    val change: KeywordChange,
    val nativeKeyword: String,
    val capability: String?,
    val recipient: KeywordRecipient,
    val targetRequirementId: String?,
    val groupRecipientId: String?,
    val expiry: KeywordExpiry?,
    val ongoingConditionPath: String?,
    val branchSupport: Verdict,
    val applicationCheckpoint: KeywordCheckpoint = KeywordCheckpoint.RESOLVING_INSTRUCTION,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val attachmentSourceId: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val attachmentSupport: Verdict? = null
) {
    fun completeStructure(): Boolean = capability != null && recipient != KeywordRecipient.UNRESOLVED &&
        (recipient != KeywordRecipient.ATTACHED_HOST || attachmentSupport == Verdict.MATCH) &&
        (expiry != null || applicationCheckpoint == KeywordCheckpoint.STATIC_WHILE_ACTIVE) &&
        (ongoingConditionPath == null || attachmentSupport == Verdict.MATCH) && branchSupport == Verdict.MATCH
}

internal data class NativeKeywordInstruction(
    val keyword: String, val target: EffectTarget, val duration: Duration,
    val change: KeywordChange, val hasOngoingCondition: Boolean = false
)

internal fun Effect.keywordInstruction(): NativeKeywordInstruction? = when (this) {
    is GrantKeywordEffect -> NativeKeywordInstruction(keyword, target, duration, KeywordChange.GRANT, condition != null)
    is RemoveKeywordEffect -> NativeKeywordInstruction(keyword, target, duration, KeywordChange.REMOVE)
    else -> null
}

private val capabilityNames = (AbilityFlag.entries.map { it.name to it.displayName } +
    Keyword.entries.map { it.name to it.displayName }).toMap()

internal fun NativeKeywordInstruction.describeAt(
    path: String, recipient: KeywordRecipient, targetRequirementId: String?,
    group: GroupOperationRecipient?, branchSupport: Verdict
): KeywordOperation = KeywordOperation(path, change, keyword, capabilityNames[keyword],
    recipient, targetRequirementId, group?.id,
    KeywordExpiry.TURN_CLEANUP.takeIf { duration == Duration.EndOfTurn },
    "$path.condition".takeIf { hasOngoingCondition }, branchSupport)

/** Query bindings point back to the original operation and its owning action. */
internal data class KeywordRecipientBinding(
    val scope: ObjectScope,
    val prerequisites: List<String>,
    val excludesSource: Boolean = false,
    val activationSupport: Verdict = Verdict.MATCH,
    val conditionSupport: Verdict? = null
)

internal fun StaticAbility.keywordProjection(path: String, conditionPath: String?):
    Pair<KeywordOperation, GroupFilter>? {
    val (keyword, filter, change) = when (this) {
        is GrantKeyword -> Triple(keyword, filter, KeywordChange.GRANT)
        is RemoveKeywordStatic -> Triple(keyword, filter, KeywordChange.REMOVE)
        else -> return null
    }
    val recipient = when {
        filter == GroupFilter.source() -> KeywordRecipient.SOURCE
        filter.scope == Scope.AttachedTo -> KeywordRecipient.ATTACHED_HOST
        boundedBattlefieldGroup(filter) -> KeywordRecipient.BATTLEFIELD_GROUP
        else -> KeywordRecipient.UNRESOLVED
    }
    return KeywordOperation(path, change, keyword, capabilityNames[keyword], recipient, null, null, null,
        conditionPath, Verdict.MATCH, KeywordCheckpoint.STATIC_WHILE_ACTIVE) to filter
}
