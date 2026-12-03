package net.yadaframework.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.apache.commons.configuration2.XMLConfiguration;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.multipart.MultipartFile;
import org.thymeleaf.IEngineConfiguration;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templateresource.ITemplateResource;
import org.thymeleaf.templateresource.StringTemplateResource;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import net.yadaframework.components.YadaEmailService;
import net.yadaframework.components.YadaFileManager;
import net.yadaframework.components.YadaNotify;
import net.yadaframework.components.YadaTemplateVariables;
import net.yadaframework.components.YadaWebUtil;
import net.yadaframework.core.YadaConfiguration;
import net.yadaframework.core.YadaConstants;
import net.yadaframework.core.YadaWebConfig;

/**
 * The four global template variables of {@link YadaTemplateVariables} are usable as plain variables
 * in every expression that Thymeleaf 3.1.7 evaluates in restricted mode, while a bean reference
 * (<code>@bean</code>) is still forbidden there.
 */
class YadaTemplateVariablesTest {

	private YadaConfiguration config;
	private YadaWebUtil yadaWebUtil;
	private YadaFileManager yadaFileManager;
	private YadaNotify yadaNotify;
	private YadaTemplateVariables yadaTemplateVariables;
	private YadaWebConfig webConfig;

	private void setup() {
		config = new YadaConfiguration() {};
		config.setConfiguration(new XMLConfiguration());
		yadaWebUtil = new YadaWebUtil();
		ReflectionTestUtils.setField(yadaWebUtil, "config", config);
		yadaFileManager = new YadaFileManager();
		ReflectionTestUtils.setField(yadaFileManager, "config", config);
		yadaNotify = new YadaNotify();
		ReflectionTestUtils.setField(yadaNotify, "yadaConfiguration", config);
		yadaTemplateVariables = new YadaTemplateVariables(config, yadaWebUtil, yadaFileManager, yadaNotify);
		webConfig = new YadaWebConfig();
		ReflectionTestUtils.setField(webConfig, "config", config);
	}

	private String render(String template) throws Exception {
		return render(template, Map.of());
	}

