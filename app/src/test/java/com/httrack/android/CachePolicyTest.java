package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/** Truth table for the cache-priority decision, then the same decision read off the argv the
 *  shipped mapper builds around the engine's words. */
public class CachePolicyTest {
  private static final String CONTINUE = "0";
  private static final String UPDATE = "1";
  private static final String NEW = null;

  /** Each answer is written out rather than computed, so the table cannot agree with a change
   *  to the expression it checks. */
  @Test
  public void onlyContinuePrioritizesTheCache() {
    assertEquals("continue", true, CachePolicy.prioritizesCache(CONTINUE));
    assertEquals("update", false, CachePolicy.prioritizesCache(UPDATE));
    assertEquals("new", false, CachePolicy.prioritizesCache(NEW));
  }

  /** CurrentAction also arrives from winprofile.ini and from saved preferences, so a value the
   *  RadioGroup would never write is reachable. */
  @Test
  public void theActionIsReadAsAnIndexAndNotAsText() {
    assertTrue("\"00\" is index 0", CachePolicy.prioritizesCache("00"));
    assertTrue("\" +0x\" is index 0", CachePolicy.prioritizesCache(" +0x"));
    assertFalse("\"01\" is index 1", CachePolicy.prioritizesCache("01"));
    assertFalse("empty holds no number", CachePolicy.prioritizesCache(""));
    assertFalse("non-numeric holds no number", CachePolicy.prioritizesCache("zero"));
    assertFalse("an overflowing digit run is no index",
        CachePolicy.prioritizesCache("99999999999999999999"));
  }

  @Test
  public void onlyTheEnginesCacheOptionIsReplaced() {
    assertTrue(CachePolicy.isCacheOption("--cache=0"));
    assertTrue(CachePolicy.isCacheOption("--cache=2"));
    assertFalse(CachePolicy.isCacheOption("--cache"));
    assertFalse(CachePolicy.isCacheOption("-C0"));
    assertFalse(CachePolicy.isCacheOption(null));
  }

  /* The shipped mapper, around what the engine answers for either state of the box. */
  private static List<String> argv(final String action, final String engineCache)
      throws IOException {
    final OptionsMapper mapper = new OptionsMapper();
    mapper.setMap(R.id.radioAction, action);
    return mapper.commandline(new String[] { "-r3", engineCache, "-s2" });
  }

  @Test
  public void continueKeepsItsCacheModeWhicheverTheBox() throws IOException {
    for (final String cache : new String[] { "--cache=0", "--cache=2" }) {
      assertEquals(cache, Arrays.asList("-iC1", "-r3", "-C1", "-s2"), argv(CONTINUE, cache));
      assertEquals(cache, Arrays.asList("-iC1", "-r3", "-C1", "-s2"), argv("00", cache));
    }
  }

  @Test
  public void updateAndNewHonourTheBox() throws IOException {
    assertEquals(Arrays.asList("-iC2", "-r3", "--cache=0", "-s2"), argv(UPDATE, "--cache=0"));
    assertEquals(Arrays.asList("-iC2", "-r3", "--cache=2", "-s2"), argv(UPDATE, "--cache=2"));
    assertEquals(Arrays.asList("-r3", "--cache=0", "-s2"), argv(NEW, "--cache=0"));
  }
}
