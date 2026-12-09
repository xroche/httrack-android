package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.httrack.android.AcceptPresets.Preset;
import java.io.File;
import java.lang.reflect.Field;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/**
 * The Accept headers box: twelve rows, each shipping --accept for one kind of link. An empty row
 * means automatic, so a row that emitted anything for it would send a header nobody asked for.
 */
public class AcceptHeadersTest {
  /** A value with a comma, a slash and a q factor, since a real one has all three. */
  private static final String VALUE = "image/avif,image/webp,*/*;q=0.8";

  /* The engine's own words, not a second copy of our belief about them. An unknown kind word is
     not refused: the engine takes the whole token as the default Accept, so a rename there would
     quietly turn one row's value into every row's. */
  @Test
  public void theKindsAreTheEnginesOwn() throws IOException {
    final String table = TestSources.between(
        TestSources.read(TestSources.engineFile("src/htsfetch.c")),
        "static const char *const accept_kinds[]", "};");
    final List<String> engine = new ArrayList<String>();
    final Matcher word = Pattern.compile("\"([^\"]+)\"").matcher(table);
    while (word.find()) {
      engine.add(word.group(1));
    }
    final List<String> ours = new ArrayList<String>();
    for (final String row[] : AcceptPresets.ROWS) {
      if (!AcceptPresets.NO_KIND.equals(row[AcceptPresets.KIND])) {
        ours.add(row[AcceptPresets.KIND]);
      }
    }
    assertEquals(engine, ours);
    assertEquals("the default row comes first and carries no kind",
        AcceptPresets.NO_KIND, AcceptPresets.ROWS[0][AcceptPresets.KIND]);
    assertEquals("one row per kind, plus the default", engine.size() + 1,
        AcceptPresets.ROWS.length);
  }

  /* The box's twelve keys and AcceptLanguage are the only ones starting that way, so a thirteenth
     row added to one table and not the other is caught here. */
  @Test
  public void theSavedKeysAreTheRowsAndNothingElse() {
    final TreeSet<String> ours = new TreeSet<String>();
    for (final String row[] : AcceptPresets.ROWS) {
      ours.add(row[AcceptPresets.KEY]);
    }
    final TreeSet<String> saved = new TreeSet<String>();
    for (final String key : TestSources.serializerKeys()) {
      if (key.startsWith("Accept") && !"AcceptLanguage".equals(key)) {
        saved.add(key);
      }
    }
    assertEquals(ours, saved);
  }

  /* A key and the kind it asks the engine for are two hand-written halves of one row, so a
     swap that moves BOTH passes every other test here while the Style row offers the Image
     presets and ships image=. The key names the kind, so the row can check itself. */
  @Test
  public void everyKeyNamesItsOwnKind() {
    for (final String row[] : AcceptPresets.ROWS) {
      final String key = row[AcceptPresets.KEY];
      final String kind = row[AcceptPresets.KIND];
      final String named = key.substring("Accept".length()).toLowerCase(
          Locale.ROOT);
      assertEquals(key, AcceptPresets.NO_KIND.equals(kind) ? "default" : kind,
          named);
    }
  }

  /* Both tables are keyed by name alone, so swapping two rows' ids in fieldsSerializer leaves
     every other test green while the Images row ships the Style row's value. */
  @Test
  public void everyRowIsWiredToItsOwnWidget() throws Exception {
    final Map<Integer, String> names = new LinkedHashMap<Integer, String>();
    for (final Field field : R.id.class.getFields()) {
      names.put(Integer.valueOf(field.getInt(null)), field.getName());
    }
    for (final String row[] : AcceptPresets.ROWS) {
      final String key = row[AcceptPresets.KEY];
      final Integer id = OptionsMapper.fieldsNameToId.get(key);
      assertTrue(key + " names no widget", id != null);
      assertEquals(key, "editAccept" + key.substring("Accept".length()),
          names.get(id));
    }
  }

  /** The widget behind each id, read off the Accept headers layout. */
  private static Map<String, Element> fields() throws IOException {
    final Map<String, Element> fields = new LinkedHashMap<String, Element>();
    for (final File layout : TestSources.layouts("activity_options_accept")) {
      final Matcher m = Pattern.compile(
          "<(\\w+)\\b([^>]*android:id=\"@\\+?id/(\\w+)\"[^>]*)>").matcher(
          TestSources.read(layout));
      while (m.find()) {
        fields.put(m.group(3), new Element(m.group(1), m.group(2)));
      }
    }
    return fields;
  }

  private static final class Element {
    final String tag;
    final String attributes;

    Element(final String tag, final String attributes) {
      this.tag = tag;
      this.attributes = attributes;
    }
  }

  /* A plain EditText offers no dropdown, and a hint of anything but "Automatic" leaves the user
     no way to read an empty row. */
  @Test
  public void everyRowIsAnEditableComboHintedAutomatic() throws IOException {
    final Map<String, Element> fields = fields();
    for (final String row[] : AcceptPresets.ROWS) {
      final String id = "editAccept"
          + row[AcceptPresets.KEY].substring("Accept".length());
      final Element field = fields.get(id);
      assertTrue("no " + id + " in the Accept headers layout", field != null);
      assertEquals(id, "AutoCompleteTextView", field.tag);
      assertTrue(id + " is hinted " + field.attributes,
          field.attributes.contains("android:hint=\"@string/accept_automatic\""));
    }
  }

