package kitty.health;
public class Main extends android.app.Activity {
 public void onCreate(android.os.Bundle state){
  super.onCreate(state);
  android.widget.TextView v=new android.widget.TextView(this);
  v.setText("小猫健康档案"); v.setGravity(17); setContentView(v);
 }
}
