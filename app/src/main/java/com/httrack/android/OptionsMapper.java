/*
HTTrack Android Java Interface.

HTTrack Website Copier, Offline Browser for Windows and Unix
Copyright (C) Xavier Roche and other contributors

This program is free software; you can redistribute it and/or
modify it under the terms of the GNU General Public License
as published by the Free Software Foundation; either version 3
of the License, or any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program; if not, write to the Free Software
Foundation, Inc., 59 Temple Place - Suite 330, Boston, MA  02111-1307, USA.
 */

package com.httrack.android;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Parcelable;
import android.util.Log;
import android.util.Pair;
import android.util.SparseArray;

import com.httrack.android.jni.HTTrackLib;

/**
 * Options mapper, storing and managing options, and mapping GUI fields from/to
 * them.
 */
public class OptionsMapper {
  protected static final String PREFS_NAME = "HTTrackDefaultSettings";
  protected static final String BASE_NAME = "BasePath";

  /* The action radio's -iC word by index, Continue then Update. A new mirror sends none. */
  private static final String ACTION_WORDS[] = { "-iC1", "-iC2" };

  static final String WARC_OPTION = "--warc";

  // Fields used in serialization
  // note: names tend to match the Windows winprofile.ini version
  @SuppressWarnings("unchecked")
  protected static final Pair<Integer, String> fieldsSerializer[] = new Pair[] {
      /* Global settings */
      new Pair<Integer, String>(R.id.fieldProjectName, "ProjectName"),
      new Pair<Integer, String>(R.id.fieldProjectCategory, "Category"),

      /* URL */
      new Pair<Integer, String>(R.id.radioAction, "CurrentAction"),
      new Pair<Integer, String>(R.id.fieldWebsiteURLs, "CurrentUrl"),

      /* Scan Rules */
      new Pair<Integer, String>(R.id.editRules, "WildCardFilters"),

      /* Limits */
      new Pair<Integer, String>(R.id.editMaxDepth, "Depth"),
      new Pair<Integer, String>(R.id.editMaxExtDepth, "ExtDepth"),
      new Pair<Integer, String>(R.id.editMaxSizeHtml, "MaxHtml"),
      new Pair<Integer, String>(R.id.editMaxSizeOther, "MaxOther"),
      new Pair<Integer, String>(R.id.editSiteSizeLimit, "MaxAll"),
      new Pair<Integer, String>(R.id.editMaxTimeOverall, "MaxTime"),
      new Pair<Integer, String>(R.id.editMaxTransferRate, "MaxRate"),
      new Pair<Integer, String>(R.id.editMaxConnectionsSecond, "MaxConn"),
      new Pair<Integer, String>(R.id.editMaxNumberLinks, "MaxLinks"),

      /* Flow control */
      new Pair<Integer, String>(R.id.editNumberOfConnections, "Sockets"),
      new Pair<Integer, String>(R.id.checkPersistentConnections, "KeepAlive"),
      new Pair<Integer, String>(R.id.editTimeout, "TimeOut"),
      new Pair<Integer, String>(R.id.checkRemoveHostIfTimeout, "RemoveTimeout"),
      new Pair<Integer, String>(R.id.editRetries, "Retry"),
      new Pair<Integer, String>(R.id.editMaxRetryAfter, "MaxRetryAfter"),
      new Pair<Integer, String>(R.id.editMinTransferRate, "RateOut"),
      new Pair<Integer, String>(R.id.checkRemoveHostIfSlow, "RemoveRateout"),
      new Pair<Integer, String>(R.id.editPause, "PauseFiles"),

      /* Links */
      new Pair<Integer, String>(R.id.checkDetectAllLinks, "ParseAll"),
      new Pair<Integer, String>(R.id.checkGetNonHtmlNear, "Near"),
      new Pair<Integer, String>(R.id.checkTestAllLinks, "Test"),
      new Pair<Integer, String>(R.id.checkGetHtmlFirst, "HTMLFirst"),
      new Pair<Integer, String>(R.id.checkKeepWwwPrefix, "KeepWww"),
      new Pair<Integer, String>(R.id.checkKeepDoubleSlashes, "KeepSlashes"),
      new Pair<Integer, String>(R.id.checkKeepQueryOrder, "KeepQueryOrder"),

      /* Build */
      new Pair<Integer, String>(R.id.checkDosNames, "Dos"),
      new Pair<Integer, String>(R.id.checkIso9660, "Iso9660"),
      new Pair<Integer, String>(R.id.checkNoErrorPages, "NoErrorPages"),
      new Pair<Integer, String>(R.id.checkNoExternalPages, "NoExternalPages"),
      new Pair<Integer, String>(R.id.checkHidePasswords, "NoPwdInPages"),
      new Pair<Integer, String>(R.id.checkHideQueryStrings, "NoQueryStrings"),
      new Pair<Integer, String>(R.id.checkDoNotPurge, "NoPurgeOldFiles"),
      new Pair<Integer, String>(R.id.checkSingleFile, "SingleFile"),
      new Pair<Integer, String>(R.id.editSingleFileMaxSize,
          "SingleFileMaxSize"),
      new Pair<Integer, String>(R.id.checkWarc, "Warc"),
      new Pair<Integer, String>(R.id.editWarcFile, "WarcFile"),
      new Pair<Integer, String>(R.id.radioBuild, "Build"),
      new Pair<Integer, String>(R.id.editCustomBuild, "BuildString"),

      /* Browser ID */
      new Pair<Integer, String>(R.id.editBrowserIdentity, "UserID"),
      new Pair<Integer, String>(R.id.editHtmlFooter, "Footer"),
      new Pair<Integer, String>(R.id.editAcceptLanguage, "AcceptLanguage"),
      new Pair<Integer, String>(R.id.editOtherHeaders, "OtherHeaders"),
      new Pair<Integer, String>(R.id.editDefaultReferer, "DefaultReferer"),

      /* Accept headers, one row per kind of link plus the default. */
      new Pair<Integer, String>(R.id.editAcceptDefault, "AcceptDefault"),
      new Pair<Integer, String>(R.id.editAcceptDocument, "AcceptDocument"),
      new Pair<Integer, String>(R.id.editAcceptIframe, "AcceptIframe"),
      new Pair<Integer, String>(R.id.editAcceptFrame, "AcceptFrame"),
      new Pair<Integer, String>(R.id.editAcceptImage, "AcceptImage"),
      new Pair<Integer, String>(R.id.editAcceptStyle, "AcceptStyle"),
      new Pair<Integer, String>(R.id.editAcceptScript, "AcceptScript"),
      new Pair<Integer, String>(R.id.editAcceptFont, "AcceptFont"),
      new Pair<Integer, String>(R.id.editAcceptAudio, "AcceptAudio"),
      new Pair<Integer, String>(R.id.editAcceptVideo, "AcceptVideo"),
      new Pair<Integer, String>(R.id.editAcceptObject, "AcceptObject"),
      new Pair<Integer, String>(R.id.editAcceptEmbed, "AcceptEmbed"),

      /* Spider */
      new Pair<Integer, String>(R.id.checkAcceptCookies, "Cookies"),
      new Pair<Integer, String>(R.id.editCookiesFile, "CookiesFile"),
      new Pair<Integer, String>(R.id.radioCheckDocumentType, "CheckType"),
      new Pair<Integer, String>(R.id.checkParseJavaFiles, "ParseJava"),
      new Pair<Integer, String>(R.id.radioSpider, "FollowRobotsTxt"),
      new Pair<Integer, String>(R.id.checkSitemap, "Sitemap"),
      new Pair<Integer, String>(R.id.editSitemapUrl, "SitemapUrl"),
      new Pair<Integer, String>(R.id.checkUpdateHacks, "UpdateHack"),
      new Pair<Integer, String>(R.id.checkUrlHacks, "URLHack"),
      new Pair<Integer, String>(R.id.checkTolerentRequests, "TolerantRequests"),
      new Pair<Integer, String>(R.id.checkForceHttp10, "HTTP10"),

      /* Proxy */
      new Pair<Integer, String>(R.id.radioProxyProtocol, "ProxyType"),
      new Pair<Integer, String>(R.id.editProxy, "Proxy"),
      new Pair<Integer, String>(R.id.editProxyPort, "Port"),
      new Pair<Integer, String>(R.id.checkUseProxyForFtp, "UseHTTPProxyForFTP"),

      /* Log, Index, Cache */
      new Pair<Integer, String>(R.id.checkStoreAllFilesInCache,
          "StoreAllInCache"),
      new Pair<Integer, String>(R.id.checkDoNotRedownloadLocallErasedFiles,
          "NoRecatch"),
      new Pair<Integer, String>(R.id.checkChanges, "Changes"),
      new Pair<Integer, String>(R.id.checkCreateLogFiles, "Log"),
      /* FIXME with Log */
      new Pair<Integer, String>(R.id.radioVerbosity, "LogType"),
      new Pair<Integer, String>(R.id.checkUseIndex, "Index"),
      new Pair<Integer, String>(R.id.checkUseWordIndex, "WordIndex"),
      new Pair<Integer, String>(R.id.checkUseMailIndex, "MailIndex"),

      /*
       * Type/MIME associations (lame mapping, but compatible with the
       * WinHTTrack one)
       */
      new Pair<Integer, String>(R.id.editExtDef1, "MIMEDefsExt1"),
      new Pair<Integer, String>(R.id.editMimeDef1, "MIMEDefsMime1"),
      new Pair<Integer, String>(R.id.editExtDef2, "MIMEDefsExt2"),
      new Pair<Integer, String>(R.id.editMimeDef2, "MIMEDefsMime2"),
      new Pair<Integer, String>(R.id.editExtDef3, "MIMEDefsExt3"),
      new Pair<Integer, String>(R.id.editMimeDef3, "MIMEDefsMime3"),
      new Pair<Integer, String>(R.id.editExtDef4, "MIMEDefsExt4"),
      new Pair<Integer, String>(R.id.editMimeDef4, "MIMEDefsMime4"),
      new Pair<Integer, String>(R.id.editExtDef5, "MIMEDefsExt5"),
      new Pair<Integer, String>(R.id.editMimeDef5, "MIMEDefsMime5"),
      new Pair<Integer, String>(R.id.editExtDef6, "MIMEDefsExt6"),
      new Pair<Integer, String>(R.id.editMimeDef6, "MIMEDefsMime6"),
      new Pair<Integer, String>(R.id.editExtDef7, "MIMEDefsExt7"),
      new Pair<Integer, String>(R.id.editMimeDef7, "MIMEDefsMime7"),
      new Pair<Integer, String>(R.id.editExtDef8, "MIMEDefsExt8"),
      new Pair<Integer, String>(R.id.editMimeDef8, "MIMEDefsMime8"),

      /* Experts Only */
      new Pair<Integer, String>(R.id.checkUseCacheForUpdates, "Cache"),
      new Pair<Integer, String>(R.id.radioPrimaryScanRule, "PrimaryScan"),
      new Pair<Integer, String>(R.id.radioTravelMode, "Travel"),
      new Pair<Integer, String>(R.id.radioGlobalTravelMode, "GlobalTravel"),
      new Pair<Integer, String>(R.id.radioRewriteLinks, "RewriteLinks"),
      new Pair<Integer, String>(R.id.editStripQuery, "StripQuery"),
      new Pair<Integer, String>(R.id.editHostAlias, "HostAlias"),
      new Pair<Integer, String>(R.id.checkActivateDebugging, "DebugMode"),

  };

