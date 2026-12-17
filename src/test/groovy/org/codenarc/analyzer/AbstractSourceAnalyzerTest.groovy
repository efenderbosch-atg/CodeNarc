/*
 * Copyright 2013 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.codenarc.analyzer

import org.codehaus.groovy.control.Phases
import org.codenarc.rule.MockRule
import org.codenarc.rule.Rule
import org.codenarc.ruleset.ListRuleSet
import org.codenarc.source.NotFoundCachingClassNodeResolver
import org.codenarc.source.SourceCode
import org.codenarc.test.AbstractTestCase
import org.junit.jupiter.api.Test

/**
 * Tests for AbstractSourceAnalyzer
 */
class AbstractSourceAnalyzerTest extends AbstractTestCase {

    private AbstractSourceAnalyzer analyzer = new StringSourceAnalyzer('class MyClass {}')

    @Test
    void testProvidesRulesWithSourceCodeOfRequiredAstCompilationPhase() {
        def results = analyzer.analyze(new ListRuleSet([
            astCompilerPhaseAssertingRule(Phases.CONVERSION),
            astCompilerPhaseAssertingRule(Phases.SEMANTIC_ANALYSIS),
            astCompilerPhaseAssertingRule(Phases.CANONICALIZATION)
        ]))
        assert results.violations.isEmpty()
    }

    @Test
    void testSourcesOfALaterCompilerPhaseShareTheAnalyzersClassesNotFound() {
        List resolvers = []
        def rule = new MockRule(
            compilerPhase: Phases.SEMANTIC_ANALYSIS,
            applyTo: { SourceCode source ->
                resolvers << source.classNodeResolver
                []
            }
        )
        def ruleSet = new ListRuleSet([rule])
        analyzer.analyze(ruleSet)
        analyzer.analyze(ruleSet)
        new StringSourceAnalyzer('class Other {}').analyze(ruleSet)

        assert resolvers.size() == 3
        assert resolvers.every { it instanceof NotFoundCachingClassNodeResolver }
        assert resolvers.unique(false) { System.identityHashCode(it) }.size() == 3     // one for each compilation
        assert resolvers[1].classesNotFound.is(resolvers[0].classesNotFound)        // the same analyzer
        assert !resolvers[2].classesNotFound.is(resolvers[0].classesNotFound)       // another analyzer
    }

    private Rule astCompilerPhaseAssertingRule(int compilerPhase) {
        return new MockRule(
            compilerPhase: compilerPhase,
            applyTo: { SourceCode source ->
                assert source.astCompilerPhase == compilerPhase
                []
            }
        )
    }
}
