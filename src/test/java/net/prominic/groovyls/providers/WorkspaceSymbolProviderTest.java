////////////////////////////////////////////////////////////////////////////////
// Copyright 2022 Prominic.NET, Inc.
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
// http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License
//
// Author: Prominic.NET, Inc.
// No warranty of merchantability or fitness of any kind.
// Use this software at your own risk.
////////////////////////////////////////////////////////////////////////////////
package net.prominic.groovyls.providers;

import java.net.URI;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.SourceUnit;
import org.eclipse.lsp4j.SymbolInformation;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import net.prominic.groovyls.compiler.ast.ASTNodeVisitor;

class WorkspaceSymbolProviderTest {

  private CompilerConfiguration config;
  private ASTNodeVisitor visitor;
  private WorkspaceSymbolProvider provider;

  @BeforeEach
  void setUp() {
    config = new CompilerConfiguration();
    visitor = new ASTNodeVisitor();
    provider = new WorkspaceSymbolProvider(visitor);
  }

  /**
   * Test with null AST - should return empty list
   */
  @Test
  void testProvideWorkspaceSymbolsWithNullAST() throws ExecutionException, InterruptedException {
    WorkspaceSymbolProvider nullProvider = new WorkspaceSymbolProvider(null);
    CompletableFuture<List<? extends SymbolInformation>> result =
      nullProvider.provideWorkspaceSymbols("test");

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertNotNull(symbols);
    Assertions.assertTrue(symbols.isEmpty());
  }

  /**
   * Test with empty query - should return all symbols
   */
  @Test
  void testProvideWorkspaceSymbolsWithEmptyQuery() throws ExecutionException, InterruptedException {
    String code = "class TestClass { void testMethod() {} }";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);
    visitor.visitSourceUnit(sourceUnit);

    CompletableFuture<List<? extends SymbolInformation>> result =
      provider.provideWorkspaceSymbols("");

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertNotNull(symbols);
    Assertions.assertFalse(symbols.isEmpty());
  }

  /**
   * Test finding ClassNode with different query patterns (exact, partial, case insensitive)
   */
  @ParameterizedTest
  @ValueSource(strings = {"MyTestClass", "test", "MYTESTCLASS"})
  void testProvideWorkspaceSymbolsFindClass(String query)
      throws ExecutionException, InterruptedException {
    String code = "class MyTestClass { }";
    SourceUnit sourceUnit = createSourceUnit("MyTestClass.groovy", code);
    visitor.visitSourceUnit(sourceUnit);

    CompletableFuture<List<? extends SymbolInformation>> result =
      provider.provideWorkspaceSymbols(query);

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertFalse(symbols.isEmpty(),
      "Should find symbols for query: " + query);
  }

  private static Stream<Arguments> provideMemberSymbolTestCases() {
    return Stream.of(
      Arguments.of("class TestClass { void myTestMethod() {} }", "myTestMethod", "myTestMethod"),
      Arguments.of("class TestClass { private String myField }", "myField", "myField"),
      Arguments.of("class TestClass { String myProperty }", "myProperty", "myProperty")
    );
  }

  /**
   * Test finding different member types (methods, fields, properties)
   */
  @ParameterizedTest
  @MethodSource("provideMemberSymbolTestCases")
  void testProvideWorkspaceSymbolsFindMembers(String code, String query, String expectedSymbol)
      throws ExecutionException, InterruptedException {
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);
    visitor.visitSourceUnit(sourceUnit);

    CompletableFuture<List<? extends SymbolInformation>> result =
      provider.provideWorkspaceSymbols(query);

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertTrue(symbols.stream()
      .anyMatch(s -> s.getName().contains(expectedSymbol)),
      "Should find symbol: " + expectedSymbol);
  }

  /**
   * Test with query that doesn't match any symbol
   */
  @Test
  void testProvideWorkspaceSymbolsNoMatches() throws ExecutionException, InterruptedException {
    String code = "class TestClass { void testMethod() {} }";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);
    visitor.visitSourceUnit(sourceUnit);

    CompletableFuture<List<? extends SymbolInformation>> result =
      provider.provideWorkspaceSymbols("NonExistentSymbol");

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertTrue(symbols.isEmpty());
  }

  private static Stream<Arguments> provideComplexClassTestCases() {
    return Stream.of(
      Arguments.of(
        """
        class FirstClass {
            void firstMethod() {}
            String firstField
        }
        class SecondClass {
            void secondMethod() {}
        }
        """,
        "first",
        2
      ),
      Arguments.of(
        """
        class ComplexClass {
            private String field1
            public int field2

            void method1() {}
            String method2() { return null }

            String property1
        }
        """,
        "ComplexClass",
        1
      ),
      Arguments.of(
        """
        class TestClass {
            void testMethod1() {}
            void testMethod2() {}
            void anotherMethod() {}
        }
        """,
        "testMethod",
        2
      )
    );
  }

  /**
   * Test with complex classes containing multiple symbols
   */
  @ParameterizedTest
  @MethodSource("provideComplexClassTestCases")
  void testProvideWorkspaceSymbolsComplexClasses(String code, String query, int minExpectedSymbols)
      throws ExecutionException, InterruptedException {
    SourceUnit sourceUnit = createSourceUnit("Test.groovy", code);
    visitor.visitSourceUnit(sourceUnit);

    CompletableFuture<List<? extends SymbolInformation>> result =
      provider.provideWorkspaceSymbols(query);

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertTrue(symbols.size() >= minExpectedSymbols,
      "Expected at least " + minExpectedSymbols + " symbols, found: " + symbols.size());
  }

  /**
   * Test with inner class
   */
  @Test
  void testProvideWorkspaceSymbolsInnerClass() throws ExecutionException, InterruptedException {
    String code = """
            class OuterClass {
                class InnerClass {
                    void innerMethod() {}
                }
            }
            """;
    SourceUnit sourceUnit = createSourceUnit("OuterClass.groovy", code);
    visitor.visitSourceUnit(sourceUnit);

    CompletableFuture<List<? extends SymbolInformation>> result =
      provider.provideWorkspaceSymbols("Inner");

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertFalse(symbols.isEmpty());
  }

  /**
   * Test with special characters in query
   */
  @Test
  void testProvideWorkspaceSymbolsSpecialCharacters() throws ExecutionException, InterruptedException {
    String code = "class Test_Class { void test_method() {} }";
    SourceUnit sourceUnit = createSourceUnit("Test.groovy", code);
    visitor.visitSourceUnit(sourceUnit);

    CompletableFuture<List<? extends SymbolInformation>> result =
      provider.provideWorkspaceSymbols("test_");

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertFalse(symbols.isEmpty());
  }

  /**
   * Test with constructor
   */
  @Test
  void testProvideWorkspaceSymbolsConstructor() throws ExecutionException, InterruptedException {
    String code = """
            class TestClass {
                TestClass() {}
                TestClass(String param) {}
            }
            """;
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);
    visitor.visitSourceUnit(sourceUnit);

    CompletableFuture<List<? extends SymbolInformation>> result =
      provider.provideWorkspaceSymbols("TestClass");

    List<? extends SymbolInformation> symbols = result.get();
    Assertions.assertFalse(symbols.isEmpty());
  }

  /**
   * Helper method to create and compile SourceUnit
   */
  private SourceUnit createSourceUnit(String fileName, String code) {
    URI uri = URI.create("file:///" + fileName);
    org.codehaus.groovy.control.CompilationUnit unit =
      new org.codehaus.groovy.control.CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();
    return sourceUnit;
  }
}
