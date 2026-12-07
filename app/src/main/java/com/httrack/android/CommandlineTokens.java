package com.httrack.android;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Classifies engine commandline tokens; pure, Android-free, so it is unit-testable. */
public final class CommandlineTokens {
  private CommandlineTokens() {
  }

  /**
   * True if the token would be read by the engine as an option or scan-filter
   * rule ("-...", "+...") rather than a URL. Only a tampered profile puts one in
   * the URL field, since no legitimate URL begins with those characters.
   */
  public static boolean isOptionLike(final String token) {
    return token.length() != 0
        && (token.charAt(0) == '-' || token.charAt(0) == '+');
  }

  /**
   * Split a URL-field value into argv tokens, dropping empty ones, any that an engine would
   * read as an option, and any address isAllowedAddress() refuses. This is the enforcement point for the
   * winprofile.ini URL-field hardening, kept here so it is unit-testable without
   * loading OptionsMapper (whose static init needs Android).
   */
  public static List<String> urlTokens(final String value) {
    final List<String> out = new ArrayList<String>();
    if (value == null) {
      return out;
    }
    // Collapse whitespace (as OptionsMapper.cleanupString does) then split on it.
    for (String token : value.replaceAll("\\s+", " ").trim().split("\\s+")) {
      token = token.trim();
      if (token.length() != 0 && !isOptionLike(token) && isAllowedAddress(token)) {
        out.add(token);
      }
    }
    return out;
  }

  /**
   * Split a scan-rules field value into the rules and addresses it may pass on. A dropped option
   * takes the next word with it, unless that word is a rule. A tampered profile could otherwise
   * pass -V and run a command, or name a saved login, which only the URL field may do.
   */
  public static List<String> filterTokens(final String value) {
    final List<String> out = new ArrayList<String>();
    if (value == null) {
      return out;
    }
    boolean afterOption = false;
    for (final String token : normalizeLine(value).split(" ")) {
      if (afterOption && !isOptionLike(token)) {
        // The value of the option just dropped.
        afterOption = false;
        continue;
      }
      afterOption = isReadAsOption(token);
      if (token.length() != 0 && !afterOption && isAllowedAddress(token)
          && !percentDecoded(token).contains(BrowserLoginPolicy.BUNDLE_SUFFIX)) {
        out.add(token);
      }
    }
    return out;
  }

  /** Would the engine read TOKEN as an option rather than as a scan rule or an address? */
  static boolean isReadAsOption(final String raw) {
    // The engine reads a leading -& as -% before it looks at the word.
    final String token = raw.startsWith("-&") ? "-%" + raw.substring(2) : raw;
    if (token.equals("+")) {
      return true;
    } else if (!token.startsWith("-")) {
      return false;
    } else if (token.length() == 1 || token.charAt(1) == '-') {
      return true;
    }
    // As in hts_rule_would_be_read_as_opt(), a dot marks a host unless a '%' is there.
    if (token.indexOf('.') != -1 && token.indexOf('%') == -1) {
      return false;
    }
    return token.indexOf('/') == -1 && token.indexOf('*') == -1;
  }

  /**
   * May TOKEN, a scan rule or an address, go on the command line? An address may not start
   * with '@', nor name a scheme but http, https or ftp, because file: reads a local file, nor
   * hold ?>post, because ?>postfile: sends a local file. The engine decodes %XX twice and HTML
   * entities and skips leading blanks, so this decodes %XX until none is left and refuses
   * entities.
   */
  static boolean isAllowedAddress(final String token) {
    final String address = fullyDecoded(token).replaceFirst("^[\\x00- ]+", "");
    // A decoded %2D or %2B would make an address a scan rule. The engine also reads
    // http://file:/// as a local file, so file: anywhere is refused.
    if (address.startsWith("@") || address.contains(POST_TAG)
        || (!isOptionLike(token) && isOptionLike(address))
        || HTML_ENTITY.matcher(address).find()
        || address.toLowerCase(Locale.ROOT).contains("file:")) {
      return false;
    }
    int letters = 0;
    while (letters < address.length() && isAsciiLetter(address.charAt(letters))) {
      letters++;
    }
    // Without "//" after it, the engine reads no scheme and puts http:// in front.
    if (letters == 0 || !address.startsWith("://", letters)) {
      return true;
    }
    final String scheme = address.substring(0, letters).toLowerCase(Locale.ROOT);
    return scheme.equals("http") || scheme.equals("https") || scheme.equals("ftp");
  }

  /** The engine also decodes HTML entities in a start URL, so &gt; or &#101; could hide one. */
  private static final Pattern HTML_ENTITY = Pattern.compile("&[#A-Za-z0-9]+;");

  /** The engine's POSTTOK, which makes a start URL post data or a local file. */
  private static final String POST_TAG = "?>post";

  private static boolean isAsciiLetter(final char c) {
    return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
  }

  /** TOKEN decoded until no %XX is left, because the engine decodes a start URL twice. */
  private static String fullyDecoded(final String token) {
    String decoded = token;
    for (String previous = null; !decoded.equals(previous);) {
      previous = decoded;
      decoded = percentDecoded(decoded);
    }
    return decoded;
  }

  /** TOKEN with each %XX turned into the character it codes, once. */
  private static String percentDecoded(final String token) {
    final StringBuilder out = new StringBuilder(token.length());
    for (int i = 0; i < token.length(); i++) {
      final char c = token.charAt(i);
      if (c == '%' && i + 2 < token.length() && Character.digit(token.charAt(i + 1), 16) != -1
          && Character.digit(token.charAt(i + 2), 16) != -1) {
        out.append((char) Integer.parseInt(token.substring(i + 1, i + 3), 16));
        i += 2;
      } else {
        out.append(c);
      }
    }
    return out.toString();
  }

  /** LINE as the engine receives it: inner runs of blanks collapsed, both ends trimmed. */
  public static String normalizeLine(final String line) {
    return line.replaceAll("\\s+", " ").trim();
  }

  /**
   * Split a line-separated field value into one value per line, dropping the
   * blank ones. Blanks inside a line are collapsed rather than split on, since
   * an extra header or a rule holds them.
   */
  public static List<String> lineTokens(final String value) {
    final List<String> out = new ArrayList<String>();
    if (value == null) {
      return out;
    }
    for (final String line : value.split("\n")) {
      final String trimmed = normalizeLine(line);
      if (trimmed.length() != 0) {
        out.add(trimmed);
      }
    }
    return out;
  }

  /* -%Z is the checkbox; --single-file-max-size switches single-file on by
     itself, so both spellings count. */
  private static final String SINGLE_FILE_TOKENS[] = { "-%Z",
      "--single-file-max-size" };

  /**
   * True if these arguments ask for both ways of making one self-contained
   * page. The engine refuses to start on MHTML (-%M) and single-file HTML
   * together, naming the flags rather than the two boxes.
   */
  public static boolean hasSelfContainedConflict(final List<String> commandline) {
    if (!commandline.contains("-%M")) {
      return false;
    }
    for (final String token : SINGLE_FILE_TOKENS) {
      if (commandline.contains(token)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Split a rule-list field value into one rule per engine flag. Whitespace
   * separates two rules. Beside a ',' or an '=' it holds one rule together
   * instead, so it is dropped there rather than splitting the rule in three.
   */
  public static List<String> ruleTokens(final String value) {
    final List<String> out = new ArrayList<String>();
    if (value == null) {
      return out;
    }
    for (final String rule : value.replaceAll("\\s*([,=])\\s*", "$1")
        .split("\\s+")) {
      if (rule.length() != 0) {
        out.add(rule);
      }
    }
    return out;
  }
}
