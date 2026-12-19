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
import org.jetbrains.kotlin.psi.KtElement
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtValueArgument

/**
 * A look written into feature code instead of read from the theme: a Material import, a color,
 * corner shape, corner radius (also one held in a `…Corner` or
 * `…CornerRadius` name), text size or font family literal. Everything the app draws itself with comes from
 * `AppTheme` and `:composables`, so that changing one token restyles the whole app.
 *
 * It reads names, not types. Where a literal is right -- `:theme`, `:composables`, what the outputs
 * draw, artwork -- the file is listed under the rule's `excludes:` in config/detekt/detekt.yml.
 */
class ThemeTokensOnly(config: Config = Config.empty) : Rule(config) {

    override val issue = Issue(
        javaClass.simpleName,
        Severity.Maintainability,
        "Colors, shapes, text styles and controls come from AppTheme and :composables.",
        Debt.FIVE_MINS,
    )

    override fun visitImportDirective(importDirective: KtImportDirective) {
        super.visitImportDirective(importDirective)
        val path = importDirective.importedFqName?.asString() ?: return
        if (isMaterialImport(path)) {
            smell(importDirective, "`$path` is Material. Use :composables, and AppTheme for its tokens.")
        }
    }

    override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
        super.visitDotQualifiedExpression(expression)
        if (expression.receiverExpression.text != "Color") return
        val name = (expression.selectorExpression as? KtNameReferenceExpression)?.getReferencedName() ?: return
        if (name.first().isUpperCase() && name !in NEUTRAL_COLORS) {
            smell(expression, "`Color.$name` is a color literal. Read it from AppTheme.colors.")
        }
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        when (expression.calleeExpression?.text) {
            "RoundedCornerShape", "AppShape" -> smell(expression, "Name a shape of AppTheme.shapes.")
            "CornerRadius" -> if (expression.valueArguments.any { DP_LITERAL.containsMatchIn(it.asElement().text) }) {
                smell(expression, "`${expression.text}` is a radius literal. Read it from AppRadius.")
            }
            "Color" -> if (expression.valueArguments.any { isNumber(it.getArgumentExpression()?.text) }) {
                smell(expression, "`${expression.text}` is a color literal. Read it from AppTheme.colors.")
            }
        }
    }

    override fun visitArgument(argument: KtValueArgument) {
        super.visitArgument(argument)
        val name = argument.getArgumentName()?.asName?.asString() ?: return
        check(argument, name, argument.getArgumentExpression()?.text)
    }

    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        check(parameter, parameter.name.orEmpty(), parameter.defaultValue?.text)
    }

    override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        val value = property.initializer?.text ?: return
        checkCorner(property, property.name.orEmpty(), value)
        if (property.name.orEmpty().contains("size", ignoreCase = true) && SP_LITERAL.matches(value)) {
            smell(property, "`${property.name} = $value` is a text size. Take it from AppTheme.typography.")
        }
    }

    private fun check(element: KtElement, name: String, value: String?) {
        if (value == null) return
        checkCorner(element, name, value)
        if (name == "fontSize" && SP_LITERAL.containsMatchIn(value)) {
            smell(element, "`fontSize = $value` is a text size. Take it from AppTheme.typography.")
        }
        if (name == "fontFamily" && value.startsWith("FontFamily.")) {
            smell(element, "`fontFamily = $value` is a font literal. Take it from AppTheme.typography.")
        }
    }

    private fun checkCorner(element: KtElement, name: String, value: String) {
        val plain = name.replace("_", "").lowercase()
        if (CORNER_NAMES.any { plain.endsWith(it) } && DP_LITERAL.matches(value)) {
            smell(element, "`$name = $value` is a radius literal. Read it from AppRadius.")
        }
    }

    private fun smell(element: KtElement, message: String) = report(CodeSmell(issue, Entity.from(element), message))

    private companion object {
        val NEUTRAL_COLORS = setOf("Transparent", "Unspecified")
        val CORNER_NAMES = listOf("corner", "cornerradius")
        val DP_LITERAL = Regex("""(?<![\w.])\d+(\.\d+)?f?\.dp\b""")
        val SP_LITERAL = Regex("""(?<![\w.])\d+(\.\d+)?f?\.sp\b""")
    }
}

/** Whether [path] imports a Material component or token; the icon sets are only drawings. */
internal fun isMaterialImport(path: String): Boolean =
    (path.startsWith("androidx.compose.material3.") || path.startsWith("androidx.compose.material.")) &&
        !path.startsWith("androidx.compose.material.icons.")

/** Whether [text] is a number written out, as `0xFF102030` or `0.5f` is. */
internal fun isNumber(text: String?): Boolean = text?.firstOrNull()?.isDigit() == true
