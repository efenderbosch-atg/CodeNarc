/*
 * Copyright 2026 the original author or authors.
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

import org.codehaus.groovy.ast.ClassNode
import org.codehaus.groovy.control.ClassNodeResolver

/**
 * A ClassNodeResolver that shares, with other resolvers, the names of the classes that it did not find on the
 * classpath.
 * <p/>
 * Each CompilationUnit gets its own ClassNodeResolver, so the classes that a source file refers to are looked up
 * again for every source file. To resolve a simple class name, the compiler also tries it in each default import
 * package, such as java.lang.Foo, java.util.Foo and groovy.lang.Foo, and most of those lookups fail. Sharing the
 * names that were not found means that each of those lookups fails once, not once for each source file.
 * <p/>
 * The classes that were found are cached by this resolver only, as ClassNodeResolver does. A class found on the
 * classpath refers to the CompilationUnit that loaded it, so sharing it would keep the AST of that source file in
 * memory for as long as the cache.
 * <p/>
 * Create one resolver for each CompilationUnit. The set of names may be shared across threads, so it must be
 * thread-safe. The names assume that the classpath does not change while the set is in use.
 */
class NotFoundCachingClassNodeResolver extends ClassNodeResolver {

    /** The names of the classes not found on the classpath, shared with other resolvers */
    final Set<String> classesNotFound

    NotFoundCachingClassNodeResolver(Set<String> classesNotFound) {
        assert classesNotFound != null
        this.classesNotFound = classesNotFound
    }

    @Override
    void cacheClass(String name, ClassNode res) {
        if (res.is(NO_CLASS)) {
            classesNotFound.add(name)
        }
        super.cacheClass(name, res)
    }

    @Override
    ClassNode getFromClassCache(String name) {
        classesNotFound.contains(name) ? NO_CLASS : super.getFromClassCache(name)
    }
}
