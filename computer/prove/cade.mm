// Solo per le prove sul Mac: se il programma cade scrive dov'era.
#import <Foundation/Foundation.h>
#include <execinfo.h>
#include <signal.h>
#include <unistd.h>
static void giu(int s){void*b[80];int n=backtrace(b,80);const char m[]="\nCADUTA: dove era\n";write(1,m,sizeof m-1);backtrace_symbols_fd(b,n,1);signal(s,SIG_DFL);raise(s);}
static void ecc(NSException*x){NSString*s=[NSString stringWithFormat:@"\nECCEZIONE %@: %@\n%@\n",x.name,x.reason,[x.callStackSymbols componentsJoinedByString:@"\n"]];const char*c=s.UTF8String;write(1,c,strlen(c));}
__attribute__((constructor)) static void su(){signal(SIGABRT,giu);NSSetUncaughtExceptionHandler(ecc);}
