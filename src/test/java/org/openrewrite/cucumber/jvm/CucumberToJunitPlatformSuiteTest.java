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

import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openrewrite.DocumentExample;
import org.openrewrite.InMemoryExecutionContext;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.style.ImportLayoutStyle;
import org.openrewrite.style.NamedStyles;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.Tree.randomId;
import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.maven.Assertions.pomXml;
import static org.openrewrite.maven.Assertions.withLocalRepository;

class CucumberToJunitPlatformSuiteTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.cucumber.jvm.CucumberToJunitPlatformSuite");
    }

    @DocumentExample
    @Test
    void sharedVersionProperty() {
        rewriteRun(
                mavenProject("app",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <groupId>com.example</groupId>
                                            <artifactId>app</artifactId>
                                            <version>1.0.0</version>
                                            <properties>
                                                <cucumber.version>1.2.6</cucumber.version>
                                            </properties>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-java</artifactId>
                                                    <version>${cucumber.version}</version>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit</artifactId>
                                                    <version>${cucumber.version}</version>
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
                                            <properties>
                                                <cucumber.version>%1$s</cucumber.version>
                                            </properties>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-java</artifactId>
                                                    <version>${cucumber.version}</version>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit-platform-engine</artifactId>
                                                    <version>%1$s</version>
                                                    <scope>test</scope>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """.formatted(cucumber7(actual)))
                        )
                )
        );
    }

    @Test
    void parentManagesOnlyCucumberJUnit() {
        withLocalRepository(
                corporateParent(
                        //language=xml
                        """
                                <dependency>
                                    <groupId>io.cucumber</groupId>
                                    <artifactId>cucumber-junit</artifactId>
                                    <version>4.8.1</version>
                                </dependency>
                                """),
                () -> rewriteRun(
                        mavenProject("app",
                                //language=xml
                                pomXml(
                                        """
                                                <project>
                                                    <parent>
                                                        <groupId>com.example</groupId>
                                                        <artifactId>corporate-parent</artifactId>
                                                        <version>1.0.0</version>
                                                    </parent>
                                                    <artifactId>app</artifactId>
                                                    <dependencies>
                                                        <dependency>
                                                            <groupId>io.cucumber</groupId>
                                                            <artifactId>cucumber-java</artifactId>
                                                            <version>4.8.1</version>
                                                            <scope>test</scope>
                                                        </dependency>
                                                        <dependency>
                                                            <groupId>io.cucumber</groupId>
                                                            <artifactId>cucumber-junit</artifactId>
                                                            <scope>test</scope>
                                                        </dependency>
                                                    </dependencies>
                                                </project>
                                                """,
                                        spec -> spec.after(actual -> """
                                                <project>
                                                    <parent>
                                                        <groupId>com.example</groupId>
                                                        <artifactId>corporate-parent</artifactId>
                                                        <version>1.0.0</version>
                                                    </parent>
                                                    <artifactId>app</artifactId>
                                                    <dependencies>
                                                        <dependency>
                                                            <groupId>io.cucumber</groupId>
                                                            <artifactId>cucumber-java</artifactId>
                                                            <version>%1$s</version>
                                                            <scope>test</scope>
                                                        </dependency>
                                                        <dependency>
                                                            <groupId>io.cucumber</groupId>
                                                            <artifactId>cucumber-junit-platform-engine</artifactId>
                                                            <scope>test</scope>
                                                            <version>%1$s</version>
                                                        </dependency>
                                                    </dependencies>
                                                </project>
                                                """.formatted(cucumber7(actual)))
                                )
                        )
                )
        );
    }

    @Test
    void parentManagesTheFamily() {
        withLocalRepository(
                corporateParent(
                        //language=xml
                        """
                                <dependency>
                                    <groupId>io.cucumber</groupId>
                                    <artifactId>cucumber-java</artifactId>
                                    <version>7.18.0</version>
                                </dependency>
                                <dependency>
                                    <groupId>io.cucumber</groupId>
                                    <artifactId>cucumber-junit</artifactId>
                                    <version>7.18.0</version>
                                </dependency>
                                """),
                () -> rewriteRun(
                        mavenProject("app",
                                //language=xml
                                pomXml(
                                        """
                                                <project>
                                                    <parent>
                                                        <groupId>com.example</groupId>
                                                        <artifactId>corporate-parent</artifactId>
                                                        <version>1.0.0</version>
                                                    </parent>
                                                    <artifactId>app</artifactId>
                                                    <dependencies>
                                                        <dependency>
                                                            <groupId>io.cucumber</groupId>
                                                            <artifactId>cucumber-java</artifactId>
                                                            <scope>test</scope>
                                                        </dependency>
                                                        <dependency>
                                                            <groupId>io.cucumber</groupId>
                                                            <artifactId>cucumber-junit</artifactId>
                                                            <scope>test</scope>
                                                        </dependency>
                                                    </dependencies>
                                                </project>
                                                """,
                                        spec -> spec.after(actual -> """
                                                <project>
                                                    <parent>
                                                        <groupId>com.example</groupId>
                                                        <artifactId>corporate-parent</artifactId>
                                                        <version>1.0.0</version>
                                                    </parent>
                                                    <artifactId>app</artifactId>
                                                    <dependencies>
                                                        <dependency>
                                                            <groupId>io.cucumber</groupId>
                                                            <artifactId>cucumber-java</artifactId>
                                                            <scope>test</scope>
                                                            <version>%1$s</version>
                                                        </dependency>
                                                        <dependency>
                                                            <groupId>io.cucumber</groupId>
                                                            <artifactId>cucumber-junit-platform-engine</artifactId>
                                                            <scope>test</scope>
                                                            <version>%1$s</version>
                                                        </dependency>
                                                    </dependencies>
                                                </project>
                                                """.formatted(cucumber7(actual)))
                                )
                        )
                )
        );
    }

    @Test
    void managedByCucumberBom() {
        rewriteRun(
                mavenProject("app",
                        //language=xml
                        pomXml(
                                """
                                        <project>
                                            <groupId>com.example</groupId>
                                            <artifactId>app</artifactId>
                                            <version>1.0.0</version>
                                            <dependencyManagement>
                                                <dependencies>
                                                    <dependency>
                                                        <groupId>io.cucumber</groupId>
                                                        <artifactId>cucumber-bom</artifactId>
                                                        <version>7.18.0</version>
                                                        <type>pom</type>
                                                        <scope>import</scope>
                                                    </dependency>
                                                </dependencies>
                                            </dependencyManagement>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-java</artifactId>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit</artifactId>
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
                                            <dependencyManagement>
                                                <dependencies>
                                                    <dependency>
                                                        <groupId>io.cucumber</groupId>
                                                        <artifactId>cucumber-bom</artifactId>
                                                        <version>%s</version>
                                                        <type>pom</type>
                                                        <scope>import</scope>
                                                    </dependency>
                                                </dependencies>
                                            </dependencyManagement>
                                            <dependencies>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-java</artifactId>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit-platform-engine</artifactId>
                                                    <scope>test</scope>
                                                </dependency>
                                            </dependencies>
                                        </project>
                                        """.formatted(cucumber7(actual)))
                        )
                )
        );
    }

    @Test
    void upgradeFromCucumber4MigratesTheRunnerInTheSameRun() {
        rewriteRun(
                spec -> spec
                        .recipeFromResources("org.openrewrite.cucumber.jvm.UpgradeCucumber7x")
                        .parser(JavaParser.fromJavaVersion()
                                .classpathFromResources(new InMemoryExecutionContext(), "junit-4", "cucumber-junit-4.8.1")),
                mavenProject("app",
                        srcTestJava(
                                //language=java
                                java(
                                        """
                                                package com.example;

                                                import cucumber.api.junit.Cucumber;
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
                                                    <artifactId>cucumber-java</artifactId>
                                                    <version>4.8.1</version>
                                                    <scope>test</scope>
                                                </dependency>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit</artifactId>
                                                    <version>4.8.1</version>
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
                                                    <artifactId>cucumber-java</artifactId>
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
                                            </dependencies>
                                        </project>
                                        """.formatted(cucumber7(actual), CucumberRunWithToSuiteTest.addedJUnitPlatformSuiteVersion(actual)))
                        )
                )
        );
    }

    @Test
    void upgradeFromCucumber4MigratesARunnerExtendingAHelperClass() {
        rewriteRun(
                spec -> spec
                        .recipeFromResources("org.openrewrite.cucumber.jvm.UpgradeCucumber7x")
                        .parser(JavaParser.fromJavaVersion()
                                // Whether five imports fold into a star otherwise depends on whether the pom change has marked the classpath stale yet
                                .styles(List.of(new NamedStyles(randomId(), "NoStarImports", "No star imports", null, Set.of(),
                                        List.of(ImportLayoutStyle.builder()
                                                .classCountToUseStarImport(999)
                                                .nameCountToUseStarImport(999)
                                                .importAllOthers()
                                                .blankLine()
                                                .importStaticAllOthers()
                                                .build()))))
                                .classpathFromResources(new InMemoryExecutionContext(),
                                        "junit-4",
                                        "cucumber-junit-4.8.1",
                                        "cucumber-core-4.8.1")),
                mavenProject("app",
                        srcTestJava(
                                //language=java
                                java(
                                        """
                                                package com.example;

                                                abstract class AttackRunner {
                                                    protected static void setUpProxy() {
                                                    }
                                                }
                                                """
                                ),
                                //language=java
                                java(
                                        """
                                                package com.example;

                                                import cucumber.api.CucumberOptions;
                                                import cucumber.api.junit.Cucumber;
                                                import org.junit.BeforeClass;
                                                import org.junit.runner.RunWith;

                                                @RunWith(Cucumber.class)
                                                @CucumberOptions(features = "src/test/resources/features/SqlInjection.feature", glue = {"com.example.attacks"})
                                                public class SqlInjectionRunner extends AttackRunner {
                                                    @BeforeClass
                                                    public static void setup() {
                                                        setUpProxy();
                                                    }
                                                }
                                                """,
                                        """
                                                package com.example;

                                                import org.junit.platform.suite.api.BeforeSuite;
                                                import org.junit.platform.suite.api.ConfigurationParameter;
                                                import org.junit.platform.suite.api.IncludeEngines;
                                                import org.junit.platform.suite.api.SelectClasspathResource;
                                                import org.junit.platform.suite.api.Suite;

                                                import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;

                                                @Suite
                                                @IncludeEngines("cucumber")
                                                @SelectClasspathResource("features/SqlInjection.feature")
                                                @ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "com.example.attacks")
                                                public class SqlInjectionRunner extends AttackRunner {
                                                    @BeforeSuite
                                                    public static void setup() {
                                                        setUpProxy();
                                                    }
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
                                                    <artifactId>cucumber-java</artifactId>
                                                    <version>4.8.1</version>
                                                </dependency>
                                                <dependency>
                                                    <groupId>io.cucumber</groupId>
                                                    <artifactId>cucumber-junit</artifactId>
                                                    <version>4.8.1</version>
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
                                                    <artifactId>cucumber-java</artifactId>
                                                    <version>%1$s</version>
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
                                            </dependencies>
                                        </project>
                                        """.formatted(cucumber7(actual), CucumberRunWithToSuiteTest.addedJUnitPlatformSuiteVersion(actual)))
                        )
                )
        );
    }

    @Test
    void upgradeFromCucumber4KeepsCucumberJUnitForARunnerThatIsNotMigrated() {
        rewriteRun(
                spec -> spec
                        .recipeFromResources("org.openrewrite.cucumber.jvm.UpgradeCucumber7x")
                        .parser(JavaParser.fromJavaVersion()
                                .classpathFromResources(new InMemoryExecutionContext(),
                                        "junit-4",
                                        "cucumber-junit-4.8.1",
                                        "cucumber-core-4.8.1")),
                mavenProject("app",
                        srcTestJava(
                                //language=java
                                java(
                                        """
                                                package com.example;

                                                import cucumber.api.CucumberOptions;
                                                import cucumber.api.junit.Cucumber;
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
                                                    <version>4.8.1</version>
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
                                        """.formatted(cucumber7(actual), CucumberRunWithToSuiteTest.addedJUnitPlatformSuiteVersion(actual),
                                        CucumberRunWithToSuiteTest.addedJUnitVintageVersion(actual)))
                        )
                )
        );
    }

    // A parent that is not among the sources, as in a corporate parent resolved from a repository, which the
    // recipe can neither see the sources of nor change. The local repository needs no context of the test's own, so
    // the test keeps the default one, which loads the Maven settings and resolves Cucumber through the mirror they
    // name, if any, as the other tests do
    private static String corporateParent(String managedDependencies) {
        //language=xml
        return """
                <project>
                    <groupId>com.example</groupId>
                    <artifactId>corporate-parent</artifactId>
                    <version>1.0.0</version>
                    <packaging>pom</packaging>
                    <dependencyManagement>
                        <dependencies>
                            %s
                        </dependencies>
                    </dependencyManagement>
                </project>
                """.formatted(managedDependencies);
    }

    // The family moves to whichever 7.x is the latest on Maven Central; read it back out of the migrated pom to keep
    // asserting the whole document without pinning a release
    private static final Pattern CUCUMBER_7_VERSION = Pattern.compile(">(7\\.\\d+\\.\\d+)<");

    static String cucumber7(String actual) {
        Matcher matcher = CUCUMBER_7_VERSION.matcher(actual);
        assertThat(matcher.find()).as("Cucumber 7.x version in %s", actual).isTrue();
        String version = matcher.group(1);
        return assertThat(version).as("moved off the original 7.18.0").isNotEqualTo("7.18.0").actual();
    }
}
