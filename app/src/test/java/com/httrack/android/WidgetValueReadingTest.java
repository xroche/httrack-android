package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** The options screen must read a box or radio value as the crawl does. */
public class WidgetValueReadingTest {
  @Test
  public void theScreenReadsValuesLikeTheMapper() throws IOException {
    final String source = TestSources.withoutCommentsAndStrings(TestSources.read(
        TestSources.mainFile("java/com/httrack/android/WidgetDataExchange.java")));
    final Matcher calls = Pattern.compile("OptionValues\\.leadingInt\\(value\\)").matcher(source);
    int count = 0;
    while (calls.find()) {
      count++;
    }
    assertEquals("checkbox and radio both read with leadingInt", 2, count);
    assertFalse("parseInt throws on a hand-edited value", source.contains("Integer.parseInt(value)"));
  }
}
