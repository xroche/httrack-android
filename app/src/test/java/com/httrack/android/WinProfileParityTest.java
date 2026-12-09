package com.httrack.android;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.httrack.android.OptionsMapper.ProfileFormat;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.Test;

/** Checks winprofile.ini storage against WinHTTrack's conventions. */
public class WinProfileParityTest {
  /* A profile file, in the order its lines appear. */
  private static Map<String, String> file(final String... pairs) {
    final Map<String, String> raw = new LinkedHashMap<String, String>();
    for (int i = 0; i < pairs.length; i += 2) {
      raw.put(pairs[i], pairs[i + 1]);
    }
    return raw;
  }

  private static String[] boxes(final Map<String, String> values) {
    return new String[] { values.get("Dos"), values.get("Iso9660") };
  }

  @Test
  public void winHttrackProfileOpensWithBothBoxes() {
    assertArrayEquals(new String[] { "0", "0" },
        boxes(ProfileFormat.resolve(file("Dos", "0"))));
    assertArrayEquals(new String[] { "1", "0" },
        boxes(ProfileFormat.resolve(file("Dos", "1"))));
    assertArrayEquals(new String[] { "0", "1" },
        boxes(ProfileFormat.resolve(file("Dos", "2"))));
    assertArrayEquals(new String[] { "1", "1" },
        boxes(ProfileFormat.resolve(file("Dos", "3"))));
  }

  /* Our own older profiles wrote Dos as a plain boolean beside an Iso9660. */
  @Test
  public void olderProfileKeepsEveryRenamedSetting() {
    final Map<String, String> values = ProfileFormat.resolve(file("Dos", "1",
        "Iso9660", "1", "ProxyProtocol", "1", "KeepWwwPrefix", "1",
        "KeepDoubleSlashes", "1", "Pause", "2:5", "Debugging", "1"));
    assertArrayEquals(new String[] { "1", "1" }, boxes(values));
    assertEquals("1", values.get("ProxyType"));
    assertEquals("1", values.get("KeepWww"));
    assertEquals("1", values.get("KeepSlashes"));
    assertEquals("2:5", values.get("PauseFiles"));
    assertEquals("1", values.get("DebugMode"));
    assertFalse(values.containsKey("ProxyProtocol"));
    assertFalse(values.containsKey("Debugging"));
  }

  /* The split must read the file, not the map it is filling: a profile with no
     Dos line would otherwise clear a saved Iso9660. */
  @Test
  public void profileWithoutDosLeavesBothBoxesAlone() {
    final Map<String, String> values = ProfileFormat.resolve(file("ProxyType",
        "1"));
    assertFalse(values.containsKey("Dos"));
    assertFalse(values.containsKey("Iso9660"));
  }

  @Test
  public void aDosWithNoValueAtAllLeavesTheBoxesAlone() {
    final Map<String, String> values = ProfileFormat.resolve(file("Dos", null));
    assertNull(values.get("Dos"));
    assertFalse(values.containsKey("Iso9660"));
  }

  @Test
  public void unreadableDosLeavesTheBoxesAlone() {
    assertEquals("yes", ProfileFormat.resolve(file("Dos", "yes")).get("Dos"));
    assertNull(ProfileFormat.resolve(file("Dos", "yes")).get("Iso9660"));
    assertEquals("", ProfileFormat.resolve(file("Dos", "")).get("Dos"));
  }

  @Test
  public void dosPacksBothBoxes() {
    assertEquals("0", ProfileFormat.pack("0", "0"));
    assertEquals("1", ProfileFormat.pack("1", "0"));
    assertEquals("2", ProfileFormat.pack("0", "1"));
    assertEquals("3", ProfileFormat.pack("1", "1"));
    assertEquals("0", ProfileFormat.pack(null, null));
  }

