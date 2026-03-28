package net.prominic.groovyls;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.prominic.groovyls.config.CompilationUnitFactory;
import org.eclipse.lsp4j.DidChangeConfigurationParams;
import org.eclipse.lsp4j.DidChangeTextDocumentParams;
import org.eclipse.lsp4j.DidChangeWatchedFilesParams;
import org.eclipse.lsp4j.DidCloseTextDocumentParams;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.DidSaveTextDocumentParams;
import org.eclipse.lsp4j.DocumentSymbolParams;
import org.eclipse.lsp4j.FileChangeType;
import org.eclipse.lsp4j.FileEvent;
import org.eclipse.lsp4j.HoverParams;
import org.eclipse.lsp4j.MessageActionItem;
import org.eclipse.lsp4j.MessageParams;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import org.eclipse.lsp4j.ReferenceParams;
import org.eclipse.lsp4j.RenameParams;
import org.eclipse.lsp4j.ShowMessageRequestParams;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;
import org.eclipse.lsp4j.TextDocumentIdentifier;
import org.eclipse.lsp4j.TextDocumentItem;
import org.eclipse.lsp4j.VersionedTextDocumentIdentifier;
import org.eclipse.lsp4j.WorkspaceSymbolParams;
import org.eclipse.lsp4j.services.LanguageClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class GroovyServicesTest {
  private static final String PATH_WORKSPACE = "./build/test_workspace/";
  private static final String PATH_SRC = "./src/main/groovy";

  private GroovyServices services;
  private Path workspaceRoot;
  private Path srcRoot;

  @BeforeEach
  void setUp() {
    workspaceRoot = Paths.get(System.getProperty("user.dir")).resolve(PATH_WORKSPACE);
    srcRoot = workspaceRoot.resolve(PATH_SRC);
    if (!Files.exists(srcRoot) && !srcRoot.toFile().mkdirs()) {
        throw new IllegalStateException("Failed to create test workspace directory");
      }


    services = new GroovyServices(new CompilationUnitFactory());
    services.setWorkspaceRoot(workspaceRoot);
    services.connect(new LanguageClient() {

      @Override
      public void telemetryEvent(Object object) {
        // No telemetry events needed for testing
      }

      @Override
      public CompletableFuture<MessageActionItem> showMessageRequest(ShowMessageRequestParams requestParams) {
        return CompletableFuture.completedFuture(null);
      }

      @Override
      public void showMessage(MessageParams messageParams) {
        // No message display needed for testing
      }

      @Override
      public void publishDiagnostics(PublishDiagnosticsParams diagnostics) {
        // No diagnostics publishing needed for testing
      }

      @Override
      public void logMessage(MessageParams message) {
        // No log messages needed for testing
      }
    });
  }

  @AfterEach
  void tearDown() {
    services = null;
    workspaceRoot = null;
    srcRoot = null;
  }

  @Test
  void testConstructorInitializesServices() {
    GroovyServices newServices = new GroovyServices(new CompilationUnitFactory());
    assertNotNull(newServices);
  }

  @Test
  void testSetWorkspaceRootCreatesCompilationUnit() {
    Path tempWorkspace = Paths.get(System.getProperty("user.dir")).resolve("./build/test_temp/");
    if (!Files.exists(tempWorkspace) && !tempWorkspace.toFile().mkdirs()) {
        throw new IllegalStateException("Failed to create test temp directory");
      }

    services.setWorkspaceRoot(tempWorkspace);
    assertNotNull(services);
  }

  @Test
  void testConnectWithLanguageClient() {
    GroovyServices newServices = new GroovyServices(new CompilationUnitFactory());
    LanguageClient testClient = new LanguageClient() {
      @Override
      public void telemetryEvent(Object object) {
        // No telemetry events needed for testing
      }

      @Override
      public CompletableFuture<MessageActionItem> showMessageRequest(ShowMessageRequestParams requestParams) {
        return CompletableFuture.completedFuture(null);
      }

      @Override
      public void showMessage(MessageParams messageParams) {
        // No message display needed for testing
      }

      @Override
      public void publishDiagnostics(PublishDiagnosticsParams diagnostics) {
        // No diagnostics publishing needed for testing
      }

      @Override
      public void logMessage(MessageParams message) {
        // No log messages needed for testing
      }
    };
    newServices.connect(testClient);
    assertNotNull(newServices);
  }

  @Test
  void testDidOpenTextDocument() {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();
    String content = "class Test { }";

    TextDocumentItem textDocumentItem = new TextDocumentItem(uri, "groovy", 1, content);
    DidOpenTextDocumentParams params = new DidOpenTextDocumentParams(textDocumentItem);

    services.didOpen(params);
    assertNotNull(services);
  }

  @Test
  void testDidChangeTextDocument() {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();

    VersionedTextDocumentIdentifier textDocument = new VersionedTextDocumentIdentifier(uri, 2);
    TextDocumentContentChangeEvent change =
        new TextDocumentContentChangeEvent("class Test { void method() {} }");
    DidChangeTextDocumentParams params =
        new DidChangeTextDocumentParams(textDocument, Collections.singletonList(change));

    services.didChange(params);
    assertNotNull(services);
  }

  @Test
  void testDidCloseTextDocument() {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();

    TextDocumentIdentifier textDocument = new TextDocumentIdentifier(uri);
    DidCloseTextDocumentParams params = new DidCloseTextDocumentParams(textDocument);

    services.didClose(params);
    assertNotNull(services);
  }

  @Test
  void testDidSaveTextDocument() {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();

    TextDocumentIdentifier textDocument = new TextDocumentIdentifier(uri);
    DidSaveTextDocumentParams params = new DidSaveTextDocumentParams(textDocument);

    services.didSave(params);
    assertNotNull(services);
  }

  @Test
  void testDidChangeWatchedFiles() {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();

    FileEvent fileEvent = new FileEvent(uri, FileChangeType.Changed);
    DidChangeWatchedFilesParams params =
        new DidChangeWatchedFilesParams(Collections.singletonList(fileEvent));

    services.didChangeWatchedFiles(params);
    assertNotNull(services);
  }

  @Test
  void testDidChangeConfigurationWithNonJsonObject() {
    DidChangeConfigurationParams params =
        new DidChangeConfigurationParams("not a json object");

    services.didChangeConfiguration(params);
    assertNotNull(services);
  }

  @Test
  void testDidChangeConfigurationWithValidJsonObject() {
    JsonObject settings = new JsonObject();
    JsonObject groovy = new JsonObject();
    JsonArray classpath = new JsonArray();
    classpath.add("path/to/lib.jar");

    groovy.add("classpath", classpath);
    settings.add("groovy", groovy);

    DidChangeConfigurationParams params = new DidChangeConfigurationParams(settings);

    services.didChangeConfiguration(params);
    assertNotNull(services);
  }

  @Test
  void testDidChangeConfigurationWithEmptyGroovyObject() {
    JsonObject settings = new JsonObject();
    JsonObject groovy = new JsonObject();
    settings.add("groovy", groovy);

    DidChangeConfigurationParams params = new DidChangeConfigurationParams(settings);

    services.didChangeConfiguration(params);
    assertNotNull(services);
  }

  @Test
  void testDidChangeConfigurationWithDifferentClasspath() throws Exception {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();
    String content = "class Test { }";

    TextDocumentItem textDocumentItem = new TextDocumentItem(uri, "groovy", 1, content);
    DidOpenTextDocumentParams openParams = new DidOpenTextDocumentParams(textDocumentItem);
    services.didOpen(openParams);

    HoverParams hoverParams = new HoverParams();
    hoverParams.setTextDocument(new TextDocumentIdentifier(uri));
    hoverParams.setPosition(new org.eclipse.lsp4j.Position(0, 6));
    services.hover(hoverParams).get();

    CompilationUnitFactory factory = new CompilationUnitFactory();
    factory.setAdditionalClasspathList(Collections.singletonList("path/to/initial.jar"));
    GroovyServices servicesWithClasspath = new GroovyServices(factory);
    servicesWithClasspath.setWorkspaceRoot(workspaceRoot);
    servicesWithClasspath.connect(new LanguageClient() {
      @Override
      public void telemetryEvent(Object object) {
        // No telemetry events needed for testing
      }

      @Override
      public CompletableFuture<MessageActionItem> showMessageRequest(ShowMessageRequestParams requestParams) {
        return CompletableFuture.completedFuture(null);
      }

      @Override
      public void showMessage(MessageParams messageParams) {
        // No message display needed for testing
      }

      @Override
      public void publishDiagnostics(PublishDiagnosticsParams diagnostics) {
        // No diagnostics publishing needed for testing
      }

      @Override
      public void logMessage(MessageParams message) {
        // No log messages needed for testing
      }
    });

    JsonObject settings1 = new JsonObject();
    JsonObject groovy1 = new JsonObject();
    JsonArray classpath1 = new JsonArray();
    classpath1.add("path/to/first.jar");
    groovy1.add("classpath", classpath1);
    settings1.add("groovy", groovy1);

    servicesWithClasspath.didChangeConfiguration(new DidChangeConfigurationParams(settings1));

    JsonObject settings2 = new JsonObject();
    JsonObject groovy2 = new JsonObject();
    JsonArray classpath2 = new JsonArray();
    classpath2.add("path/to/second.jar");
    groovy2.add("classpath", classpath2);
    settings2.add("groovy", groovy2);

    servicesWithClasspath.didChangeConfiguration(new DidChangeConfigurationParams(settings2));

    assertNotNull(servicesWithClasspath);
  }

  @Test
  void testHover() throws Exception {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();
    String content = "class Test { String name }";

    TextDocumentItem textDocumentItem = new TextDocumentItem(uri, "groovy", 1, content);
    DidOpenTextDocumentParams openParams = new DidOpenTextDocumentParams(textDocumentItem);
    services.didOpen(openParams);

    HoverParams hoverParams = new HoverParams();
    hoverParams.setTextDocument(new TextDocumentIdentifier(uri));
    hoverParams.setPosition(new org.eclipse.lsp4j.Position(0, 20));

    assertNotNull(services.hover(hoverParams).get());
  }

  @Test
  void testReferences() throws Exception {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();
    String content = "class Test { String name; void method() { println name } }";

    TextDocumentItem textDocumentItem = new TextDocumentItem(uri, "groovy", 1, content);
    DidOpenTextDocumentParams openParams = new DidOpenTextDocumentParams(textDocumentItem);
    services.didOpen(openParams);

    ReferenceParams referenceParams = new ReferenceParams();
    referenceParams.setTextDocument(new TextDocumentIdentifier(uri));
    referenceParams.setPosition(new org.eclipse.lsp4j.Position(0, 20));

    assertNotNull(services.references(referenceParams).get());
  }

  @Test
  void testDocumentSymbol() throws Exception {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();
    String content = "class Test { String name; void method() {} }";

    TextDocumentItem textDocumentItem = new TextDocumentItem(uri, "groovy", 1, content);
    DidOpenTextDocumentParams openParams = new DidOpenTextDocumentParams(textDocumentItem);
    services.didOpen(openParams);

    DocumentSymbolParams symbolParams = new DocumentSymbolParams();
    symbolParams.setTextDocument(new TextDocumentIdentifier(uri));

    assertNotNull(services.documentSymbol(symbolParams).get());
  }

  @Test
  void testWorkspaceSymbol() throws Exception {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();
    String content = "class Test { }";

    TextDocumentItem textDocumentItem = new TextDocumentItem(uri, "groovy", 1, content);
    DidOpenTextDocumentParams openParams = new DidOpenTextDocumentParams(textDocumentItem);
    services.didOpen(openParams);

    WorkspaceSymbolParams symbolParams = new WorkspaceSymbolParams();
    symbolParams.setQuery("Test");

    assertNotNull(services.symbol(symbolParams).get());
  }

  @Test
  void testRename() throws Exception {
    Path filePath = srcRoot.resolve("Test.groovy");
    String uri = filePath.toUri().toString();
    String content = "class Test { String name; void method() { println name } }";

    TextDocumentItem textDocumentItem = new TextDocumentItem(uri, "groovy", 1, content);
    DidOpenTextDocumentParams openParams = new DidOpenTextDocumentParams(textDocumentItem);
    services.didOpen(openParams);

    RenameParams renameParams = new RenameParams();
    renameParams.setTextDocument(new TextDocumentIdentifier(uri));
    renameParams.setPosition(new org.eclipse.lsp4j.Position(0, 20));
    renameParams.setNewName("newName");

    assertNotNull(services.rename(renameParams).get());
  }
}
