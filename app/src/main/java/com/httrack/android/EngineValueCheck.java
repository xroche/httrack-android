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

import com.httrack.android.jni.HTTrackLib;

/**
 * Asks the engine whether it takes a value, so a profile's bad value drops one option and not
 * the whole crawl.
 */
public final class EngineValueCheck {
  private EngineValueCheck() {
  }

  /** The question, replaceable because unit tests have no engine. */
  interface Check {
    boolean accepts(String option, String value);
  }

  static final Check ENGINE = new Check() {
    @Override
    public boolean accepts(final String option, final String value) {
      // Without the engine, CrawlRun's check of the whole argv still refuses a bad value.
      if (!HTTrackLib.loadAttempted() || !HTTrackLib.loadedSuccessfully()) {
        return true;
      }
      return HTTrackLib.checkArgv(new String[] { "httrack", option, value }) < 0;
    }
  };

  static volatile Check check = ENGINE;

  /**
   * Would the engine take VALUE as the value of OPTION? Call it on any thread.
   *
   * @return false only when the engine refuses it
   */
  public static boolean accepts(final String option, final String value) {
    return check.accepts(option, value);
  }
}
