package net.yadaframework.components;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import net.yadaframework.core.YadaConfiguration;

/**
 * Registry of the global template variables that the framework installs in every rendering context:
 * <ul>
 * <li>{@value #CONFIG_VARIABLE} - the application configuration (the {@link YadaConfiguration} subclass bean)</li>
 * <li>{@value #YADA_WEB_UTIL_VARIABLE} - {@link YadaWebUtil}</li>
 * <li>{@value #YADA_FILE_MANAGER_VARIABLE} - {@link YadaFileManager}</li>
 * <li>{@value #YADA_NOTIFY_VARIABLE} - {@link YadaNotify}</li>
 * </ul>
 * They are set as static variables of the view resolvers of {@link net.yadaframework.core.YadaWebConfig}
 * and as context variables by {@link YadaEmailService#loadTemplate}, so they are available in HTML,
 * JavaScript and XML views and in email templates. Spring bean references (<code>@bean</code>) are
 * forbidden in the expressions that Thymeleaf evaluates in restricted mode, so templates always use
 * the plain variable names and never the <code>@</code> form for these beans.
 * <p>
 * The four names are reserved: a model attribute, a <code>th:with</code> variable or a fragment
 * parameter with the same name hides the global value, because ThymeleafView merges the static
 * variables before the model.
 */
@Component
public class YadaTemplateVariables {
	public static final String CONFIG_VARIABLE = "config";
	public static final String YADA_WEB_UTIL_VARIABLE = "yadaWebUtil";
	public static final String YADA_FILE_MANAGER_VARIABLE = "yadaFileManager";
	public static final String YADA_NOTIFY_VARIABLE = "yadaNotify";

	private final Map<String, Object> variables;

	public YadaTemplateVariables(YadaConfiguration config, @Lazy YadaWebUtil yadaWebUtil, YadaFileManager yadaFileManager, YadaNotify yadaNotify) {
		Map<String, Object> variables = new HashMap<>();
		variables.put(CONFIG_VARIABLE, config);
		variables.put(YADA_WEB_UTIL_VARIABLE, yadaWebUtil);
		variables.put(YADA_FILE_MANAGER_VARIABLE, yadaFileManager);
		variables.put(YADA_NOTIFY_VARIABLE, yadaNotify);
		this.variables = Collections.unmodifiableMap(variables);
	}

	/**
	 * The global template variables, keyed by name. Never modified after construction.
	 */
	public Map<String, Object> getVariables() {
		return variables;
	}
}
