package org.churchpresenter.detektrules

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

/** The build's look rules, as `theme-tokens:` in config/detekt/detekt.yml. */
class ThemeTokensRuleSetProvider : RuleSetProvider {

    override val ruleSetId: String = "theme-tokens"

    override fun instance(config: Config): RuleSet = RuleSet(ruleSetId, listOf(ThemeTokensOnly(config)))
}
