/// /////////////////////////////////////////////////////////////////////////////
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
package net.prominic.groovyls.compiler.util;

import java.util.Collections;
import java.util.List;

import org.codehaus.groovy.ast.ASTNode;
import org.codehaus.groovy.ast.ClassNode;
import org.codehaus.groovy.ast.FieldNode;
import org.codehaus.groovy.ast.ImportNode;
import org.codehaus.groovy.ast.MethodNode;
import org.codehaus.groovy.ast.ModuleNode;
import org.codehaus.groovy.ast.Parameter;
import org.codehaus.groovy.ast.PropertyNode;
import org.codehaus.groovy.ast.Variable;
import org.codehaus.groovy.ast.expr.ArgumentListExpression;
import org.codehaus.groovy.ast.expr.BinaryExpression;
import org.codehaus.groovy.ast.expr.ClassExpression;
import org.codehaus.groovy.ast.expr.ConstantExpression;
import org.codehaus.groovy.ast.expr.ConstructorCallExpression;
import org.codehaus.groovy.ast.expr.DeclarationExpression;
import org.codehaus.groovy.ast.expr.Expression;
import org.codehaus.groovy.ast.expr.MethodCall;
import org.codehaus.groovy.ast.expr.MethodCallExpression;
import org.codehaus.groovy.ast.expr.PropertyExpression;
import org.codehaus.groovy.ast.expr.VariableExpression;
import org.codehaus.groovy.ast.stmt.ExpressionStatement;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import net.prominic.groovyls.compiler.ast.ASTNodeVisitor;
import net.prominic.groovyls.util.GroovyLanguageServerUtils;

public class GroovyASTUtils {
  private static final int EXACT_TYPE_MATCH_SCORE = 1000;
  private static final int DERIVED_TYPE_MATCH_SCORE = 100;

  private GroovyASTUtils() {
    throw new UnsupportedOperationException("Utility class");
  }

  public static ASTNode getEnclosingNodeOfType(ASTNode offsetNode,
                                               Class<? extends ASTNode> nodeType,
                                               ASTNodeVisitor astVisitor) {
    ASTNode current = offsetNode;
    while (current != null) {
      if (nodeType.isInstance(current)) {
        return current;
      }
      current = astVisitor.getParent(current);
    }
    return null;
  }

  public static ASTNode getDefinition(ASTNode node, boolean strict, ASTNodeVisitor astVisitor) {
    if (node == null) {
      return null;
    }

    ASTNode unwrappedNode = unwrapExpressionStatement(node);
    return getDefinitionForNodeType(unwrappedNode, strict, astVisitor);
  }

  private static ASTNode getDefinitionForNodeType(ASTNode unwrappedNode, boolean strict,
                                                   ASTNodeVisitor astVisitor) {
    ASTNode classDefinition = getDefinitionForClassTypes(unwrappedNode, strict, astVisitor);
    if (classDefinition != null) {
      return classDefinition;
    }

    ASTNode expressionDefinition = getDefinitionForExpressionTypes(unwrappedNode, strict,
        astVisitor);
    if (expressionDefinition != null) {
      return expressionDefinition;
    }

    return getDefinitionForVariableTypes(unwrappedNode);
  }

  private static ASTNode getDefinitionForClassTypes(ASTNode node, boolean strict,
                                                     ASTNodeVisitor astVisitor) {
    if (node instanceof ClassNode classNode) {
      return tryToResolveOriginalClassNode(classNode, strict, astVisitor);
    }
    if (node instanceof ClassExpression classExpression) {
      return tryToResolveOriginalClassNode(classExpression.getType(), strict, astVisitor);
    }
    if (node instanceof ImportNode importNode) {
      return tryToResolveOriginalClassNode(importNode.getType(), strict, astVisitor);
    }
    return null;
  }

  private static ASTNode getDefinitionForExpressionTypes(ASTNode node, boolean strict,
                                                          ASTNodeVisitor astVisitor) {
    if (node instanceof ConstructorCallExpression constructorCallExpression) {
      return getMethodFromCallExpression(constructorCallExpression, astVisitor);
    }
    if (node instanceof DeclarationExpression declarationExpression) {
      return getDefinitionFromDeclaration(declarationExpression, strict, astVisitor);
    }
    if (node instanceof ConstantExpression) {
      return getDefinitionFromConstant(astVisitor.getParent(node), astVisitor);
    }
    if (node instanceof MethodNode) {
      return node;
    }
    return null;
  }

  private static ASTNode getDefinitionForVariableTypes(ASTNode node) {
    if (node instanceof VariableExpression variableExpression) {
      return getDefinitionFromVariable(variableExpression);
    }
    if (node instanceof Variable) {
      return node;
    }
    return null;
  }

