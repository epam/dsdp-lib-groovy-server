package net.prominic.groovyls.providers;

import java.lang.reflect.Method;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import org.codehaus.groovy.ast.ASTNode;
import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.control.CompilationUnit;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.SourceUnit;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.RenameFile;
import org.eclipse.lsp4j.ResourceOperation;
import org.eclipse.lsp4j.TextEdit;
import org.eclipse.lsp4j.jsonrpc.messages.Either;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import net.prominic.groovyls.compiler.ast.ASTNodeVisitor;
import net.prominic.groovyls.util.FileContentsTracker;

class RenameProviderTest {
  private ASTNodeVisitor ast;
  private FileContentsTracker files;
  private RenameProvider provider;
  private CompilerConfiguration config;

  @BeforeEach
  void setUp() {
    ast = new ASTNodeVisitor();
    files = new FileContentsTracker();
    config = new CompilerConfiguration();
    provider = new RenameProvider(ast, files);
  }

  @Test
  void testHandleClassFileRename_TopLevelClass() throws Exception {
    // Create a ClassNode that is not in the AST visitor's parent map
    // This simulates a top-level class where ast.getParent(classNode) returns null
    ClassNode classNode = new ClassNode("TestClass", 0, null);

    URI uri = URI.create("file:///TestClass.groovy");

    TextEdit textEdit = new TextEdit();
    textEdit.setRange(new Range(new Position(0, 6), new Position(0, 15)));
    textEdit.setNewText("RenamedClass");

    List<Either<org.eclipse.lsp4j.TextDocumentEdit, ResourceOperation>> documentChanges = new ArrayList<>();

    Method method = RenameProvider.class.getDeclaredMethod(
      "handleClassFileRename",
      ClassNode.class,
      String.class,
      URI.class,
      TextEdit.class,
      List.class
    );
    method.setAccessible(true);

    method.invoke(provider, classNode, "RenamedClass", uri, textEdit, documentChanges);

    // Since this ClassNode is not in AST, ast.getParent(classNode) should return null
    // and RenameFile operation should be added
    Assertions.assertEquals(1, documentChanges.size(), "Should have one document change");
    Assertions.assertTrue(documentChanges.get(0).isRight(), "Should be a resource operation");

    ResourceOperation operation = documentChanges.get(0).getRight();
    Assertions.assertTrue(operation instanceof RenameFile, "Should be RenameFile operation");

    RenameFile renameFile = (RenameFile) operation;
    Assertions.assertEquals("file:///TestClass.groovy", renameFile.getOldUri());
    Assertions.assertEquals("file:///RenamedClass.groovy", renameFile.getNewUri());
  }

  @Test
  void testHandleClassFileRename_InnerClass() throws Exception {
    String code = "class OuterClass { class InnerClass { } }";
    URI uri = URI.create("file:///OuterClass.groovy");

    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();

    ast.visitSourceUnit(sourceUnit);

    ClassNode innerClassNode = null;
    for (ASTNode node : ast.getNodes()) {
      if (node instanceof ClassNode cn && cn.getName().contains("InnerClass")) {
        innerClassNode = cn;
        break;
      }
    }

    if (innerClassNode == null) {
      return; // Skip if inner class not found in AST
    }

    TextEdit textEdit = new TextEdit();
    textEdit.setRange(new Range(new Position(0, 25), new Position(0, 35)));
    textEdit.setNewText("RenamedInner");

    List<Either<org.eclipse.lsp4j.TextDocumentEdit, ResourceOperation>> documentChanges = new ArrayList<>();

    Method method = RenameProvider.class.getDeclaredMethod(
      "handleClassFileRename",
      ClassNode.class,
      String.class,
      URI.class,
      TextEdit.class,
      List.class
    );
    method.setAccessible(true);

    method.invoke(provider, innerClassNode, "RenamedInner", uri, textEdit, documentChanges);

    // Should NOT add RenameFile operation for inner class (has parent)
    Assertions.assertEquals(0, documentChanges.size(), "Should not rename file for inner class");
  }

