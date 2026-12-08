package com.httrack.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.httrack.android.OptionsMapper.OptionMapper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** A value the engine refuses drops its own option, and leaves the rest of the crawl alone. */
public class EngineValueCheckTest {
  private final List<String> asked = new ArrayList<String>();

  @Before
  public void refuseBadValues() {
    EngineValueCheck.check = new EngineValueCheck.Check() {
      @Override
      public boolean accepts(final String option, final String value) {
        asked.add(option + " " + value);
        return !value.contains("bad");
      }
    };
  }

  @After
  public void restoreTheEngine() {
    EngineValueCheck.check = EngineValueCheck.ENGINE;
  }

  private static List<String> emit(final String key, final String value) {
    final OptionMapper mapper = new OptionsMapper().fieldsNameToMapper.get(key);
    final List<String> cmd = new ArrayList<String>();
    mapper.emit(cmd, value);
    return cmd;
  }

  @Test
  public void aRefusedValueSendsNothing() {
    assertEquals(Arrays.asList("-%G", "1:3"), emit("PauseFiles", "1:3"));
    assertTrue(emit("PauseFiles", "bad").isEmpty());
    assertEquals(Arrays.asList("-%g", "utm_source"), emit("StripQuery", "utm_source"));
    assertTrue(emit("StripQuery", "-bad").isEmpty());
    assertEquals(Arrays.asList("-%G 1:3", "-%G bad", "-%g utm_source", "-%g -bad"), asked);
  }

  @Test
  public void aRefusedHostAliasRuleDropsThatRuleAlone() {
    assertEquals(Arrays.asList("--host-alias", "a.example=b.example"),
        emit("HostAlias", "bad a.example=b.example"));
  }

  @Test
  public void anEmptyValueAsksNothing() {
    assertTrue(emit("PauseFiles", "").isEmpty());
    assertTrue(emit("HostAlias", "").isEmpty());
    assertTrue(asked.isEmpty());
  }

  /* With no engine loaded, CrawlRun's check of the whole argv is the guard. */
  @Test
  public void withoutTheEngineEveryValuePasses() {
    restoreTheEngine();
    assertSame(EngineValueCheck.ENGINE, EngineValueCheck.check);
    assertEquals(Arrays.asList("-%G", "abc"), emit("PauseFiles", "abc"));
  }
}