	private String render(String template, Map<String, Object> model) throws Exception {
		MockServletContext servletContext = new MockServletContext();
		try (StaticWebApplicationContext applicationContext = new StaticWebApplicationContext()) {
			applicationContext.setServletContext(servletContext);
			applicationContext.refresh();
			servletContext.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, applicationContext);

			StringTemplateResolver page = new StringTemplateResolver() {
				@Override
				protected ITemplateResource computeTemplateResource(IEngineConfiguration configuration, String ownerTemplate, String name, Map<String, Object> attributes) {
					return new StringTemplateResource(template);
				}
			};
			page.setResolvablePatterns(Set.of("test"));
			SpringTemplateEngine engine = new SpringTemplateEngine();
			engine.addTemplateResolver(webConfig.yadaTemplateResolver());
			engine.addTemplateResolver(page);

			ThymeleafViewResolver resolver = new ThymeleafViewResolver();
			resolver.setApplicationContext(applicationContext);
			resolver.setTemplateEngine(engine);
			resolver.setStaticVariables(yadaTemplateVariables.getVariables());
			MockHttpServletRequest request = new MockHttpServletRequest(servletContext, "GET", "/test");
			MockHttpServletResponse response = new MockHttpServletResponse();
			RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
			try {
				resolver.resolveViewName("test", Locale.ENGLISH).render(model, request, response);
			} finally {
				RequestContextHolder.resetRequestAttributes();
			}
			return response.getContentAsString();
		}
	}

	private String causalChainMessages(Throwable throwable) {
		StringBuilder messages = new StringBuilder();
		for (Throwable current = throwable; current != null; current = current.getCause()) {
			messages.append(current.getMessage()).append(" <- ");
		}
		return messages.toString();
	}

	@Test
	void globalVariableInFragmentTemplateName() throws Exception {
		setup();
		String template = """
			<form th:object="${example}" method="post">
				<div th:replace="~{${yadaWebUtil.getFormFragment('text')} :: field(fieldName='subject', label='Example label', required=true)}"></div>
			</form>
			""";

		Document page = Jsoup.parse(render(template, Map.of("example", new ExampleForm())));

		assertEquals(1, page.select("form input.form-control[name=subject][type=text][required]").size());
		assertEquals("Example label", page.select("form label").text());
	}

	@Test
	void globalVariableInFragmentParameter() throws Exception {
		setup();
		String template = """
			<div th:replace="~{test :: frag(text=${config.bootstrapVersion})}"></div>
			<span th:fragment="frag(text)" th:text="${text}">none</span>
			""";

		String page = render(template);

		assertTrue(page.contains("<span>5</span>"), () -> "Unexpected rendering: " + page);
	}

	@Test
	void globalVariableInLinkBaseLiteralSubstitution() throws Exception {
		setup();
		String template = "<script th:src=\"@{|/res/js/app${config.min}.js|}\"></script>";

		String page = render(template);

		assertTrue(page.contains("src=\"/res/js/app" + config.getMin() + ".js\""), () -> "Unexpected rendering: " + page);
	}

	@Test
	void globalVariableInLinkBase() throws Exception {
		setup();
		String template = "<a th:href=\"@{${yadaFileManager.getFileUrl('/contents', 'manual.pdf')}}\">manual</a>";

		String page = render(template);

		assertTrue(page.contains("href=\"" + yadaFileManager.getFileUrl("/contents", "manual.pdf") + "\""), () -> "Unexpected rendering: " + page);
	}

	@Test
	void globalVariableInThHref() throws Exception {
		setup();
		String template = "<a th:href=\"${yadaNotify.viewName}\">notify</a>";

		String page = render(template);

		assertTrue(page.contains("href=\"" + yadaNotify.getViewName() + "\""), () -> "Unexpected rendering: " + page);
	}

	@Test
	void globalVariableInThSrcset() throws Exception {
		setup();
		String template = "<img th:srcset=\"${yadaFileManager.getFileUrl('/contents', 'a.png')} + ' 1x'\">";

		String page = render(template);

		assertTrue(page.contains("srcset=\"" + yadaFileManager.getFileUrl("/contents", "a.png") + " 1x\""), () -> "Unexpected rendering: " + page);
	}

	@Test
	void globalVariableInThDataAttribute() throws Exception {
		setup();
		String template = "<div th:data-view=\"${yadaNotify.viewName}\"></div>";

		String page = render(template);

		assertTrue(page.contains("data-view=\"" + yadaNotify.getViewName() + "\""), () -> "Unexpected rendering: " + page);
	}

	@Test
	void globalVariableInThAttr() throws Exception {
		setup();
		String template = "<div th:attr=\"data-view=${yadaNotify.viewName}\"></div>";

		String page = render(template);

		assertTrue(page.contains("data-view=\"" + yadaNotify.getViewName() + "\""), () -> "Unexpected rendering: " + page);
	}

	@Test
	void globalVariableInThUtext() throws Exception {
		setup();
		String template = "<p th:utext=\"${config.bootstrapVersion}\">0</p>";

		assertEquals("<p>5</p>", render(template));
	}

	@Test
	void globalVariableInUnescapedInline() throws Exception {
		setup();
		String template = "<p>[(${config.bootstrapVersion})]</p>";

		assertEquals("<p>5</p>", render(template));
	}

	@Test
	void beanReferenceInFragmentTemplateNameStillFails() throws Exception {
		setup();
		String template = "<div th:replace=\"~{${@yadaWebUtil.getFormFragment('text')} :: field}\"></div>";

		Exception exception = assertThrows(Exception.class, () -> render(template));

		String messages = causalChainMessages(exception);
		assertTrue(messages.contains("forbidden in this context"), () -> "Expected 'forbidden in this context' in " + messages);
	}

	@Test
	void emailTemplateUsesTheGlobalVariables() throws Exception {
		setup();
		SpringTemplateEngine engine = new SpringTemplateEngine();
		ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
		resolver.setPrefix(YadaConstants.EMAIL_TEMPLATES_PREFIX);
		resolver.setResolvablePatterns(Set.of("/email/*"));
		resolver.setSuffix(".html");
		resolver.setCharacterEncoding("UTF-8");
		resolver.setTemplateMode(TemplateMode.HTML);
		engine.addTemplateResolver(resolver);
		YadaEmailService emailService = new YadaEmailService();
		ReflectionTestUtils.setField(emailService, "emailTemplateEngine", engine);
		ReflectionTestUtils.setField(emailService, "yadaTemplateVariables", yadaTemplateVariables);
		try (StaticApplicationContext applicationContext = new StaticApplicationContext()) {
			applicationContext.refresh();
			ReflectionTestUtils.setField(emailService, "applicationContext", applicationContext);

			String body = emailService.loadTemplate(Locale.ENGLISH, null, "templateVariablesTest");

			assertTrue(body.contains("<p>5</p>"), () -> "config missing in th:utext of " + body);
			assertTrue(body.contains("<span>5</span>"), () -> "config missing in fragment parameter of " + body);
			assertTrue(body.contains("href=\"" + yadaFileManager.getFileUrl("/contents", "manual.pdf") + "\""), () -> "yadaFileManager missing in th:href of " + body);
			assertTrue(body.contains("data-view=\"" + yadaNotify.getViewName() + "\""), () -> "yadaNotify missing in th:data-view of " + body);
			assertTrue(body.contains("src=\"" + yadaWebUtil.getFormFragment("text") + "\""), () -> "yadaWebUtil missing in th:src of " + body);
		}
	}

	public static class ExampleForm {
		public String getSubject() {
			return "A subject";
		}

		public MultipartFile getAttachment() {
			return null;
		}

		public List<String> getTags() {
			return List.of("red");
		}
	}
}
