package io.technoirlab.ktlint.rules

import io.github.ktlint.core.cli.ruleset.core.api.RuleSetV2Provider
import io.github.ktlint.core.rule.engine.core.api.RuleSetId
import io.github.ktlint.core.rule.engine.core.api.RuleV2
import io.github.ktlint.core.rule.engine.core.api.RuleV2Provider
import java.io.Serial

class TechnoirLabRuleSetProvider : RuleSetV2Provider(RuleSetId(ID)) {
    override fun getRuleProviders(): Set<RuleV2Provider> = setOf(
        RuleV2Provider { ForbiddenImportRule() },
    )

    internal companion object {
        internal const val ID = "technoirlab"
        internal val ABOUT = RuleV2.About(
            maintainer = "Technoir Lab",
            repositoryUrl = "https://github.com/technoir-lab/convention-plugins",
            issueTrackerUrl = "https://github.com/technoir-lab/convention-plugins/issues",
        )

        @Serial
        private const val serialVersionUID: Long = -3030186594870071318L
    }
}
