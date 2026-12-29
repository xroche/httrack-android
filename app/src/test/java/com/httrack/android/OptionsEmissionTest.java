package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/**
 * What the app adds around the engine's words: hts_winprofile_argv() reads the profile, and the
 * action, the start URLs and the cookies file stay ours.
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
  public void theActionComesFirstThenTheUrlsThenTheEngine() throws IOException {
    final OptionsMapper update = mapper(R.id.radioAction, "1", R.id.fieldWebsiteURLs,
        "http://a.example/ \n http://b.example/");
    assertEquals(with(list("-iC2", "http://a.example/", "http://b.example/"), ENGINE),
        update.commandline(ENGINE));
  }

  @Test
  public void aNewMirrorSendsNoAction() throws IOException {
    for (final String action : new String[] { null, "", "2", "-1", "x" }) {
      assertEquals(action, with(list(), ENGINE),
          mapper(R.id.radioAction, action).commandline(ENGINE));
    }
  }

  /* The URL field is the one hardening point left on our side. */
  @Test
  public void aUrlThatReadsAsAnOptionIsDropped() throws IOException {
    assertEquals(with(list("http://a.example/"), ENGINE),
        mapper(R.id.fieldWebsiteURLs, "-r5 http://a.example/ file:///etc/passwd")
            .commandline(ENGINE));
  }

  @Test
  public void theCookiesFileIsOursToSend() throws IOException {
    assertEquals(with(with(list(), ENGINE), "-%K", "c.txt"),
        mapper(R.id.editCookiesFile, "c.txt").commandline(ENGINE));
    assertEquals(with(list(), ENGINE), mapper(R.id.editCookiesFile, "").commandline(ENGINE));
  }

  /* The engine sends the WARC name, so it goes in the profile and not after it. */
  @Test
  public void theWarcNameIsTheEnginesToSend() throws IOException {
    final OptionsMapper named = mapper(R.id.checkWarc, "1", R.id.editWarcFile, "site");
    assertTrue(lines(named).contains("WarcFile=site"));
    assertEquals(list("--warc"), named.commandline(new String[] { "--warc" }));
  }

  /* The engine refuses a whole profile with a line over 31999 bytes. */
  @Test
  public void manyStartUrlsStillGiveTheEngineAProfileItReads() throws IOException {
    final StringBuilder urls = new StringBuilder();
    for (int i = 0; urls.length() <= 32000; i++) {
      urls.append("http://example.com/page").append(i).append('\n');
    }
    final OptionsMapper many = mapper(R.id.fieldWebsiteURLs, urls.toString());
    for (final String line : lines(many)) {
      assertTrue(line.substring(0, Math.min(line.length(), 40)), line.length() <= 31999);
    }
    assertTrue(many.commandline(ENGINE).contains("http://example.com/page0"));
  }

  private static List<String> lines(final OptionsMapper mapper) {
    return Arrays.asList(mapper.crawlProfileText().split("\n", -1));
  }

  /* An empty line ends the file for the engine's reader, and a raw line break starts a new key. */
  @Test
  public void theProfileStatesEveryKeyOnOneLine() {
    final List<String> lines = lines(mapper(R.id.editOtherHeaders, "X-A: 1\r\nX-B: 2",
        R.id.editMaxDepth, ""));
    assertEquals("", lines.get(lines.size() - 1));
    for (final String line : lines.subList(0, lines.size() - 1)) {
      assertTrue(line, line.matches("[A-Za-z0-9]+=.*"));
    }
    assertTrue(lines.toString(), lines.contains("OtherHeaders=X-A: 1%0d%0aX-B: 2"));
    assertTrue(lines.toString(), lines.contains("Depth="));
    assertFalse("folded into Dos", lines.toString().contains("Iso9660="));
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

  /* The engine drops an option in the filter field with the word after it. */
  @Test
  public void theFilterFieldReachesTheEngineAsTyped() {
    final List<String> lines = lines(mapper(R.id.editRules, "+*.png -r 5 -%P x -*.zip"));
    assertTrue(lines.toString(), lines.contains("WildCardFilters=+*.png -r 5 -%%P x -*.zip"));
  }

  @Test(expected = IOException.class)
  public void anEngineThatCouldNotReadTheProfileStopsTheCrawl() throws IOException {
    new OptionsMapper().commandline(null);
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