  /* WinHTTrack has no Iso9660 key, so ours must not survive into the file. */
  @Test
  public void writtenProfileFoldsIso9660IntoDos() {
    final Map<String, String> written = ProfileFormat.toFile(file("Dos", "0",
        "Iso9660", "1", "ProxyType", "1"));
    assertEquals("2", written.get("Dos"));
    assertFalse(written.containsKey("Iso9660"));
    assertEquals("1", written.get("ProxyType"));
  }

  @Test
  public void everyBoxCombinationSurvivesAWriteAndRead() {
    for (final String dos : new String[] { "0", "1" }) {
      for (final String iso9660 : new String[] { "0", "1" }) {
        final Map<String, String> values = ProfileFormat.resolve(ProfileFormat
            .toFile(file("Dos", dos, "Iso9660", iso9660)));
        assertArrayEquals(dos + "/" + iso9660,
            new String[] { dos, iso9660 }, boxes(values));
      }
    }
  }

  @Test
  public void renamedKeysMapBothWays() {
    assertEquals("ProxyType", ProfileFormat.canonicalName("ProxyProtocol"));
    assertEquals("ProxyProtocol", ProfileFormat.legacyName("ProxyType"));
    assertEquals("KeepWww", ProfileFormat.canonicalName("KeepWwwPrefix"));
    assertEquals("KeepSlashes",
        ProfileFormat.canonicalName("KeepDoubleSlashes"));
    assertEquals("PauseFiles", ProfileFormat.canonicalName("Pause"));
    assertEquals("Pause", ProfileFormat.legacyName("PauseFiles"));
    assertEquals("DebugMode", ProfileFormat.canonicalName("Debugging"));
    assertEquals("Debugging", ProfileFormat.legacyName("DebugMode"));
    assertEquals("Near", ProfileFormat.canonicalName("Near"));
    assertNull(ProfileFormat.legacyName("Near"));
  }

  private static List<String> serializerKeys() {
    return TestSources.serializerKeys();
  }

  @Test
  public void keysUseTheWinHttrackSpelling() {
    final List<String> keys = serializerKeys();
    assertTrue(keys.containsAll(Arrays.asList("ProxyType", "KeepWww",
        "KeepSlashes", "PauseFiles")));
    for (final String legacy : new String[] { "ProxyProtocol",
        "KeepWwwPrefix", "KeepDoubleSlashes", "Pause" }) {
      assertFalse(legacy + " still written", keys.contains(legacy));
    }
  }

  /* A rename that leaves canonicalName pointing at no field drops the setting
     in silence, so the targets have to stay real keys. */
  @Test
  public void everyRenameTargetIsAStoredKey() {
    final List<String> keys = serializerKeys();
    for (final String key : keys) {
      final String legacy = ProfileFormat.legacyName(key);
      if (legacy != null) {
        assertEquals(key, ProfileFormat.canonicalName(legacy));
      }
    }
    for (final String legacy : new String[] { "ProxyProtocol",
        "KeepWwwPrefix", "KeepDoubleSlashes", "Pause" }) {
      assertTrue(legacy + " resolves to no stored key",
          keys.contains(ProfileFormat.canonicalName(legacy)));
    }
  }

  /* Keys the engine sends no option for: the app sends these, or nobody does. */
  private static final List<String> OURS = Arrays.asList("CurrentUrl", "CurrentAction",
      "CookiesFile", "WarcFile", "ProjectName", "Category", "Iso9660");

  /* A stored key the engine never reads, and the app does not send, never reaches the crawl. The
     Accept and MIME keys are spelt piecewise there. */
  @Test
  public void everyStoredKeyReachesTheEngineOrUs() throws IOException {
    final String engine = TestSources.read(TestSources.engineFile("src/htswinprofile.c"));
    assertTrue(engine.contains("StringCat(key, \"Accept\")"));
    assertTrue(engine.contains("\"MIMEDefsExt%d\""));
    for (final String key : serializerKeys()) {
      if (!OURS.contains(key) && !key.startsWith("Accept") && !key.startsWith("MIMEDefs")) {
        assertTrue(key + " is read by neither side", engine.contains("\"" + key + "\""));
      }
    }
  }
}
