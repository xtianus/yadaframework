package net.yadaframework.web.dialect;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.dialect.SpringStandardDialect;
import org.thymeleaf.spring6.expression.SPELVariableExpressionEvaluator;
import org.thymeleaf.standard.expression.IStandardVariableExpressionEvaluator;
import org.thymeleaf.standard.expression.StandardExpressionExecutionContext;

import net.yadaframework.core.YadaConfiguration;

/**
 * DANGER SECURITY BYPASS: a {@link SpringStandardDialect} that disables the Thymeleaf restricted expression mode.
 * Every restriction check of the standard dialect (bean references like <code>@bean</code>, static access like
 * <code>T(...)</code>, instantiation with <code>new</code>, <code>#vars</code>/<code>#ctx</code>, request parameters)
 * is routed through the variable expression evaluator, so returning an evaluator that always executes expressions
 * with {@link StandardExpressionExecutionContext#NORMAL} turns the restricted mode off. The "only numbers or
 * booleans" check of <code>th:on*</code> event attributes lives in the variable expression itself and stays active.
 * Installed only when <code>config/thymeleaf/disableRestrictedMode</code> is true: see
 * "Disabling Thymeleaf restricted mode" in the Yada documentation (upgrade page).
 */
public class YadaUnrestrictedStandardDialect extends SpringStandardDialect {
	private static final Logger log = LoggerFactory.getLogger(YadaUnrestrictedStandardDialect.class);

	private static final IStandardVariableExpressionEvaluator UNRESTRICTED_EVALUATOR = (context, expression, executionContext) ->
		SPELVariableExpressionEvaluator.INSTANCE.evaluate(context, expression,
			executionContext.getPerformTypeConversion() ? StandardExpressionExecutionContext.NORMAL.withTypeConversion() : StandardExpressionExecutionContext.NORMAL);

	@Override
	public IStandardVariableExpressionEvaluator getVariableExpressionEvaluator() {
		return UNRESTRICTED_EVALUATOR;
	}

	/**
	 * Replaces the engine standard dialect with the unrestricted one when
	 * <code>config/thymeleaf/disableRestrictedMode</code> is true, does nothing otherwise.
	 * Must be called right after the engine creation, before <code>setEnableSpringELCompiler</code>
	 * and before any <code>addDialect</code>, because it replaces every dialect of the engine.
	 * @param engine the engine being configured
	 * @param config the application configuration
	 */
	public static void installIfEnabled(SpringTemplateEngine engine, YadaConfiguration config) {
		if (config.isThymeleafRestrictedModeDisabled()) {
			engine.setDialect(new YadaUnrestrictedStandardDialect());
			log.warn("DANGER SECURITY BYPASS: Thymeleaf restricted expression mode is disabled (config/thymeleaf/disableRestrictedMode). Spring beans, T(...), new, #vars and request parameters are allowed in every expression of this engine, so request-controlled text that reaches an expression can run arbitrary code on the server.");
		}
	}
}
