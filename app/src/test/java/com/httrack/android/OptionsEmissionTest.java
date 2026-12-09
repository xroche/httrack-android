package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/**
 * What the app adds around the engine's words: hts_winprofile_argv() reads the profile, and the
 * action, the start URLs, the cookies file and the WARC name stay ours.
 */
public class OptionsEmissionTest {
  private static final String[] ENGINE = { "-r3", "--cache=2", "-s2", "+*.png" };

  private static OptionsMapper mapper(final Object... idValues) {
    final OptionsMapper mapper = new OptionsMapper();
    for (int i = 0; i < idValues.length; i += 2) {
      mapper.setMap((Integer) idValues[i], (String) idValues[i + 1]);
    }
    return mapper;
  }

  private static List<String> list(final String... words) {
    return new ArrayList<String>(Arrays.asList(words));
  }

  private static List<String> with(final List<String> head, final String... tail) {
    head.addAll(Arrays.asList(tail));
    return head;
  }

  /* The engine counts URLs positionally and -iC* carries its 'i': behind the URL it clears the
     count instead of leaving it at one, which switches the crawl onto the doit.log recovery path. */
  @Test
  public void theActionComesFirstThenTheUrlsThenTheEngine() {
    final OptionsMapper update = mapper(R.id.radioAction, "1", R.id.fieldWebsiteURLs,
        "http://a.example/ \n http://b.example/");
    assertEquals(with(list("-iC2", "http://a.example/", "http://b.example/"), ENGINE),
        update.commandline(ENGINE));
  }

  @Test
  public void aNewMirrorSendsNoAction() {
    for (final String action : new String[] { null, "", "2", "-1", "x" }) {
      assertEquals(action, with(list(), ENGINE),
          mapper(R.id.radioAction, action).commandline(ENGINE));
    }
  }

  @Test
  public void continueAsksForCachePriority() {
    assertEquals(list("-iC1", "-r3", "-C1", "-s2", "+*.png"),
        mapper(R.id.radioAction, "0").commandline(ENGINE));
  }

  /* The URL field is the one hardening point left on our side. */
  @Test
  public void aUrlThatReadsAsAnOptionIsDropped() {
    assertEquals(with(list("http://a.example/"), ENGINE),
        mapper(R.id.fieldWebsiteURLs, "-r5 http://a.example/ file:///etc/passwd")
            .commandline(ENGINE));
  }

  @Test
  public void theCookiesFileIsOursToSend() {
    assertEquals(with(list(), "-r3", "--cache=2", "-s2", "+*.png", "-%K", "c.txt"),
        mapper(R.id.editCookiesFile, "c.txt").commandline(ENGINE));
    assertEquals(with(list(), ENGINE), mapper(R.id.editCookiesFile, "").commandline(ENGINE));
  }

  /* The engine reads no WarcFile key, and the name switches WARC on by itself. */
  @Test
  public void theWarcNameNeedsTheEngineToSendWarc() {
    final OptionsMapper named = mapper(R.id.editWarcFile, "site");
    assertEquals(list("--warc", "--warc-file", "site"),
        named.commandline(new String[] { "--warc" }));
    assertEquals(list("-s2"), named.commandline(new String[] { "-s2" }));
    assertEquals(list("--warc"),
        mapper(R.id.editWarcFile, "").commandline(new String[] { "--warc" }));
  }

  private static List<String> lines(final OptionsMapper mapper) {
    return Arrays.asList(mapper.profileText().split("\n", -1));
  }

  /* An empty line ends the file for the engine's reader, so no key may write one. */
  @Test
  public void theProfileStatesEveryKeyOnceAndNoEmptyLine() {
    final List<String> lines = lines(new OptionsMapper());
    assertEquals("", lines.get(lines.size() - 1));
    final List<String> keys = new ArrayList<String>();
    for (final String line : lines.subList(0, lines.size() - 1)) {
      assertTrue(line, line.indexOf('=') > 0);
      final String key = line.substring(0, line.indexOf('='));
      assertFalse("twice: " + key, keys.contains(key));
      keys.add(key);
    }
    assertTrue(keys.contains("Footer"));
    assertFalse("folded into Dos", keys.contains("Iso9660"));
  }

  @Test
  public void anUnsetKeyIsLeftToTheEngine() {
    assertFalse(lines(new OptionsMapper()).toString().contains("Depth="));
    assertTrue(lines(mapper(R.id.editMaxDepth, "")).contains("Depth="));
  }

  /* WinHTTrack's reader decodes %0a and %%, so a header box keeps its lines. */
  @Test
  public void aValueIsEncodedAsWinHttrackReadsIt() {
    final List<String> lines = lines(mapper(R.id.editOtherHeaders, "X-A: 1\nX-B: 50%",
        R.id.checkDosNames, "0", R.id.checkIso9660, "1"));
    assertTrue(lines.contains("OtherHeaders=X-A: 1%0aX-B: 50%%"));
    assertTrue(lines.contains("Dos=2"));
  }

  /* The engine lets these through the filter field, and the old guard refuses them. */
  @Test
  public void theFilterFieldKeepsOurGuard() {
    final List<String> lines = lines(mapper(R.id.editRules,
        "+*.png -O /x http://file:///etc/passwd http://a/?>postfile:/x"
            + " http://a/#httrack-bundle=x -*.zip"));
    assertTrue(lines.toString(), lines.contains("WildCardFilters=+*.png -*.zip"));
  }

  @Test
  public void hostAliasIsWiredIntoTheProfile() {
    assertTrue("HostAlias missing", TestSources.serializerKeys().contains("HostAlias"));
  }

  /* --mime-html and single-file HTML are two ways to fold a page into one file, and the engine
     refuses to start on both. */
  @Test
  public void bothWaysToOneSelfContainedPageAreRefused() {
    assertTrue(CommandlineTokens.hasSelfContainedConflict(list("--mime-html",
        "--single-file")));
    assertTrue(CommandlineTokens.hasSelfContainedConflict(list("--mime-html",
        "--single-file-max-size", "5000000")));
    assertFalse(CommandlineTokens.hasSelfContainedConflict(list("--mime-html",
        "--search-index")));
    assertFalse(CommandlineTokens.hasSelfContainedConflict(list("--single-file")));
  }
}