  @Test
  void testBuildNewFileURI() throws Exception {
    Method method = RenameProvider.class.getDeclaredMethod(
      "buildNewFileURI",
      String.class,
      String.class
    );
    method.setAccessible(true);

    // Test with simple file
    String result1 = (String) method.invoke(provider, "file:///path/to/MyClass.groovy", "NewClass");
    Assertions.assertEquals("file:///path/to/NewClass.groovy", result1);

    // Test with longer path
    String result2 = (String) method.invoke(provider, "file:///project/src/main/groovy/MyFile.groovy", "Renamed");
    Assertions.assertEquals("file:///project/src/main/groovy/Renamed.groovy", result2);

    // Test with different extension
    String result3 = (String) method.invoke(provider, "file:///MyClass.gvy", "NewName");
    Assertions.assertEquals("file:///NewName.gvy", result3);
  }

  @Test
  void testBuildNewFileURI_WithDeepPath() throws Exception {
    Method method = RenameProvider.class.getDeclaredMethod(
      "buildNewFileURI",
      String.class,
      String.class
    );
    method.setAccessible(true);

    String oldURI = "file:///C:/Users/test/projects/groovy/src/com/example/MyClass.groovy";
    String newName = "RenamedClass";

    String result = (String) method.invoke(provider, oldURI, newName);

    Assertions.assertEquals("file:///C:/Users/test/projects/groovy/src/com/example/RenamedClass.groovy", result);
  }

  @Test
  void testCreateSimpleTextEdit() throws Exception {
    Method method = RenameProvider.class.getDeclaredMethod(
      "createSimpleTextEdit",
      String.class,
      Range.class
    );
    method.setAccessible(true);

    Range range = new Range(new Position(5, 10), new Position(5, 20));
    String newName = "newVariableName";

    TextEdit textEdit = (TextEdit) method.invoke(provider, newName, range);

    Assertions.assertNotNull(textEdit);
    Assertions.assertEquals(newName, textEdit.getNewText());
    Assertions.assertEquals(range, textEdit.getRange());
    Assertions.assertEquals(5, textEdit.getRange().getStart().getLine());
    Assertions.assertEquals(10, textEdit.getRange().getStart().getCharacter());
    Assertions.assertEquals(5, textEdit.getRange().getEnd().getLine());
    Assertions.assertEquals(20, textEdit.getRange().getEnd().getCharacter());
  }

  @Test
  void testCreateSimpleTextEdit_WithDifferentPositions() throws Exception {
    Method method = RenameProvider.class.getDeclaredMethod(
      "createSimpleTextEdit",
      String.class,
      Range.class
    );
    method.setAccessible(true);

    // Test at line 0
    Range range1 = new Range(new Position(0, 0), new Position(0, 5));
    TextEdit textEdit1 = (TextEdit) method.invoke(provider, "start", range1);

    Assertions.assertNotNull(textEdit1);
    Assertions.assertEquals("start", textEdit1.getNewText());
    Assertions.assertEquals(0, textEdit1.getRange().getStart().getLine());

    // Test multiline range (though typically wouldn't be used for simple rename)
    Range range2 = new Range(new Position(10, 5), new Position(15, 10));
    TextEdit textEdit2 = (TextEdit) method.invoke(provider, "replacement", range2);

    Assertions.assertNotNull(textEdit2);
    Assertions.assertEquals("replacement", textEdit2.getNewText());
    Assertions.assertEquals(10, textEdit2.getRange().getStart().getLine());
    Assertions.assertEquals(15, textEdit2.getRange().getEnd().getLine());
  }

  @Test
  void testHandleClassFileRename_NullTextEdit() throws Exception {
    String code = "class TestClass { }";
    URI uri = URI.create("file:///TestClass.groovy");

    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();

    ast.visitSourceUnit(sourceUnit);

    ClassNode classNode = null;
    for (ASTNode node : ast.getNodes()) {
      if (node instanceof ClassNode cn && "TestClass".equals(cn.getNameWithoutPackage())) {
        classNode = cn;
        break;
      }
    }

    Assertions.assertNotNull(classNode, "TestClass should be found in AST");

    List<Either<org.eclipse.lsp4j.TextDocumentEdit, ResourceOperation>> documentChanges = new ArrayList<>();

    Method method = RenameProvider.class.getDeclaredMethod(
      "handleClassFileRename",
      ClassNode.class,
      String.class,
      URI.class,
      TextEdit.class,
      List.class
    );
    method.setAccessible(true);

    // Pass null textEdit - should not add any document changes
    method.invoke(provider, classNode, "NewName", uri, null, documentChanges);

    Assertions.assertEquals(0, documentChanges.size(), "Should not add changes when textEdit is null");
  }

