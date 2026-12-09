package org.churchpresenter.detektrules

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression

/**
 * Words the user reads, written into a composable instead of read from a string resource: a literal
 * handed to `Text`, or to a `contentDescription`, `placeholder`, `supportingText` or `tooltip`
 * argument. Every user-facing string is a resource in `:strings` (CODING_STANDARDS.md, "User-facing
 * text"), so that the language setting reaches it.
 *
 * It reads names, not types, and it only looks at the places a visible or spoken label goes through
 * on every screen. A literal with no letter in it (`"×"`, `"%"`, `"1:1"`) and a string template are
 * never reported, and neither is a qualified call such as `Frame.Text(...)`. Where English is right
 * -- `:crossword` -- the module is listed under the rule's `excludes:` in config/detekt/detekt.yml.
 */
class HardcodedUserText(config: Config = Config.empty) : Rule(config) {

    override val issue = Issue(
        javaClass.simpleName,
        Severity.Maintainability,
        "User-facing text is a string resource in :strings, not a literal in a composable.",
        Debt.FIVE_MINS,
    )

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val callee = expression.calleeExpression?.text.orEmpty()
        // `Frame.Text("...")` is a WebSocket frame, not the composable.
        if (expression.parent is KtDotQualifiedExpression) return
        expression.valueArguments.forEachIndexed { index, argument ->
            val name = argument.getArgumentName()?.asName?.asString()
            val isTextContent = callee in TEXT_CALLS && (name == "text" || (name == null && index == 0))
            val shown = name in LABEL_ARGUMENTS || isTextContent
            val literal = argument.getArgumentExpression() as? KtStringTemplateExpression
            if (shown && literal != null && isWords(literal)) {
                report(
                    CodeSmell(
                        issue,
                        Entity.from(literal),
                        "`${literal.text}` is user-facing text. Add it to :strings as a resource and read it " +
                            "with stringResource.",
                    ),
                )
            }
        }
    }

    private companion object {
        val TEXT_CALLS = setOf("Text", "OutlinedText", "BackdropText")
        val LABEL_ARGUMENTS = setOf("contentDescription", "placeholder", "supportingText", "tooltip")
    }
}

/** Whether [literal] is plain text with a letter in it: not a template, and not a symbol or a number. */
internal fun isWords(literal: KtStringTemplateExpression): Boolean =
    !literal.hasInterpolation() && literal.entries.any { entry -> entry.text.any { it.isLetter() } }
