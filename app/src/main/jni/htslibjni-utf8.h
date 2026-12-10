/*
HTTrack Android JAVA Native Interface Stubs.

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


/* Byte-level conversion to the modified UTF-8 NewStringUTF takes. Pure, so the host test in
   app/src/test/c can drive it. */
#ifndef HTTRACK_HTSLIBJNI_UTF8_H
#define HTTRACK_HTSLIBJNI_UTF8_H

#include <stdint.h>
#include <stdlib.h>
#include <string.h>

/* Append code unit U (a BMP character or a surrogate half) as 3 bytes. */
static size_t putUtf8Unit(char *out, size_t j, const uint32_t u) {
  out[j++] = (char) (0xE0 | (u >> 12));
  out[j++] = (char) (0x80 | ((u >> 6) & 0x3F));
  out[j++] = (char) (0x80 | (u & 0x3F));
  return j;
}

/* Sanitize server-controlled bytes to well-formed modified UTF-8, so hostile input cannot reach
   NewStringUTF, which aborts under CheckJNI. A 4-byte character becomes its surrogate pair, and
   an invalid sequence becomes '?'. Returns NULL on OOM; the caller frees the result. */
static char *sanitizeModifiedUtf8(const char *s) {
  const size_t len = strlen(s);
  /* A 4-byte character grows to 6 bytes. */
  char *const out = len < SIZE_MAX / 2 ? malloc(len + len / 2 + 1) : NULL;
  if (out != NULL) {
    const unsigned char *const in = (const unsigned char *) s;
    size_t i = 0, j = 0;
    while (i < len) {
      const unsigned char c = in[i];
      unsigned int seq = 0;
      if (c <= 0x7F) {
        seq = 1;
      } else if (c >= 0xC2 && c <= 0xDF) {
        if (i + 1 < len && (in[i + 1] & 0xC0) == 0x80) {
          seq = 2;
        }
      } else if (c >= 0xE0 && c <= 0xEF) {
        /* Reject overlong E0 80..9F; surrogate halves (ED A0..BF) stay, they are valid here. */
        const unsigned char lo = (c == 0xE0) ? 0xA0 : 0x80;
        if (i + 2 < len && in[i + 1] >= lo && (in[i + 1] & 0xC0) == 0x80
            && (in[i + 2] & 0xC0) == 0x80) {
          seq = 3;
        }
      } else if (c >= 0xF0 && c <= 0xF4) {
        /* F0 80..8F is overlong and F4 90..BF is past U+10FFFF. */
        const unsigned char lo = (c == 0xF0) ? 0x90 : 0x80;
        const unsigned char hi = (c == 0xF4) ? 0x8F : 0xBF;
        if (i + 3 < len && in[i + 1] >= lo && in[i + 1] <= hi
            && (in[i + 2] & 0xC0) == 0x80 && (in[i + 3] & 0xC0) == 0x80) {
          const uint32_t cp = (((uint32_t) (c & 0x07) << 18) | ((uint32_t) (in[i + 1] & 0x3F) << 12)
                               | ((uint32_t) (in[i + 2] & 0x3F) << 6) | (in[i + 3] & 0x3F))
                              - 0x10000;
          j = putUtf8Unit(out, j, 0xD800 | (cp >> 10));
          j = putUtf8Unit(out, j, 0xDC00 | (cp & 0x3FF));
          i += 4;
          continue;
        }
      }
      if (seq != 0) {
        for (unsigned int k = 0; k < seq; k++) {
          out[j++] = (char) in[i++];
        }
      } else {
        out[j++] = '?';
        i++;
      }
    }
    out[j] = '\0';
  }
  return out;
}

#endif
