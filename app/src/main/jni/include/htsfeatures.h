/* The public headers read their layout switches (HTS_INET6, HTS_USEOPENSSL...) from here.
   htslibjni must see the values libhttrack was built with, so both read the one config.h. */
#ifndef HTTRACK_FEATURES_DEFH
#define HTTRACK_FEATURES_DEFH
#include "config.h"
#endif
