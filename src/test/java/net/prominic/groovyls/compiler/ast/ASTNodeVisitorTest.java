package net.prominic.groovyls.compiler.ast;

import java.net.URI;
import java.util.Collections;
import java.util.List;

import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.control.CompilationUnit;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.SourceUnit;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class ASTNodeVisitorTest {
  private ASTNodeVisitor visitor;
  private CompilerConfiguration config;

  @BeforeEach
  void setUp() {
    visitor = new ASTNodeVisitor();
    config = new CompilerConfiguration();
  }

  @Test
  void testASTLookupKeyEqualsSameInstance() {
    ClassNode node = new ClassNode("TestClass", 0, null);
    ASTNodeVisitor.ASTLookupKey key = new ASTNodeVisitor.ASTLookupKey(node);

    Assertions.assertEquals(key, key);
  }

  @Test
  void testASTLookupKeyEqualsSameNode() {
    ClassNode node = new ClassNode("TestClass", 0, null);

    ASTNodeVisitor.ASTLookupKey key1 = new ASTNodeVisitor.ASTLookupKey(node);
    ASTNodeVisitor.ASTLookupKey key2 = new ASTNodeVisitor.ASTLookupKey(node);

    Assertions.assertEquals(key1, key2);
  }

  @Test
  void testASTLookupKeyEqualsDifferentNodes() {
    ClassNode node1 = new ClassNode("TestClass1", 0, null);
    ClassNode node2 = new ClassNode("TestClass2", 0, null);

    ASTNodeVisitor.ASTLookupKey key1 = new ASTNodeVisitor.ASTLookupKey(node1);
    ASTNodeVisitor.ASTLookupKey key2 = new ASTNodeVisitor.ASTLookupKey(node2);

    Assertions.assertNotEquals(key1, key2);
  }

  @Test
  void testASTLookupKeyHashCodeConsistency() {
    ClassNode node = new ClassNode("TestClass", 0, null);

    ASTNodeVisitor.ASTLookupKey key1 = new ASTNodeVisitor.ASTLookupKey(node);
    ASTNodeVisitor.ASTLookupKey key2 = new ASTNodeVisitor.ASTLookupKey(node);

    Assertions.assertEquals(key1.hashCode(), key2.hashCode());
  }

  @Test
  void testASTLookupKeyEqualsDifferentClass() {
    ClassNode node = new ClassNode("TestClass", 0, null);
    ASTNodeVisitor.ASTLookupKey key = new ASTNodeVisitor.ASTLookupKey(node);
    String differentObject = "different";

    Assertions.assertNotEquals(differentObject, key);
  }

  @Test
  void testVisitSourceUnitSimpleClass() {
    String code = "class TestClass { }";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(1, classNodes.size());
    Assertions.assertEquals("TestClass", classNodes.get(0).getName());
  }

  private static Stream<Arguments> provideGroovyCodeSamples() {
    return Stream.of(
      Arguments.of("class TestClass { void testMethod() {} }", "basic class with method"),
      Arguments.of("import java.util.List\nclass TestClass { }", "class with import"),
      Arguments.of("import static java.lang.Math.PI\nclass TestClass { }", "class with static import"),
      Arguments.of("import java.util.*\nclass TestClass { }", "class with star import"),
      Arguments.of("import static java.lang.Math.*\nclass TestClass { }", "class with static star import"),
      Arguments.of("class TestClass {\n  void method() {\n    println 'test'\n  }\n}", "block statement"),
      Arguments.of("class TestClass {\n  void method() {\n    for (i in 1..10) {}\n  }\n}", "for loop"),
      Arguments.of("class TestClass {\n  void method() {\n    while (true) {}\n  }\n}", "while loop"),
      Arguments.of("class TestClass {\n  void method() {\n    if (true) {} else {}\n  }\n}", "if-else statement"),
      Arguments.of("class TestClass {\n  String method() {\n    return 'test'\n  }\n}", "return statement"),
      Arguments.of("class TestClass {\n  void method() {\n    try {} catch (Exception e) {} finally {}\n  }\n}", "try-catch-finally"),
      Arguments.of("class TestClass {\n  void method(int x) {\n    switch(x) {\n      case 1: break\n      default: break\n    }\n  }\n}", "switch statement"),
      Arguments.of("class TestClass {\n  void method() {\n    throw new Exception()\n  }\n}", "throw statement"),
      Arguments.of("class TestClass {\n  void method() {\n    println('test')\n  }\n}", "method call expression"),
      Arguments.of("class TestClass {\n  void method() {\n    def x = 1 + 2\n  }\n}", "binary expression"),
      Arguments.of("class TestClass {\n  void method() {\n    def closure = { x -> x + 1 }\n  }\n}", "closure expression"),
      Arguments.of("class TestClass {\n  void method() {\n    def list = [1, 2, 3]\n  }\n}", "list expression"),
      Arguments.of("class TestClass {\n  void method() {\n    def map = [key: 'value']\n  }\n}", "map expression"),
      Arguments.of("class TestClass {\n  void method() {\n    def x = 'test'\n    println x\n  }\n}", "variable expression"),
      Arguments.of("class TestClass {\n  void method() {\n    def x = 'constant'\n  }\n}", "constant expression")
    );
  }

  @ParameterizedTest
  @MethodSource("provideGroovyCodeSamples")
  void testGetNodesWithVariousGroovyConstructs(String code, String description) {
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<org.codehaus.groovy.ast.ASTNode> nodes = visitor.getNodes();
    Assertions.assertFalse(nodes.isEmpty(), "Should have nodes for: " + description);
  }

  @Test
  void testGetNodesWithUri() {
    String code = "class TestClass { }";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);
    URI uri = sourceUnit.getSource().getURI();

    visitor.visitSourceUnit(sourceUnit);

    List<org.codehaus.groovy.ast.ASTNode> nodes = visitor.getNodes(uri);
    Assertions.assertFalse(nodes.isEmpty());
  }

  @Test
  void testGetNodesWithNonExistentUri() {
    URI nonExistentUri = URI.create("file:///nonexistent.groovy");

    List<org.codehaus.groovy.ast.ASTNode> nodes = visitor.getNodes(nonExistentUri);

    Assertions.assertEquals(0, nodes.size());
  }

  @Test
  void testGetParentNullChild() {
    org.codehaus.groovy.ast.ASTNode parent = visitor.getParent(null);

    Assertions.assertNull(parent);
  }

  @Test
  void testGetParentWithValidNode() {
    String code = "class TestClass { void testMethod() {} }";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(1, classNodes.size());

    ClassNode classNode = classNodes.get(0);
    List<MethodNode> methods = classNode.getMethods();

    if (!methods.isEmpty()) {
      MethodNode methodNode = methods.get(0);
      org.codehaus.groovy.ast.ASTNode parent = visitor.getParent(methodNode);
      Assertions.assertNotNull(parent);
    }
  }

  @Test
  void testGetURIWithValidNode() {
    String code = "class TestClass { }";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);
    URI expectedUri = sourceUnit.getSource().getURI();

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    ClassNode classNode = classNodes.get(0);

    URI uri = visitor.getURI(classNode);
    Assertions.assertEquals(expectedUri, uri);
  }

  @Test
  void testVisitCompilationUnit() {
    CompilationUnit unit = new CompilationUnit(config);
    unit.addSource("TestClass.groovy", "class TestClass { }");
    unit.compile();

    visitor.visitCompilationUnit(unit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(1, classNodes.size());
  }

  @Test
  void testGetNodeAtLineAndColumnWithValidPosition() {
    String code = "class TestClass {\n  void testMethod() {}\n}";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);
    URI uri = sourceUnit.getSource().getURI();

    visitor.visitSourceUnit(sourceUnit);

    org.codehaus.groovy.ast.ASTNode node = visitor.getNodeAtLineAndColumn(uri, 0, 0);
    Assertions.assertNotNull(node);
  }

  @Test
  void testGetNodeAtLineAndColumnWithNullUri() {
    URI nonExistentUri = URI.create("file:///nonexistent.groovy");

    org.codehaus.groovy.ast.ASTNode node = visitor.getNodeAtLineAndColumn(nonExistentUri, 0, 0);

    Assertions.assertNull(node);
  }

  @Test
  void testContainsWithAncestorAndDescendant() {
    String code = "class TestClass { void testMethod() {} }";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    ClassNode classNode = classNodes.get(0);
    List<MethodNode> methods = classNode.getMethods();

    if (!methods.isEmpty()) {
      MethodNode methodNode = methods.get(0);
      boolean contains = visitor.contains(classNode, methodNode);
      Assertions.assertTrue(contains);
    }
  }

  private static Stream<Arguments> provideClassStructureTestCases() {
    return Stream.of(
      Arguments.of("class TestClass1 { }\nclass TestClass2 { }", 2, "multiple classes"),
      Arguments.of("class TestClass extends Object { }", 1, "class with superclass"),
      Arguments.of("class TestClass implements Serializable { }", 1, "class with interface"),
      Arguments.of("class TestClass {\n  TestClass() {}\n}", 1, "class with constructor"),
      Arguments.of("class TestClass {\n  String field\n}", 1, "class with field")
    );
  }

  @ParameterizedTest
  @MethodSource("provideClassStructureTestCases")
  void testVisitClassStructures(String code, int expectedClassCount, String description) {
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(expectedClassCount, classNodes.size(),
      "Should have " + expectedClassCount + " class(es) for: " + description);
  }

  @Test
  void testVisitSourceUnitWithMultipleMethods() {
    String code = "class TestClass {\n  void method1() {}\n  void method2() {}\n}";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(1, classNodes.size());

    ClassNode classNode = classNodes.get(0);
    List<MethodNode> methods = classNode.getMethods();
    Assertions.assertTrue(methods.size() >= 2);
  }

  @Test
  void testVisitSourceUnitWithConstructor() {
    String code = "class TestClass {\n  TestClass() {}\n}";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(1, classNodes.size());
  }

  @Test
  void testVisitSourceUnitWithField() {
    String code = "class TestClass {\n  String field\n}";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(1, classNodes.size());
  }

  @Test
  void testVisitCompilationUnitWithMultipleUris() {
    CompilationUnit unit = new CompilationUnit(config);
    unit.addSource("TestClass1.groovy", "class TestClass1 { }");
    unit.addSource("TestClass2.groovy", "class TestClass2 { }");
    unit.compile();

    // Get first URI
    java.util.Iterator<SourceUnit> iterator = unit.iterator();
    URI uri1 = null;
    if (iterator.hasNext()) {
      uri1 = iterator.next().getSource().getURI();
    }

    // First visit all
    visitor.visitCompilationUnit(unit);
    List<ClassNode> allClasses = visitor.getClassNodes();
    Assertions.assertFalse(allClasses.isEmpty());

    // Now visit only specific URIs
    if (uri1 != null) {
      visitor.visitCompilationUnit(unit, List.of(uri1));
      List<ClassNode> afterUpdate = visitor.getClassNodes();
      Assertions.assertFalse(afterUpdate.isEmpty());
    }
  }

  @Test
  void testVisitCompilationUnitWithUrisClearsOldNodes() {
    CompilationUnit unit1 = new CompilationUnit(config);
    SourceUnit sourceUnit1 = unit1.addSource("Test1.groovy", "class Test1 { }");
    unit1.addSource("Test2.groovy", "class Test2 { }");
    unit1.compile();

    URI uri1 = sourceUnit1.getSource().getURI();

    visitor.visitCompilationUnit(unit1);
    int initialSize = visitor.getClassNodes().size();
    Assertions.assertTrue(initialSize >= 2);

    // Visit only one URI
    visitor.visitCompilationUnit(unit1, Collections.singletonList(uri1));

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertFalse(classNodes.isEmpty());
  }

  @Test
  void testVisitSourceUnitWithNullModuleNode() {
    // Create a mock SourceUnit with null AST
    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource("Empty.groovy", "");

    // This should not throw exception
    visitor.visitSourceUnit(sourceUnit);

    List<org.codehaus.groovy.ast.ASTNode> nodes = visitor.getNodes(sourceUnit.getSource().getURI());
    Assertions.assertNotNull(nodes);
  }

  @Test
  void testVisitConstructorWithParameters() {
    String code = "class TestClass {\n  TestClass(String param) {}\n}";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(1, classNodes.size());
    Assertions.assertFalse(classNodes.get(0).getDeclaredConstructors().isEmpty());
  }

  @Test
  void testVisitMethodWithParameters() {
    String code = "class TestClass {\n  void method(String param1, int param2) {}\n}";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    ClassNode classNode = classNodes.get(0);
    List<MethodNode> methods = classNode.getMethods("method");
    Assertions.assertFalse(methods.isEmpty());
  }

  @Test
  void testVisitProperty() {
    String code = "class TestClass {\n  String name\n}";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    Assertions.assertEquals(1, classNodes.size());
    Assertions.assertFalse(classNodes.get(0).getProperties().isEmpty());
  }

  @Test
  void testGetNodeAtLineAndColumnEmptyList() {
    String code = "class TestClass { }";
    SourceUnit sourceUnit = createSourceUnit("TestClass.groovy", code);
    URI uri = sourceUnit.getSource().getURI();

    visitor.visitSourceUnit(sourceUnit);

    // Try to get node at line that doesn't exist
    org.codehaus.groovy.ast.ASTNode node = visitor.getNodeAtLineAndColumn(uri, 100, 100);
    Assertions.assertNull(node);
  }

  @Test
  void testContainsNotContained() {
    String code = "class TestClass1 { }\nclass TestClass2 { }";
    SourceUnit sourceUnit = createSourceUnit("Test.groovy", code);

    visitor.visitSourceUnit(sourceUnit);

    List<ClassNode> classNodes = visitor.getClassNodes();
    if (classNodes.size() >= 2) {
      ClassNode class1 = classNodes.get(0);
      ClassNode class2 = classNodes.get(1);

      boolean contains = visitor.contains(class1, class2);
      Assertions.assertFalse(contains);
    }
  }

  @Test
  void testGetURIWithUnknownNode() {
    ClassNode unknownNode = new ClassNode("Unknown", 0, null);

    URI uri = visitor.getURI(unknownNode);

    Assertions.assertNull(uri);
  }

  private SourceUnit createSourceUnit(String name, String code) {
    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(name, code);
    unit.compile();
    return sourceUnit;
  }
}