  /* Nothing at runtime says a row has no dropdown, so the call that gives it one is pinned. */
  @Test
  public void theTabOffersThePresetsWhenItIsShown() throws IOException {
    final String source = TestSources.withoutCommentsAndStrings(TestSources
        .javaSource("OptionsActivity"));
    final String tab = TestSources.balancedBlock(source,
        TestSources.indexOf(source, "class AcceptHeaders extends Tab"));
    assertTrue("AcceptHeaders.onShow() must call offerPresets",
        tab.contains("AcceptPresets.offerPresets(view)"));
  }

  /* The engine answers for the Default row from the legacy table alone, and a browser offered
     with no value would clear the field, which reads as automatic. */
  @Test
  public void aBrowserWithoutAValueIsLeftOut() {
    final List<Preset> presets = AcceptPresets.presets(new String[] { "Chrome",
        "Firefox", "Old HTTrack value" }, new String[] { null, "",
        "text/html,*/*;q=0.1" });
    assertEquals(2, presets.size());
    assertEquals("Old HTTrack value", presets.get(0).label);
    assertEquals("text/html,*/*;q=0.1", presets.get(0).value);
    assertEquals("*/*", presets.get(1).value);
    assertEquals("the catch-all names itself", "", presets.get(1).label);
  }

  /* Chrome and Firefox both send the catch-all for scripts, so three rows offered the same
     bytes before this folded them. Device-checked on the Scripts row. */
  @Test
  public void browsersSendingTheSameValueShareOneRow() {
    final List<Preset> presets = AcceptPresets.presets(new String[] {
        "Chrome default", "Firefox default", "Old HTTrack value" },
        new String[] { "*/*", "*/*", "text/html,*/*;q=0.1" });
    assertEquals(2, presets.size());
    assertEquals("*/*", presets.get(0).value);
    assertEquals("Chrome default, Firefox default", presets.get(0).label);
    assertEquals("text/html,*/*;q=0.1", presets.get(1).value);
    assertEquals("Old HTTrack value", presets.get(1).label);
  }

  /* The catch-all is not offered twice when a browser already sends it. */
  @Test
  public void theCatchAllFoldsIntoABrowserRowThatHoldsIt() {
    final List<Preset> presets = AcceptPresets.presets(
        new String[] { "Chrome default" }, new String[] { "*/*" });
    assertEquals(1, presets.size());
    assertEquals("*/*", presets.get(0).value);
    assertEquals("Chrome default", presets.get(0).label);
  }

  /* The fold is whole-value equality, and it has to hold BOTH ways round. A prefix test one
     way names Chrome for a value that only starts like Chrome's; the other way it swallows the
     shorter value, and the user can no longer pick it. */
  @Test
  public void aValueThatMerelyStartsLikeAnotherKeepsItsOwnRow() {
    final String pairs[][] = { { "*/*", "*/*;q=0.8" }, { "*/*;q=0.8", "*/*" } };
    for (final String pair[] : pairs) {
      final List<Preset> presets = AcceptPresets.presets(new String[] {
          "Chrome default", "Firefox default" }, pair);
      final String shown = presets.toString();
      assertEquals(shown, 2, presets.size());
      assertEquals(shown, pair[0], presets.get(0).value);
      assertEquals(shown, "Chrome default", presets.get(0).label);
      assertEquals(shown, pair[1], presets.get(1).value);
      assertEquals(shown, "Firefox default", presets.get(1).label);
    }
  }

  /* The invariant behind the fold, rather than a count. A row that loses one value and gains a
     duplicate of another counts the same either way, so check that no value is offered twice
     and that no distinct value is lost. Pointed out by the httrack-windows session. */
  @Test
  public void noRowOffersAValueTwiceAndNoneIsLost() {
    final String labels[] = { "Chrome default", "Firefox default",
        "Old HTTrack value" };
    final String sets[][] = { { "*/*", "*/*", "*/*" },
        { "*/*", "*/*", "text/html" }, { "a/b", "c/d", "e/f" },
        { "*/*", "c/d", "*/*" }, { "a/b", "a/b", "*/*" }, { null, "", "*/*" },
        { null, null, null } };
    for (final String values[] : sets) {
      final List<Preset> presets = AcceptPresets.presets(labels, values);
      final Set<String> offered = new TreeSet<String>();
      for (final Preset preset : presets) {
        assertTrue(preset.value + " offered twice in " + presets,
            offered.add(preset.value));
      }
      final Set<String> wanted = new TreeSet<String>();
      for (final String value : values) {
        if (value != null && value.length() != 0) {
          wanted.add(value);
        }
      }
      wanted.add("*/*");
      assertEquals("a value went missing from " + presets, wanted, offered);
    }
  }

  /* With no engine there is still something to pick, and it is never an empty entry. */
  @Test
  public void theCatchAllIsOfferedWithNoBrowserValueAtAll() {
    final List<Preset> presets = AcceptPresets.presets(new String[] { "Chrome" },
        new String[] { null });
    assertEquals(1, presets.size());
    assertEquals("*/*", presets.get(0).value);
  }

  /* The dropdown shows the value with the browser name under it, and picking a row leaves the
     value behind. That holds only because the entry's own text is the value: a label reaching
     the field would ship --accept 'Chrome default'. */
  @Test
  public void pickingASuggestionLeavesTheValueBehind() {
    assertEquals(VALUE, new Preset("Chrome default", VALUE).toString());
  }
}
