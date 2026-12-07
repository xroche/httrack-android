/* Host test for htslibjni-transfers.h: which transfer rows the progress screen lists. */
#include <stdio.h>
#include <string.h>

#include "htslibjni-transfers.h"

static int failures = 0;

#define CHECK(COND) do {                                              \
    if (!(COND)) {                                                    \
      fprintf(stderr, "%s:%d: CHECK(%s) failed\n", __FILE__, __LINE__, #COND); \
      failures++;                                                     \
    }                                                                 \
  } while (0)

static hts_transfer rows[64];

static void set_rows(int n, hts_transfer_state st) {
  int i;
  memset(rows, 0, sizeof(rows));
  for (i = 0; i < n; i++) {
    rows[i].state = st;
  }
}

/* Each engine state shows as the UI state the Java side names, or not at all. */
static void test_mapping(void) {
  static const struct {
    hts_transfer_state engine;
    hts_state_id_t ui;
  } cases[] = {
    {HTS_TRANSFER_RECEIVE, STATE_RECEIVE},   {HTS_TRANSFER_REQUEST, STATE_RECEIVE},
    {HTS_TRANSFER_CONNECTING, STATE_CONNECTING}, {HTS_TRANSFER_DNS, STATE_DNS},
    {HTS_TRANSFER_FTP, STATE_FTP},           {HTS_TRANSFER_DONE, STATE_READY},
    {HTS_TRANSFER_TLS, STATE_NONE},          {HTS_TRANSFER_KEEPALIVE, STATE_NONE},
    {HTS_TRANSFER_OTHER, STATE_NONE},
  };
  size_t k;
  for (k = 0; k < sizeof(cases) / sizeof(cases[0]); k++) {
    hts_state_t out[TRANSFERS_MAX];
    set_rows(1, cases[k].engine);
    const size_t n = select_transfers(rows, 1, out);
    CHECK(n == (cases[k].ui != STATE_NONE ? 1u : 0u));
    CHECK(n == 0 || out[0].state == cases[k].ui);
  }
}

/* The current row comes first, then receiving, then requests, then finished rows. */
static void test_order(void) {
  hts_state_t out[TRANSFERS_MAX];
  memset(rows, 0, sizeof(rows));
  rows[0].state = HTS_TRANSFER_DONE;
  rows[1].state = HTS_TRANSFER_CONNECTING;
  rows[2].state = HTS_TRANSFER_RECEIVE;
  rows[3].state = HTS_TRANSFER_DONE;
  rows[3].current = HTS_TRUE;
  rows[4].state = HTS_TRANSFER_REQUEST;
  rows[5].state = HTS_TRANSFER_RECEIVE;
  CHECK(select_transfers(rows, 6, out) == 6);
  CHECK(out[0].index == 3 && out[0].state == STATE_READY);
  CHECK(out[1].index == 2 && out[2].index == 5);
  CHECK(out[3].index == 1 && out[3].state == STATE_CONNECTING);
  CHECK(out[4].index == 4 && out[4].state == STATE_RECEIVE);
  CHECK(out[5].index == 0);
}

/* At most TRANSFERS_MAX rows are listed, and hidden rows do not use up that budget. */
static void test_cap(void) {
  hts_state_t out[TRANSFERS_MAX];
  set_rows(40, HTS_TRANSFER_RECEIVE);
  CHECK(select_transfers(rows, 40, out) == TRANSFERS_MAX);
  CHECK(out[TRANSFERS_MAX - 1].index == TRANSFERS_MAX - 1);
  set_rows(40, HTS_TRANSFER_KEEPALIVE);
  rows[39].state = HTS_TRANSFER_RECEIVE;
  CHECK(select_transfers(rows, 40, out) == 1 && out[0].index == 39);
  CHECK(select_transfers(rows, 0, out) == 0);
}

int main(void) {
  test_mapping();
  test_order();
  test_cap();
  if (failures != 0) {
    fprintf(stderr, "%d check(s) failed\n", failures);
    return 1;
  }
  printf("transfers_test: all checks passed\n");
  return 0;
}
