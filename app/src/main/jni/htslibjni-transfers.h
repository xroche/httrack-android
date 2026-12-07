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


/* Which hts_get_transfers() rows the progress screen lists, and in what order. Pure, so the
   host test in app/src/test/c can drive it. */
#ifndef HTTRACK_HTSLIBJNI_TRANSFERS_H
#define HTTRACK_HTSLIBJNI_TRANSFERS_H

#include "httrack-library.h"

/* Rows shown per refresh. */
#define TRANSFERS_MAX 32

/* The states HTTrackStats.Element.state names. */
typedef enum hts_state_id_t {
  STATE_NONE = 0,
  STATE_RECEIVE,
  STATE_CONNECTING,
  STATE_DNS,
  STATE_FTP,
  STATE_READY,
  STATE_MAX
} hts_state_id_t;

/* One listed row: its index in the hts_get_transfers() rows, and its UI state. */
typedef struct hts_state_t {
  size_t index;
  hts_state_id_t state;
} hts_state_t;

/* The UI state of a transfer, and its display priority in *priority: receiving first, then
   requests, then finished slots. STATE_NONE hides it. */
static hts_state_id_t transfer_state(hts_transfer_state st, int *priority) {
  switch (st) {
  case HTS_TRANSFER_RECEIVE:
    *priority = 0;
    return STATE_RECEIVE;
  case HTS_TRANSFER_REQUEST:
    *priority = 1;
    return STATE_RECEIVE;
  case HTS_TRANSFER_CONNECTING:
    *priority = 1;
    return STATE_CONNECTING;
  case HTS_TRANSFER_DNS:
    *priority = 1;
    return STATE_DNS;
  case HTS_TRANSFER_FTP:
    *priority = 1;
    return STATE_FTP;
  case HTS_TRANSFER_DONE:
    *priority = 2;
    return STATE_READY;
  default:
    *priority = 3;
    return STATE_NONE;
  }
}

/* Fills out[] with at most TRANSFERS_MAX of the @p rows rows, the current one first, then the
   rest by priority. Returns how many it listed. */
static size_t select_transfers(const hts_transfer *rows, int n, hts_state_t out[TRANSFERS_MAX]) {
  size_t count = 0;
  int pass;
  for(pass = -1 ; pass < 3 ; pass++) {
    int i;
    for(i = 0 ; i < n && count < TRANSFERS_MAX ; i++) {
      int priority;
      const hts_state_id_t id = transfer_state(rows[i].state, &priority);
      if (id != STATE_NONE && (rows[i].current ? -1 : priority) == pass) {
        out[count].index = (size_t) i;
        out[count].state = id;
        count++;
      }
    }
  }
  return count;
}

#endif
