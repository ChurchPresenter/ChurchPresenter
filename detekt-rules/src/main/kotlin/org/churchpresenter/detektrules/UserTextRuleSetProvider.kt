package org.churchpresenter.detektrules

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

/** The build's user-text rules, as `user-text:` in config/detekt/detekt.yml. */
class UserTextRuleSetProvider : RuleSetProvider {

    override val ruleSetId: String = "user-text"

    override fun instance(config: Config): RuleSet = RuleSet(ruleSetId, listOf(HardcodedUserText(config)))
}