  private static ASTNode unwrapExpressionStatement(ASTNode node) {
    if (node instanceof ExpressionStatement expressionStatement) {
      return expressionStatement.getExpression();
    }
    return node;
  }

  private static ASTNode getDefinitionFromDeclaration(DeclarationExpression declExpression,
                                                      boolean strict,
                                                      ASTNodeVisitor astVisitor) {
    if (declExpression.isMultipleAssignmentDeclaration()) {
      return null;
    }
    ClassNode originType = declExpression.getVariableExpression().getOriginType();
    return tryToResolveOriginalClassNode(originType, strict, astVisitor);
  }

  private static ASTNode getDefinitionFromConstant(ASTNode parentNode, ASTNodeVisitor astVisitor) {
    if (parentNode == null) {
      return null;
    }
    if (parentNode instanceof MethodCallExpression methodCallExpression) {
      return getMethodFromCallExpression(methodCallExpression, astVisitor);
    }
    if (parentNode instanceof PropertyExpression propertyExpression) {
      PropertyNode propNode = getPropertyFromExpression(propertyExpression, astVisitor);
      if (propNode != null) {
        return propNode;
      }
      return getFieldFromExpression(propertyExpression, astVisitor);
    }
    return null;
  }

  private static ASTNode getDefinitionFromVariable(VariableExpression variableExpression) {
    Variable accessedVariable = variableExpression.getAccessedVariable();
    if (accessedVariable instanceof ASTNode astNode) {
      return astNode;
    }
    // DynamicVariable is not an ASTNode, so skip it
    return null;
  }

  public static ASTNode getTypeDefinition(ASTNode node, ASTNodeVisitor astVisitor) {
    ASTNode definitionNode = getDefinition(node, false, astVisitor);
    if (definitionNode == null) {
      return null;
    }
    if (definitionNode instanceof MethodNode method) {
      return tryToResolveOriginalClassNode(method.getReturnType(), true, astVisitor);
    } else if (definitionNode instanceof Variable variable) {
      return tryToResolveOriginalClassNode(variable.getOriginType(), true, astVisitor);
    }
    return null;
  }

  public static List<ASTNode> getReferences(ASTNode node, ASTNodeVisitor ast) {
    ASTNode definitionNode = getDefinition(node, true, ast);
    if (definitionNode == null) {
      return Collections.emptyList();
    }
    return ast.getNodes().stream().filter(otherNode -> {
      ASTNode otherDefinition = getDefinition(otherNode, false, ast);
      return definitionNode.equals(
          otherDefinition) && node.getLineNumber() != -1 && node.getColumnNumber() != -1;
    }).toList();
  }

  private static ClassNode tryToResolveOriginalClassNode(ClassNode node,
                                                         boolean strict,
                                                         ASTNodeVisitor ast) {
    for (ClassNode originalNode : ast.getClassNodes()) {
      if (originalNode.equals(node)) {
        return originalNode;
      }
    }
    if (strict) {
      return null;
    }
    return node;
  }

  public static PropertyNode getPropertyFromExpression(PropertyExpression node,
                                                       ASTNodeVisitor astVisitor) {
    ClassNode classNode = getTypeOfNode(node.getObjectExpression(), astVisitor);
    if (classNode != null) {
      return classNode.getProperty(node.getProperty().getText());
    }
    return null;
  }

  public static FieldNode getFieldFromExpression(PropertyExpression node,
                                                 ASTNodeVisitor astVisitor) {
    ClassNode classNode = getTypeOfNode(node.getObjectExpression(), astVisitor);
    if (classNode != null) {
      return classNode.getField(node.getProperty().getText());
    }
    return null;
  }

  public static List<FieldNode> getFieldsForLeftSideOfPropertyExpression(Expression node,
                                                                         ASTNodeVisitor astVisitor) {
    ClassNode classNode = getTypeOfNode(node, astVisitor);
    if (classNode != null) {
      boolean statics = node instanceof ClassExpression;
      return classNode.getFields().stream()
          .filter(fieldNode -> statics ? fieldNode.isStatic() : !fieldNode.isStatic())
          .toList();
    }
    return Collections.emptyList();
  }

  public static List<PropertyNode> getPropertiesForLeftSideOfPropertyExpression(Expression node,
                                                                                ASTNodeVisitor astVisitor) {
    ClassNode classNode = getTypeOfNode(node, astVisitor);
    if (classNode != null) {
      boolean statics = node instanceof ClassExpression;
      return classNode.getProperties().stream()
          .filter(propNode -> statics ? propNode.isStatic() : !propNode.isStatic())
          .toList();
    }
    return Collections.emptyList();
  }

