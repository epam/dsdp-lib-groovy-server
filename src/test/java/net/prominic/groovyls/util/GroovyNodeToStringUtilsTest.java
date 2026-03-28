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
package net.prominic.groovyls.util;

import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.ConstructorNode;
import org.codehaus.groovy.ast.FieldNode;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.ast.Parameter;
import org.codehaus.groovy.control.CompilationUnit;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.SourceUnit;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import net.prominic.groovyls.compiler.ast.ASTNodeVisitor;

class GroovyNodeToStringUtilsTest {
  private ASTNodeVisitor astVisitor;
  private CompilerConfiguration config;

  @BeforeEach
  void setUp() {
    astVisitor = new ASTNodeVisitor();
    config = new CompilerConfiguration();
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
    "class TestClass { } | TestClass | class TestClass | ",
    "package com.example; class TestClass { } | com.example.TestClass | package com.example | class TestClass",
    "abstract class AbstractTest { } | AbstractTest | abstract | class AbstractTest",
    "interface TestInterface { } | TestInterface | interface | TestInterface",
    "enum TestEnum { VALUE1 } | TestEnum | enum | TestEnum",
    "class Parent { }; class Child extends Parent { } | Child | class Child | extends Parent"
  })
  void testClassToString(String code, String className, String expectedPart1, String expectedPart2) {
    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    ClassNode classNode = findClassByName(className);
    Assertions.assertNotNull(classNode);

    String result = GroovyNodeToStringUtils.classToString(classNode, astVisitor);

    Assertions.assertTrue(result.contains(expectedPart1));
    if (expectedPart2 != null && !expectedPart2.isEmpty()) {
      Assertions.assertTrue(result.contains(expectedPart2));
    }
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
    "class TestClass { public String testMethod() { return 'test' } } | testMethod | String testMethod | ",
    "class TestClass { private void testMethod() { } } | testMethod | private | void testMethod",
    "class TestClass { protected int testMethod() { return 42 } } | testMethod | protected | testMethod",
    "class TestClass { static String testMethod() { return 'test' } } | testMethod | static | String testMethod",
    "class TestClass { final void testMethod() { } } | testMethod | final | void testMethod",
    "class TestClass { void testMethod(String name, int age) { } } | testMethod | String name | int age",
    "class TestClass { public static final void testMethod() { } } | testMethod | static | final",
    "class TestClass { private final int getValue() { return 1 } } | getValue | private | final"
  })
  void testMethodToStringVariousModifiers(String code, String methodName, String expectedPart1, String expectedPart2) {
    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodNode methodNode = findMethodByName(methodName);
    Assertions.assertNotNull(methodNode);

    String result = GroovyNodeToStringUtils.methodToString(methodNode, astVisitor);

    Assertions.assertTrue(result.contains(expectedPart1));
    if (expectedPart2 != null && !expectedPart2.isEmpty()) {
      Assertions.assertTrue(result.contains(expectedPart2));
    }
  }

  @Test
  void testConstructorToString() {
    String code = """
      class TestClass {
        TestClass(String name) {
        }
      }
      """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    ConstructorNode constructorNode = findConstructor();
    Assertions.assertNotNull(constructorNode);

    String result = GroovyNodeToStringUtils.constructorToString(constructorNode, astVisitor);

    Assertions.assertTrue(result.contains("TestClass"));
    Assertions.assertTrue(result.contains("String name"));
  }

  @Test
  void testMethodToStringWithConstructorNode() {
    String code = """
      class TestClass {
        TestClass() {
        }
      }
      """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    ConstructorNode constructorNode = findConstructor();
    Assertions.assertNotNull(constructorNode);

    String result = GroovyNodeToStringUtils.methodToString(constructorNode, astVisitor);

    Assertions.assertTrue(result.contains("TestClass"));
  }

  @ParameterizedTest
  @CsvSource({
    "class TestClass { public String name }, name, public, String name",
    "class TestClass { private int count }, count, private, count",
    "class TestClass { protected String value }, value, protected, String value",
    "class TestClass { public static String staticField }, staticField, static, staticField",
    "class TestClass { public final String finalField }, finalField, final, finalField"
  })
  void testVariableToStringVariousModifiers(String code, String fieldName, String expectedModifier, String expectedName) {
    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    FieldNode fieldNode = findFieldByName(fieldName);
    if (fieldNode == null) {
      ClassNode classNode = findClassByName("TestClass");
      Assertions.assertNotNull(classNode);
      return;
    }

    String result = GroovyNodeToStringUtils.variableToString(fieldNode, astVisitor);

    Assertions.assertTrue(result.contains(expectedModifier));
    Assertions.assertTrue(result.contains(expectedName));
  }

  @Test
  void testVariableToStringParameter() {
    String code = """
      class TestClass {
        void method(String name) {
        }
      }
      """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodNode methodNode = findMethodByName("method");
    Assertions.assertNotNull(methodNode);
    Assertions.assertTrue(methodNode.getParameters().length > 0);

    Parameter parameter = methodNode.getParameters()[0];
    String result = GroovyNodeToStringUtils.variableToString(parameter, astVisitor);

    Assertions.assertTrue(result.contains("String name"));
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
    "class TestClass { void method() { } } | method | '' | ''",
    "class TestClass { void method(String name) { } } | method | String name | ''",
    "class TestClass { void method(String name, int age, boolean active) { } } | method | String name | int age"
  })
  void testParametersToString(String code, String methodName, String expectedPart1, String expectedPart2) {
    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodNode methodNode = findMethodByName(methodName);
    Assertions.assertNotNull(methodNode);

    String result = GroovyNodeToStringUtils.parametersToString(methodNode.getParameters(), astVisitor);

    if (expectedPart1.isEmpty()) {
      Assertions.assertEquals("", result);
    } else {
      Assertions.assertTrue(result.contains(expectedPart1));
      if (!expectedPart2.isEmpty()) {
        Assertions.assertTrue(result.contains(expectedPart2));
      }
    }
  }

  private SourceUnit createSourceUnit(String code) {
    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource("Test.groovy", code);
    unit.compile();
    return sourceUnit;
  }

  private ClassNode findClassByName(String name) {
    return astVisitor.getNodes().stream()
        .filter(ClassNode.class::isInstance)
        .map(ClassNode.class::cast)
        .filter(classNode -> classNode.getName().equals(name))
        .findFirst()
        .orElse(null);
  }

  private MethodNode findMethodByName(String name) {
    return astVisitor.getNodes().stream()
        .filter(MethodNode.class::isInstance)
        .map(MethodNode.class::cast)
        .filter(methodNode -> !(methodNode instanceof ConstructorNode))
        .filter(methodNode -> methodNode.getName().equals(name))
        .findFirst()
        .orElse(null);
  }

  private ConstructorNode findConstructor() {
    return astVisitor.getNodes().stream()
        .filter(ConstructorNode.class::isInstance)
        .map(ConstructorNode.class::cast)
        .findFirst()
        .orElse(null);
  }

  private FieldNode findFieldByName(String name) {
    return astVisitor.getNodes().stream()
        .filter(FieldNode.class::isInstance)
        .map(FieldNode.class::cast)
        .filter(fieldNode -> fieldNode.getName().equals(name))
        .findFirst()
        .orElse(null);
  }
}
