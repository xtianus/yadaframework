# Thymeleaf 3.1.7 upgrade with global template variables — technical specification

Status: draft for review (2026-12-02). Target framework version: 0.8.0.

## Context

The framework pins `org.thymeleaf:thymeleaf-spring6:3.1.3.RELEASE` in [YadaWeb/build.gradle](../YadaWeb/build.gradle) and `org.thymeleaf.extras:thymeleaf-extras-springsecurity6:3.1.3.RELEASE` in [YadaWebSecurity/build.gradle](../YadaWebSecurity/build.gradle). The latest stable release of all three Thymeleaf artifacts on Maven Central is 3.1.7.RELEASE (published 2026-11-11).

From 3.1.4 on, a Spring bean reference (`@bean`) is forbidden in every expression that Thymeleaf evaluates in restricted mode. This was verified on the 3.1.7 sources and with a throwaway render on the 3.1.7 jars:

- `SpringStandardExpressionUtils.containsExternalAccess()` treats any `@` (and a single `&`) as external access, and `SPELVariableExpressionEvaluator` throws "Instantiation of new objects and access to static classes or parameters is forbidden in this context" when the execution context restricts external access. `ThymeleafEvaluationContext` also returns an empty bean resolver in restricted mode.
- Restricted contexts are: the whole fragment expression `~{...}` (template name, selector and parameters, also the unwrapped `th:replace="name :: sel"` form and `th:include`); the base of every link expression `@{...}` in any attribute (link parameters are not restricted); `th:href` and `th:src` outside link parameters; `th:utext` and `[(...)]`; `th:attr`, `th:attrappend`, `th:attrprepend`; `th:on*`; every `th:*` attribute without a specific processor, such as `th:data-*`, `th:aria-*`, `th:srcset`; `__...__` preprocessing. `yada:*` attributes are evaluated in normal mode, but a link base inside them is still restricted.
- In the same contexts a plain context variable (`${name.method()}`) and its method calls are allowed. Only `#ctx`, `#vars`, `#root`, `#this`, `#execInfo`, `param`, `new` and `T(...)` stay forbidden.

## Goal

- Upgrade Thymeleaf to 3.1.7.RELEASE.
- Make every framework bean that templates use in restricted contexts available as a plain global template variable, in every rendering context, so that `@` is not needed for them anywhere.
- Migrate the framework templates, YadaExamples and YadaTests to the plain names, and document the application migration.

Success criteria: the framework tests pass on 3.1.7; Danese starts, renders the public pages, the CMS forms and the modals without "forbidden in this context" errors; no template in the framework uses `@config.`, `@yadaWebUtil.`, `@yadaFileManager.` or `@yadaNotify.`.

## Decisions

- No Thymeleaf expression objects and no template resolver indirection: templates call plain variables, e.g. `~{${yadaWebUtil.getFormFragment('text')} :: field(...)}`.
- No method is deprecated: `YadaWebUtil.getFormFragment`, `getModalGenericViewName`, `getModalConfirmViewName` and `YadaNotify.getViewName` stay the template and Java API.
- The four global variables are `config`, `yadaWebUtil`, `yadaFileManager`, `yadaNotify`. Their names are the bean names, so a template migrates by deleting the `@`.
- The `@` is removed from these four names everywhere (restricted and normal contexts), so the rule is simply "never `@` for the four framework variables". Other beans keep `@` where they are allowed.

## Design

### Global variable registry

A new singleton component `YadaTemplateVariables` in `net.yadaframework.components` (root context, scanned by `YadaAppConfig`). It receives through constructor injection the `YadaConfiguration` bean, `YadaWebUtil` (injected `@Lazy`, because `YadaWebUtil` is `@Lazy` to avoid a circular reference with `YadaCmsConfiguration`), `YadaFileManager` and `YadaNotify`. It exposes an unmodifiable `Map<String, Object> getVariables()` with the entries `config`, `yadaWebUtil`, `yadaFileManager`, `yadaNotify`. The `config` entry is the application's `YadaConfiguration` subclass instance, so application getters such as `getRecaptchaSiteKey()` work too. Session- and request-scoped beans are not part of the registry.

The Javadoc of the class lists the variable names and states that they are reserved: a model attribute, `th:with` variable or fragment parameter with the same name shadows the global value, because `ThymeleafView` merges the static variables before the model.

### Rendering contexts

| Context | Where | Change |
|---|---|---|
| HTML views, ajax fragments, exception-handler views, error pages, mail preview pages | `YadaWebConfig.viewResolver` | `setStaticVariables(variables)` |
| JavaScript views (`*.js`) | `YadaWebConfig.javascriptViewResolver` | `setStaticVariables(variables)` |
| XML views (`/xml/*`) | `YadaWebConfig.xmlViewResolver` | `setStaticVariables(variables)` |
| Email | `YadaEmailService.loadTemplate` | `ctx.setVariables(variables)` before the template parameters, replacing `ctx.setVariable("config", config)` and its obsolete TODO comments |

`YadaWebConfig` reads the registry from its application context in a single protected helper called by the three resolver bean methods, so their public signatures do not change. In `loadTemplate` the template parameters are set after the global variables, so a caller can still override a name, as the model does for views. The `ThymeleafEvaluationContext` variable in `loadTemplate` stays, because email templates may use other beans with `@` in normal contexts.

No other code in the framework, Danese, ArtemideSite or ArtemideCommon renders templates through a different engine or `process()` call.

### Thymeleaf version

`thymeleaf-spring6` and `thymeleaf-extras-springsecurity6` go to 3.1.7.RELEASE; the comment about the `@bean` limitation on the YadaWeb dependency is removed.