  // Default fields for empty profile
  @SuppressWarnings("unchecked")
  protected static final Pair<String, String> fieldsDefaults[] = new Pair[] {
      new Pair<String, String>("Near", "0"),
      new Pair<String, String>("Test", "0"),
      new Pair<String, String>("ParseAll", "1"),
      new Pair<String, String>("HTMLFirst", "0"),
      new Pair<String, String>("Cache", "1"),
      new Pair<String, String>("NoRecatch", "0"),
      new Pair<String, String>("Dos", "0"),
      new Pair<String, String>("Iso9660", "0"),
      new Pair<String, String>("Index", "1"),
      new Pair<String, String>("WordIndex", "0"),
      new Pair<String, String>("MailIndex", "0"),
      new Pair<String, String>("DebugMode", "0"),
      new Pair<String, String>("Log", "1"),
      new Pair<String, String>("RemoveTimeout", "0"),
      new Pair<String, String>("RemoveRateout", "0"),
      new Pair<String, String>("KeepAlive", "1"),
      new Pair<String, String>("FollowRobotsTxt", "2"),
      new Pair<String, String>("NoErrorPages", "0"),
      new Pair<String, String>("NoExternalPages", "0"),
      new Pair<String, String>("NoPwdInPages", "0"),
      new Pair<String, String>("NoQueryStrings", "0"),
      new Pair<String, String>("NoPurgeOldFiles", "0"),
      new Pair<String, String>("Warc", "0"),
      new Pair<String, String>("Sitemap", "0"),
      new Pair<String, String>("SingleFile", "0"),
      new Pair<String, String>("Changes", "0"),
      new Pair<String, String>("Cookies", "1"),
      new Pair<String, String>("CheckType", "1"),
      new Pair<String, String>("ParseJava", "1"),
      new Pair<String, String>("HTTP10", "0"),
      new Pair<String, String>("TolerantRequests", "0"),
      new Pair<String, String>("UpdateHack", "1"),
      new Pair<String, String>("URLHack", "1"),
      new Pair<String, String>("StoreAllInCache", "0"),
      new Pair<String, String>("LogType", "0"),
      new Pair<String, String>("UseHTTPProxyForFTP", "1"),
      new Pair<String, String>("Build", "0"),
      new Pair<String, String>("PrimaryScan", "3"),
      new Pair<String, String>("Travel", "1"),
      new Pair<String, String>("GlobalTravel", "0"),
      new Pair<String, String>("RewriteLinks", "0"),
      new Pair<String, String>("BuildString", "%h%p/%n%q.%t"),
      // Empty: no -F, so the engine supplies its own current versioned User-Agent.
      new Pair<String, String>("UserID", ""),
      new Pair<String, String>("ProxyType", "0"),
      new Pair<String, String>("KeepWww", "0"),
      new Pair<String, String>("KeepSlashes", "0"),
      new Pair<String, String>("KeepQueryOrder", "0"),
      /* A single %s anywhere puts the whole template back on the engine's
       * legacy positional path, where named fields render verbatim. */
      new Pair<String, String>("Footer",
          "<!-- Mirrored from {url} by HTTrack Website Copier/3.x [XR&CO], {date} -->"),
      new Pair<String, String>("AcceptLanguage", "en,*"),
      new Pair<String, String>("OtherHeaders", ""),
      new Pair<String, String>("DefaultReferer", ""),
      new Pair<String, String>(
          "WildCardFilters",
          "+*.png +*.gif +*.jpg +*.jpeg +*.webp +*.avif +*.svg +*.css +*.js +*.woff2 +*.woff +*.ttf +*.otf +*.mp4 +*.webm -ad.doubleclick.net/* -mime:application/foobar"),
  // new Pair<String, String>("CurrentAction", "0")
  };

