"""Rende difficile da ricostruire il programma per computer. Uso: proteggi.py proguard.jar programma.jar uscita.jar prove.jar uscita_prove.jar"""
import glob,os,subprocess,sys
pg,a,ao,b,bo=sys.argv[1:]; q=os.path.dirname(os.path.abspath(__file__)); jl=glob.glob(os.path.join(os.environ['JAVA_HOME'],'jmods','*.jmod')); assert jl
open('protezione_tutta.pro','w',encoding='utf-8').write(open(os.path.join(q,'protezione.pro'),encoding='utf-8').read()+'\n-injars "%s"\n-outjars "%s"\n-injars "%s"\n-outjars "%s"\n'%(a,ao,b,bo)+''.join('-libraryjars "%s"(!**.jar;!module-info.class)\n'%x for x in jl)+'-keep class it.pepperaw.ProvaPC { public static void main(java.lang.String[]); }\n')
sys.exit(subprocess.call([os.path.join(os.environ['JAVA_HOME'],'bin','java'),'-Xmx2g','-jar',pg,'@protezione_tutta.pro']))
