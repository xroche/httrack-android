package com.httrack.android;

/**
 * What becomes of the engine's cache option on Continue. The engine raises HTS_CACHE_PRIORITY on
 * finding hts-cache/hts-in_progress.lock and only then parses --cache, so --cache=0 or --cache=2
 * would undo the resume. No Android type appears here, so the decision can be checked against its
 * truth table.
 */
final class CachePolicy {
  /** Action radio index of "Continue interrupted download". */
  static final int ACTION_CONTINUE = 0;

  /** What replaces the engine's cache option on Continue: HTS_CACHE_PRIORITY. */
  static final String PRIORITY = "-C1";

  private CachePolicy() {
  }

  /**
   * Does the action need cache priority, so the engine's cache option gives way to -C1?
   *
   * @param action
   *          the action radio value, or null when no mirror exists to continue or update
   */
  static boolean prioritizesCache(final String action) {
    // Read as the action word is picked, so " 0" is Continue as much as "0".
    final Integer index = OptionValues.leadingInt(action);
    return index != null && index.intValue() == ACTION_CONTINUE;
  }

  /** Is WORD the cache option hts_winprofile_argv() sends, --cache=N? */
  static boolean isCacheOption(final String word) {
    return word != null && word.startsWith("--cache=");
  }
}
