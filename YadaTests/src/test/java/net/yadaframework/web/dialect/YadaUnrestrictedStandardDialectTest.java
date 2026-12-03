package net.yadaframework.web.dialect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.Locale;

import org.apache.commons.configuration2.XMLConfiguration;
import org.apache.commons.configuration2.io.FileHandler;
import org.apache.commons.configuration2.tree.xpath.XPathExpressionEngine;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.thymeleaf.context.Context;
import org.thymeleaf.dialect.IDialect;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.dialect.SpringStandardDialect;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import net.yadaframework.core.YadaConfiguration;

class YadaUnrestrictedStandardDialectTest {

	private YadaConfiguration buildConfiguration(String thymeleafSection) throws Exception {
		String xml = "<combined><config>" + thymeleafSection + "</config></combined>";
		XMLConfiguration xmlConfiguration = new XMLConfiguration();
		xmlConfiguration.setExpressionEngine(new XPathExpressionEngine());
		new FileHandler(xmlConfiguration).load(new StringReader(xml));
		YadaConfiguration config = new YadaConfiguration() {};
		config.setConfiguration(xmlConfiguration);
		return config;
	}

	private SpringTemplateEngine newEngine(YadaConfiguration config) {
		SpringTemplateEngine engine = new SpringTemplateEngine();
		YadaUnrestrictedStandardDialect.installIfEnabled(engine, config);
		engine.setTemplateResolver(new StringTemplateResolver());
		return engine;
	}

	private IDialect standardDialect(SpringTemplateEngine engine) {
		return engine.getDialects().stream().filter(SpringStandardDialect.class::isInstance).findFirst().orElseThrow();
	}

	private Context newContext(StaticApplicationContext applicationContext) {
		Context context = new Context(Locale.ENGLISH);
		context.setVariable(ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
			new ThymeleafEvaluationContext(applicationContext, null));
		return context;
	}

	private String causalChainMessages(Throwable throwable) {
		StringBuilder messages = new StringBuilder();
		for (Throwable current = throwable; current != null; current = current.getCause()) {
			messages.append(current.getMessage()).append(" <- ");
		}
		return messages.toString();
	}

	private void assertForbidden(SpringTemplateEngine engine, String template, Context context) {
		Exception exception = assertThrows(Exception.class, () -> engine.process(template, context));
		String messages = causalChainMessages(exception);
		assertTrue(messages.contains("forbidden in this context"), () -> "Expected 'forbidden in this context' in " + messages);
	}

	@Test
	void restrictedModeStaysOnWhenSwitchIsAbsent() throws Exception {
		try (StaticApplicationContext applicationContext = new StaticApplicationContext()) {
			applicationContext.registerSingleton("bean", TestBean.class);
			applicationContext.refresh();
			SpringTemplateEngine engine = newEngine(buildConfiguration(""));

			assertEquals(SpringStandardDialect.class, standardDialect(engine).getClass());
			assertForbidden(engine, "<p th:utext=\"${T(java.lang.Math).max(1,2)}\">a</p>", newContext(applicationContext));
		}
	}

	@Test
	void restrictedModeStaysOnWhenSwitchIsFalse() throws Exception {
		try (StaticApplicationContext applicationContext = new StaticApplicationContext()) {
			applicationContext.registerSingleton("bean", TestBean.class);
			applicationContext.refresh();
			SpringTemplateEngine engine = newEngine(buildConfiguration("<thymeleaf><disableRestrictedMode>false</disableRestrictedMode></thymeleaf>"));

			assertEquals(SpringStandardDialect.class, standardDialect(engine).getClass());
			assertForbidden(engine, "<p th:utext=\"${T(java.lang.Math).max(1,2)}\">a</p>", newContext(applicationContext));
		}
	}

	@Test
	void restrictedModeIsDisabledWhenSwitchIsTrue() throws Exception {
		try (StaticApplicationContext applicationContext = new StaticApplicationContext()) {
			applicationContext.registerSingleton("bean", TestBean.class);
			applicationContext.refresh();
			SpringTemplateEngine engine = newEngine(buildConfiguration("<thymeleaf><disableRestrictedMode>true</disableRestrictedMode></thymeleaf>"));
			Context context = newContext(applicationContext);

			assertEquals(YadaUnrestrictedStandardDialect.class, standardDialect(engine).getClass());
			assertEquals("<p>2</p>", engine.process("<p th:utext=\"${T(java.lang.Math).max(1,2)}\">a</p>", context));
			assertEquals("<div>FRAG</div>", engine.process("<div th:replace=\"~{${@bean.frag()} :: f}\"></div>", context));
			assertEquals("<a href=\"https://example.com/u\">a</a>", engine.process("<a th:href=\"${@bean.url()}\">a</a>", context));

			// The "only numbers or booleans" check of th:on* lives in the VariableExpression itself and stays active
			Exception exception = assertThrows(Exception.class,
				() -> engine.process("<button th:onclick=\"${'x'}\">b</button>", context));
			assertTrue(causalChainMessages(exception).contains("numbers or booleans"),
				() -> "Expected 'numbers or booleans' in " + causalChainMessages(exception));
		}
	}

	public static class TestBean {
		public String url() {
			return "https://example.com/u";
		}

		public String frag() {
			return "<div th:fragment=\"f\">FRAG</div>";
		}
	}
}
