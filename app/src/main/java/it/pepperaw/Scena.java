package it.pepperaw;

import java.util.Arrays;

/** Che cosa c'è nell'inquadratura, a grandi linee: serve solo a consigliare uno stile. Le voci sono le mille categorie di ImageNet, raccolte in pochi gruppi. */
final class Scena {
    private Scena(){}
    static final String[] NOMI={"animale","cibo","natura","fiori","strada","edificio","casa","palco","oggetto"};
    private static final int[] CIBO={415,440,441,504,505,509,532,572,762,809,907,909,987},NATURA={449,460,472,484,536,970,972,973,974,975,976,977,978,979,980},FIORI={580,738,883,984,985,986,989},
        STRADA={407,436,444,466,468,475,479,511,547,555,565,569,571,573,575,603,609,612,627,637,640,654,656,661,665,670,671,675,703,704,705,717,733,734,751,757,779,817,820,821,829,839,864,867,870,874,880,888,919,920},
        EDIFICIO={425,437,442,483,497,500,538,562,660,663,668,682,698,708,716,743,825,832,853,858,873,900,915},CASA={421,423,431,435,453,492,493,495,516,520,526,527,534,548,553,556,559,564,579,598,619,624,648,651,721,750,753,760,765,789,794,799,811,827,831,846,851,854,857,859,861,876,881,894,896,897,904,905};
    private static final byte[] DI=new byte[1000]; static { Arrays.fill(DI,(byte)8); Arrays.fill(DI,0,398,(byte)0); Arrays.fill(DI,923,970,(byte)1); int[][] g={null,CIBO,NATURA,FIORI,STRADA,EDIFICIO,CASA,{819}}; for(int k=1;k<g.length;k++) for(int i:g[k]) DI[i]=(byte)k; DI[958]=2; }
    /** Il gruppo più probabile, o una scritta vuota quando non c'è niente di abbastanza chiaro. */
    static String gruppo(float[] p){ if(p==null) return ""; float[] s=new float[NOMI.length]; for(int i=0;i<1000;i++) s[DI[i]]+=p[i]; int b=0; for(int i=1;i<s.length;i++) if(s[i]>s[b]) b=i; return s[b]<(b==8?.6f:.45f)?"":NOMI[b]; }
}
