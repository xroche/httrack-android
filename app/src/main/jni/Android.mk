# Copyright (C) 2009 The Android Open Source Project
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#      http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

LOCAL_PATH := $(call my-dir)

# ndk-build compiles with absolute paths, so __FILE__ and the debug info bake
# this checkout's location into every library, which breaks a reproducible build.
# The second map is needed because ndk-build compiles from app/, above LOCAL_PATH,
# so DW_AT_comp_dir lands in the build-id and survives the strip.
RB_PREFIX_MAP := -ffile-prefix-map=$(LOCAL_PATH)=jni
RB_PREFIX_MAP += -ffile-prefix-map=$(abspath $(LOCAL_PATH)/../../..)=.

# <https://github.com/langresser/libiconv-1.15-android/blob/master/Android.mk>
include $(CLEAR_VARS)
LOCAL_MODULE    := libiconv
# Build arm64-v8a with pointer authentication and branch target identification.
# Never raise -march to armv8.3-a or later. Clang then fuses the return into retaa,
# which faults on an ARMv8.0 core instead of decoding as a NOP.
LOCAL_BRANCH_PROTECTION := standard
LOCAL_CFLAGS := \
  -Wno-multichar \
  -DANDROID \
  -DLIBDIR="\"c\"" \
  -DBUILDING_LIBICONV \
  -DIN_LIBRARY \
  -DLIBICONV_PLUG
LOCAL_SRC_FILES := \
  libiconv-1.17/libcharset/lib/localcharset.c \
  libiconv-1.17/lib/iconv.c \
  libiconv-1.17/lib/relocatable.c
LOCAL_C_INCLUDES += \
  $(LOCAL_PATH)/include/iconv \
  $(LOCAL_PATH)/libiconv-1.17/include \
  $(LOCAL_PATH)/libiconv-1.17/libcharset \
  $(LOCAL_PATH)/libiconv-1.17/lib \
  $(LOCAL_PATH)/libiconv-1.17/libcharset/include \
  $(LOCAL_PATH)/libiconv-1.17/srclib
LOCAL_EXPORT_C_INCLUDES       := $(LOCAL_PATH)/libiconv-1.17/include
LOCAL_CFLAGS += $(RB_PREFIX_MAP)
include $(BUILD_SHARED_LIBRARY)

# TODO FIXME: INVESTIGATE THIS
# Android seems to have both /system/lib/libcrypto.so and
# /system/lib/libssl.so, and Java loads them in priority when using
# System.loadLibrary(...)
# We should either ensure that the system libs are fine (they seems fine BTW)
# or explicitly load the application-cached-library using some dirty magic
# (ie. giving the explicit full path and .so)
# For now, we do not ship the libraries, which will spare some space, and
# hope the ABI won't change too much.

include $(CLEAR_VARS)
LOCAL_MODULE    := libcrypto
LOCAL_SRC_FILES := ../prebuild/$(TARGET_ARCH_ABI)/libcrypto.a
include $(PREBUILT_STATIC_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE    := libssl
LOCAL_SRC_FILES := ../prebuild/$(TARGET_ARCH_ABI)/libssl.a
include $(PREBUILT_STATIC_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE    := libhttrack
LOCAL_BRANCH_PROTECTION := standard
# The engine owns its source list and required defines. Self-tests stay out (HTS_NO_SELFTEST below).
include $(LOCAL_PATH)/httrack/src/libhttrack-sources.mk
LOCAL_SRC_FILES := $(addprefix httrack/src/,$(LIBHTTRACK_SOURCES))
LOCAL_C_INCLUDES := $(LOCAL_PATH)/httrack/src	\
	$(LOCAL_PATH)/httrack/src/coucal			\
	$(LOCAL_PATH)/../prebuild/$(TARGET_ARCH_ABI)/include	\
	$(LOCAL_PATH)/include
LOCAL_LDLIBS := -ldl -lz
LOCAL_LDLIBS += -L$(LOCAL_PATH)/../prebuild/$(TARGET_ARCH_ABI)
LOCAL_SHARED_LIBRARIES := libiconv
LOCAL_STATIC_LIBRARIES := libssl libcrypto
LOCAL_CFLAGS += -O3 -g3 -funwind-tables -fPIC 					\
	-fstrict-aliasing -fvisibility=hidden									\
	-Wall -Wformat -Wformat-security -Wmultichar -Wwrite-strings -Wcast-qual\
	-Wcast-align -Wstrict-prototypes -Wmissing-prototypes					\
	-Wmissing-declarations -Wpointer-arith	\
	-Wsequence-point -Wnested-externs -Wparentheses -Winit-self				\
	-Wunused-but-set-parameter -Waddress -Wuninitialized -Wformat=2			\
	-Wformat-nonliteral -Wold-style-definition		\
	-Wignored-qualifiers -Wstrict-aliasing -Wno-sign-compare				\
	-Wno-type-limits -Wno-missing-field-initializers -Wno-cast-align		\
	-Wno-nested-externs														\
	-D_REENTRANT -DPIC -DANDROID -D_ANDROID -DHAVE_CONFIG_H -DINET6			\
	-DHTS_INTHASH_USES_MD5 -DLIBICONV_PLUG
LOCAL_CFLAGS += $(addprefix -D,$(LIBHTTRACK_DEFINES))
# The app never asks the engine for a self-test. LIBHTTRACK_SELFTEST_SOURCES stays
# out of LOCAL_SRC_FILES, because htsselftest_int.h #errors under this macro.
LOCAL_CFLAGS += -DHTS_NO_SELFTEST
LOCAL_CPPFLAGS += -pthread
LOCAL_CFLAGS += $(RB_PREFIX_MAP)
include $(BUILD_SHARED_LIBRARY)

# NOTE: the old `libhtsjava` module (httrack/src/htsjava.c) was dropped — the
# engine removed htsjava.c (the desktop Java-applet parser bridge) after 3.49-2,
# and nothing on Android used it. "htsjava" is likewise removed from
# HTTrackLib.loadLibraries().

include $(CLEAR_VARS)
LOCAL_MODULE    := htslibjni
LOCAL_BRANCH_PROTECTION := standard
LOCAL_SRC_FILES := htslibjni.c coffeecatch/coffeecatch.c coffeecatch/coffeejni.c
LOCAL_C_INCLUDES := $(LOCAL_PATH)/httrack/src	\
	$(LOCAL_PATH)/httrack/src/coucal			\
	$(LOCAL_PATH)/coffeecatch					\
	$(LOCAL_PATH)/../prebuild/$(TARGET_ARCH_ABI)/include	\
	$(LOCAL_PATH)/include
LOCAL_SHARED_LIBRARIES := libhttrack
LOCAL_LDLIBS := -llog
LOCAL_CFLAGS := -O3 -g -funwind-tables -DHAVE_CONFIG_H -DHTS_INTERNAL_BUILD \
	-W -Wall -Wextra -Werror -Wno-unused-parameter
LOCAL_CFLAGS += $(RB_PREFIX_MAP)
include $(BUILD_SHARED_LIBRARY)
