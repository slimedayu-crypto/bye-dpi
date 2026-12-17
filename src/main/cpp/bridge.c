#include <jni.h>
#include <stdatomic.h>
#include "hev-main.h"

// The quit pipe exists only after init. Expose readiness before entering the event loop.
static atomic_bool ready;
int __real_hev_socks5_tunnel_run(void);
int __wrap_hev_socks5_tunnel_run(void) {
    atomic_store(&ready, 1);
    int rc = __real_hev_socks5_tunnel_run();
    atomic_store(&ready, 0);
    return rc;
}

JNIEXPORT jint JNICALL Java_dev_luma_Tunnel_run(JNIEnv *env, jclass c, jstring config, jint fd) {
    const char *text = (*env)->GetStringUTFChars(env, config, NULL);
    if (!text) return -1;
    int rc = hev_socks5_tunnel_main_from_str((const unsigned char *)text,
        (*env)->GetStringUTFLength(env, config), fd);
    (*env)->ReleaseStringUTFChars(env, config, text);
    return rc;
}

JNIEXPORT jboolean JNICALL Java_dev_luma_Tunnel_ready(JNIEnv *env, jclass c) {
    return atomic_load(&ready);
}

JNIEXPORT void JNICALL Java_dev_luma_Tunnel_stop(JNIEnv *env, jclass c) {
    if (atomic_load(&ready)) hev_socks5_tunnel_quit();
}