  public static List<MethodNode> getMethodsForLeftSideOfPropertyExpression(Expression node,
                                                                           ASTNodeVisitor astVisitor) {
    ClassNode classNode = getTypeOfNode(node, astVisitor);
    if (classNode != null) {
      boolean statics = node instanceof ClassExpression;
      return classNode.getMethods().stream()
          .filter(methodNode -> statics ? methodNode.isStatic() : !methodNode.isStatic())
          .toList();
    }
    return Collections.emptyList();
  }

  public static ClassNode getTypeOfNode(ASTNode node, ASTNodeVisitor astVisitor) {
    if (node instanceof BinaryExpression binaryExpression) {
      return getTypeOfBinaryExpression(binaryExpression);
    }
    if (node instanceof ClassExpression classExpression) {
      return classExpression.getType();
    }
    if (node instanceof ConstructorCallExpression constructorCallExpression) {
      return constructorCallExpression.getType();
    }
    if (node instanceof MethodCallExpression methodCallExpression) {
      return getTypeOfMethodCall(methodCallExpression, astVisitor);
    }
    if (node instanceof PropertyExpression propertyExpression) {
      return getTypeOfPropertyExpression(propertyExpression, astVisitor);
    }
    if (node instanceof Variable variable) {
      return getTypeOfVariable(variable, astVisitor);
    }
    if (node instanceof Expression expression) {
      return expression.getType();
    }
    return null;
  }

  private static ClassNode getTypeOfBinaryExpression(BinaryExpression binaryExpr) {
    Expression leftExpr = binaryExpr.getLeftExpression();
    if (binaryExpr.getOperation().getText().equals("[") && leftExpr.getType().isArray()) {
      return leftExpr.getType().getComponentType();
    }
    return null;
  }

  private static ClassNode getTypeOfMethodCall(MethodCallExpression expression,
                                               ASTNodeVisitor astVisitor) {
    MethodNode methodNode = getMethodFromCallExpression(expression, astVisitor);
    if (methodNode != null) {
      return methodNode.getReturnType();
    }
    return expression.getType();
  }

  private static ClassNode getTypeOfPropertyExpression(PropertyExpression expression,
                                                       ASTNodeVisitor astVisitor) {
    PropertyNode propNode = getPropertyFromExpression(expression, astVisitor);
    if (propNode != null) {
      return getTypeOfNode(propNode, astVisitor);
    }
    return expression.getType();
  }

  private static ClassNode getTypeOfVariable(Variable variable, ASTNodeVisitor astVisitor) {
    if (variable.getName().equals("this")) {
      return getTypeOfThisVariable(variable, astVisitor);
    }
    if (variable.isDynamicTyped()) {
      ClassNode dynamicType = getTypeOfDynamicVariable(variable, astVisitor);
      if (dynamicType != null) {
        return dynamicType;
      }
    }
    return variable.getOriginType();
  }

  private static ClassNode getTypeOfThisVariable(Variable variable, ASTNodeVisitor astVisitor) {
    return (ClassNode) getEnclosingNodeOfType((ASTNode) variable, ClassNode.class, astVisitor);
  }

  private static ClassNode getTypeOfDynamicVariable(Variable variable, ASTNodeVisitor astVisitor) {
    ASTNode defNode = getDefinition((ASTNode) variable, false, astVisitor);
    if (!(defNode instanceof Variable defVar)) {
      return null;
    }

    if (defVar.hasInitialExpression()) {
      return getTypeOfNode(defVar.getInitialExpression(), astVisitor);
    }

    ASTNode declNode = astVisitor.getParent(defNode);
    if (declNode instanceof DeclarationExpression declarationExpression) {
      return getTypeOfNode(declarationExpression.getRightExpression(), astVisitor);
    }

    return null;
  }

  public static List<MethodNode> getMethodOverloadsFromCallExpression(MethodCall node,
                                                                      ASTNodeVisitor astVisitor) {
    if (node instanceof MethodCallExpression methodCallExpr) {
      ClassNode leftType = getTypeOfNode(methodCallExpr.getObjectExpression(), astVisitor);
      if (leftType != null) {
        return leftType.getMethods(methodCallExpr.getMethod().getText());
      }
    } else if (node instanceof ConstructorCallExpression constructorCallExpr) {
      ClassNode constructorType = constructorCallExpr.getType();
      if (constructorType != null) {
        return constructorType.getDeclaredConstructors().stream()
            .map(MethodNode.class::cast)
            .toList();
      }
    }
    return Collections.emptyList();
  }

