/*
 * Copyright 2026 the original author or authors.
 * <p>
 * Licensed under the Moderne Source Available License (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * https://docs.moderne.io/licensing/moderne-source-available-license
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.openrewrite.cucumber.jvm;

import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.maven.Assertions.pomXml;

class CucumberRunWithToSuiteTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
                .parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(), "junit-4", "cucumber-junit-7"))
                .recipe(new CucumberRunWithToSuite());
    }

    @DocumentExample
    @Test
    void runnerWithOptions() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example.retry.acceptance;

                                import io.cucumber.junit.Cucumber;
                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                @CucumberOptions(
                                  plugin = {"pretty", "html:target/cucumber-html-reports", "json:target/cucumber.json"},
                                  features = "src/test/resources/acceptance/",
                                  glue = "com.example.retry.acceptance.steps",
                                  tags = "@component_tests")
                                public class AcceptanceTest {
                                }
                                """,
                        """
                                package com.example.retry.acceptance;

                                import org.junit.platform.suite.api.ConfigurationParameter;
                                import org.junit.platform.suite.api.IncludeEngines;
                                import org.junit.platform.suite.api.SelectClasspathResource;
                                import org.junit.platform.suite.api.Suite;

                                import static io.cucumber.junit.platform.engine.Constants.*;

                                @Suite
                                @IncludeEngines("cucumber")
                                @SelectClasspathResource("acceptance")
                                @ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "pretty, html:target/cucumber-html-reports, json:target/cucumber.json")
                                @ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "@component_tests")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example.retry.acceptance.steps")
                                public class AcceptanceTest {
                                }
                                """
                )
        );
    }

    @Test
    void runnerWithoutOptionsUsesItsOwnPackage() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                public class RunCucumberTest {
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.platform.suite.api.ConfigurationParameter;
                                import org.junit.platform.suite.api.IncludeEngines;
                                import org.junit.platform.suite.api.SelectClasspathResource;
                                import org.junit.platform.suite.api.Suite;

                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                @Suite
                                @IncludeEngines("cucumber")
                                @SelectClasspathResource("com/example")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example")
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void allOptions() {
        rewriteRun(
                // Bounds `objectFactory`, and is in `cucumber-core`, which the parser classpath lacks
                //language=java
                java(
                        """
                                package io.cucumber.core.backend;

                                public interface ObjectFactory {
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import io.cucumber.junit.CucumberOptions;
                                import io.cucumber.junit.CucumberOptions.SnippetType;
                                import org.junit.runner.RunWith;

                                @SuppressWarnings("unused")
                                @RunWith(Cucumber.class)
                                @CucumberOptions(
                                  features = {"classpath:features/a", "classpath:/features/b/"},
                                  extraGlue = "com.example.hooks",
                                  name = "^Checkout",
                                  monochrome = true,
                                  dryRun = false,
                                  publish = true,
                                  snippets = SnippetType.CAMELCASE,
                                  objectFactory = CustomObjectFactory.class,
                                  strict = false,
                                  stepNotifications = true,
                                  useFileNameCompatibleName = true)
                                public class RunCucumberTest {
                                }

                                class CustomObjectFactory implements io.cucumber.core.backend.ObjectFactory {
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.platform.suite.api.ConfigurationParameter;
                                import org.junit.platform.suite.api.IncludeEngines;
                                import org.junit.platform.suite.api.SelectClasspathResource;
                                import org.junit.platform.suite.api.Suite;

                                import static io.cucumber.junit.platform.engine.Constants.*;

                                @SuppressWarnings("unused")
                                @Suite
                                @IncludeEngines("cucumber")
                                @SelectClasspathResource("features/a")
                                @SelectClasspathResource("features/b")
                                @ConfigurationParameter(key = FILTER_NAME_PROPERTY_NAME, value = "^Checkout")
                                @ConfigurationParameter(key = ANSI_COLORS_DISABLED_PROPERTY_NAME, value = "true")
                                @ConfigurationParameter(key = PLUGIN_PUBLISH_ENABLED_PROPERTY_NAME, value = "true")
                                @ConfigurationParameter(key = SNIPPET_TYPE_PROPERTY_NAME, value = "camelcase")
                                @ConfigurationParameter(key = OBJECT_FACTORY_PROPERTY_NAME, value = "com.example.CustomObjectFactory")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example, com.example.hooks")
                                public class RunCucumberTest {
                                }

                                class CustomObjectFactory implements io.cucumber.core.backend.ObjectFactory {
                                }
                                """
                )
        );
    }

    @Test
    void featuresOutsideTheClasspath() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                @CucumberOptions(features = "src/test/features/checkout.feature:12", glue = "com.example.steps")
                                public class RunCucumberTest {
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.platform.suite.api.ConfigurationParameter;
                                import org.junit.platform.suite.api.IncludeEngines;
                                import org.junit.platform.suite.api.Suite;

                                import static io.cucumber.junit.platform.engine.Constants.FEATURES_PROPERTY_NAME;
                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                @Suite
                                @IncludeEngines("cucumber")
                                @ConfigurationParameter(key = FEATURES_PROPERTY_NAME, value = "src/test/features/checkout.feature:12")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example.steps")
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void commentOnOptionsReferringToConstants() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                @CucumberOptions(features = RunCucumberTest.FEATURES)
                                public class RunCucumberTest {
                                    static final String FEATURES = "classpath:features";
                                }
                                """,
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                // TODO Not migrated to a JUnit Platform `@Suite`, as `features` is not a string literal
                                @RunWith(Cucumber.class)
                                @CucumberOptions(features = RunCucumberTest.FEATURES)
                                public class RunCucumberTest {
                                    static final String FEATURES = "classpath:features";
                                }
                                """
                )
        );
    }

    @Test
    void commentOnRunnerInTheDefaultPackage() {
        rewriteRun(
                //language=java
                java(
                        """
                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                public class RunCucumberTest {
                                }
                                """,
                        """
                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                // TODO Not migrated to a JUnit Platform `@Suite`, as it is in the default package and has no `features`
                                @RunWith(Cucumber.class)
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void emptyFeaturesAndGlueFallBackToThePackage() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                @CucumberOptions(features = {}, glue = {})
                                public class RunCucumberTest {
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.platform.suite.api.ConfigurationParameter;
                                import org.junit.platform.suite.api.IncludeEngines;
                                import org.junit.platform.suite.api.SelectClasspathResource;
                                import org.junit.platform.suite.api.Suite;

                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                @Suite
                                @IncludeEngines("cucumber")
                                @SelectClasspathResource("com/example")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example")
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void tagsArrayIsCombinedWithAnd() {
        rewriteRun(
                spec -> spec.parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(), "junit-4", "cucumber-junit-5.7.0")),
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                @CucumberOptions(tags = {"@a", "not @b"}, glue = "com.example.steps")
                                public class RunCucumberTest {
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.platform.suite.api.ConfigurationParameter;
                                import org.junit.platform.suite.api.IncludeEngines;
                                import org.junit.platform.suite.api.SelectClasspathResource;
                                import org.junit.platform.suite.api.Suite;

                                import static io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME;
                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                @Suite
                                @IncludeEngines("cucumber")
                                @SelectClasspathResource("com/example")
                                @ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "(@a) and (not @b)")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example.steps")
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void classLevelSetupBecomesSuiteLifecycle() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.AfterClass;
                                import org.junit.BeforeClass;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                public class RunCucumberTest {
                                    @BeforeClass
                                    public static void startServer() {
                                    }

                                    @AfterClass
                                    public static void stopServer() {
                                    }
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.platform.suite.api.*;

                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                @Suite
                                @IncludeEngines("cucumber")
                                @SelectClasspathResource("com/example")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example")
                                public class RunCucumberTest {
                                    @BeforeSuite
                                    public static void startServer() {
                                    }

                                    @AfterSuite
                                    public static void stopServer() {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void jupiterClassLevelSetupBecomesSuiteLifecycle() {
        rewriteRun(
                spec -> spec.parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "junit-4",
                                "cucumber-junit-7",
                                "junit-jupiter-api")),
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.jupiter.api.AfterAll;
                                import org.junit.jupiter.api.BeforeAll;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                public class RunCucumberTest {
                                    @BeforeAll
                                    static void startServer() {
                                    }

                                    @AfterAll
                                    static void stopServer() {
                                    }
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.platform.suite.api.*;

                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                @Suite
                                @IncludeEngines("cucumber")
                                @SelectClasspathResource("com/example")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example")
                                public class RunCucumberTest {
                                    @BeforeSuite
                                    static void startServer() {
                                    }

                                    @AfterSuite
                                    static void stopServer() {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void commentOnRunnerInheritingOptions() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.CucumberOptions;

                                @CucumberOptions(features = "classpath:features", glue = "com.example.steps")
                                public abstract class BaseRunner {
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                public class RunCucumberTest extends BaseRunner {
                                }
                                """,
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                // TODO Not migrated to a JUnit Platform `@Suite`, as it inherits `@CucumberOptions` from `BaseRunner`
                                @RunWith(Cucumber.class)
                                public class RunCucumberTest extends BaseRunner {
                                }
                                """
                )
        );
    }

    @Test
    void runnerExtendingAClassWithoutOptions() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                abstract class BaseRunner {
                                    protected static void setUpProxy() {
                                    }
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.BeforeClass;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                @CucumberOptions(features = "classpath:features", glue = "com.example.steps")
                                public class RunCucumberTest extends BaseRunner {
                                    @BeforeClass
                                    public static void setup() {
                                        setUpProxy();
                                    }
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.platform.suite.api.*;

                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                @Suite
                                @IncludeEngines("cucumber")
                                @SelectClasspathResource("features")
                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example.steps")
                                public class RunCucumberTest extends BaseRunner {
                                    @BeforeSuite
                                    public static void setup() {
                                        setUpProxy();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void commentOnRunnerInheritingClassLevelSetup() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import org.junit.BeforeClass;

                                public abstract class BaseRunner {
                                    @BeforeClass
                                    public static void startServer() {
                                    }
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                public class RunCucumberTest extends BaseRunner {
                                }
                                """,
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                // TODO Not migrated to a JUnit Platform `@Suite`, as it inherits class-level setup or teardown from `BaseRunner`
                                @RunWith(Cucumber.class)
                                public class RunCucumberTest extends BaseRunner {
                                }
                                """
                )
        );
    }

    @Test
    void commentOnRunnerInheritingClassRule() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import org.junit.ClassRule;
                                import org.junit.rules.TemporaryFolder;

                                public abstract class BaseRunner {
                                    @ClassRule
                                    public static TemporaryFolder folder = new TemporaryFolder();
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                public class RunCucumberTest extends BaseRunner {
                                }
                                """,
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                // TODO Not migrated to a JUnit Platform `@Suite`, as it inherits a class rule from `BaseRunner`
                                @RunWith(Cucumber.class)
                                public class RunCucumberTest extends BaseRunner {
                                }
                                """
                )
        );
    }

    @Test
    void commentOnRunnerSubclass() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runners.model.InitializationError;

                                public class GlueCucumber extends Cucumber {
                                    public GlueCucumber(Class<?> clazz) throws InitializationError {
                                        super(clazz);
                                    }
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                @RunWith(GlueCucumber.class)
                                @CucumberOptions(features = "classpath:features")
                                public class RunCucumberTest {
                                }
                                """,
                        """
                                package com.example;

                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                /*
                                 * TODO Not migrated to a JUnit Platform `@Suite`, as it runs with `GlueCucumber`.
                                 * Carry over what that adds to the Cucumber runner, as configuration parameters, hooks or a plugin,
                                 * then replace `@RunWith` and `@CucumberOptions` with a `@Suite`.
                                 */
                                @RunWith(GlueCucumber.class)
                                @CucumberOptions(features = "classpath:features")
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void commentOnCucumberApiRunnerSubclass() {
        rewriteRun(
                //language=java
                java(
                        """
                                package cucumber.api.junit;

                                import org.junit.runners.BlockJUnit4ClassRunner;
                                import org.junit.runners.model.InitializationError;

                                public class Cucumber extends BlockJUnit4ClassRunner {
                                    public Cucumber(Class<?> clazz) throws InitializationError {
                                        super(clazz);
                                    }
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import cucumber.api.junit.Cucumber;
                                import org.junit.runners.model.InitializationError;

                                public class GlueCucumber extends Cucumber {
                                    public GlueCucumber(Class<?> clazz) throws InitializationError {
                                        super(clazz);
                                    }
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import org.junit.runner.RunWith;

                                @RunWith(value = GlueCucumber.class)
                                public class RunCucumberTest {
                                }
                                """,
                        """
                                package com.example;

                                import org.junit.runner.RunWith;

                                /*
                                 * TODO Not migrated to a JUnit Platform `@Suite`, as it runs with `GlueCucumber`.
                                 * Carry over what that adds to the Cucumber runner, as configuration parameters, hooks or a plugin,
                                 * then replace `@RunWith` and `@CucumberOptions` with a `@Suite`.
                                 */
                                @RunWith(value = GlueCucumber.class)
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void cucumberApiRunnerIsLeftForThePackageRename() {
        rewriteRun(
                spec -> spec.parser(JavaParser.fromJavaVersion()
                        .classpathFromResources(new InMemoryExecutionContext(),
                                "junit-4",
                                "cucumber-junit-4",
                                "cucumber-core-4")),
                //language=java
                java(
                        """
                                package com.example;

                                import cucumber.api.junit.Cucumber;
                                import org.junit.runner.RunWith;

                                @RunWith(Cucumber.class)
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void commentOnRunnerSubclassWhenUpgradingFromCucumber4() {
        rewriteRun(
                spec -> spec
                        .parser(JavaParser.fromJavaVersion()
                                .classpathFromResources(new InMemoryExecutionContext(),
                                        "junit-4",
                                        "cucumber-junit-4",
                                        "cucumber-core-4"))
                        .recipeFromResources("org.openrewrite.cucumber.jvm.UpgradeCucumber7x"),
                //language=java
                java(
                        """
                                package com.example;

                                import cucumber.api.junit.Cucumber;
                                import org.junit.runners.model.InitializationError;

                                public class GlueCucumber extends Cucumber {
                                    public GlueCucumber(Class<?> clazz) throws InitializationError {
                                        super(clazz);
                                    }
                                }
                                """,
                        """
                                package com.example;

                                import io.cucumber.junit.Cucumber;
                                import org.junit.runners.model.InitializationError;

                                public class GlueCucumber extends Cucumber {
                                    public GlueCucumber(Class<?> clazz) throws InitializationError {
                                        super(clazz);
                                    }
                                }
                                """
                ),
                //language=java
                java(
                        """
                                package com.example;

                                import cucumber.api.CucumberOptions;
                                import org.junit.runner.RunWith;

                                @RunWith(GlueCucumber.class)
                                @CucumberOptions(features = "classpath:features")
                                public class RunCucumberTest {
                                }
                                """,
                        """
                                package com.example;

                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;

                                /*
                                 * TODO Not migrated to a JUnit Platform `@Suite`, as it runs with `GlueCucumber`.
                                 * Carry over what that adds to the Cucumber runner, as configuration parameters, hooks or a plugin,
                                 * then replace `@RunWith` and `@CucumberOptions` with a `@Suite`.
                                 */
                                @RunWith(GlueCucumber.class)
                                @CucumberOptions(features = "classpath:features")
                                public class RunCucumberTest {
                                }
                                """
                )
        );
    }

    @Test
    void otherRunnerIsLeftAlone() {
        rewriteRun(
                //language=java
                java(
                        """
                                package com.example;

                                import io.cucumber.junit.CucumberOptions;
                                import org.junit.runner.RunWith;
                                import org.junit.runners.JUnit4;

                                @RunWith(JUnit4.class)
                                @CucumberOptions(features = "classpath:features")
                                public class SomeTest {
                                }
                                """
                )
        );
    }

    @Test
    void swapsCucumberJUnitDependency() {
        rewriteRun(
                spec -> spec.recipeFromResources("org.openrewrite.cucumber.jvm.CucumberToJunitPlatformSuite"),
                mavenProject("project",
                        srcTestJava(
                                //language=java
                                java(
                                        """
                                                package com.example;

                                                import io.cucumber.junit.Cucumber;
                                                import org.junit.runner.RunWith;

                                                @RunWith(Cucumber.class)
                                                public class RunCucumberTest {
                                                }
                                                """,
                                        """
                                                package com.example;

                                                import org.junit.platform.suite.api.ConfigurationParameter;
                                                import org.junit.platform.suite.api.IncludeEngines;
                                                import org.junit.platform.suite.api.SelectClasspathResource;
                                                import org.junit.platform.suite.api.Suite;

                                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                                @Suite
                                                @IncludeEngines("cucumber")
                                                @SelectClasspathResource("com/example")
                                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example")
                                                public class RunCucumberTest {
                                                }
                                                """
                                )
                        ),
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <groupId>com.example</groupId>
                                            <artifactId>app</artifactId>
                                            <version>1.0.0</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit</artifactId>
                                                    <version>7.18.0</version>
                                                    <scope>test</scope>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """,
                                spec -> spec.after(actual -> """
                                        <project>
                                            <groupId>com.example</groupId>
                                            <artifactId>app</artifactId>
                                            <version>1.0.0</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit-platform-engine</artifactId>
                                                    <version>%s</version>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>org.junit.platform</groupId>
                                                    <artifactId>junit-platform-suite</artifactId>
                                                    <version>%s</version>
                                                    <scope>test</scope>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """.formatted(CucumberToJunitPlatformSuiteTest.cucumber7(actual), addedJUnitPlatformSuiteVersion(actual)))
                        )
                )
        );
    }

    @Test
    void keepsCucumberJUnitForARunnerThatIsNotMigrated() {
        rewriteRun(
                spec -> spec.recipeFromResources("org.openrewrite.cucumber.jvm.CucumberToJunitPlatformSuite"),
                mavenProject("project",
                        srcTestJava(
                                //language=java
                                java(
                                        """
                                                package com.example;

                                                import io.cucumber.junit.Cucumber;
                                                import io.cucumber.junit.CucumberOptions;
                                                import org.junit.runner.RunWith;

                                                @RunWith(Cucumber.class)
                                                @CucumberOptions(features = RunCucumberTest.FEATURES)
                                                public class RunCucumberTest {
                                                    static final String FEATURES = "classpath:features";
                                                }
                                                """,
                                        """
                                                package com.example;

                                                import io.cucumber.junit.Cucumber;
                                                import io.cucumber.junit.CucumberOptions;
                                                import org.junit.runner.RunWith;

                                                // TODO Not migrated to a JUnit Platform `@Suite`, as `features` is not a string literal
                                                @RunWith(Cucumber.class)
                                                @CucumberOptions(features = RunCucumberTest.FEATURES)
                                                public class RunCucumberTest {
                                                    static final String FEATURES = "classpath:features";
                                                }
                                                """
                                )
                        ),
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <groupId>com.example</groupId>
                                            <artifactId>app</artifactId>
                                            <version>1.0.0</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit</artifactId>
                                                    <version>7.18.0</version>
                                                    <scope>test</scope>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """,
                                spec -> spec.after(actual -> """
                                        <project>
                                            <groupId>com.example</groupId>
                                            <artifactId>app</artifactId>
                                            <version>1.0.0</version>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit</artifactId>
                                                    <version>%1$s</version>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit-platform-engine</artifactId>
                                                    <version>%1$s</version>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>org.junit.platform</groupId>
                                                    <artifactId>junit-platform-suite</artifactId>
                                                    <version>%2$s</version>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>org.junit.vintage</groupId>
                                                    <artifactId>junit-vintage-engine</artifactId>
                                                    <version>%3$s</version>
                                                    <scope>test</scope>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """.formatted(CucumberToJunitPlatformSuiteTest.cucumber7(actual), addedJUnitPlatformSuiteVersion(actual), addedJUnitVintageVersion(actual)))
                        )
                )
        );
    }

    private static final Pattern JUNIT_VINTAGE_VERSION =
            Pattern.compile("<artifactId>junit-vintage-engine</artifactId>\\s+<version>(5\\.\\d+[^<]*)</version>");

    static String addedJUnitVintageVersion(String actual) {
        Matcher matcher = JUNIT_VINTAGE_VERSION.matcher(actual);
        assertThat(matcher.find()).as("junit-vintage-engine added to %s", actual).isTrue();
        return matcher.group(1);
    }

    // `AddDependency` resolves `1.x` against Maven Central, so the version moves with each JUnit release;
    // read it back out of the migrated pom to keep asserting the whole document without pinning a release
    private static final Pattern JUNIT_PLATFORM_SUITE_VERSION =
            Pattern.compile("<artifactId>junit-platform-suite</artifactId>\\s+<version>(1\\.\\d+[^<]*)</version>");

    static String addedJUnitPlatformSuiteVersion(String actual) {
        Matcher matcher = JUNIT_PLATFORM_SUITE_VERSION.matcher(actual);
        assertThat(matcher.find()).as("junit-platform-suite added to %s", actual).isTrue();
        return matcher.group(1);
    }
}
