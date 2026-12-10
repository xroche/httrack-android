/* Host test for htslibjni-utf8.h: the bytes NewStringUTF gets from engine strings. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "htslibjni-utf8.h"

static int failures = 0;

static void expect(const char *in, const char *want) {
  char *const got = sanitizeModifiedUtf8(in);
  if (got == NULL || strcmp(got, want) != 0) {
    fprintf(stderr, "sanitize(\"%s\") gave \"%s\", want \"%s\"\n", in,
            got != NULL ? got : "(null)", want);
    failures++;
  }
  free(got);
}

int main(void) {
  expect("plain", "plain");
  expect("caf\xC3\xA9 \xE2\x82\xAC", "caf\xC3\xA9 \xE2\x82\xAC");
  /* U+1F600 and U+10000 to U+10FFFF become surrogate pairs. */
  expect("\xF0\x9F\x98\x80", "\xED\xA0\xBD\xED\xB8\x80");
  expect("\xF0\x90\x80\x80", "\xED\xA0\x80\xED\xB0\x80");
  expect("\xF4\x8F\xBF\xBF", "\xED\xAF\xBF\xED\xBF\xBF");
  expect("a\xF3\xA0\x80\x81z", "a\xED\xAD\x80\xED\xB0\x81z");
  /* Overlong, past U+10FFFF, truncated, or a stray continuation byte. */
  expect("\xF0\x8F\xBF\xBF", "????");
  expect("\xF4\x90\x80\x80", "????");
  expect("\xF5\x80\x80\x80", "????");
  expect("\xF0\x9F\x98", "???");
  expect("\xF0\x9F\x98z", "???z");
  expect("\xC0\xAF\x80", "???");
  expect("\xE0\x80\xAF", "???");
  if (failures != 0) {
    fprintf(stderr, "%d failure(s)\n", failures);
    return 1;
  }
  printf("utf8_test: OK\n");
  return 0;
}
