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
package net.prominic.groovyls.config;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.SourceUnit;

import groovy.lang.GroovyClassLoader;
import lombok.extern.slf4j.Slf4j;
import net.prominic.groovyls.compiler.control.GroovyLSCompilationUnit;
import net.prominic.groovyls.compiler.control.io.StringReaderSourceWithURI;
import net.prominic.groovyls.util.FileContentsTracker;

@Slf4j
public class CompilationUnitFactory implements ICompilationUnitFactory {
	private static final String FILE_EXTENSION_GROOVY = ".groovy";

	private GroovyLSCompilationUnit compilationUnit;
	private CompilerConfiguration config;
	private GroovyClassLoader classLoader;
	private List<String> additionalClasspathList;

	public CompilationUnitFactory() {
		// Default constructor - initialization happens lazily via getters/setters
	}

	public List<String> getAdditionalClasspathList() {
		if (additionalClasspathList == null) {
			return new ArrayList<>();
		}
		return new ArrayList<>(additionalClasspathList);
	}

	public void setAdditionalClasspathList(List<String> additionalClasspathList) {
		if (additionalClasspathList == null) {
			this.additionalClasspathList = new ArrayList<>();
		} else {
			this.additionalClasspathList = new ArrayList<>(additionalClasspathList);
		}
		invalidateCompilationUnit();
	}

	public void invalidateCompilationUnit() {
		compilationUnit = null;
		config = null;
		classLoader = null;
	}

	public GroovyLSCompilationUnit create(Path workspaceRoot, FileContentsTracker fileContentsTracker) {
		if (config == null) {
			config = getConfiguration();
		}

		if (classLoader == null) {
			classLoader = new GroovyClassLoader(ClassLoader.getSystemClassLoader().getParent(), config, true);
		}

		Set<URI> changedUris = fileContentsTracker.getChangedURIs();
		if (compilationUnit == null) {
			compilationUnit = new GroovyLSCompilationUnit(config, null, classLoader);
			// we don't care about changed URIs if there's no compilation unit yet
			changedUris = null;
		} else {
			compilationUnit.setClassLoader(classLoader);
			final Set<URI> urisToRemove = changedUris;
			List<SourceUnit> sourcesToRemove = new ArrayList<>();
			compilationUnit.iterator().forEachRemaining(sourceUnit -> {
				URI uri = sourceUnit.getSource().getURI();
				if (urisToRemove.contains(uri)) {
					sourcesToRemove.add(sourceUnit);
				}
			});
			// if an URI has changed, we remove it from the compilation unit so
			// that a new version can be built from the updated source file
			compilationUnit.removeSources(sourcesToRemove);
		}

		if (workspaceRoot != null) {
			addDirectoryToCompilationUnit(workspaceRoot, compilationUnit, fileContentsTracker, changedUris);
		} else {
			final Set<URI> urisToAdd = changedUris;
			fileContentsTracker.getOpenURIs().forEach(uri -> {
				// if we're only tracking changes, skip all files that haven't
				// actually changed
				if (urisToAdd != null && !urisToAdd.contains(uri)) {
					return;
				}
				String contents = fileContentsTracker.getContents(uri);
				addOpenFileToCompilationUnit(uri, contents, compilationUnit);
			});
		}

		return compilationUnit;
	}

	protected CompilerConfiguration getConfiguration() {
		CompilerConfiguration config = new CompilerConfiguration();

		Map<String, Boolean> optimizationOptions = new HashMap<>();
		optimizationOptions.put(CompilerConfiguration.GROOVYDOC, true);
		config.setOptimizationOptions(optimizationOptions);

		List<String> classpathList = new ArrayList<>();
		getClasspathList(classpathList);
		config.setClasspathList(classpathList);

		return config;
	}

	protected void getClasspathList(List<String> result) {
		if (additionalClasspathList == null) {
			return;
		}

		for (String entry : additionalClasspathList) {
			processClasspathEntry(entry, result);
		}
	}

	private static void processClasspathEntry(String entry, List<String> result) {
		boolean mustBeDirectory = false;
		if (entry.endsWith("*")) {
			entry = entry.substring(0, entry.length() - 1);
			mustBeDirectory = true;
		}

		File file = new File(entry);
		if (!file.exists()) {
			return;
		}
		if (file.isDirectory()) {
			addJarsFromDirectory(file, result);
		} else if (!mustBeDirectory && file.isFile() && file.getName().endsWith(".jar")) {
			result.add(entry);
		}
	}

	private static void addJarsFromDirectory(File directory, List<String> result) {
		File[] files = directory.listFiles();
		if (files == null) {
			return;
		}

		for (File child : files) {
			if (child.isFile() && child.getName().endsWith(".jar")) {
				result.add(child.getPath());
			}
		}
	}

	protected void addDirectoryToCompilationUnit(Path dirPath, GroovyLSCompilationUnit compilationUnit,
																							 FileContentsTracker fileContentsTracker, Set<URI> changedUris) {
		try {
			if (Files.exists(dirPath)) {
				Files.walk(dirPath).forEach(filePath ->
					processGroovyFile(filePath, compilationUnit, fileContentsTracker, changedUris)
				);
			}
		} catch (IOException e) {
			log.error("Failed to walk directory for source files: {}", dirPath, e);
		}

		fileContentsTracker.getOpenURIs().forEach(uri ->
			processOpenFile(uri, dirPath, fileContentsTracker, compilationUnit, changedUris)
		);
	}

	private void processGroovyFile(Path filePath, GroovyLSCompilationUnit compilationUnit,
																 FileContentsTracker fileContentsTracker, Set<URI> changedUris) {
		if (!filePath.toString().endsWith(FILE_EXTENSION_GROOVY)) {
			return;
		}

		URI fileURI = filePath.toUri();
		if (fileContentsTracker.isOpen(fileURI)) {
			return;
		}

		File file = filePath.toFile();
		if (!file.isFile()) {
			return;
		}

		if (changedUris == null || changedUris.contains(fileURI)) {
			compilationUnit.addSource(file);
		}
	}

	private void processOpenFile(URI uri, Path dirPath, FileContentsTracker fileContentsTracker,
															 GroovyLSCompilationUnit compilationUnit, Set<URI> changedUris) {
		Path openPath = Paths.get(uri);
		if (!openPath.normalize().startsWith(dirPath.normalize())) {
			return;
		}

		if (changedUris != null && !changedUris.contains(uri)) {
			return;
		}

		String contents = fileContentsTracker.getContents(uri);
		addOpenFileToCompilationUnit(uri, contents, compilationUnit);
	}

	protected void addOpenFileToCompilationUnit(URI uri, String contents, GroovyLSCompilationUnit compilationUnit) {
		Path filePath = Paths.get(uri);
		SourceUnit sourceUnit = new SourceUnit(filePath.toString(),
				new StringReaderSourceWithURI(contents, uri, compilationUnit.getConfiguration()),
				compilationUnit.getConfiguration(), compilationUnit.getClassLoader(),
				compilationUnit.getErrorCollector());
		compilationUnit.addSource(sourceUnit);
	}
}
