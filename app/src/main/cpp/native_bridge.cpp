#include <jni.h>
#include <dlfcn.h>
#include <string>
#include <adrenotools/driver.h>
#include <adrenotools/priv.h>

static std::string from_java(JNIEnv *env, jstring value) {
    if (!value) return {};
    const char *raw = env->GetStringUTFChars(value, nullptr);
    if (!raw) return {};
    std::string result(raw);
    env->ReleaseStringUTFChars(value, raw);
    return result;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_synzhui_bootstrap_SynZhuiAppComponentFactory_nativeInit(
    JNIEnv *env, jclass, jstring hook_dir, jstring driver_dir, jstring driver_name) {
    std::string hooks = from_java(env, hook_dir);
    std::string directory = from_java(env, driver_dir);
    std::string name = from_java(env, driver_name);
    if (hooks.empty() || directory.empty() || name.empty()) return JNI_FALSE;
    if (directory.back() != '/') directory.push_back('/');
    void *handle = adrenotools_open_libvulkan(
        RTLD_NOW, ADRENOTOOLS_DRIVER_CUSTOM, nullptr,
        hooks.c_str(), directory.c_str(), name.c_str(), nullptr, nullptr);
    return handle ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_synzhui_bootstrap_SynZhuiAppComponentFactory_nativeSetTurbo(
    JNIEnv *, jclass, jboolean enabled) {
    adrenotools_set_turbo(enabled == JNI_TRUE);
}
