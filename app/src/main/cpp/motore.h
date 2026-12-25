// PeppeRaw - motore di sviluppo. Codice portabile: lo stesso gira su Android, Mac e Windows.
#pragma once
#include <cstdint>
#include <string>
#include <vector>
#include <memory>
#include <mutex>
namespace peppe {
// Indici dei parametri (gli stessi di Par.java)
enum { ESP=0,CON,LUM,SAT,ALTE,OMBRE,BIANCO,NERO,CHI,CHI_MET,STR,KELVIN,TINTA,FOSCHIA,VIGN,NIT,NIT_RAG,NIT_SOG,
       RUM_L,RUM_DET,RUM_C,GRANA,GRANA_DIM,PROT_PELLE,PELLE,PELLE_TRAMA,BN,BN_R, HSL=33, RUOTE=57,
       INC_H=68,INC_UH,INC_US,INC_UL,INC_DH,INC_DS,INC_DL,INC_ON, LIV_LO=76,LIV_G,LIV_HI,LIV_OLO,LIV_OHI,
       DIST=81,CA_R,CA_B,CAD_LUCE, ROT90=85,FLIP,ANGOLO,CROP, SPAZIO=92,ALONI=93,INC_S=94, CURVE=100, NCUR=33, NPAR=265 };
enum { L_TIPO=0,L_INV,L_OPAC,L_X0,L_Y0,L_X1,L_Y1,L_SFUMA,L_LMIN,L_LMAX,L_MASK,L_DELTA=20,L_N=40 };
struct Maschera { int w=0,h=0; std::vector<uint8_t> d; };
struct Livello { int w=0,h=0; std::vector<uint16_t> d; };      // rgb intercalato, codifica radice
struct Foto {
  int w=0,h=0,resa=1; bool raw=false; float cam2p3[9]; float xyz2cam[9]; float kelvin0=5500,tinta0=0; float sigmaL=0,sigmaC=0;
  std::string info; std::vector<Livello> mip; std::vector<Maschera> masch; std::mutex mx;
  struct Toppa{int x,y,w,h;std::vector<uint16_t> d;}; std::vector<Toppa> toppe;
};
std::shared_ptr<Foto> apriRaw(const uint8_t*buf,size_t n,int resa,std::string&err);
std::shared_ptr<Foto> apriPixel(const uint8_t*rgba,int w,int h,int stride,int spazio);          // JPEG e simili
std::shared_ptr<Foto> apriTiff(const uint8_t*buf,size_t n,std::string&err);
bool miniatura(const uint8_t*buf,size_t n,std::vector<uint8_t>&jpg,int&flip);
void misure(const Foto&f,const float*P,int&w,int&h);
// disegna il riquadro x,y,w,h della foto finita ridotta di "scala"; out8 RGBA oppure out16 RGB
void rendi(Foto&f,const float*P,const float*L,int nL,double scala,int x,int y,int w,int h,uint8_t*out8,int stride,uint16_t*out16,int mostraMasch=-1);
bool scriviTiff(Foto&f,const float*P,const float*L,int nL,double scala,int fd);
void contagocce(Foto&f,const float*P,float u,float v,float&k,float&t);                   // u,v 0..1 sulla foto finita
void coloreIn(Foto&f,const float*P,float u,float v,float*lch);
void autom(Foto&f,const float*P,float*out);
void versoSorgente(const Foto&f,const float*P,float u,float v,float&su,float&sv);
bool cerotto(Foto&f,float su,float sv,float raggio); void togliCerotti(Foto&f,int quanti);
int nCerotti(const Foto&f);
std::vector<uint8_t> icc(int spazio);
}
