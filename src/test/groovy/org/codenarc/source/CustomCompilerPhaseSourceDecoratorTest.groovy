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
package org.codenarc.source

import org.codehaus.groovy.ast.ModuleNode
import org.codehaus.groovy.control.ClassNodeResolver
import org.codehaus.groovy.control.CompilationUnit
import org.codehaus.groovy.control.Phases
import org.codenarc.test.AbstractTestCase
import org.codenarc.test.TestUtil
import org.junit.jupiter.api.Test

import java.util.concurrent.ConcurrentHashMap

/**
 * Tests for CustomCompilerPhaseSourceDecorator
 */
class CustomCompilerPhaseSourceDecoratorTest extends AbstractTestCase {

    private static final PHASES_CAUSING_OUTPUT = [
        Phases.OUTPUT,
        Phases.FINALIZATION,
        Phases.ALL
    ]

    @Test
    void EnsuresCompilerPhaseBeforeClassOutputToDisk() {
        def source = new SourceString('class MyClass {}')

        PHASES_CAUSING_OUTPUT.each { int phase ->
            TestUtil.shouldFail(AssertionError) {
                new CustomCompilerPhaseSourceDecorator(source, phase)
            }
        }
    }

    @Test
    void OverridesReturnedAST() {
        def source = new SourceString('class SomeThrowable extends Throwable {}')
        def decoratedSource = new CustomCompilerPhaseSourceDecorator(source, Phases.SEMANTIC_ANALYSIS)
        log(decoratedSource)
        assert decoratedSource.ast != source.ast
        assert interfacesOfSuperclassIn(source.ast).isEmpty()
        assert interfacesOfSuperclassIn(decoratedSource.ast) == [Serializable.name]
    }

    @Test
    void CompilationError_ReferencesClassNotOnClasspath() {
        def source = new SourceString('class MyClass extends SomeOtherClass {}')
        def decoratedSource = new CustomCompilerPhaseSourceDecorator(source, Phases.SEMANTIC_ANALYSIS)
        log(decoratedSource)
        assert decoratedSource.ast == null
    }

    @Test
    void ClassNodeResolver_DefaultsToNull() {
        def decoratedSource = new CustomCompilerPhaseSourceDecorator(new SourceString('class MyClass {}'), Phases.SEMANTIC_ANALYSIS)
        assert decoratedSource.classNodeResolver == null
        assert decoratedSource.ast
    }

    @Test
    void NotFoundCachingClassNodeResolver_LooksUpAClassNotOnTheClasspathOnceForAllSources() {
        Set<String> classesNotFound = ConcurrentHashMap.newKeySet()
        def resolver1 = new LookupRecordingResolver(classesNotFound)
        def source1 = new CustomCompilerPhaseSourceDecorator(
            new SourceString('class One extends SomeOtherClass {}'), Phases.SEMANTIC_ANALYSIS, resolver1)
        assert source1.ast == null
        def notFoundByFirst = resolver1.lookups.findAll { it.endsWith('SomeOtherClass') }
        assert notFoundByFirst
        assert classesNotFound.containsAll(notFoundByFirst)

        def resolver2 = new LookupRecordingResolver(classesNotFound)
        def source2 = new CustomCompilerPhaseSourceDecorator(
            new SourceString('class Two extends SomeOtherClass {}'), Phases.SEMANTIC_ANALYSIS, resolver2)
        assert source2.ast == null
        assert resolver2.lookups.disjoint(notFoundByFirst)
    }

    @Test
    void NotFoundCachingClassNodeResolver_DoesNotShareTheClassesFound() {
        Set<String> classesNotFound = ConcurrentHashMap.newKeySet()
        def resolver1 = new NotFoundCachingClassNodeResolver(classesNotFound)
        def source1 = new CustomCompilerPhaseSourceDecorator(
            new SourceString('class SomeThrowable extends Throwable {}'), Phases.SEMANTIC_ANALYSIS, resolver1)
        assert interfacesOfSuperclassIn(source1.ast) == [Serializable.name]
        assert resolver1.getFromClassCache(Throwable.name)
        assert !classesNotFound.contains(Throwable.name)

        def resolver2 = new LookupRecordingResolver(classesNotFound)
        def source2 = new CustomCompilerPhaseSourceDecorator(
            new SourceString('class OtherThrowable extends Throwable {}'), Phases.SEMANTIC_ANALYSIS, resolver2)
        assert interfacesOfSuperclassIn(source2.ast) == [Serializable.name]
        assert resolver2.lookups.contains(Throwable.name)
    }

    private List<String> interfacesOfSuperclassIn(ModuleNode ast) {
        assert ast.classes.size() == 1
        ast.classes.first().superClass.allInterfaces*.name
    }
    private static class LookupRecordingResolver extends NotFoundCachingClassNodeResolver {
        final List<String> lookups = Collections.synchronizedList([])

        LookupRecordingResolver(Set<String> classesNotFound) {
            super(classesNotFound)
        }

        @Override
        ClassNodeResolver.LookupResult findClassNode(String name, CompilationUnit compilationUnit) {
            lookups << name
            super.findClassNode(name, compilationUnit)
        }
    }
}
