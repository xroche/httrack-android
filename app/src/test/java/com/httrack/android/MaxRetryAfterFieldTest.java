package com.httrack.android;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** The Retry-After field: its hint and its keyboard. The engine owns the cap. */
public class MaxRetryAfterFieldTest {
  private static String engineDefine(final String name) throws Exception {
    final String header =
        TestSources.read(TestSources.engineFile("src/htsglobal.h"));
    final Matcher define =
        Pattern.compile("#define\\s+" + name + "\\s+(\\d+)").matcher(header);
    assertTrue("the engine no longer defines " + name, define.find());
    return define.group(1);
  }

  /** The hint is what the user reads as the value they get by leaving it blank. */
  @Test
  public void everyVariantHintsTheEnginesDefault() throws Exception {
    final String hint =
        "android:hint=\"" + engineDefine("HTS_DEFAULT_MAX_RETRY_AFTER") + "\"";
    int declaring = 0;
    for (final File layout :
        TestSources.layouts("activity_options_flowcontrol")) {
      final String source = TestSources.read(layout);
      if (!source.contains("editMaxRetryAfter")) {
        continue;
      }
      declaring++;
      assertTrue(layout.getName() + " does not hint the engine default",
          TestSources.between(source, "editMaxRetryAfter", "/>").contains(hint));
    }
    assertTrue("no flow-control layout declares the field", declaring > 0);
  }

  /** Without it the field takes whatever the device keyboard offers. */
  @Test
  public void theFieldAcceptsOnlyLatinDigits() throws Exception {
    final String field = TestSources.between(
        TestSources.read(TestSources.layouts("activity_options_flowcontrol").get(0)),
        "editMaxRetryAfter", "/>");
    assertTrue("the field lost android:digits",
        field.contains("android:digits=\"@string/latin_digits_list\""));
  }
}
