// Le stesse funzioni che Android offre per le immagini, fatte sulla classe Bitmap del computer: un intero ARGB per punto.
#pragma once
#include <jni.h>
#include <cstdint>
#include <cstdlib>
#define ANDROID_BITMAP_FORMAT_RGBA_8888 1
struct AndroidBitmapInfo{uint32_t width,height,stride;int32_t format;};
int AndroidBitmap_getInfo(JNIEnv*e,jobject b,AndroidBitmapInfo*i);
int AndroidBitmap_lockPixels(JNIEnv*e,jobject b,void**p);
int AndroidBitmap_unlockPixels(JNIEnv*e,jobject b);
