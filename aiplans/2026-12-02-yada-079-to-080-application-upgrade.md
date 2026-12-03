# Yada 0.7.9 → 0.8.0 Application Upgrade

Templates must be updated for Thymeleaf 3.1.7; no changes are needed in Java sources, static JavaScript or the database. Details in [upgrade.adoc](../YadaDocs/src/docs/asciidoc/en/upgrade.adoc), "Changes in 0.8.0".

## Required

- [ ] Install a JDK 25 and make it visible to Gradle (`org.gradle.java.installations.paths`); remove stale JDK paths.
- [ ] Remove the `com.meiuwa.gradle.sass` plugin, the `sass {}` and `sassCompile {}` blocks, the Sass platform-detection block and `sass.properties`.
- [ ] Apply `YadaTools/scripts/dart-sass.gradle` and call `configureDartSass(sources: …, outputDir: …)` as in [template.gradle](../YadaTools/scripts/template.gradle); pass the complete source tree, partials included.
- [ ] Add `war.dependsOn 'sassCompile'` if the WAR is built by the standard `war` task.
- [ ] Add `/.sass*/` to `.gitignore`; make the `*.min.css.map` tracking rule consistent.
- [ ] Upgrade the Gradle wrapper to 9.9.2 (bin, SHA-256 `971fcd7150ca4ba04852c0b2ca0d2d0ab9468e14b03473eab19528809914c76b`).
- [ ] Set `sourceCompatibility`, `targetCompatibility`, the toolchain and `eclipse.jdt` to Java 25.
- [ ] Source-linked applications: delete `sourceCompatibility` / `targetCompatibility` from the `subprojects {}` block of the framework modules.
- [ ] Jar consumers: set the `net.yadaframework` artifact versions to `0.8.0`.
- [ ] YadaTools buildscript classpath: keep `yadatools:0.7.7.R4` if it works on Gradle 9, otherwise use the local `YadaTools-0.8.0.jar` with `classpath files(…)`, add `org.hibernate.javax.persistence:hibernate-jpa-2.1-api:1.0.2.Final`, and add `gradle/gradle-daemon-jvm.properties` with `toolchainVersion=25`.
- [ ] Upgrade `org.hidetake.ssh` to 2.12.0.
- [ ] Replace Gradle APIs removed in Gradle 9 (`distsDir`, `libsDir`, `buildDir`, `project.exec`, `project.javaexec`, `ConfigureUtil`), or delete the tasks that use them.
- [ ] Regenerate the Eclipse metadata (`cleanEclipse`, then `eclipse`).
- [ ] Run every server (Tomcat) on JDK 25; replace Java 8 GC logging flags (`UseGCLogFileRotation`, `Xloggc`, …) with `-Xlog`.
- [ ] Thymeleaf 3.1.7: remove the `@` from `@config.`, `@yadaWebUtil.`, `@yadaFileManager.` and `@yadaNotify.` in every template (`.html`, email templates, `.js` and `.xml` views), in all contexts.
- [ ] Don't use `config`, `yadaWebUtil`, `yadaFileManager` or `yadaNotify` as model attribute, `th:with` variable or fragment parameter names.
- [ ] Move any remaining `@bean` call in a restricted context (fragment expression `~{...}` including its parameters, link base `@{...}`, `th:href`/`th:src` outside link parameters, `th:utext`, `[(...)]`, `th:attr*`, `th:on*`, `th:data-*`/`th:aria-*`/`th:srcset`, `__...__`) to a `th:with`, on a wrapping `th:block` when the element has `th:replace` or `th:insert`.
- [ ] Render every page type, ajax fragments, error pages and emails included, and check the log for "forbidden in this context".

## Recommended

- [ ] Replace Sass `@import` of partials with `@use`; for partials that emit CSS mid-file, wrap their rules in a mixin and `@include` it at the old position.
- [ ] Remove any explicit `concurrentlinkedhashmap-lru` dependency.
- [ ] Align dependencies declared by the application with the framework: Hibernate 7.4.17, Hibernate Validator 9.2.0, Flyway 13.13.0, MySQL Connector/J 26.10.0, Vibur 26.0, Tomcat 11.0.29, Selenium 4.54.0, Jackson 2.23.0, Logback 1.6.8, commons-lang3 3.22.0, guava 33.8.0, jsoup 1.24.1, metadata-extractor 2.22.0.
- [ ] Use `name = "x"` style assignments, `addTestListener` instead of `afterSuite {}`, and `filesMatching { filter {} }` instead of `ant.replace`.
- [ ] Point JDK references in `.launch` files, scripts, CI and docs to JDK 25.

## Only if applicable

- [ ] Plain `ar` locale where digits matter: use `ar-u-nu-arab` or `ar-u-nu-latn`.
- [ ] Mockito tests: load the Mockito agent with `-javaagent` on the `Test` task.
- [ ] `new ViburDBCPDataSource(` in application code: use `YadaViburDBCPDataSource`.
- [ ] `com.github.node-gradle.node` 3.x: upgrade to 7.1.0, with `download = true`, a pinned Node version, `npmInstallCommand = 'ci'`, a `package.json` / `package-lock.json` and `/node_modules/` in `.gitignore`.
- [ ] `from("/env/…")` in packaging tasks: use `"$projectDir/env/…"`.
- [ ] `META-INF/persistence.xml` copied into `classes/java/main`: exclude it from `processResources`, `jar` and the WAR.
- [ ] Embedded MariaDB: optional `<database><embedded><arg>` elements for extra `mariadbd` arguments.
