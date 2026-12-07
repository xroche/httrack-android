package com.httrack.android;

import java.util.ArrayList;
import java.util.List;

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
   * Split a URL-field value into argv tokens, dropping empty ones and any that an
   * engine would read as an option. This is the enforcement point for the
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
      if (token.length() != 0 && !isOptionLike(token)) {
        out.add(token);
      }
    }
    return out;
  }

  /**
   * Split a scan-rules field value into the rules and addresses it may pass on. An option typed
   * there is dropped with the word after it, its likely value, as the engine's own winprofile
   * reader does, because a tampered profile could otherwise pass -V and run a command.
   */
  public static List<String> filterTokens(final String value) {
    final List<String> out = new ArrayList<String>();
    if (value == null) {
      return out;
    }
    boolean afterOption = false;
    for (final String token : value.replaceAll("\\s+", " ").trim().split(" ")) {
      final boolean option = isReadAsOption(token);
      if (token.length() == 0 || (afterOption && !isOptionLike(token))) {
        afterOption = false;
      } else if (option) {
        afterOption = true;
      } else {
        afterOption = false;
        if (isAllowedAddress(token)) {
          out.add(token);
        }
      }
    }
    return out;
  }

  /** Would the engine read TOKEN as an option rather than as a scan rule or an address? */
  static boolean isReadAsOption(final String token) {
    if (token.equals("+")) {
      return true;
    } else if (!token.startsWith("-")) {
      return false;
    } else if (token.length() == 1 || token.charAt(1) == '-') {
      return true;
    }
    // The engine's hts_rule_would_be_read_as_opt(): a dot makes a host, unless a '%' is there.
    if (token.indexOf('.') != -1 && token.indexOf('%') == -1) {
      return false;
    }
    return token.indexOf('/') == -1 && token.indexOf('*') == -1;
  }

  /**
   * May TOKEN, a scan rule or an address, go on the command line? An address may not start
   * with '@', nor name a scheme but http, https or ftp, because file: reads a local file.
   */
  static boolean isAllowedAddress(final String token) {
    if (isOptionLike(token)) {
      return true;
    } else if (token.startsWith("@")) {
      return false;
    }
    int letters = 0;
    while (letters < token.length() && Character.isLetter(token.charAt(letters))) {
      letters++;
    }
    if (letters == token.length() || token.charAt(letters) != ':') {
      return true;
    }
    final String scheme = token.substring(0, letters).toLowerCase(java.util.Locale.ROOT);
    return scheme.equals("http") || scheme.equals("https") || scheme.equals("ftp");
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
