package net.prominic.groovyls.config;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import net.prominic.groovyls.compiler.control.GroovyLSCompilationUnit;
import net.prominic.groovyls.util.FileContentsTracker;

class CompilationUnitFactoryTest {
  private CompilationUnitFactory factory;

  @TempDir
  Path tempDir;

  @BeforeEach
  void setUp() {
    factory = new CompilationUnitFactory();
  }

  @Test
  void testSetAdditionalClasspathList() {
    List<String> classpath = Arrays.asList("path1", "path2", "path3");

    factory.setAdditionalClasspathList(classpath);

    List<String> result = factory.getAdditionalClasspathList();
    Assertions.assertEquals(3, result.size());
    Assertions.assertTrue(result.contains("path1"));
    Assertions.assertTrue(result.contains("path2"));
    Assertions.assertTrue(result.contains("path3"));
  }

  @Test
  void testSetAdditionalClasspathListCreatesCopy() {
    List<String> classpath = new ArrayList<>(List.of("path1"));

    factory.setAdditionalClasspathList(classpath);
    classpath.add("path2"); // Modify original list

    List<String> result = factory.getAdditionalClasspathList();
    Assertions.assertEquals(1, result.size());
    Assertions.assertEquals("path1", result.get(0));
  }

  @Test
  void testGetAdditionalClasspathListReturnsCopy() {
    List<String> classpath = Arrays.asList("path1", "path2");
    factory.setAdditionalClasspathList(classpath);

    List<String> result = factory.getAdditionalClasspathList();
    result.add("path3"); // Modify returned list

    List<String> result2 = factory.getAdditionalClasspathList();
    Assertions.assertEquals(2, result2.size());
    Assertions.assertFalse(result2.contains("path3"));
  }

  @Test
  void testGetClasspathListWithNullAdditionalClasspath() {
    List<String> result = new ArrayList<>();

    factory.getClasspathList(result);

    Assertions.assertTrue(result.isEmpty());
  }

  @Test
  void testGetClasspathListWithJarFile() throws IOException {
    // Create a temporary jar file
    Path jarFile = tempDir.resolve("test.jar");
    Files.createFile(jarFile);

    List<String> classpath = List.of(jarFile.toString());
    factory.setAdditionalClasspathList(classpath);

    List<String> result = new ArrayList<>();
    factory.getClasspathList(result);

    Assertions.assertEquals(1, result.size());
    Assertions.assertEquals(jarFile.toString(), result.get(0));
  }

  @Test
  void testGetClasspathListWithDirectory() throws IOException {
    // Create a directory with jar files
    Path dir = tempDir.resolve("libs");
    Files.createDirectories(dir);
    Path jar1 = dir.resolve("lib1.jar");
    Path jar2 = dir.resolve("lib2.jar");
    Path txtFile = dir.resolve("readme.txt");
    Files.createFile(jar1);
    Files.createFile(jar2);
    Files.createFile(txtFile);

    List<String> classpath = List.of(dir + "*");
    factory.setAdditionalClasspathList(classpath);

    List<String> result = new ArrayList<>();
    factory.getClasspathList(result);

    Assertions.assertEquals(2, result.size());
    Assertions.assertTrue(result.stream().anyMatch(p -> p.endsWith("lib1.jar")));
    Assertions.assertTrue(result.stream().anyMatch(p -> p.endsWith("lib2.jar")));
  }

  @Test
  void testGetClasspathListWithNonExistentPath() {
    List<String> classpath = List.of("/non/existent/path.jar");
    factory.setAdditionalClasspathList(classpath);

    List<String> result = new ArrayList<>();
    factory.getClasspathList(result);

    Assertions.assertTrue(result.isEmpty());
  }

  @Test
  void testGetClasspathListWithNonJarFile() throws IOException {
    // Create a non-jar file
    Path txtFile = tempDir.resolve("file.txt");
    Files.createFile(txtFile);

    List<String> classpath = List.of(txtFile.toString());
    factory.setAdditionalClasspathList(classpath);

    List<String> result = new ArrayList<>();
    factory.getClasspathList(result);

    Assertions.assertTrue(result.isEmpty());
  }

