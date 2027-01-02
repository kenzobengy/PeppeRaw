// Touch ID: il controllo lo fa il Mac, che risponde solo sì o no. Il segno dice se le impronte registrate sono cambiate, non quali sono.
#import <Foundation/Foundation.h>
#import <LocalAuthentication/LocalAuthentication.h>
#include <jni.h>
static NSString*segno(LAContext*c){NSData*d=c.evaluatedPolicyDomainState;if(!d)return @"senza";NSMutableString*s=[NSMutableString string];const unsigned char*b=(const unsigned char*)d.bytes;for(NSUInteger i=0;i<d.length;i++)[s appendFormat:@"%02x",b[i]];return s;}
/** null: questo Mac non ha Touch ID, o adesso non si può usare (portatile chiuso, nessuna impronta registrata). */
extern "C" JNIEXPORT jstring JNICALL Java_it_pepperaw_Dito_stato(JNIEnv*e,jclass){@autoreleasepool{LAContext*c=[[LAContext alloc] init];NSError*x=nil;if(![c canEvaluatePolicy:LAPolicyDeviceOwnerAuthenticationWithBiometrics error:&x])return nullptr;return e->NewStringUTF(segno(c).UTF8String);}}
/** Aspetta la risposta. 1 riconosciuto, 0 annullato, 2 vuole il PIN, 3 non riconosciuto o non si può. */
extern "C" JNIEXPORT jint JNICALL Java_it_pepperaw_Dito_chiedi(JNIEnv*e,jclass,jstring jt){@autoreleasepool{const jchar*t=e->GetStringChars(jt,nullptr);NSString*s=[NSString stringWithCharacters:(const unichar*)t length:e->GetStringLength(jt)];e->ReleaseStringChars(jt,t);
  LAContext*c=[[LAContext alloc] init];c.localizedFallbackTitle=@"Usa il PIN";c.localizedCancelTitle=@"Annulla";__block int r=3;dispatch_semaphore_t q=dispatch_semaphore_create(0);
  [c evaluatePolicy:LAPolicyDeviceOwnerAuthenticationWithBiometrics localizedReason:s reply:^(BOOL si,NSError*x){r=si?1:x.code==LAErrorUserFallback?2:(x.code==LAErrorUserCancel||x.code==LAErrorSystemCancel||x.code==LAErrorAppCancel)?0:3;dispatch_semaphore_signal(q);}];
  dispatch_semaphore_wait(q,DISPATCH_TIME_FOREVER);return r;}}
