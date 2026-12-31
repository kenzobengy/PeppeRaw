// Differenze fra Android e computer, incluse prima di ogni file del motore
#pragma once
#define FOTOLUCE_PC 1
#include <cstdio>
#include <cstdlib>
#include <algorithm>
void*apriOrt();
#ifdef _WIN32
// i tipi di Java come sugli altri sistemi: su Windows int e long sono grandi uguali
#define _JAVASOFT_JNI_MD_H_
#define JNIEXPORT __declspec(dllexport)
#define JNIIMPORT __declspec(dllimport)
#define JNICALL __stdcall
typedef int jint;
typedef long long jlong;
typedef signed char jbyte;
#ifndef _Frees_ptr_opt_
#define _Frees_ptr_opt_
#endif
#include <io.h>
#include <sys/types.h>
#include <sys/stat.h>
#define fstat _fstat64
#define stat _stat64
#define lseek _lseeki64
void*cercaOrt(void*h,const char*n);
#define dlsym cercaOrt
const char*dlerror();
#define RTLD_NOW 2
#endif

