package kitty.health;

import android.accessibilityservice.AccessibilityService;
import android.graphics.PixelFormat;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.content.SharedPreferences;

public final class Light extends AccessibilityService {
    private static java.lang.ref.WeakReference<Light> current=new java.lang.ref.WeakReference<>(null);
    private View dot;
    static boolean connected(){return current.get()!=null;}
    static void refresh(){Light l=current.get();if(l!=null)l.drawDot();}
    public void onServiceConnected(){current=new java.lang.ref.WeakReference<>(this);drawDot();}
    public void onAccessibilityEvent(AccessibilityEvent ignored){}
    public void onInterrupt(){}
    public void onDestroy(){remove();current.clear();super.onDestroy();}
    private void remove(){
        if(dot!=null){
            try{getSystemService(WindowManager.class).removeViewImmediate(dot);}
            catch(IllegalArgumentException ignored){}
            dot=null;
        }
    }
    private void drawDot(){
        remove();
        SharedPreferences prefs=getSharedPreferences("light",MODE_PRIVATE);
        if(!Bridge.running||!prefs.getBoolean("enabled",false))return;
        int px=prefs.getInt("size",5);
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(px,px,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
        p.gravity=Gravity.CENTER_VERTICAL|(prefs.getBoolean("left",false)?Gravity.START:Gravity.END);
        p.alpha=prefs.getBoolean("dim",false)?0.5f:1f;
        dot=new View(this);
        dot.setBackgroundColor(prefs.getBoolean("gold",false)?0xffffad32:0xff1bd7a3);
        dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        try{getSystemService(WindowManager.class).addView(dot,p);}
        catch(RuntimeException denied){dot=null;}
    }
}
