package net.prominic.groovyls.compiler.util;

import net.prominic.groovyls.compiler.ast.ASTNodeVisitor;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.ast.expr.MethodCall;
import org.codehaus.groovy.ast.expr.MethodCallExpression;
import org.codehaus.groovy.control.CompilationUnit;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.SourceUnit;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class GroovyASTUtilsTest {
  private ASTNodeVisitor astVisitor;
  private CompilerConfiguration config;

  @BeforeEach
  void setUp() {
    astVisitor = new ASTNodeVisitor();
    config = new CompilerConfiguration();
  }

  @Test
  void testGetMethodFromCallExpressionExactTypeMatch() {
    String code = """
            class Test {
              void method(String arg) {}
              void method(Integer arg) {}
              void test() {
                method('hello')
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCall methodCall = findMethodCall();
    Assertions.assertNotNull(methodCall);

    MethodNode result = GroovyASTUtils.getMethodFromCallExpression(methodCall, astVisitor, 0);

    Assertions.assertNotNull(result);
    Assertions.assertTrue(result.getParameters().length > 0);
    Assertions.assertEquals("java.lang.String", result.getParameters()[0].getType().getName());
  }

  @Test
  void testGetMethodFromCallExpressionNoArguments() {
    String code = """
            class Test {
              void method() {}
              void method(String arg) {}
              void test() {
                method()
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCall methodCall = findMethodCall();
    Assertions.assertNotNull(methodCall);

    MethodNode result = GroovyASTUtils.getMethodFromCallExpression(methodCall, astVisitor, 0);

    Assertions.assertNotNull(result);
    Assertions.assertTrue(result.getParameters().length <= 1);
  }

  @Test
  void testGetMethodFromCallExpressionMultipleArguments() {
    String code = """
            class Test {
              void method(String s, Integer i) {}
              void method(Object o1, Object o2) {}
              void test() {
                method('test', 42)
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCall methodCall = findMethodCall();
    Assertions.assertNotNull(methodCall);

    MethodNode result = GroovyASTUtils.getMethodFromCallExpression(methodCall, astVisitor, 0);

    Assertions.assertNotNull(result);
    Assertions.assertTrue(result.getParameters().length >= 2);
    Assertions.assertTrue(
      result.getParameters()[0].getType().getName().contains("String") ||
        result.getParameters()[0].getType().getName().contains("Object")
    );
  }

  @Test
  void testGetMethodFromCallExpressionWrongNumberOfArgs() {
    String code = """
            class Test {
              void method(String s) {}
              void method(String s, Integer i) {}
              void test() {
                method('test', 42)
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCall methodCall = findMethodCall();
    Assertions.assertNotNull(methodCall);

    MethodNode result = GroovyASTUtils.getMethodFromCallExpression(methodCall, astVisitor, 0);

    Assertions.assertNotNull(result);
    Assertions.assertEquals(2, result.getParameters().length);
  }

  @Test
  void testGetMethodFromCallExpressionArgIndexBeyondActualArgs() {
    String code = """
            class Test {
              void method(String s) {}
              void method(String s, String s2, String s3) {}
              void test() {
                method('test')
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCall methodCall = findMethodCall();
    Assertions.assertNotNull(methodCall);

    MethodNode result = GroovyASTUtils.getMethodFromCallExpression(methodCall, astVisitor, 2);

    Assertions.assertNotNull(result);
  }

  @Test
  void testGetMethodFromCallExpressionThreeArguments() {
    String code = """
            class Test {
              void method(String s, Integer i, Boolean b) {}
              void method(Object o1, Object o2, Object o3) {}
              void test() {
                method('test', 42, true)
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCall methodCall = findMethodCall();
    Assertions.assertNotNull(methodCall);

    MethodNode result = GroovyASTUtils.getMethodFromCallExpression(methodCall, astVisitor, 0);

    Assertions.assertNotNull(result);
    Assertions.assertEquals(3, result.getParameters().length);
  }

  @Test
  void testGetMethodFromCallExpressionNullArgument() {
    String code = """
            class Test {
              void method(String s) {}
              void method(Integer i) {}
              void test() {
                method(null)
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCall methodCall = findMethodCall();
    Assertions.assertNotNull(methodCall);

    MethodNode result = GroovyASTUtils.getMethodFromCallExpression(methodCall, astVisitor, 0);

    Assertions.assertNotNull(result);
  }

  private static Stream<String> provideCodeSamplesForASTVisit() {
    return Stream.of(
      """
      class TestClass {
        void method() {
          TestClass tc = new TestClass()
        }
      }
      """,
      """
      class Test {
        void method() {
          String name = 'test'
          println(name)
        }
      }
      """,
      """
      class Test {
        void method() {
          String s = 'test'
          Integer i = 42
          Boolean b = true
        }
      }
      """
    );
  }

  @ParameterizedTest
  @MethodSource("provideCodeSamplesForASTVisit")
  void testASTVisitProducesNodes(String code) {
    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    Assertions.assertFalse(astVisitor.getNodes().isEmpty());
  }

  private static Stream<String> provideTypeMatchingTestCases() {
    return Stream.of(
      """
      class Test {
        void method(Object arg) {}
        void method(Number arg) {}
        void test() {
          method(123)
        }
      }
      """,
      """
      class Test {
        void method(String s) {}
        void method(Integer i) {}
        void test() {
          method(123)
        }
      }
      """,
      """
      class Test {
        void method(CharSequence cs) {}
        void method(Object obj) {}
        void test() {
          method("string")
        }
      }
      """
    );
  }

  @ParameterizedTest
  @MethodSource("provideTypeMatchingTestCases")
  void testGetMethodFromCallExpressionTypeMatching(String code) {
    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCall methodCall = findMethodCall();
    Assertions.assertNotNull(methodCall);

    MethodNode result = GroovyASTUtils.getMethodFromCallExpression(methodCall, astVisitor, 0);

    Assertions.assertNotNull(result);
    Assertions.assertTrue(result.getParameters().length > 0);
  }

  @Test
  void testGetDefinitionNullNode() {
    org.codehaus.groovy.ast.ASTNode result = GroovyASTUtils.getDefinition(null, true, astVisitor);
    Assertions.assertNull(result);
  }

  @Test
  void testGetEnclosingNodeOfType() {
    String code = """
            class Test {
              void method() {
                String s = 'test'
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    Assertions.assertFalse(astVisitor.getClassNodes().isEmpty());
  }

  @Test
  void testGetReferences() {
    String code = """
            class Test {
              String name = 'test'
              void method() {
                println name
                String x = name
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    org.codehaus.groovy.ast.ASTNode firstNode = astVisitor.getNodes().stream()
        .filter(node -> node instanceof org.codehaus.groovy.ast.expr.VariableExpression)
        .findFirst()
        .orElse(null);

    Assertions.assertNotNull(firstNode);
    java.util.List<org.codehaus.groovy.ast.ASTNode> references =
        GroovyASTUtils.getReferences(firstNode, astVisitor);
    Assertions.assertNotNull(references);
  }

  @Test
  void testGetTypeOfMethodCall() {
    String code = """
            class Test {
              String getName() { return 'test' }
              void method() {
                String result = getName()
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    MethodCallExpression methodCall = (MethodCallExpression) astVisitor.getNodes().stream()
        .filter(MethodCallExpression.class::isInstance)
        .findFirst()
        .orElse(null);

    Assertions.assertNotNull(methodCall);
    org.codehaus.groovy.ast.ClassNode type = GroovyASTUtils.getTypeOfNode(methodCall, astVisitor);
    Assertions.assertNotNull(type);
  }

  @Test
  void testGetTypeOfPropertyExpression() {
    String code = """
            class Test {
              String name = 'test'
              void method() {
                println this.name
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    org.codehaus.groovy.ast.expr.PropertyExpression propExpr =
        (org.codehaus.groovy.ast.expr.PropertyExpression) astVisitor.getNodes().stream()
            .filter(node -> node instanceof org.codehaus.groovy.ast.expr.PropertyExpression)
            .findFirst()
            .orElse(null);

    Assertions.assertNotNull(propExpr);
    org.codehaus.groovy.ast.ClassNode type = GroovyASTUtils.getTypeOfNode(propExpr, astVisitor);
    Assertions.assertNotNull(type);
  }

  @Test
  void testGetTypeOfDynamicVariable() {
    String code = """
            class Test {
              void method() {
                def name = 'test'
                println name
              }
            }
            """;

    SourceUnit sourceUnit = createSourceUnit(code);
    astVisitor.visitSourceUnit(sourceUnit);

    org.codehaus.groovy.ast.expr.VariableExpression varExpr =
        (org.codehaus.groovy.ast.expr.VariableExpression) astVisitor.getNodes().stream()
            .filter(node -> node instanceof org.codehaus.groovy.ast.expr.VariableExpression)
            .filter(node -> ((org.codehaus.groovy.ast.expr.VariableExpression) node)
                .getName().equals("name"))
            .findFirst()
            .orElse(null);

    Assertions.assertNotNull(varExpr);
    org.codehaus.groovy.ast.ClassNode type = GroovyASTUtils.getTypeOfNode(varExpr, astVisitor);
    Assertions.assertNotNull(type);
  }

  private SourceUnit createSourceUnit(String code) {
    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource("Test.groovy", code);
    unit.compile();
    return sourceUnit;
  }

  private MethodCall findMethodCall() {
    for (org.codehaus.groovy.ast.ASTNode node : astVisitor.getNodes()) {
      if (node instanceof MethodCallExpression) {
        return (MethodCallExpression) node;
      }
    }
    return null;
  }
}
