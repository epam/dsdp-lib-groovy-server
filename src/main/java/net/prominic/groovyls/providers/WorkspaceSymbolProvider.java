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
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.codehaus.groovy.ast.ASTNode;
import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.FieldNode;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.ast.PropertyNode;
import org.eclipse.lsp4j.SymbolInformation;

import net.prominic.groovyls.compiler.ast.ASTNodeVisitor;
import net.prominic.groovyls.compiler.util.GroovyASTUtils;
import net.prominic.groovyls.util.GroovyLanguageServerUtils;

public class WorkspaceSymbolProvider {
	private final ASTNodeVisitor ast;

	public WorkspaceSymbolProvider(ASTNodeVisitor ast) {
		this.ast = ast;
	}

	@SuppressWarnings("java:S1452") // Wildcard types required for LSP4J compatibility
	public CompletableFuture<List<? extends SymbolInformation>> provideWorkspaceSymbols(String query) {
		if (ast == null) {
			// this shouldn't happen, but let's avoid an exception if something
			// goes terribly wrong.
			return CompletableFuture.completedFuture(Collections.emptyList());
		}
		String lowerCaseQuery = query.toLowerCase();
		List<ASTNode> nodes = ast.getNodes();
		List<SymbolInformation> symbols = nodes.stream()
				.filter(node -> matchesQuery(node, lowerCaseQuery))
				.map(this::nodeToSymbolInformation)
				.filter(Objects::nonNull)
				.toList();
		return CompletableFuture.completedFuture(symbols);
	}

	private boolean matchesQuery(ASTNode node, String lowerCaseQuery) {
		String name = getNodeName(node);
		return name != null && name.toLowerCase().contains(lowerCaseQuery);
	}

	private String getNodeName(ASTNode node) {
		if (node instanceof ClassNode classNode) {
			return classNode.getName();
		} else if (node instanceof MethodNode methodNode) {
			return methodNode.getName();
		} else if (node instanceof FieldNode fieldNode) {
			return fieldNode.getName();
		} else if (node instanceof PropertyNode propNode) {
			return propNode.getName();
		}
		return null;
	}

	private SymbolInformation nodeToSymbolInformation(ASTNode node) {
		URI uri = ast.getURI(node);
		if (node instanceof ClassNode classNode) {
			return GroovyLanguageServerUtils.astNodeToSymbolInformation(classNode, uri, null);
		}

		ClassNode classNode = (ClassNode) GroovyASTUtils.getEnclosingNodeOfType(node, ClassNode.class, ast);
		String className = classNode != null ? classNode.getName() : null;

		if (node instanceof MethodNode methodNode) {
			return GroovyLanguageServerUtils.astNodeToSymbolInformation(methodNode, uri, className);
		}
		if (node instanceof PropertyNode propNode) {
			return GroovyLanguageServerUtils.astNodeToSymbolInformation(propNode, uri, className);
		}
		if (node instanceof FieldNode fieldNode) {
			return GroovyLanguageServerUtils.astNodeToSymbolInformation(fieldNode, uri, className);
		}
		// this should never happen
		return null;
	}
}
