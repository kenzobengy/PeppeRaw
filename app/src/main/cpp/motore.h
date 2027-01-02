// PeppeRaw - motore di sviluppo. Codice portabile: lo stesso gira su Android, Mac e Windows.
#pragma once
#include <cstdint>
#include <string>
#include <vector>
#include <memory>
#include <array>
#include <mutex>
#include <atomic>
#include <thread>
#include <stdexcept>
namespace peppe {
// Indici dei parametri (gli stessi di Par.java)
enum { ESP=0,CON,LUM,SAT,ALTE,OMBRE,BIANCO,NERO,CHI,CHI_MET,STR,KELVIN,TINTA,FOSCHIA,VIGN,NIT,NIT_RAG,NIT_SOG,
       RUM_L,RUM_DET,RUM_C,GRANA,GRANA_DIM,PROT_PELLE,PELLE,PELLE_TRAMA,BN,BN_R, HSL=33, RUOTE=57,
       INC_H=68,INC_UH,INC_US,INC_UL,INC_DH,INC_DS,INC_DL,INC_ON, LIV_LO=76,LIV_G,LIV_HI,LIV_OLO,LIV_OHI,
       DIST=81,CA_R,CA_B,CAD_LUCE, ROT90=85,FLIP,ANGOLO,CROP, SPAZIO=92,ALONI=93,INC_S=94,
       STILE=95,        // stile colore: 0 Naturale 4 Lineare 10 Standard 11 Ritratto 12 Paesaggio 13 Vivace 14 Neutro 15 Piatto 21-26 Pellicole 30-33 bianco e nero (senza filtro, giallo, rosso, verde)
       OTT_ON=96,       // correzione dell'obiettivo accesa
       CURVE=100, NCUR=33,
       // fino a 4 visi, ognuno con i suoi valori
       VIS=265,VN=36,NVISI=4, R_BORSE=0,R_OMBRA,R_MACCHIE,R_UNIF,R_TRAMA,R_CONT,R_IR_S,R_IR_D,R_SC_S,R_SC_D,R_DENTI,R_FORZA,
       O_GR_S=12,O_AL_S,O_LA_S,O_IN_S,O_GR_D,O_AL_D,O_LA_D,O_IN_D,O_DIST,N_AL,N_LA,B_SORR,B_LA,B_AL,B_SUP,B_INF,V_FRONTE,V_MENTO,V_MAND,V_LA,V_AL,R_IC_S,R_IC_D, // R_IC: colore dell'iride
       FLU_FORZA=409, SF=410, S_TIPO=0,S_DIST,S_GRAND,S_X,S_Y,S_SFOC,S_TINTA,S_TSAT,S_LUM,S_CON,S_CAL,S_SAT,S_GRANA,S_AVV,S_FUS,S_OMBRA,S_CHIAZZE,S_BORDO,S_MORB,S_SPEC,S_ALONE,S_RIVEL,S_NOPIA,
       // luci sullo sfondo: stanno davanti, illuminano solo dietro e la persona fa ombra (misure in metri dal viso)
       LUCI=434,LUN=12,NLUCI=4, U_ON=0,U_X,U_Y,U_SX,U_SY,U_SZ,U_TINTA,U_SAT,U_FORZA,U_AMP,U_BORDO,U_OMBRA,
       // luci sul soggetto: si sommano a tutto e arrivano anche dietro
       LSOG=482,GUN=10,NSOG=3, G_ON=0,G_SX,G_SY,G_SZ,G_TINTA,G_SAT,G_FORZA,G_MORB,G_OMBRA,G_FONTE, // G_FONTE: larghezza della fonte in metri; 0 = vale la morbidezza
      