  /**
   * What a winprofile.ini key means, kept out of the tables above so tests can
   * reach it: the stub android.jar nulls Pair's fields and throws on
   * SparseArray.
   */
  public static class ProfileFormat {
    // Spellings earlier builds wrote; accepted on read, never written back.
    private static final String LEGACY_NAMES[][] = {
        { "ProxyProtocol", "ProxyType" }, { "KeepWwwPrefix", "KeepWww" },
        { "KeepDoubleSlashes", "KeepSlashes" }, { "Pause", "PauseFiles" },
        { "Debugging", "DebugMode" } };

    // WinHTTrack packs both name-mangling boxes in Dos; Iso9660 is ours alone.
    static final String DOS_KEY = "Dos";
    static final String ISO9660_KEY = "Iso9660";

    /** Current spelling of KEY, which is KEY itself unless it was renamed. */
    static String canonicalName(final String key) {
      for (final String[] legacy : LEGACY_NAMES) {
        if (legacy[0].equals(key)) {
          return legacy[1];
        }
      }
      return key;
    }

    /** Spelling an earlier build used for KEY, or null if it never changed. */
    static String legacyName(final String key) {
      for (final String[] legacy : LEGACY_NAMES) {
        if (legacy[1].equals(key)) {
          return legacy[0];
        }
      }
      return null;
    }