### Framework migration

- Remove `@` from `@config.`, `@yadaWebUtil.`, `@yadaFileManager.`, `@yadaNotify.` in all templates (`.html`, `.js` views, `.xml`) of YadaWeb, YadaWebSecurity, YadaWebCMS, YadaWebCommerce, YadaExamples, YadaTests and the new-project template in `YadaTools/src/main/resources/META-INF/template` (34 files, 108 lines when this spec was written).
- Update the Javadoc examples that show the old syntax: `YadaWebUtil` (`getFormFragment`, `randomId6`, `randomId12`, `versionifyResourceUrl`, `getWebappAddress`), `YadaConfiguration.getMin`. The `YadaSecurityUtil.loggedIn` Javadoc wrongly shows `@yadaWebUtil.loggedIn`: it becomes `@yadaSecurityUtil.loggedIn`, which is not a global variable and keeps the `@`.
- Verify that no other `@bean` remains in a restricted context of the framework templates (the scan found none besides the four names).

### Opt-in unrestricted mode

An escape hatch for applications that cannot migrate immediately: `config/thymeleaf/disableRestrictedMode` (default false) installs `net.yadaframework.web.dialect.YadaUnrestrictedStandardDialect`, a `SpringStandardDialect` subclass whose `getVariableExpressionEvaluator()` delegates to `SPELVariableExpressionEvaluator` with `StandardExpressionExecutionContext.NORMAL`, so no restriction check applies. `YadaUnrestrictedStandardDialect.installIfEnabled(engine, config)` is the first statement after `new SpringTemplateEngine()` in `YadaWebConfig.templateEngine()`, `javascriptTemplateEngine()`, `xmlTemplateEngine()` and `YadaAppConfig.emailTemplateEngine()`, because `setDialect` replaces every dialect and must precede `setEnableSpringELCompiler`. The `th:on*` numbers-or-booleans check lives in `VariableExpression` and stays active. A startup WARN marks the bypass. Documented in upgrade.adoc, "Disabling Thymeleaf restricted mode".

## Tests (YadaTests)

- `YadaBootstrapFormFragmentTest` uses `${yadaWebUtil.getFormFragment(...)}` and provides `yadaWebUtil` as a static variable of its `ThymeleafViewResolver` instead of a bean reference.
- A new rendering test on 3.1.7 with a `SpringTemplateEngine`, a `ThymeleafViewResolver` whose static variables come from a `YadaTemplateVariables` instance, and one template per restricted context using the plain variables: fragment template name, fragment parameter, link base with literal substitution, `th:href` without `@{}`, `th:srcset`, `th:data-*`, `th:attr`, `th:utext`, `[(...)]`. All render the expected value.
- The same test asserts that `~{${@yadaWebUtil.getFormFragment('text')} :: field}` fails with the "forbidden in this context" message, documenting why the variables exist.
- An email test calls `YadaEmailService.loadTemplate` with a test template under `/email/` that uses `config`, `yadaWebUtil`, `yadaFileManager` and `yadaNotify` in restricted contexts and checks the rendered values.
- `YadaUnrestrictedStandardDialectTest` covers the opt-out: absent and explicit `false` leave the engine with the exact `SpringStandardDialect` and `T(...)` stays forbidden, `true` renders `T(...)`, `@bean` fragment names and `th:href` bean calls, and `th:on*` still rejects a non-number/boolean result.

## Verification

- Framework: `YadaTests` unit tests, then the integration tests.
- Danese (after its migration): build, start the dev server, open the home page, a product page with images and downloads, the news page, the CMS product/article/designer edit forms, a confirmation modal and a notification modal; the server log contains no "forbidden in this context".
- A repository scan for `@config.`, `@yadaWebUtil.`, `@yadaFileManager.`, `@yadaNotify.` in templates returns nothing.

## Application migration

Documented in [upgrade.adoc](../YadaDocs/src/docs/asciidoc/en/upgrade.adoc), "Changes in 0.8.0", and in the checklist [2026-12-02-yada-079-to-080-application-upgrade.md](../aiplans/2026-12-02-yada-079-to-080-application-upgrade.md).

- Every application removes `@` from the four names in its templates, including email templates and `.js`/`.xml` views.
- Every application finds its own beans used in restricted contexts and moves the call to a normal context, typically a `th:with` on the element or on a wrapping `th:block` (fragment insertion runs before `th:with` on the same element), or exposes the value from the controller.
- No application may use the four names for model attributes, `th:with` variables or fragment parameters.

Known application impact when this spec was written:

- Danese: 33 files, 169 lines with the four names; no application beans in restricted contexts.
- ArtemideSite: 101 files, 281 lines with the four names; `company/designer.html` calls `@companyController.getSlug(...)` in a link base (the method only delegates to `yadaWebUtil.makeSlug`, so the template calls `yadaWebUtil.makeSlug` directly); `my/collections.html` passes `@myController.getProducts(collection)` and `@myController.getProjects(collection)` as fragment parameters (moved to a wrapping `th:block th:with`). ArtemideSiteExternal was not checked.

## Documentation

After the implementation: the YadaDocs pages that show the old syntax (18 files, 32 lines) use the plain names, the generated `docs/` site is rebuilt, and [bootstrap_views_and_mail_notes.md](../aiknowledge/bootstrap_views_and_mail_notes.md) describes the global variables.

## Out of scope

- Thymeleaf expression objects, a template resolver mapping version-less names, and generic exposure of arbitrary beans.
- A registration hook for application-defined global variables.
- Replacing `@` for other beans in normal contexts.
