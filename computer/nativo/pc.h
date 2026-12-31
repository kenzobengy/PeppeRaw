// Differenze fra Android e computer, incluse prima di ogni file del motore
#pragma once
#define FOTOLUCE_PC 1
#include <cstdio>
#include <cstdlib>
#include <algorithm>
void*apriOrt();
#ifdef _WIN32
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

