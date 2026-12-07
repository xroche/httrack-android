package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * A tampered winprofile.ini must not inject engine options through the URL field.
 * These exercise the actual token-production (urlTokens), which UrlSplit.emit
 * delegates to, not just the isOptionLike predicate.
 */
public class ImportProfileHardeningTest {
  @Test
  public void dropsInjectedOptionTokensButKeepsTheUrl() {
    // A CurrentUrl tampered to inject -O: the flag is dropped, the real URL survives.
    final List<String> tokens = CommandlineTokens.urlTokens("-O /evil http://real.example/");
    assertFalse(tokens.contains("-O"));
    assertTrue(tokens.contains("http://real.example/"));
  }

  @Test
  public void keepsNormalUrls() {
    final List<String> tokens =
        CommandlineTokens.urlTokens("http://example.com/ www.foo.org example.com/path?a=b");
    assertEquals(3, tokens.size());
    assertTrue(tokens.contains("www.foo.org"));
  }

  @Test
  public void dropsAllOptionAndPlusTokens() {
    assertTrue(CommandlineTokens.urlTokens("-%O +x").isEmpty());
  }

  /** Rules look like options, so isOptionLike alone cannot filter them. */
  @Test
  public void filterTokensAreOptionLike() {
    assertTrue(CommandlineTokens.isOptionLike("+*.png"));
    assertTrue(CommandlineTokens.isOptionLike("-*.gif"));
    assertFalse(CommandlineTokens.isOptionLike("http://x/"));
  }

  /** The scan-rules field keeps every rule and plain address the app itself writes there. */
  @Test
  public void keepsTheDefaultRulesAndPlainAddresses() throws IOException {
    final Matcher m = Pattern.compile("\"WildCardFilters\",\\s*\"([^\"]*)\"")
        .matcher(TestSources.javaSource("OptionsMapper"));
    assertTrue("no WildCardFilters default", m.find());
    assertEquals(Arrays.asList(m.group(1).split(" ")), CommandlineTokens.filterTokens(m.group(1)));
    final String kept = "-www.ads.com -*/private/* +mime:text/* -*.gif% "
        + "-/private/ http://a.example/ HTTPS://b.example/ ftp://c.example/ www.d.example "
        + "d.example:8080/x localhost:8080/x";
    assertEquals(Arrays.asList(kept.split(" ")), CommandlineTokens.filterTokens(kept));
  }

  /** A tampered profile must not pass an option through the scan-rules field. */
  @Test
  public void dropsOptionsWithTheirValues() {
    assertEquals(Arrays.asList("+*.zip", "-*.exe"), CommandlineTokens.filterTokens(
        "-V touch +*.zip -%W lib.so -O /sdcard/x -%L /x --user-agent x -*.exe -%c0.5 - +"
        + " --proxy=evil.example:8080"));
    // A rule after an option is kept, and ends the option's value.
    assertEquals(Arrays.asList("+*.zip", "http://a/"),
        CommandlineTokens.filterTokens("-r5 +*.zip http://a/"));
    assertEquals(Arrays.asList("-www.x.com"), CommandlineTokens.filterTokens("-O -www.x.com"));
    // -& is -% to the engine, so -&c0.5V is a rate then -V.
    assertEquals(Arrays.asList(), CommandlineTokens.filterTokens("-&c0.5V touch"));
    // Only one word goes as the value.
    assertEquals(Arrays.asList("www.ok.example"),
        CommandlineTokens.filterTokens("-V touch www.ok.example"));
    assertEquals(Arrays.asList(), CommandlineTokens.filterTokens("   "));
    assertEquals(Arrays.asList(), CommandlineTokens.filterTokens(""));
  }

  /** file: reads a local file and @ a local list, so only web addresses pass. */
  @Test
  public void dropsLocalAddresses() {
    assertEquals(Arrays.asList("+*.zip"), CommandlineTokens.filterTokens(
        "file:///etc/passwd FILE:///x @list gopher://x +*.zip"));
  }

  /** The URL field takes the same address check, but may name a saved login. */
  @Test
  public void urlFieldDropsLocalAddresses() {
    assertEquals(Arrays.asList("http://b.example/#httrack-bundle=login", "localhost:8080/x"),
        CommandlineTokens.urlTokens("file:///x @list %2B* %2D*.png http://a.example/?>postfile:/x"
            + " http://b.example/#httrack-bundle=login localhost:8080/x"));
  }

  /** The engine decodes %XX in an address before it reads the scheme. */
  @Test
  public void dropsEncodedLocalAddresses() {
    assertEquals(Arrays.asList("http://a.example/a%20b"), CommandlineTokens.filterTokens(
        "%66ile:///x fil%65:///x %46ILE://x %20file:///x %40list http://a.example/a%20b"
            + " http://a.example/?>postfile:/x http://a.example/%3F%3Epost:x"
            + " http://a.example/#httrack-bundle=login"
            + " http://a.example/x&quest;&gt;postfile:/x fil&#101;:///x file&colon;///x"
            + " http://a.example/x?&GT;post:x"
            + " http://file:///x file:\\\\/x %%366ile:///x"));
  }
}
