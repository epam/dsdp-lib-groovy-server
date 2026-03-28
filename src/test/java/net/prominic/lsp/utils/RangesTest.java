package net.prominic.lsp.utils;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class RangesTest {

  @Test
  void testGetSubstringSingleLine() {
    String text = "Hello World";
    Range range = new Range(new Position(0, 0), new Position(0, 5));

    String result = Ranges.getSubstring(text, range);

    Assertions.assertEquals("Hello", result);
  }

  @Test
  void testGetSubstringMultipleLines() {
    String text = """
      First line
      Second line
      Third line""";

    Range range = new Range(new Position(0, 6), new Position(2, 5));

    String result = Ranges.getSubstring(text, range);

    Assertions.assertEquals("line\nSecond line\nThird", result);
  }

  @Test
  void testGetSubstringWithMaxLines() {
    String text = """
      Line 1
      Line 2
      Line 3
      Line 4""";

    Range range = new Range(new Position(0, 0), new Position(3, 6));

    String result = Ranges.getSubstring(text, range, 2);

    Assertions.assertEquals("Line 1\n", result);
  }

  @Test
  void testGetSubstringStartPositionOnly() {
    String text = "Test";
    Range range = new Range(new Position(0, 2), new Position(0, 4));

    String result = Ranges.getSubstring(text, range);

    Assertions.assertEquals("st", result);
  }

  @Test
  void testGetSubstringEmptyRange() {
    String text = "Hello";
    Range range = new Range(new Position(0, 2), new Position(0, 2));

    String result = Ranges.getSubstring(text, range);

    Assertions.assertEquals("", result);
  }

  @Test
  void testGetSubstringRangeExceedsText() {
    String text = "Short";
    Range range = new Range(new Position(0, 0), new Position(5, 100));

    String result = Ranges.getSubstring(text, range);

    Assertions.assertEquals("Short", result);
  }

  @Test
  void testGetSubstringMultiLineWithNewlines() {
    String text = """
      package com.example;
      class Test {
        public void method() {
        }
      }""";

    Range range = new Range(new Position(1, 0), new Position(3, 3));

    String result = Ranges.getSubstring(text, range);

    Assertions.assertEquals("class Test {\n  public void method() {\n  }", result);
  }

  @Test
  void testIntersectRangesIntersect() {
    Range range1 = new Range(new Position(0, 0), new Position(2, 10));
    Range range2 = new Range(new Position(1, 5), new Position(3, 0));

    boolean result = Ranges.intersect(range1, range2);

    Assertions.assertTrue(result);
  }

  @Test
  void testIntersectRangesDoNotIntersect() {
    Range range1 = new Range(new Position(0, 0), new Position(1, 10));
    Range range2 = new Range(new Position(3, 0), new Position(4, 10));

    boolean result = Ranges.intersect(range1, range2);

    Assertions.assertFalse(result);
  }

  @Test
  void testIntersectRange2StartInsideRange1() {
    Range range1 = new Range(new Position(0, 0), new Position(2, 10));
    Range range2 = new Range(new Position(1, 0), new Position(3, 0));

    boolean result = Ranges.intersect(range1, range2);

    Assertions.assertTrue(result);
  }

  @Test
  void testIntersectRange2EndInsideRange1() {
    Range range1 = new Range(new Position(1, 0), new Position(3, 10));
    Range range2 = new Range(new Position(0, 0), new Position(2, 0));

    boolean result = Ranges.intersect(range1, range2);

    Assertions.assertTrue(result);
  }

  @Test
  void testIntersectRangesIdentical() {
    Range range1 = new Range(new Position(0, 0), new Position(2, 10));
    Range range2 = new Range(new Position(0, 0), new Position(2, 10));

    boolean result = Ranges.intersect(range1, range2);

    Assertions.assertTrue(result);
  }

  @Test
  void testIntersectRangesTouchAtBoundary() {
    Range range1 = new Range(new Position(0, 0), new Position(1, 10));
    Range range2 = new Range(new Position(1, 10), new Position(2, 10));

    boolean result = Ranges.intersect(range1, range2);

    Assertions.assertTrue(result);
  }

  @Test
  void testPrivateConstructor() throws Exception {
    Constructor<Ranges> constructor = Ranges.class.getDeclaredConstructor();
    constructor.setAccessible(true);

    InvocationTargetException exception = Assertions.assertThrows(
      InvocationTargetException.class,
      constructor::newInstance
    );

    Throwable cause = exception.getCause();
    Assertions.assertTrue(cause instanceof UnsupportedOperationException);
    Assertions.assertEquals("Utility class", cause.getMessage());
  }
}