  @Test
  void testAddDirectoryToCompilationUnitWithIOException() throws IOException {
    FileContentsTracker tracker = new FileContentsTracker();
    GroovyLSCompilationUnit compilationUnit = factory.create(null, tracker);

    // Create a path that will cause IOException (permission denied or invalid)
    // We'll use a file instead of directory to trigger an error
    Path filePath = tempDir.resolve("notadirectory.txt");
    Files.createFile(filePath);

    // Make it appear as a directory path but it's actually a file
    // This should trigger IOException internally but be caught and logged
    Set<URI> changedUris = new HashSet<>();

    // This should not throw exception, just log the error
    Assertions.assertDoesNotThrow(() -> factory.addDirectoryToCompilationUnit(filePath, compilationUnit, tracker, changedUris));
  }

  @Test
  void testSetAdditionalClasspathListInvalidatesCompilationUnit() {
    FileContentsTracker tracker = new FileContentsTracker();

    // Create initial compilation unit
    GroovyLSCompilationUnit unit1 = factory.create(null, tracker);
    Assertions.assertNotNull(unit1);

    // Set classpath - this should invalidate compilation unit
    List<String> classpath = List.of("path1");
    factory.setAdditionalClasspathList(classpath);

    // Create new compilation unit - should be different instance
    GroovyLSCompilationUnit unit2 = factory.create(null, tracker);
    Assertions.assertNotNull(unit2);
    Assertions.assertNotSame(unit1, unit2);
  }

  @Test
  void testAddDirectoryToCompilationUnitWithNonGroovyFiles() throws IOException {
    // Create directory with non-.groovy files
    Path sourceDir = tempDir.resolve("src");
    Files.createDirectories(sourceDir);

    Path javaFile = sourceDir.resolve("Test.java");
    Path txtFile = sourceDir.resolve("readme.txt");

    Files.writeString(javaFile, "class Test { }");
    Files.writeString(txtFile, "readme");

    FileContentsTracker tracker = new FileContentsTracker();
    GroovyLSCompilationUnit compilationUnit = factory.create(null, tracker);

    factory.addDirectoryToCompilationUnit(sourceDir, compilationUnit, tracker, null);

    // Verify no files were added (only .groovy should be added)
    List<org.codehaus.groovy.control.SourceUnit> sources = new ArrayList<>();
    compilationUnit.iterator().forEachRemaining(sources::add);

    Assertions.assertEquals(0, sources.size());
  }

  @Test
  void testAddDirectoryToCompilationUnitWithDirectoryAsFile() throws IOException {
    // Create a directory path that is actually a directory (not a file)
    Path sourceDir = tempDir.resolve("src");
    Files.createDirectories(sourceDir);

    // Create a subdirectory with same name as potential groovy file
    Path notAFile = sourceDir.resolve("NotAFile.groovy");
    Files.createDirectories(notAFile); // Create as directory, not file

    FileContentsTracker tracker = new FileContentsTracker();
    GroovyLSCompilationUnit compilationUnit = factory.create(null, tracker);

    // Should not throw exception, directory should be skipped
    Assertions.assertDoesNotThrow(() -> factory.addDirectoryToCompilationUnit(sourceDir, compilationUnit, tracker, null));
  }

  @Test
  void testAddDirectoryToCompilationUnitWithEmptyChangedUris() throws IOException {
    // Create directory with groovy file
    Path sourceDir = tempDir.resolve("src");
    Files.createDirectories(sourceDir);

    Path groovyFile = sourceDir.resolve("Test.groovy");
    Files.writeString(groovyFile, "class Test { }");

    FileContentsTracker tracker = new FileContentsTracker();
    GroovyLSCompilationUnit compilationUnit = factory.create(null, tracker);

    // Empty changedUris set - no files should be added
    Set<URI> changedUris = new HashSet<>();

    factory.addDirectoryToCompilationUnit(sourceDir, compilationUnit, tracker, changedUris);

    List<org.codehaus.groovy.control.SourceUnit> sources = new ArrayList<>();
    compilationUnit.iterator().forEachRemaining(sources::add);

    Assertions.assertEquals(0, sources.size());
  }
}
