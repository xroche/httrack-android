package com.httrack.android;

import java.util.ArrayList;
import java.util.List;

/**
 * The command line the engine is started with. The prelude is positional: the engine counts URLs
 * from the first argument that is not an option, so nothing may be appended after the options.
 */
final class CrawlArgv {
  /** -%X carries a whole header line, so its value can hold an Authorization or Cookie secret. */
  private static final String HEADER_OPTION = "-%X";

  /** The mirror directory rides -O1 and is a local path, so its text is never a credential. */
  private static final String TARGET_OPTION = "-O1";

  /** The proxy address has no path, so a '/' before its last '@' is still in the password. */
  private static final String PROXY_OPTION = "-P";

  private CrawlArgv() {
  }

  /**
   * Build the whole engine argv.
   *
   * @param ipv6Enabled
   *          whether this device has an IPv6 address; without one the engine is pinned to IPv4
   * @param targetPath
   *          the mirror directory, the engine's -O1 argument
   * @param options
   *          the options the mapper emitted, appended in order
   * @return the argv, program name first
   */
  static String[] build(final boolean ipv6Enabled, final String targetPath,
      final List<String> options) {
    final List<String> args = new ArrayList<String>();
    args.add("httrack");
    if (!ipv6Enabled) {
      args.add("-@i4");
    }
    /* -O1, not -O: -O splits "html,log" on an unquoted comma, which truncates a
     * comma-bearing project name. */
    args.add("-O1");
    args.add(targetPath);
    args.addAll(options);
    return args.toArray(new String[] {});
  }

  /**
   * The argv as one log line, with credentials blanked out. A URL and the proxy address are free
   * text and the engine takes a password in either, so the raw argv is not loggable. Redacting too
   * much only costs log detail, so anything shaped like userinfo goes.
   *
   * @param argv
   *          the argv as handed to the engine
   * @return the log line, arguments separated by a space
   */
  static String redacted(final String[] argv) {
    final StringBuilder out = new StringBuilder();
    String option = "";
    for (final String arg : argv) {
      if (out.length() != 0) {
        out.append(' ');
      }
      out.append(redactedWord(option, arg));
      option = arg;
    }
    return out.toString();
  }

  /** Blank out the credentials in WORD, which follows the word PREVIOUS. */
  private static String redactedWord(final String previous, final String word) {
    if (HEADER_OPTION.equals(previous)) {
      return "***";
    } else if (TARGET_OPTION.equals(previous) || word.matches("-@[^@]*")) {
      return word;
    } else if (PROXY_OPTION.equals(previous)) {
      return word.replaceAll("^([a-z0-9]+://)?.*@", "$1***@");
    }
    // Up to the LAST '@' of each run, because the engine reads that one as the end of the
    // userinfo and a password may itself contain '@'.
    return word.replaceAll("[^/\\s]*@", "***@");
  }

  /** The longest word refusedWord() shows, because the engine also refuses a too-long word. */
  static final int SHOWN_WORD_MAX = 64;

  /**
   * Blank out the credentials in the word the engine refused, and cut it to SHOWN_WORD_MAX
   * characters.
   *
   * @param argv
   *          the argv as handed to the engine
   * @param index
   *          the index the engine named
   * @return the word to put in the message
   */
  static String refusedWord(final String[] argv, final int index) {
    final String word = redactedWord(index > 0 ? argv[index - 1] : "", argv[index]);
    if (word.length() <= SHOWN_WORD_MAX) {
      return word;
    }
    // Never cut a surrogate pair in two.
    final int cut = Character.isHighSurrogate(word.charAt(SHOWN_WORD_MAX - 1))
        ? SHOWN_WORD_MAX - 1 : SHOWN_WORD_MAX;
    return word.substring(0, cut) + "\u2026";
  }
}
