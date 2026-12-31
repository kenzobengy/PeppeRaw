package android.content;
import java.awt.Toolkit; import java.awt.datatransfer.*;
public class ClipboardManager { public void setPrimaryClip(ClipData d){ Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(""+d.getItemAt(0).getText()),null); } public ClipData getPrimaryClip(){ try{ return ClipData.newPlainText("",(String)Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor)); }catch(Exception e){ return null; } } }
