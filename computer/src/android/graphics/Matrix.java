package android.graphics;
import java.awt.geom.AffineTransform;
public class Matrix { public final AffineTransform t=new AffineTransform(); public void reset(){ t.setToIdentity(); } public void postRotate(float g){ t.preConcatenate(AffineTransform.getRotateInstance(Math.toRadians(g))); } public void setScale(float x,float y){ t.setToScale(x,y); } public void postScale(float x,float y){ t.preConcatenate(AffineTransform.getScaleInstance(x,y)); }
    /** Con tre punti. */
    public boolean setPolyToPoly(float[] a,int i,float[] b,int j,int n){ AffineTransform p=tre(a,i),q=tre(b,j); try{ p.invert(); }catch(java.awt.geom.NoninvertibleTransformException e){ return false; } q.concatenate(p); t.setTransform(q); return true; }
    private static AffineTransform tre(float[] a,int i){ return new AffineTransform(a[i+2]-a[i],a[i+3]-a[i+1],a[i+4]-a[i],a[i+5]-a[i+1],a[i],a[i+1]); } }