    /**
     * Pack both name-mangling boxes as WinHTTrack does: bit 0 is Dos, bit 1 is
     * Iso9660, each "1" when checked.
     *
     * @return the packed value
     */
    static String pack(final String dos, final String iso9660) {
      return String.valueOf(("1".equals(dos) ? 1 : 0)
          | ("1".equals(iso9660) ? 2 : 0));
    }

    /*
     * Split a packed value, or null when it holds no number.
     */
    private static String[] unpack(final String packed) {
      if (packed == null) {
        return null;
      }
      final int bits;
      try {
        bits = Integer.parseInt(packed.trim());
      } catch (final NumberFormatException nfe) {
        return null;
      }
      return new String[] { (bits & 1) != 0 ? "1" : "0",
          (bits & 2) != 0 ? "1" : "0" };
    }

    /**
     * Settings the raw key/value pairs of a profile stand for, under their
     * current names.
     *
     * @param raw
     *          exactly what the file held, so an absent key stays absent
     * @return the settings, with the Dos bitmask split into its two boxes
     */
    static Map<String, String> resolve(final Map<String, String> raw) {
      final Map<String, String> values = new LinkedHashMap<String, String>();
      for (final Map.Entry<String, String> entry : raw.entrySet()) {
        values.put(canonicalName(entry.getKey()), entry.getValue());
      }
      // An explicit Iso9660 wins: older profiles wrote Dos as a plain boolean
      // beside it.
      if (raw.containsKey(DOS_KEY) && !raw.containsKey(ISO9660_KEY)) {
        final String[] boxes = unpack(values.get(DOS_KEY));
        if (boxes != null) {
          values.put(DOS_KEY, boxes[0]);
          values.put(ISO9660_KEY, boxes[1]);
        }
      }
      return values;
    }

    /**
     * Inverse of {@link #resolve}: what the file holds for these settings.
     *
     * @return the pairs to write, Iso9660 folded into Dos and so absent
     */
    static Map<String, String> toFile(final Map<String, String> values) {
      final Map<String, String> file = new LinkedHashMap<String, String>(values);
      file.put(DOS_KEY, pack(values.get(DOS_KEY), values.get(ISO9660_KEY)));
      file.remove(ISO9660_KEY);
      return file;
    }

    /* The four tables below are winprofile-keys.tsv columns for the keys we
       write. */

    // default_state=derived: every front end computes its own value.
    static final String DERIVED[] = { "AcceptLanguage", "UserID" };

    // default_state=none: no reader substitutes anything for an absent key.
    static final String NO_DEFAULT[] = { "Iso9660", "MaxRate",
        "ProjectName", "Sockets", "WarcFile" };

    // empty_means=literal: a reader takes an empty value at face value instead
    // of falling back, so a cleared field still has to be stated.
    static final String EMPTY_IS_LITERAL[] = { "AcceptLanguage", "BuildString",
        "Footer", "UserID", "WildCardFilters" };

    // Shared defaults that are not ours: our action radio seeds no value.
    // A String[][] and not a Pair[]: the stub android.jar nulls Pair's fields.
    static final String SHARED_DEFAULTS[][] = { { "CurrentAction", "0" } };

    private static boolean holds(final String set[], final String key) {
      for (final String entry : set) {
        if (entry.equals(key)) {
          return true;
        }
      }
      return false;
    }

    private static String text(final String value) {
      return value != null ? value : "";
    }

    /**
     * Whether leaving KEY out says the same thing as writing BASELINE for it.
     *
     * @param baseline
     *          the value a freshly reset profile holds
     * @param ourDefault
     *          the value we substitute for an absent key
     * @return true when every reader rebuilds BASELINE from nothing
     */
    static boolean absentMeansSame(final String key, final String baseline,
        final String ourDefault) {
      final String value = text(baseline);
      if (value.length() == 0 && holds(EMPTY_IS_LITERAL, key)) {
        return false;
      }
      if (holds(DERIVED, key)) {
        return true;
      }
      if (holds(NO_DEFAULT, key)) {
        return value.length() == 0;
      }
      for (final String[] shared : SHARED_DEFAULTS) {
        if (shared[0].equals(key)) {
          return shared[1].equals(value);
        }
      }
      return text(ourDefault).equals(value);
    }