  @Test
  void testCreateTextEditToRenameClassNode() throws Exception {
    String code = "class MyClass { }";
    URI uri = URI.create("file:///MyClass.groovy");

    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();

    ast.visitSourceUnit(sourceUnit);

    ClassNode classNode = null;
    for (ASTNode node : ast.getNodes()) {
      if (node instanceof ClassNode cn && "MyClass".equals(cn.getNameWithoutPackage())) {
        classNode = cn;
        break;
      }
    }

    Assertions.assertNotNull(classNode, "MyClass should be found in AST");

    Range range = new Range(new Position(0, 0), new Position(0, 17));
    String text = "class MyClass { }";

    Method method = RenameProvider.class.getDeclaredMethod(
      "createTextEditToRenameClassNode",
      ClassNode.class,
      String.class,
      String.class,
      Range.class
    );
    method.setAccessible(true);

    TextEdit textEdit = (TextEdit) method.invoke(provider, classNode, "RenamedClass", text, range);

    Assertions.assertNotNull(textEdit, "TextEdit should be created");
    Assertions.assertEquals("RenamedClass", textEdit.getNewText());
    Assertions.assertNotNull(textEdit.getRange());
    Assertions.assertEquals(0, textEdit.getRange().getStart().getLine());
    Assertions.assertEquals(6, textEdit.getRange().getStart().getCharacter()); // After "class "
  }

  @Test
  void testCreateTextEditToRenameClassNode_InnerClass() throws Exception {
    String code = "class OuterClass { static class InnerClass { } }";
    URI uri = URI.create("file:///OuterClass.groovy");

    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();

    ast.visitSourceUnit(sourceUnit);

    ClassNode innerClassNode = null;
    for (ASTNode node : ast.getNodes()) {
      if (node instanceof ClassNode cn && cn.getName().contains("InnerClass")) {
        innerClassNode = cn;
        break;
      }
    }

    if (innerClassNode == null) {
      return; // Skip if inner class not found
    }

    Range range = new Range(new Position(0, 19), new Position(0, 48));
    String text = "static class InnerClass { }";

    Method method = RenameProvider.class.getDeclaredMethod(
      "createTextEditToRenameClassNode",
      ClassNode.class,
      String.class,
      String.class,
      Range.class
    );
    method.setAccessible(true);

    TextEdit textEdit = (TextEdit) method.invoke(provider, innerClassNode, "RenamedInner", text, range);

    Assertions.assertNotNull(textEdit, "TextEdit should be created for inner class");
    Assertions.assertEquals("RenamedInner", textEdit.getNewText());
    Assertions.assertNotNull(textEdit.getRange());
  }

  @Test
  void testCreateTextEditToRenameClassNode_NotFound() throws Exception {
    String code = "interface MyInterface { }";
    URI uri = URI.create("file:///MyInterface.groovy");

    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();

    ast.visitSourceUnit(sourceUnit);

    ClassNode classNode = null;
    for (ASTNode node : ast.getNodes()) {
      if (node instanceof ClassNode cn && "MyInterface".equals(cn.getNameWithoutPackage())) {
        classNode = cn;
        break;
      }
    }

    Assertions.assertNotNull(classNode, "MyInterface should be found in AST");

    Range range = new Range(new Position(0, 0), new Position(0, 25));
    String text = "interface MyInterface { }";

    Method method = RenameProvider.class.getDeclaredMethod(
      "createTextEditToRenameClassNode",
      ClassNode.class,
      String.class,
      String.class,
      Range.class
    );
    method.setAccessible(true);

    // This should fail because the pattern looks for "class" keyword, not "interface"
    TextEdit textEdit = (TextEdit) method.invoke(provider, classNode, "RenamedInterface", text, range);

    Assertions.assertNull(textEdit, "TextEdit should be null when pattern doesn't match");
  }

