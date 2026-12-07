package com.httrack.android;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/** The JNI glue drives the engine through its installed headers only, so a bump cannot break it. */
public class JniPublicApiTest {
  private static final String[] GLUE = {"htslibjni.c", "htslibjni.h", "htslibjni-private.h"};

  /** Basenames of the headers the engine installs (DevIncludes_DATA in src/Makefile.am). */
  private static Set<String> installedHeaders() throws IOException {
    final String am = TestSources.read(TestSources.engineFile("src/Makefile.am"))
        .replaceAll("\\\\\n\\s*", " ");
    final Matcher m = Pattern.compile("DevIncludes_DATA\\s*=\\s*([^\n]*)").matcher(am);
    assertTrue("the engine must still list its installed headers", m.find());
    final Set<String> names = new LinkedHashSet<String>();
    for (final String path : m.group(1).trim().split("\\s+")) {
      names.add(new File(path).getName());
    }
    assertTrue(names.contains("httrack-library.h"));
    return names;
  }

  @Test
  public void glueIncludesOnlyInstalledEngineHeaders() throws IOException {
    final Set<String> installed = installedHeaders();
    final File jni = TestSources.engineFile("..");
    final Pattern include = Pattern.compile("(?m)^\\s*#\\s*include\\s+\"([^\"]+)\"");
    for (final String glue : GLUE) {
      final Matcher m = include.matcher(TestSources.jniSource(glue));
      while (m.find()) {
        final String name = m.group(1);
        final boolean ours = new File(jni, name).isFile()
            || new File(new File(jni, "coffeecatch"), name).isFile();
        assertTrue(glue + " includes " + name + ", which the engine does not install",
            ours || installed.contains(name));
      }
    }
  }

  @Test
  public void glueBuildsWithoutTheInternalSwitch() throws IOException {
    final String mk = TestSources.flattenedMakefile();
    final Matcher module = Pattern.compile("LOCAL_MODULE\\s*:=\\s*htslibjni\\b").matcher(mk);
    assertTrue("Android.mk must still define the htslibjni module", module.find());
    final String body = mk.substring(module.end()).split("include \\$\\(BUILD")[0];
    assertTrue(body.contains("LOCAL_CFLAGS"));
    assertFalse("htslibjni must not see the engine internals", body.contains("HTS_INTERNAL_BUILD"));
  }
}