    /**
     * The subset of {@link #toFile(Map)} a save has to state: what the file
     * already carries, what differs from a freshly reset profile, and what
     * another front end would not put back on its own.
     *
     * @param values
     *          the settings to save
     * @param baseline
     *          the settings a freshly reset profile holds
     * @param defaults
     *          what we substitute for an absent key, by key
     * @param present
     *          the keys the file already states
     * @return the pairs to write
     */
    static Map<String, String> toFile(final Map<String, String> values,
        final Map<String, String> baseline, final Map<String, String> defaults,
        final Set<String> present) {
      final Map<String, String> file = toFile(values);
      final Map<String, String> was = toFile(baseline);
      final Map<String, String> stated = new LinkedHashMap<String, String>();
      for (final Map.Entry<String, String> entry : file.entrySet()) {
        final String key = entry.getKey();
        final String seeded = was.get(key);
        if (present.contains(key)
            || !text(entry.getValue()).equals(text(seeded))
            || !absentMeansSame(key, seeded, defaults.get(key))) {
          stated.put(key, entry.getValue());
        }
      }
      return stated;
    }

    /**
     * Reads a profile's stated pairs, values still encoded.
     *
     * @param profile
     *          The profile file (winprofile.ini), null when the project name
     *          was refused as a path
     * @return the pairs, in file order
     * @throws IOException
     *           When there is no profile to read, or upon I/O error.
     */
    static Map<String, String> rawFields(final File profile)
        throws IOException {
      if (profile == null || !profile.exists()) {
        throw new IOException("no such profile");
      }
      final Map<String, String> raw = new LinkedHashMap<String, String>();
      final BufferedReader reader = new BufferedReader(new FileReader(profile));
      try {
        String rawline;
        while ((rawline = reader.readLine()) != null) {
          final String line = rawline.trim();
          if (line.length() == 0 || line.charAt(0) == ';') {
            continue;
          }
          final int sep = line.indexOf('=');
          if (sep != -1) {
            raw.put(line.substring(0, sep), line.substring(sep + 1));
          }
        }
      } finally {
        reader.close();
      }
      return raw;
    }

    /**
     * The keys a profile file already states, under their current spelling.
     *
     * @param profile
     *          The profile file (winprofile.ini)
     * @return the keys, empty when there is no such file
     * @throws IOException
     *           Upon I/O error.
     */
    static Set<String> statedKeys(final File profile) throws IOException {
      final Set<String> keys = new HashSet<String>();
      if (!profile.exists()) {
        return keys;
      }
      final BufferedReader reader = new BufferedReader(new FileReader(profile));
      try {
        String rawline;
        while ((rawline = reader.readLine()) != null) {
          final String line = rawline.trim();
          final int sep = line.indexOf('=');
          if (line.length() == 0 || line.charAt(0) == ';' || sep == -1) {
            continue;
          }
          keys.add(canonicalName(line.substring(0, sep)));
        }
      } finally {
        reader.close();
      }
      // Both name-mangling boxes live on the Dos line, so either states it.
      if (keys.contains(ISO9660_KEY)) {
        keys.add(DOS_KEY);
      }
      return keys;
    }

    /**
     * Put PENDING in TARGET's place, dropping PENDING whichever way it goes.
     *
     * @throws IOException
     *           When the rename fails, TARGET being left as it was.
     */
    static void commit(final File pending, final File target)
        throws IOException {
      try {
        if (!pending.renameTo(target)) {
          throw new IOException("could not rename " + pending + " over "
              + target);
        }
      } finally {
        pending.delete();
      }
    }

    /**
     * Write LINES over whatever CHANNEL holds, leaving CHANNEL open.
     *
     * @param channel
     *          Where to write, never opened for append; the crawl holds its
     *          lock here, so this must not close it
     * @param lines
     *          The already-encoded values; iteration order is write order
     * @throws IOException
     *           Upon I/O error.
     */
    static void write(final FileChannel channel,
        final Map<String, String> lines) throws IOException {
      final StringBuilder text = new StringBuilder();
      for (final Map.Entry<String, String> line : lines.entrySet()) {
        text.append(line.getKey()).append('=').append(line.getValue())
            .append('\n');
      }
      // Overwritten, then trimmed. The profile is the only copy of the
      // settings, so emptying it first would lose them to a failed write.
      final ByteBuffer bytes = ByteBuffer.wrap(text.toString().getBytes());
      channel.position(0);
      while (bytes.hasRemaining()) {
        channel.write(bytes);
      }
      channel.truncate(channel.position());
    }
  }

  // Name-to-ID hash map
  protected static final HashMap<String, Integer> fieldsNameToId = new HashMap<String, Integer>();

  // The options mapping
  protected final SparseArraySerializable map = new SparseArraySerializable();

  // Is the map dirty ?
  protected boolean dirty;

  // Current context
  protected Context context;

  // Static initializer.
  static {
    // Create fieldsNameToId
    createFieldsNameToId();
  }

  /** The serialization key of a field id, or the id itself for a field no key covers. */
  private static String fieldName(final int id) {
    for (final Pair<Integer, String> field : fieldsSerializer) {
      if (field.first == id) {
        return field.second;
      }
    }
    return String.valueOf(id);
  }

