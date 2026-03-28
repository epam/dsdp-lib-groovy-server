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
package net.prominic.lsp.utils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.Comparator;

import org.eclipse.lsp4j.Position;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class Positions {
	public static final Comparator<Position> COMPARATOR = (Position p1, Position p2) -> {
		if (p1.getLine() != p2.getLine()) {
			return p1.getLine() - p2.getLine();
		}
		return p1.getCharacter() - p2.getCharacter();
	};

	public static int getOffset(String string, Position position) {
		int line = position.getLine();
		int character = position.getCharacter();

		if (line == 0) {
			return character;
		}

		int currentIndex = findLineStart(string, line);
		if (currentIndex == -1) {
			return -1;
		}

		return currentIndex + character;
	}

	private static int findLineStart(String string, int targetLine) {
		try (BufferedReader reader = new BufferedReader(new StringReader(string))) {
			int currentIndex = 0;
			int readLines = 0;

			while (true) {
				int charCode = reader.read();
				if (charCode == -1) {
					return -1;
				}

				currentIndex++;
				if (charCode == '\n') {
					readLines++;
					if (readLines == targetLine) {
						return currentIndex;
					}
				}
			}
		} catch (IOException e) {
			log.debug("For findLineStart got IOException: ", e);
			return -1;
		}
	}
}