       // luci da dietro (finestra): contorni, capelli accesi, davanti in ombra, velo
       LDIE=512,DUN=12,NDIE=2, D_ON=0,D_X,D_Y,D_TINTA,D_SAT,D_FORZA,D_LARG,D_SIL,D_VELO,D_FIN,D_GRAND,D_RIFL, 
       // editor colore avanzato: fino a 4 colori scelti a mano
       COL4=536,CN=10,NCOL=4, C_ON=0,C_H,C_AMP,C_SFU,C_DT,C_DS,C_DL,
       PROF=576,        // profilo colore: 0 Standard 1 Ritratto 2 Paesaggio 3 Neutro 4 Lineare 5 Nikon Standard 6 7 8 realme ISO bassi, medi, alti 9 automatico della macchina 10 realme luce calda 11 12 D750 e X-T10 automatico e da interno 13-19 gli stessi provati su un'altra macchina
       S_ILL=577,S_ISIL,// luce dello sfondo sul soggetto e silhouette, 0..100
       MOSTRA_COL=579,  // solo a schermo: 1..4 mostra la selezione, il resto in grigio
       // silhouette: la stanza va al buio e resta una luce dietro
       SIL=580, Z_ON=0,Z_X,Z_Y,Z_FORZA,Z_ALONE,Z_DISCO,Z_BORDO,Z_FUMO,Z_RIFL,Z_RIEMP,Z_BUIOS,Z_BUIOF,Z_TINTA,Z_SAT,Z_SOLE,Z_FONTE,Z_MACC,Z_VELO,Z_VERA, LISCIA=599, // liscia: toglie le pieghe del telo
        // raggi, grandezza della fonte (dura 0 .. morbida 100), macchie e velo sull'obiettivo
       Z_FASCI=20, // fasci di luce nel fumo, con le ombre del corpo (indice 600)
       Z_FUMOD=21, // quanto fumo c'e' anche davanti alla persona: 0 solo dietro (601)
       GF=602,GFN=3, // fascio delle luci sul soggetto: larghezza in gradi (120 = aperto), dove punta rispetto al viso in metri (destra, su)
       // Finitura: per ogni passaggio acceso e quantita'; poi le zone di luce, D&B, la mappa sfumata, e una curva di 17 punti per zona
       FIN=620,FPASSI=13, F_FOCUS=0,F_FALSO,F_MOLT,F_CANALI,F_RUMORE,F_LUCE,F_FREQ,F_DB,F_RITOCCO,F_LAB,F_OMBLUCI,F_AB,F_MAPPA,
       F_ZONE=646, F_DBL=655,F_DBO,F_DBV,F_DBLATO, F_MPELLE=659,F_COL=660, F_MOSTRA=669, F_CUR=670, F_ABA=823,F_ABB=824,
       IRR=825,IRR_SEME=826,IRR_TEMPO=827, // fumo e luce irregolari: quanto, quale, e quanto e' passato dallo scatto prima
       NPAR=830 }; // D_FIN: 0 libera 1 finestra 2 occhio di bue
enum { L_TIPO=0,L_INV,L_OPAC,L_X0,L_Y0,L_X1,L_Y1,L_SFUMA,L_LMIN,L_LMAX,L_MASK,L_CALDO,L_VERDE,L_COMB,L_CON,L_COPRE=17,L_TINTA=18,L_UNIF=19,L_P=20,L_N=20+NPAR };
// tipi: 1 sfumatura 2 cerchio 3 pennello 4 tono 5 intero 6 automatica 9 colore 10 oggetto (7 cerotto e 8 timbro lavorano sulla sorgente)
enum { M_SOGG=0,M_SFONDO,M_VISO,M_PELLE,M_CORPO,M_CAPELLI,M_VESTITI,M_IRIDI,M_SCLERE,M_LABBRA,M_SOPRAC,M_CIELO };
struct Maschera { int w=0,h=0; std::vector<uint8_t> d; };
struct Livello { int w=0,h=0; std::vector<uint16_t> d; };      // rgb intercalato, codifica radice
struct Blob { const void*p=nullptr; size_t n=0; };
struct Volto { float x[470],y[470],z[470],ri[2],lato=0,sicuro=0; };        // punti 0..1 sulla foto originale
struct Persona { int w=0,h=0; std::vector<uint8_t> d; double area=0; std::vector<Volto> visi; };
struct Campo { int w=0,h=0; std::vector<float> d; };                // spostamenti di Fluidifica, in unita' del lato lungo
struct Scontorno { int w=0,h=0; std::vector<uint8_t> a; int bw=0,bh=0; std::vector<float> B,F; };
struct Tela { int w=0,h=0; std::vector<float> d; };
/** Correzione dell'obiettivo: undici nodi dal centro all'angolo. */
struct Lente { bool c=false; float d[11],r[11],b[11],v[11],vr[11],vb[11],sc=1; std::string nome; };
struct Foto {
  Lente lente; float luce=0; // luce: stop in piu' che la macchina dava per scontati (Fuji ad alti ISO)
  int w=0,h=0,resa=1,ai=0; bool raw=false; float cam2p3[9]; float xyz2cam[9]; float kelvin0=5500,tinta0=0; float sigmaL=0,sigmaC=0;
  std::string info; std::vector<Livello> mip; std::vector<Maschera> masch; std::mutex mx;
  struct Toppa{int x,y,w,h;std::vector<uint16_t> d;}; std::vector<Toppa> toppe; int giroToppe=0; struct Fatta{unsigned long long chiave;Toppa t;}; std::vector<Fatta> fatte; std::shared_ptr<Persona> persTutta;
  float focale=0,diaframma=0,sensore=36;                              // mm; sensore = lato lungo
  std::shared_ptr<Persona> pers; std::shared_ptr<Scontorno> scont; std::shared_ptr<Campo> pennello,forma; std::vector<float> chiaveForma;
  std::vector<uint8_t> blocca; int blw=0,blh=0; std::shared_ptr<Livello> sfondo; Maschera prot,ritSc;   // ritSc: 0 togli, 128 niente, 255 tieni
  struct RitMap{std::vector<float> k;int w=0,h=0;float x0=0,y0=0,dx=0,dy=0;std::vector<float> d;float iri[3]={0,0,0};}; std::vector<std::shared_ptr<RitMap>> ritm;
  struct RitBase{std::vector<float> k;int w=0,h=0,X=0,Y=0;double s=1;std::vector<float> E[3],pel,occ,ne,tot,T[3],B0[3],B1[3],B2[3],oc[2];float mk=-1,iri[3]={0,0,0},ra[2]={1,1};}; std::vector<std::shared_ptr<RitBase>> ritb; // la parte del ritocco che non dipende dai cursori del viso
  std::vector<float> chiaveTela; std::shared_ptr<Tela> tela,contro,parete,volume; const void*volDa=nullptr; std::vector<float> chiaveLuce,chiaveVol;
  struct Fin{int w=0,h=0;std::vector<float> d;const void*di=nullptr,*sc=nullptr;bool pelle=false;}; std::shared_ptr<Fin> fin; Maschera finPen[8]; struct Segno{float r,m,dx,dy;std::vector<float> xy;}; std::shared_ptr<std::vector<Segno>> segni; // pelle, dove cade la luce, pennelli della Finitura
};
std::shared_ptr<Foto> apriRaw(const uint8_t*buf,size_t n,int resa,std::string&err,const uint8_t*rum=nullptr,size_t nr=0,int64_t orma=0,int ai=0);
// riduzione del rumore con la rete: scrive in fd i punti del sensore ripuliti
bool riduciRumore(const uint8_t*buf,size_t n,const Blob&rete,const Blob&retex,int fili,int64_t orma,int fd,std::string&err); extern std::atomic<int> rumFatto,rumTot; extern std::atomic<bool> rumStop;
std::shared_ptr<void> apriRumore(const Blob&rete,std::string&err); bool giraRumore(void*r,float*x,float cond);
std::shared_ptr<Foto> apriPixel(const uint8_t*rgba,int w,int h,int stride,int spazio);          // JPEG e simili
std::shared_ptr<Foto> apriTiff(const uint8_t*buf,size_t n,std::string&err);
// anteprima di lavoro: stessa foto, meno punti; w e h restano quelli dell'originale
bool piena(const Foto&f); std::shared_ptr<Foto> anteprima(const Foto&f,int lato); void completa(Foto&f,Foto&intera);
bool scriviAnteprima(const Foto&f,int lato,int64_t orma,int fd); std::shared_ptr<Foto> leggiAnteprima(const uint8_t*b,size_t n,int lato,int64_t orma);
bool miniatura(const uint8_t*buf,size_t n,std::vector<uint8_t>&jpg,int&flip);
void mappa(const Foto&f,const float*P,double x0,double y0,double x1,double y1,int nx,int ny,float*o);
void misure(const Foto&f,const float*P,int&w,int&h);
// disegna il riquadro x,y,w,h della foto finita ridotta di "scala"; out8 RGBA oppure out16 RGB
void rendi(Foto&f,const float*P,const float*L,int nL,double scala,int x,int y,int w,int h,uint8_t*out8,int stride,uint16_t*out16,int mostraMasch=-1);
bool scriviTiff(Foto&f,const float*P,const float*L,int nL,double scala,int fd);
void contagocce(Foto&f,const float*P,float u,float v,float&k,float&t);                   // u,v 0..1 sulla foto finita
void coloreIn(Foto&f,const float*P,float u,float v,float*lch);
void autom(Foto&f,const float*P,float*out);
void versoSorgente(const Foto&f,const float*P,float u,float v,float&su,float&sv);
void versoPiano(const Foto&f,const float*P,float u,float v,float&su,float&sv);   // senza Fluidifica
bool cerotto(Foto&f,float su,float sv,float raggio); void togliCerotti(Foto&f,int quanti);
int nCerotti(const Foto&f);
std::vector<uint8_t> icc(int spazio);
void neutri(float*P);                                               // tutti i parametri a riposo
/** Una rete qualunque, tenuta aperta sotto il suo nome: entra un blocco di numeri, escono tutti i risultati. */
bool reteLibera(const std::string&chi,const Blob&rete,std::vector<float>&x,const std::vector<int64_t>&d,int fili,std::vector<std::vector<float>>&fuori,std::string&err);void scordaRete(const std::string&chi);
bool ricostruisci(const Blob&rete,int N,const uint8_t*in,const uint8_t*via,std::vector<uint8_t>&out,std::string&err);
bool togli(Foto&f,const Blob&rete,int w,int h,const uint8_t*masc,int variante,float opac,std::string&err); // persona o oggetto via, lo sfondo si ricostruisce
bool scena(const Blob&rete,const uint32_t*q,int w,int h,float*fuori,std::string&err);
bool analizza(Foto&f,const Blob&persona,const Blob&trova,const Blob&viso,const Blob&iride,int lato,std::string&err);
void impostaPersona(Foto&f,std::shared_ptr<Persona> p);
bool maschAuto(Foto&f,int tipo,int viso,int&w,int&h,std::vector<uint8_t>&o);
// correzione: modo 0 cerotto, 1 timbro. xy sulla foto originale; dx,dy (lato lungo=1) si calcolano se auto
// i ritocchi sul Dettaglio della Separazione frequenze: per ognuno raggio, morbidezza, quanti punti, punti
void segniFin(Foto&f,const float*v,int n);
bool correggi(Foto&f,int modo,const float*xy,int n,float raggio,float morbido,float opac,bool trova,float&dx,float&dy);
// Fluidifica: 0 sposta 1 stringi 2 gonfia 3 ripristina 4 blocca 5 sblocca 6 blocca lo sfondo 7 sblocca tutto
void fluido(Foto&f,int modo,const float*xy,int n,float raggio,float forza); void fluidoZone(Foto&f,const float*z,int n); void azzeraFluido(Foto&f); void bloccaSfondo(Foto&f,bool si); void bloccaZona(Foto&f,int w,int h,const uint8_t*d,bool si);
bool selezione(Foto&f,int w,int h,const uint8_t*prendiLascia,int lato,int&W,int&H,std::vector<uint8_t>&o,bool senzaPersona=false); // oggetto da due tratti
void scontorna(Foto&f); void salvaScontorno(const Foto&f,std::vector<uint8_t>&o); bool leggiScontorno(Foto&f,const uint8_t*b,size_t n); void mettiMurale(int n,const uint8_t*rgba,int w,int h,int stride); bool haMurale(int n);
void ritoccaScontorno(Foto&f,int w,int h,const uint8_t*d);
void mettiSfondo(Foto&f,const uint8_t*rgba,int w,int h,int stride,int spazio);
bool trovaLuce(Foto&f,const float*P,float*o); void armonizza(Foto&f,const float*P,float*o); void biancoAuto(Foto&f,float&K,float&t); void autoDettaglio(const Foto&f,const float*P,float*o);
void salvaPersona(const Foto&f,std::vector<uint8_t>&o); bool leggiPersona(Foto&f,const uint8_t*p,size_t n);
}