  /*
   * Build fieldsNameToId
   */
  private static void createFieldsNameToId() {
    // Create fieldsNameToId
    for (final Pair<Integer, String> field : fieldsSerializer) {
      final int id = field.first;
      final String fkey = field.second;
      if (fieldsNameToId.containsKey(fkey)) {
        throw new RuntimeException("unexpected internal error with " + fkey);
      }
      fieldsNameToId.put(fkey, id);
    }
  }

  /*
   * Map special values, depending on the context.
   */
  private void setDynamicDefaults() {
    if (context != null) {
      // Derive the ISO code from the runtime locale, not a build-time placeholder.
      final String iso = Locale.getDefault().getLanguage();
      map.put(fieldsNameToId.get("AcceptLanguage"),
          (iso == null || iso.isEmpty() ? "en" : iso) + ",*");
    }
  }

  /*
   * Fill the map with default values
   */
  protected static void initializeMap(final SparseArraySerializable map) {
    map.clear();
    for (final Pair<String, String> field : fieldsDefaults) {
      final Integer id = fieldsNameToId.get(field.first);
      if (id == null) {
        throw new RuntimeException("unexpecter error: unknown key "
            + field.first);
      }
      map.put(id, field.second);
    }
  }

  /*
   * Fill the map with default values
   */
  public void initializeMap() {
    initializeMap(map);
    setDynamicDefaults();
  }

  /**
   * Cleanup a space-separated string.
   * 
   * @param s
   *          The string
   * @return the cleaned up string
   */
  public static String cleanupString(final String s) {
    return s != null ? s.replaceAll("\\s+", " ").trim() : null;
  }

  /**
   * Is this space-separated string non empty ?
   * 
   * @param s
   *          The string
   * @return true if the string was not empty
   */
  public static boolean isStringNonEmpty(final String s) {
    final String cleaned = cleanupString(s);
    return cleaned != null && cleaned.length() != 0;
  }

  /**
   * Build a new options mapper.
   * 
   * @param context
   *          Attached context.
   */
  public OptionsMapper(final Context context) {
    setContext(context);

    // Initialize default values for map
    initializeMap();
  }

  /**
   * Build a new options mapper.
   */
  public OptionsMapper() {
    this(null);
  }

  /**
   * Set the context.
   * 
   * @param context
   *          The context
   */
  public void setContext(final Context context) {
    this.context = context;
  }

  /**
   * Get a map value.
   * 
   * @param key
   *          The key
   * @return The value
   */
  public String getMap(final int key) {
    return map.get(key);
  }

  private String nonNullString(final String s) {
    return s != null ? s : "";
  }

  /**
   * Clear the map, wiping all keys/values, assigning default ones.
   */
  public void resetMap() {
    // Clear everything
    map.clear();

    // Initialize default values for map
    initializeMap();

    // Load default preferences if any
    loadDefaultPreferences();

    dirty = false;
  }

  /**
   * Set a map value.
   * 
   * @param key
   *          The key
   * @param value
   *          The value
   */
  public void setMap(final int key, final String value) {
    if (!dirty) {
      final String previous = map.get(key);
      dirty = previous != value
          && !nonNullString(previous).equals(nonNullString(value));
      if (dirty) {
        // A value can hold a credential, and a newline in it forges a log line.
        Log.d(getClass().getSimpleName(), "map set dirty: " + fieldName(key));
      }
    }
    map.put(key, value);
  }

  /**
   * Return the underlying map size.
   * 
   * @return the underlying map size
   */
  public int size() {
    return map.size();
  }

  /**
   * Get URLs
   * 
   * @return the URLs
   */
  protected String getProjectUrl() {
    return cleanupString(getMap(R.id.fieldWebsiteURLs));
  }

  /**
   * Get the current project name
   * 
   * @return The current project name
   */
  public String getProjectName() {
    return cleanupString(getMap(R.id.fieldProjectName));
  }