  public static MethodNode getMethodFromCallExpression(MethodCall node, ASTNodeVisitor astVisitor) {
    return getMethodFromCallExpression(node, astVisitor, -1);
  }

  public static MethodNode getMethodFromCallExpression(MethodCall node,
                                                       ASTNodeVisitor astVisitor,
                                                       int argIndex) {
    List<MethodNode> possibleMethods = getMethodOverloadsFromCallExpression(node, astVisitor);
    if (!possibleMethods.isEmpty() && node.getArguments() instanceof ArgumentListExpression actualArguments) {
      return possibleMethods.stream().max((m1, m2) -> {
        Parameter[] p1 = m1.getParameters();
        Parameter[] p2 = m2.getParameters();
        int m1Value = calculateArgumentsScore(p1, actualArguments, argIndex);
        int m2Value = calculateArgumentsScore(p2, actualArguments, argIndex);
        if (m1Value > m2Value) {
          return 1;
        } else if (m1Value < m2Value) {
          return -1;
        }
        return 0;
      }).orElse(null);
    }
    return null;
  }

  private static int calculateArgumentsScore(Parameter[] parameters,
                                             ArgumentListExpression arguments,
                                             int argIndex) {
    int paramCount = parameters.length;
    int expressionsCount = arguments.getExpressions().size();
    int argsCount = calculateArgsCount(expressionsCount, argIndex);
    int minCount = Math.min(paramCount, argsCount);

    int score = calculateEmptySignatureScore(minCount, paramCount, argsCount);
    score += calculateParameterMatchingScore(parameters, arguments, minCount, expressionsCount,
        paramCount);

    return score;
  }

  private static int calculateArgsCount(int expressionsCount, int argIndex) {
    if (argIndex >= expressionsCount) {
      return argIndex + 1;
    }
    return expressionsCount;
  }

  private static int calculateEmptySignatureScore(int minCount, int paramCount, int argsCount) {
    if (minCount == 0 && paramCount == argsCount) {
      return 1;
    }
    return 0;
  }

  private static int calculateParameterMatchingScore(Parameter[] parameters,
                                                     ArgumentListExpression arguments,
                                                     int minCount,
                                                     int expressionsCount,
                                                     int paramCount) {
    int score = 0;
    for (int i = 0; i < minCount; i++) {
      ClassNode argType = getArgumentType(arguments, i, expressionsCount);
      ClassNode paramType = getParameterType(parameters, i, paramCount);
      score += calculateTypeMatchScore(argType, paramType);
    }
    return score;
  }

  private static ClassNode getArgumentType(ArgumentListExpression arguments,
                                           int index,
                                           int expressionsCount) {
    if (index < expressionsCount) {
      return arguments.getExpression(index).getType();
    }
    return null;
  }

  private static ClassNode getParameterType(Parameter[] parameters, int index, int paramCount) {
    if (index < paramCount) {
      return parameters[index].getType();
    }
    return null;
  }

  private static int calculateTypeMatchScore(ClassNode argType, ClassNode paramType) {
    if (argType != null && paramType != null) {
      if (argType.equals(paramType)) {
        return EXACT_TYPE_MATCH_SCORE; // equal types are preferred
      }
      if (argType.isDerivedFrom(paramType)) {
        return DERIVED_TYPE_MATCH_SCORE; // subtypes are nice, but less important
      }
      return 1; // if a type doesn't match at all, it's not worth much
    }
    if (paramType != null) {
      return 1; // extra parameters are like a type not matching
    }
    return 0;
  }

  public static Range findAddImportRange(ASTNode offsetNode, ASTNodeVisitor astVisitor) {
    ModuleNode moduleNode = (ModuleNode) GroovyASTUtils.getEnclosingNodeOfType(offsetNode,
        ModuleNode.class,
        astVisitor);
    if (moduleNode == null) {
      return new Range(new Position(0, 0), new Position(0, 0));
    }
    ASTNode afterNode = null;
    List<ImportNode> importNodes = moduleNode.getImports();
    if (!importNodes.isEmpty()) {
      afterNode = importNodes.get(importNodes.size() - 1);
    }
    if (afterNode == null) {
      afterNode = moduleNode.getPackage();
    }
    if (afterNode == null) {
      return new Range(new Position(0, 0), new Position(0, 0));
    }
    Range nodeRange = GroovyLanguageServerUtils.astNodeToRange(afterNode);
    if (nodeRange == null) {
      return new Range(new Position(0, 0), new Position(0, 0));
    }
    Position position = new Position(nodeRange.getEnd().getLine() + 1, 0);
    return new Range(position, position);
  }
}
