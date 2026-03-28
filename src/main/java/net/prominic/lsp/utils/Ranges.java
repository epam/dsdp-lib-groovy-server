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
package net.prominic.lsp.utils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;

import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class Ranges {
	private Ranges() {
		throw new UnsupportedOperationException("Utility class");
	}

  public static boolean contains(Range range, Position position) {
    return Positions.COMPARATOR.compare(position, range.getStart()) >= 0
      && Positions.COMPARATOR.compare(position, range.getEnd()) <= 0;
  }

  public static boolean intersect(Range r1, Range r2) {
    return contains(r1, r2.getStart()) || contains(r1, r2.getEnd());
  }

  public static String getSubstring(String string, Range range) {
    return getSubstring(string, range, 0);
  }

  public static String getSubstring(String string, Range range, int maxLines) {
    Position start = range.getStart();
    Position end = range.getEnd();
    int startLine = start.getLine();
    int startChar = start.getCharacter();
    int endLine = end.getLine();
    int endChar = end.getCharacter();
    int lineCount = 1 + (endLine - startLine);
    if (maxLines > 0 && lineCount > maxLines) {
      endLine = startLine + maxLines - 1;
      endChar = 0;
    }
    try (BufferedReader reader = new BufferedReader(new StringReader(string))) {
      skipLines(reader, startLine);
      skipCharacters(reader, startChar);

      StringBuilder builder = new StringBuilder();
      int endCharStart = startChar;
      int maxLineBreaks = endLine - startLine;

      if (maxLineBreaks > 0) {
        endCharStart = 0;
        readLinesWithBreaks(reader, builder, maxLineBreaks);
      }

      readRemainingCharacters(reader, builder, endCharStart, endChar);
      return builder.toString();
    } catch (IOException e) {
      log.error("Error reading substring from range: {}", range, e);
      return null;
    }
  }

  private static void skipLines(BufferedReader reader, int count) throws IOException {
    for (int i = 0; i < count; i++) {
      String line = reader.readLine();
      if (line == null) {
        break;
      }
    }
  }

  private static void skipCharacters(BufferedReader reader, int count) throws IOException {
    for (int i = 0; i < count; i++) {
      if (reader.read() == -1) {
        break;
      }
    }
  }

  private static void readLinesWithBreaks(BufferedReader reader,
                                          StringBuilder builder,
                                          int maxLineBreaks) throws IOException {
    int readLines = 0;
    while (readLines < maxLineBreaks) {
      int ch = reader.read();
      if (ch == -1) {
        break;
      }
      char character = (char) ch;
      if (character == '\n') {
        readLines++;
      }
      builder.append(character);
    }
  }

  private static void readRemainingCharacters(BufferedReader reader,
                                              StringBuilder builder,
                                              int startChar,
                                              int endChar) throws IOException {
    for (int i = startChar; i < endChar; i++) {
      int ch = reader.read();
      if (ch == -1) {
        break;
      }
      builder.append((char) ch);
    }
  }
}