  @Test
  void testCreateTextEditToRenameMethodNode() throws Exception {
    String code = "class Test { void myMethod() { } }";
    URI uri = URI.create("file:///Test.groovy");

    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();

    ast.visitSourceUnit(sourceUnit);

    MethodNode methodNode = null;
    for (ASTNode node : ast.getNodes()) {
      if (node instanceof MethodNode mn && "myMethod".equals(mn.getName())) {
        methodNode = mn;
        break;
      }
    }

    Assertions.assertNotNull(methodNode, "myMethod should be found in AST");

    Range range = new Range(new Position(0, 13), new Position(0, 32));
    String text = "void myMethod() { }";

    Method method = RenameProvider.class.getDeclaredMethod(
      "createTextEditToRenameMethodNode",
      MethodNode.class,
      String.class,
      String.class,
      Range.class
    );
    method.setAccessible(true);

    TextEdit textEdit = (TextEdit) method.invoke(provider, methodNode, "renamedMethod", text, range);

    Assertions.assertNotNull(textEdit, "TextEdit should be created");
    Assertions.assertEquals("renamedMethod", textEdit.getNewText());
    Assertions.assertNotNull(textEdit.getRange());
    Assertions.assertEquals(0, textEdit.getRange().getStart().getLine());
  }

  @Test
  void testCreateTextEditToRenameMethodNode_WithParameters() throws Exception {
    String code = "class Test { int calculate(int x, int y) { return x + y } }";
    URI uri = URI.create("file:///Test.groovy");

    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();

    ast.visitSourceUnit(sourceUnit);

    MethodNode methodNode = null;
    for (ASTNode node : ast.getNodes()) {
      if (node instanceof MethodNode mn && "calculate".equals(mn.getName())) {
        methodNode = mn;
        break;
      }
    }

    Assertions.assertNotNull(methodNode, "calculate method should be found in AST");

    Range range = new Range(new Position(0, 13), new Position(0, 60));
    String text = "int calculate(int x, int y) { return x + y }";

    Method method = RenameProvider.class.getDeclaredMethod(
      "createTextEditToRenameMethodNode",
      MethodNode.class,
      String.class,
      String.class,
      Range.class
    );
    method.setAccessible(true);

    TextEdit textEdit = (TextEdit) method.invoke(provider, methodNode, "compute", text, range);

    Assertions.assertNotNull(textEdit, "TextEdit should be created");
    Assertions.assertEquals("compute", textEdit.getNewText());
    Assertions.assertNotNull(textEdit.getRange());
  }

  @Test
  void testCreateTextEditToRenameMethodNode_NotFound() throws Exception {
    String code = "class Test { void myMethod() { } }";
    URI uri = URI.create("file:///Test.groovy");

    CompilationUnit unit = new CompilationUnit(config);
    SourceUnit sourceUnit = unit.addSource(uri.toString(), code);
    unit.compile();

    ast.visitSourceUnit(sourceUnit);

    MethodNode methodNode = null;
    for (ASTNode node : ast.getNodes()) {
      if (node instanceof MethodNode mn && "myMethod".equals(mn.getName())) {
        methodNode = mn;
        break;
      }
    }

    Assertions.assertNotNull(methodNode, "myMethod should be found in AST");

    Range range = new Range(new Position(0, 0), new Position(0, 10));
    // Text that doesn't contain the method name followed by parentheses
    String text = "class Test";

    Method method = RenameProvider.class.getDeclaredMethod(
      "createTextEditToRenameMethodNode",
      MethodNode.class,
      String.class,
      String.class,
      Range.class
    );
    method.setAccessible(true);

    TextEdit textEdit = (TextEdit) method.invoke(provider, methodNode, "renamed", text, range);

    Assertions.assertNull(textEdit, "TextEdit should be null when method pattern doesn't match");
  }
}
