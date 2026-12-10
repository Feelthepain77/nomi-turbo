#include <jni.h>
#include "nomiturbo_index.hpp"

#include <memory>
#include <string>
#include <vector>

#ifdef _WIN32
#define NOMI_JNI_EXPORT __declspec(dllexport)
#else
#define NOMI_JNI_EXPORT __attribute__((visibility("default")))
#endif

namespace {

std::string jstring_to_std(JNIEnv* env, jstring jstr) {
    if (!jstr) return {};
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return {};
    std::string out(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return out;
}

} // namespace

extern "C" {

NOMI_JNI_EXPORT jboolean JNICALL
Java_com_nomiturbo_nativeengine_NativeBridge_nativeCreateIndex(
    JNIEnv* env, jclass /*clazz*/, jstring jpath, jobjectArray jentries) {
    if (!jpath || !jentries) return JNI_FALSE;

    std::string path = jstring_to_std(env, jpath);
    const jsize count = env->GetArrayLength(jentries);

    std::vector<std::string> entries;
    entries.reserve(static_cast<size_t>(count));

    for (jsize i = 0; i < count; ++i) {
        auto jitem = static_cast<jstring>(env->GetObjectArrayElement(jentries, i));
        entries.push_back(jstring_to_std(env, jitem));
        if (jitem) env->DeleteLocalRef(jitem);
    }

    return nomiturbo::build_index_file(path, entries) ? JNI_TRUE : JNI_FALSE;
}

NOMI_JNI_EXPORT jlong JNICALL
Java_com_nomiturbo_nativeengine_NativeBridge_nativeOpenIndex(
    JNIEnv* env, jclass /*clazz*/, jstring jpath) {
    if (!jpath) return 0;

    auto index = std::make_unique<nomiturbo::MappedIndex>();
    if (!index->open(jstring_to_std(env, jpath))) {
        return 0;
    }
    return reinterpret_cast<jlong>(index.release());
}

NOMI_JNI_EXPORT jintArray JNICALL
Java_com_nomiturbo_nativeengine_NativeBridge_nativeQueryIndex(
    JNIEnv* env, jclass /*clazz*/, jlong handle, jstring jquery, jint maxResults) {
    if (handle == 0 || !jquery) return env->NewIntArray(0);

    auto* index = reinterpret_cast<nomiturbo::MappedIndex*>(handle);
    std::string q = jstring_to_std(env, jquery);
    auto hits = index->query(q, maxResults > 0 ? static_cast<uint32_t>(maxResults) : 0U);

    jintArray out = env->NewIntArray(static_cast<jsize>(hits.size()));
    if (out && !hits.empty()) {
        env->SetIntArrayRegion(out, 0, static_cast<jsize>(hits.size()),
                               reinterpret_cast<const jint*>(hits.data()));
    }
    return out;
}

NOMI_JNI_EXPORT void JNICALL
Java_com_nomiturbo_nativeengine_NativeBridge_nativeCloseIndex(
    JNIEnv* /*env*/, jclass /*clazz*/, jlong handle) {
    if (handle != 0) {
        auto* index = reinterpret_cast<nomiturbo::MappedIndex*>(handle);
        delete index;
    }
}

NOMI_JNI_EXPORT jlong JNICALL
Java_com_nomiturbo_nativeengine_NativeBridge_nativeHashFile(
    JNIEnv* env, jclass /*clazz*/, jstring jpath) {
    if (!jpath) return 0;
    return static_cast<jlong>(nomiturbo::hash_file_fnv1a(jstring_to_std(env, jpath)));
}

} // extern "C"
