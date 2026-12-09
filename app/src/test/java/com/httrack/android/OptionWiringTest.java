package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.util.Pair;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Two tables carry an option from its widget to the profile the engine reads: fieldsSerializer
 * names the widget and fieldsDefaults seeds it. A row that is missing, or that points at a widget
 * of the wrong kind, costs nothing at runtime.
 *
 * <p>They reach a widget through the same table they audit, so they cannot tell two widgets of one
 * kind apart. Swapping two checkbox ids leaves every test here green. Naming which option a key
 * carries is WinProfileParityTest's job.
 */
public class OptionWiringTest {
  private static final String ANDROID_NS =
      "http://schemas.android.com/apk/res/android";

  /** Every R.id by value, so a table entry can name the widget it points at. */
  private static Map<Integer, String> idNames() throws Exception {
    final Map<Integer, String> names = new HashMap<Integer, String>();
    for (final Field field : R.id.class.getFields()) {
      names.put(Integer.valueOf(field.getInt(null)), field.getName());
    }
    return names;
  }

  private static List<Element> views(final File layout) throws Exception {
    final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    final DocumentBuilder builder = factory.newDocumentBuilder();
    final Document doc = builder.parse(layout);
    final NodeList nodes = doc.getElementsByTagName("*");
    final List<Element> views = new ArrayList<Element>();
    for (int i = 0; i < nodes.getLength(); i++) {
      views.add(Element.class.cast(nodes.item(i)));
    }
    return views;
  }

  private static String viewId(final Element view) {
    return view.getAttributeNS(ANDROID_NS, "id").replaceFirst("^@\\+?id/", "");
  }

  /** The widget class each id names, read off the tag suffix so AppCompat names count too. */
  private static Map<String, String> widgets() throws Exception {
    final Map<String, String> tags = new TreeMap<String, String>();
    for (final File layout : TestSources.layouts()) {
      for (final Element view : views(layout)) {
        final String id = viewId(view);
        if (id.length() == 0) {
          continue;
        }
        final String tag = view.getTagName();
        tags.put(id, tag.substring(tag.lastIndexOf('.') + 1));
      }
    }
    return tags;
  }

  /** How many buttons each radio group offers, which is how many choices it has to reach. */
  private static Map<String, Integer> radioButtons() throws Exception {
    final Map<String, Integer> counts = new TreeMap<String, Integer>();
    for (final File layout : TestSources.layouts()) {
      for (final Element view : views(layout)) {
        if (!view.getTagName().endsWith("RadioGroup")) {
          continue;
        }
        int buttons = 0;
        final NodeList kids = view.getElementsByTagName("*");
        for (int i = 0; i < kids.getLength(); i++) {
          if (Element.class.cast(kids.item(i)).getTagName()
              .endsWith("RadioButton")) {
            buttons++;
          }
        }
        counts.put(viewId(view), Integer.valueOf(buttons));
      }
    }
    return counts;
  }

  private static int id(final String key) {
    final Integer id = OptionsMapper.fieldsNameToId.get(key);
    assertTrue("fieldsSerializer names no widget for " + key, id != null);
    return id.intValue();
  }

  /** The keys of each serialized field, paired with the widget class behind it. */
  private static Map<String, String> keyWidgets() throws Exception {
    final Map<Integer, String> names = idNames();
    final Map<String, String> widgets = widgets();
    final Map<String, String> kinds = new LinkedHashMap<String, String>();
    for (final Pair<Integer, String> field : OptionsMapper.fieldsSerializer) {
      final String name = names.get(field.first);
      final String tag = widgets.get(name);
      assertTrue(field.second + " points at " + name
          + ", which no layout declares", tag != null);
      kinds.put(field.second, tag);
    }
    return kinds;
  }

  private static Set<String> defaultKeys() {
    final Set<String> keys = new TreeSet<String>();
    for (final Pair<String, String> field : OptionsMapper.fieldsDefaults) {
      keys.add(field.first);
    }
    return keys;
  }

  /* initializeMap() throws on a default whose key no widget holds, which is a crash at startup. */
  @Test
  public void everyDefaultNamesASavedKey() {
    final Set<String> unknown = new TreeSet<String>(defaultKeys());
    unknown.removeAll(TestSources.serializerKeys());
    assertEquals("defaults for keys we do not save", new TreeSet<String>(),
        unknown);
  }

  @Test
  public void everySavedFieldHasAWidget() throws Exception {
    final Map<String, String> kinds = keyWidgets();
    assertEquals("one entry per saved key", TestSources.serializerKeys().size(),
        kinds.size());
    assertTrue("read " + kinds.size() + " fields", kinds.size() > 90);
  }

  /** The value count the engine's key table gives each list key, as list:BASE:COUNT. */
  private static Map<String, Integer> engineChoices() throws Exception {
    final Map<String, Integer> counts = new TreeMap<String, Integer>();
    for (final String line : TestSources.read(TestSources.engineFile("data/winprofile-keys.tsv"))
        .split("\n")) {
      final String[] cols = line.split("\t");
      if (cols.length > 3 && cols[3].startsWith("list:0:")) {
        counts.put(cols[0], Integer.valueOf(cols[3].substring("list:0:".length())));
      }
    }
    return counts;
  }

  /* The engine reads an index past its table as the key's default, so a button there selects
     nothing. CurrentAction is ours to read. */
  @Test
  public void everyRadioButtonIsAChoiceTheEngineReads() throws Exception {
    final Map<String, Integer> buttons = radioButtons();
    final Map<Integer, String> names = idNames();
    final Map<String, Integer> engine = engineChoices();
    int checked = 0;
    for (final Pair<Integer, String> field : OptionsMapper.fieldsSerializer) {
      final Integer group = buttons.get(names.get(field.first));
      if (group == null || "CurrentAction".equals(field.second)) {
        continue;
      }
      final Integer count = engine.get(field.second);
      assertNotNull(field.second + " is a radio group but no engine list", count);
      assertTrue(field.second + " offers " + group + " buttons for " + count + " choices",
          group.intValue() <= count.intValue());
      checked++;
    }
    assertTrue("read " + checked + " radio groups", checked > 8);
  }

  /** A fresh project states no rate cap, so the engine applies its own default. */
  @Test
  public void aFreshProjectAsksForNoRateCap() {
    final String profile = new OptionsMapper().profileText();
    assertTrue("no profile, so the check below proves nothing", profile.contains("Footer="));
    assertFalse(profile, profile.contains("MaxRate="));
  }
}
