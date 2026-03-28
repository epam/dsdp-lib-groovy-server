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
package net.prominic.groovyls.compiler.util;

import groovy.lang.groovydoc.Groovydoc;
import groovy.lang.groovydoc.GroovydocHolder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

class GroovydocUtilsTest {

  @Test
  void testGroovydocToMarkdownDescriptionWithNull() {
    String result = GroovydocUtils.groovydocToMarkdownDescription(null);
    Assertions.assertNull(result);
  }

  @Test
  void testGroovydocToMarkdownDescriptionWithNonPresentGroovydoc() {
    Groovydoc groovydoc = createGroovydoc(null, false);
    String result = GroovydocUtils.groovydocToMarkdownDescription(groovydoc);
    Assertions.assertNull(result);
  }

  @Test
  void testGroovydocToMarkdownDescriptionSingleLine() {
    String content = "/** Simple description */";
    Groovydoc groovydoc = createGroovydoc(content, true);

    String result = GroovydocUtils.groovydocToMarkdownDescription(groovydoc);

    Assertions.assertEquals("Simple description", result);
  }

  @ParameterizedTest
  @MethodSource("provideMultiLineTestCases")
  void testGroovydocToMarkdownDescriptionMultiLine(String content, String expectedPart1, String expectedPart2) {
    Groovydoc groovydoc = createGroovydoc(content, true);

    String result = GroovydocUtils.groovydocToMarkdownDescription(groovydoc);

    Assertions.assertTrue(result.contains(expectedPart1));
    Assertions.assertTrue(result.contains(expectedPart2));
  }

  private static Stream<Arguments> provideMultiLineTestCases() {
    return Stream.of(
      Arguments.of("""
        /** First line
         * Second line
         * Third line
         */""", "First line", "Second line"),
      Arguments.of("""
        /** Text with <pre>code block</pre>
         */""", "```", "code block"),
      Arguments.of("""
        /** First line
         *
         * Third line
         */""", "First line", "Third line")
    );
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
    "/** Text with <em>emphasis</em> */ | _emphasis_",
    "/** Text with <i>italic</i> */ | _italic_",
    "/** Text with <strong>bold</strong> */ | **bold**",
    "/** Text with <b>bold</b> */ | **bold**",
    "/** Text with <code>code</code> */ | `code`",
    "/** Line one<br/>Line two */ | '  \n'",
    "/** Text with <hr/> separator */ | ---"
  })
  void testGroovydocToMarkdownDescriptionWithSimpleTags(String content, String expectedMarkdown) {
    Groovydoc groovydoc = createGroovydoc(content, true);

    String result = GroovydocUtils.groovydocToMarkdownDescription(groovydoc);

    Assertions.assertTrue(result.contains(expectedMarkdown));
  }

  @Test
  void testGroovydocToMarkdownDescriptionWithParagraphTag() {
    String content = """
      /** <p>Paragraph text
       */""";
    Groovydoc groovydoc = createGroovydoc(content, true);

    String result = GroovydocUtils.groovydocToMarkdownDescription(groovydoc);

    Assertions.assertTrue(result.contains("Paragraph text"));
  }

  @Test
  void testGroovydocToMarkdownDescriptionIgnoresAtTags() {
    String content = """
      /** Description line
       * @param name parameter description
       * @return return description
       */""";
    Groovydoc groovydoc = createGroovydoc(content, true);

    String result = GroovydocUtils.groovydocToMarkdownDescription(groovydoc);

    Assertions.assertTrue(result.contains("Description line"));
    Assertions.assertFalse(result.contains("@param"));
    Assertions.assertFalse(result.contains("@return"));
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
    "/** Text with <a href='http://example.com'>link</a> */ | link | href",
    "/** Text with <tag ns:attr='value'>content</tag> */ | content | ns:attr"
  })
  void testGroovydocToMarkdownDescriptionStripsAttributes(String content, String shouldContain, String shouldNotContain) {
    Groovydoc groovydoc = createGroovydoc(content, true);

    String result = GroovydocUtils.groovydocToMarkdownDescription(groovydoc);

    Assertions.assertTrue(result.contains(shouldContain));
    Assertions.assertFalse(result.contains(shouldNotContain));
  }

  @Test
  void testGroovydocToMarkdownDescriptionComplexExample() {
    String content = """
      /** This is a <b>complex</b> description
       * with <code>code</code> and <em>emphasis</em>
       * <pre>
       * code block example
       * </pre>
       * @param test ignored parameter
       */""";
    Groovydoc groovydoc = createGroovydoc(content, true);

    String result = GroovydocUtils.groovydocToMarkdownDescription(groovydoc);

    Assertions.assertTrue(result.contains("**complex**"));
    Assertions.assertTrue(result.contains("`code`"));
    Assertions.assertTrue(result.contains("_emphasis_"));
    Assertions.assertTrue(result.contains("```"));
    Assertions.assertFalse(result.contains("@param"));
  }

  private Groovydoc createGroovydoc(String content, boolean isPresent) {
    GroovydocHolder holder = new GroovydocHolder() {
      @Override
      public Groovydoc getGroovydoc() {
        return null;
      }

      @Override
      public Object getInstance() {
        return this;
      }
    };

    return new Groovydoc(content != null ? content : "", holder) {
      @Override
      public boolean isPresent() {
        return isPresent;
      }
    };
  }
}
