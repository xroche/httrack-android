package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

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

  /** file: reads a local file and @ a local list, so only web addresses pass. */
  @Test
  public void dropsLocalAddresses() {
    assertEquals(Arrays.asList("ftp://a/"), CommandlineTokens.urlTokens(
        "file:///etc/passwd FILE:///x @list gopher://x ftp://a/"));
  }

  /** The URL field refuses local addresses, but may name a saved login. */
  @Test
  public void urlFieldDropsLocalAddresses() {
    assertEquals(Arrays.asList("http://b.example/#httrack-bundle=login", "localhost:8080/x"),
        CommandlineTokens.urlTokens("file:///x @list %2B* %2D*.png http://a.example/?>postfile:/x"
            + " http://b.example/#httrack-bundle=login localhost:8080/x"));
  }

  /** The engine decodes %XX in an address before it reads the scheme. */
  @Test
  public void dropsEncodedLocalAddresses() {
    assertEquals(Arrays.asList("http://a.example/a%20b"), CommandlineTokens.urlTokens(
        "%66ile:///x fil%65:///x %46ILE://x %20file:///x %40list http://a.example/a%20b"
            + " http://a.example/?>postfile:/x http://a.example/%3F%3Epost:x"
            + " http://a.example/x&quest;&gt;postfile:/x fil&#101;:///x file&colon;///x"
            + " http://a.example/x?&GT;post:x"
            + " http://file:///x file:\\\\/x %%366ile:///x"));
  }
}
