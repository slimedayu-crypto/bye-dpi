ROOT_LUMA := $(call my-dir)
HEV := $(ROOT_LUMA)/../../../engine
include $(HEV)/third-part/yaml/Android.mk
include $(HEV)/third-part/lwip/Android.mk
include $(HEV)/third-part/hev-task-system/Android.mk
LOCAL_PATH := $(ROOT_LUMA)
include $(CLEAR_VARS)
SRCDIR := $(HEV)/src
include $(HEV)/build.mk
LOCAL_MODULE := luma
LOCAL_SRC_FILES := bridge.c $(patsubst $(LOCAL_PATH)/%,%,$(filter-out %/hev-jni.c,$(SRCFILES)))
LOCAL_C_INCLUDES := $(SRCDIR) $(SRCDIR)/misc $(SRCDIR)/core/include \
    $(HEV)/third-part/yaml/include $(HEV)/third-part/lwip/src/include \
    $(HEV)/third-part/lwip/src/ports/include $(HEV)/third-part/hev-task-system/include
LOCAL_CFLAGS := -O2 -DFD_SET_DEFINED -DSOCKLEN_T_DEFINED $(VERSION_CFLAGS)
LOCAL_LDFLAGS := -Wl,--wrap=hev_socks5_tunnel_run
LOCAL_STATIC_LIBRARIES := yaml lwip hev-task-system
include $(BUILD_SHARED_LIBRARY)