  /*
   * winprofile.ini encoding. the encoding is a bit lame, but is compatible with
   * WinHTTrack format.
   */
  private static String profileEncode(final String s) {
    final StringBuilder builder = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      final char c = s.charAt(i);
      if (c == '%') {
        builder.append("%%");
      } else if (c < 32) {
        builder.append('%');
        builder.append(String.format("%02x", (int) c));
      } else {
        builder.append(c);
      }
    }
    return builder.toString();
  }

  /*
   * winprofile.ini decoding. the encoding is a bit lame, but is compatible with
   * WinHTTrack format.
   */
  private static String profileDecode(final String s) throws IOException {
    final StringBuilder builder = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      final char c = s.charAt(i);
      if ((int) c < 32 && c != '\t' && c != '\r' && c != '\n') {
        throw new IOException("invalid control character");
      }
      if (c == '%') {
        if (i + 1 >= s.length()) {
          throw new IOException("invalid escaped sequence (% at end of line)");
        }
        final char d = s.charAt(i + 1);
        if (d == '%') {
          i++;
          builder.append('%');
        } else {
          if (i + 2 >= s.length()) {
            throw new IOException("invalid escaped sequence (truncated %)");
          }
          try {
            final int code = Integer.parseInt(s.substring(i + 1, i + 3), 16);
            i += 2;
            builder.append((char) code);
          } catch (final NumberFormatException nfe) {
            throw new IOException(
                "invalid escaped sequence (invalid % number): "
                    + nfe.getMessage());
          }
        }
      } else {
        builder.append(c);
      }
    }
    return builder.toString();
  }

  /**
   * Unserialize a specific profile from disk.
   * 
   * @param profile
   *          The profile file (winprofile.ini), may be null
   * @param map
   *          The map to be filled
   * 
   * @throws IOException
   *           When there is no profile to read, or upon I/O error.
   */
  public static void unserialize(final File profile,
      final SparseArray<String> map) throws IOException {
    final Map<String, String> decoded = new LinkedHashMap<String, String>();
    for (final Map.Entry<String, String> line : ProfileFormat.rawFields(profile)
        .entrySet()) {
      decoded.put(line.getKey(), OptionsMapper.profileDecode(line.getValue()));
    }
    for (final Map.Entry<String, String> field : ProfileFormat.resolve(decoded)
        .entrySet()) {
      final Integer id = OptionsMapper.fieldsNameToId.get(field.getKey());
      if (id != null) {
        map.put(id, field.getValue());
      }
    }
  }

  /**
   * Is the map dirty ?
   * 
   * @return true if the map is dirty
   */
  public boolean isDirty() {
    return dirty;
  }

  private static Map<String, String> valuesOf(final SparseArray<String> map) {
    final Map<String, String> values = new LinkedHashMap<String, String>();
    for (final Pair<Integer, String> field : OptionsMapper.fieldsSerializer) {
      values.put(field.second, map.get(field.first));
    }
    return values;
  }

  /* What a freshly reset profile holds, on a throwaway mapper: the saved
     defaults resetMap() layers on top are part of the baseline. */
  private Map<String, String> seededValues() {
    final OptionsMapper seed = new OptionsMapper(context);
    seed.resetMap();
    return valuesOf(seed.map);
  }

  /* What we substitute for an absent key, by key. */
  private static Map<String, String> ourDefaults() {
    final Map<String, String> defaults = new LinkedHashMap<String, String>();
    for (final Pair<String, String> field : OptionsMapper.fieldsDefaults) {
      defaults.put(field.first, field.second);
    }
    return defaults;
  }

  /**
   * Serialize settings to a caller-owned channel, left open.
   * 
   * @param channel
   *          Where to write, over whatever it held.
   * @param profile
   *          The existing profile whose stated keys must be preserved; not
   *          necessarily where the channel writes.
   * @throws UnsupportedEncodingException
   *           Upon encoding error
   * @throws IOException
   *           Upon I/O error.
   */
  public void serialize(final FileChannel channel, final File profile)
      throws UnsupportedEncodingException, IOException {
    final Map<String, String> values = valuesOf(map);
    Set<String> present;
    try {
      present = ProfileFormat.statedKeys(profile);
    } catch (final IOException e) {
      // Nothing may be dropped from a profile we could not read back.
      present = values.keySet();
    }
    final Map<String, String> file = ProfileFormat.toFile(values,
        seededValues(), ourDefaults(), present);
    final Map<String, String> lines = new LinkedHashMap<String, String>();
    for (final Pair<Integer, String> field : OptionsMapper.fieldsSerializer) {
      final String key = field.second;
      if (!file.containsKey(key)) {
        continue;
      }
      final String value = file.get(key);
      lines.put(key, value != null ? OptionsMapper.profileEncode(value) : "");
    }
    ProfileFormat.write(channel, lines);
    if (dirty) {
      dirty = false;
      Log.d(getClass().getSimpleName(),
          "map set clean: serialize to file (sync'ed)");
    }
  }

  /**
   * Serialize settings on disk.
   * 
   * @param profile
   *          The profile file.
   * @throws UnsupportedEncodingException
   *           Upon encoding error
   * @throws IOException
   *           Upon I/O error.
   */
  public void serialize(final File profile)
      throws UnsupportedEncodingException, IOException {
    // Through a sibling: a write that dies half way must not leave a truncated
    // profile behind, and statedKeys reads the original, which writing in place
    // would have emptied.
    final File pending = new File(profile.getPath() + ".tmp");
    try {
      final FileOutputStream fos = new FileOutputStream(pending);
      try {
        serialize(fos.getChannel(), profile);
        // Reach the disk before the rename does.
        fos.getFD().sync();
      } finally {
        fos.close();
      }
      ProfileFormat.commit(pending, profile);
    } finally {
      pending.delete();
    }
  }

  /**
   * Serialize the map
   * 
   * @return a Parcelable object
   */
  public Parcelable serialize() {
    return map;
  }

  /**
   * Unserialize profile from disk.
   * 
   * @throws IOException
   *           Upon I/O error.
   */
  protected void unserialize(final File profile) throws IOException {
    unserialize(profile, map);
    if (dirty) {
      dirty = false;
      Log.d(getClass().getSimpleName(),
          "map set clean: unserialize from file (sync'ed)");
    }
  }

  /**
   * Unserialize object.
   * 
   * @param object
   *          the Parcelable object
   */
  public void unserialize(final Parcelable object) {
    map.unserialize(object);
  }

  // Per-project identity fields: they must never be part of the default options.
  private static final int identityFields[] = {R.id.fieldProjectName,
      R.id.fieldProjectCategory};

  private static boolean isIdentityField(final int id) {
    for (final int field : OptionsMapper.identityFields) {
      if (field == id) {
        return true;
      }
    }
    return false;
  }

  /*
   * Load default preferences.
   */
  public void loadDefaultPreferences() {
    if (context != null) {
      final SharedPreferences settings = context.getSharedPreferences(
          PREFS_NAME, 0);
      // Snapshot the current project identity before the map reset wipes it.
      final SparseArray<String> identity = new SparseArray<String>();
      for (final int id : OptionsMapper.identityFields) {
        identity.put(id, getMap(id));
      }
      initializeMap();
      for (final Pair<Integer, String> field : OptionsMapper.fieldsSerializer) {
        // A stale saved default must not resurrect a wrong project identity.
        if (isIdentityField(field.first)) {
          continue;
        }
        final String key = field.second;
        String value = settings.getString(key, null);
        if (value == null) {
          final String legacy = ProfileFormat.legacyName(key);
          if (legacy != null) {
            value = settings.getString(legacy, null);
          }
        }
        if (value != null) {
          setMap(field.first, value);
        }
      }
      // Restore the project identity the default options must not touch.
      for (int i = 0; i < identity.size(); i++) {
        setMap(identity.keyAt(i), identity.valueAt(i));
      }
    }
  }

  /*
   * Save default preferences.
   */
  public void saveDefaultPreferences() {
    if (context != null) {
      final SharedPreferences settings = context.getSharedPreferences(
          PREFS_NAME, 0);
      final SharedPreferences.Editor editor = settings.edit();
      for (final Pair<Integer, String> field : OptionsMapper.fieldsSerializer) {
        // Never persist per-project identity as a global default.
        if (isIdentityField(field.first)) {
          continue;
        }
        final String value = getMap(field.first);
        final String key = field.second;
        editor.putString(key, value);
        // Make the rename one-way, so a stale copy can never win a later read.
        final String legacy = ProfileFormat.legacyName(key);
        if (legacy != null) {
          editor.remove(legacy);
        }
      }
      editor.commit();
    }
  }

  /*
   * Reset default preferences.
   */
  public void resetDefaultPreferences() {
    if (context != null) {
      final SharedPreferences settings = context.getSharedPreferences(
          PREFS_NAME, 0);
      final SharedPreferences.Editor editor = settings.edit();
      editor.clear();
      editor.commit();
    }
  }

  static final String FILTERS_KEY = "WildCardFilters";

  /**
   * The profile hts_winprofile_argv() reads for this crawl, not the file
   * serialize() saves. Every key holding a value is stated, and the scan rules
   * keep only what filterTokens() passes, because the engine drops an option
   * word there but keeps its value, so for example a rule "-r 5" leaves "5"
   * as a start address.
   */
  String crawlProfileText() {
    final Map<String, String> file = ProfileFormat.toFile(valuesOf(map));
    final String filters = file.get(FILTERS_KEY);
    if (filters != null) {
      final StringBuilder kept = new StringBuilder();
      for (final String token : CommandlineTokens.filterTokens(filters)) {
        kept.append(kept.length() != 0 ? " " : "").append(token);
      }
      file.put(FILTERS_KEY, kept.toString());
    }
    final StringBuilder text = new StringBuilder();
    for (final Map.Entry<String, String> line : file.entrySet()) {
      if (line.getValue() != null) {
        text.append(line.getKey()).append('=')
            .append(profileEncode(line.getValue())).append('\n');
      }
    }
    return text.toString();
  }

  /**
   * Build commandline arguments for the httrack engine, depending on current
   * defined settings.
   *
   * @return The commandline argument(s)
   * @throws IOException
   *           if the engine cannot read the settings
   */
  public List<String> buildCommandline() throws IOException {
    return commandline(HTTrackLib.winprofileArgv(crawlProfileText()));
  }

  /**
   * The engine's options plus -iC, the URLs, and the cookies and WARC files.
   *
   * @param engineOptions
   *          what hts_winprofile_argv() read from {@link #crawlProfileText()},
   *          or null when it could not read it
   * @throws IOException
   *           if engineOptions is null
   */
  List<String> commandline(final String[] engineOptions) throws IOException {
    if (engineOptions == null) {
      throw new IOException("the engine could not read the settings");
    }
    final List<String> args = new ArrayList<String>();
    final String action = getMap(R.id.radioAction);
    final Integer index = OptionValues.leadingInt(action);
    // The engine counts URLs positionally, so -iC* must come before the first one.
    if (index != null && index >= 0 && index < ACTION_WORDS.length) {
      args.add(ACTION_WORDS[index]);
    }
    args.addAll(CommandlineTokens.urlTokens(getMap(R.id.fieldWebsiteURLs)));
    final boolean resume = CachePolicy.prioritizesCache(action);
    for (final String word : engineOptions) {
      args.add(resume && CachePolicy.isCacheOption(word)
          ? CachePolicy.CACHE_PRIORITY_OPTION : word);
    }
    // The engine sends neither the cookies file nor the WARC file. WARC needs its box ticked.
    addValue(args, "-%K", getMap(R.id.editCookiesFile));
    if (Arrays.asList(engineOptions).contains(WARC_OPTION)) {
      addValue(args, "--warc-file", getMap(R.id.editWarcFile));
    }
    return args;
  }

  private static void addValue(final List<String> args, final String option,
      final String value) {
    if (value != null && value.length() != 0) {
      args.add(option);
      args.add(value);
    }
  }
}
