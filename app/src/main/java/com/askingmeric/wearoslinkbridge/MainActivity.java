package com.askingmeric.wearoslinkbridge;

import android.app.Activity;
import android.content.*;
import android.os.*;
import android.graphics.Typeface;
import android.view.View;
import android.widget.*;

public final class MainActivity extends Activity {
    private EditText host,port;
    private Spinner role,mode;
    private TextView state;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){@Override public void run(){android.content.SharedPreferences p=getSharedPreferences("state",0);state.setText(p.getString("status","Stopped")+"\nWatch → target: "+p.getInt("sent",0)+"    Target → watch: "+p.getInt("returned",0));handler.postDelayed(this,1000);}};
    @Override public void onCreate(Bundle saved){super.onCreate(saved);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1);
        LinearLayout root=BridgeUi.screen(this);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=BridgeUi.column(this);body.setPadding(dp(20),dp(20),dp(20),dp(24));
        scroll.addView(body,new ScrollView.LayoutParams(-1,-2));

        LinearLayout header=new LinearLayout(this);header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        ImageView mark=new ImageView(this);mark.setImageResource(R.mipmap.ic_launcher);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconLayout=new LinearLayout.LayoutParams(dp(52),dp(52));iconLayout.setMarginEnd(dp(12));header.addView(mark,iconLayout);
        LinearLayout identity=BridgeUi.column(this);
        TextView title=BridgeUi.text(this,"Wear OS Link Bridge",26,R.color.on_surface);title.setTypeface(null,Typeface.BOLD);title.setAccessibilityHeading(true);identity.addView(title);
        identity.addView(BridgeUi.text(this,"WhatsApp linking for your watch",14,R.color.muted));
        header.addView(identity,new LinearLayout.LayoutParams(0,-2,1));body.addView(header);
        TextView introduction=text("Link your watch through another Android device. Both devices must be yours; WhatsApp still asks for normal linking approval.",14);
        introduction.setPadding(dp(4),dp(16),dp(4),0);body.addView(introduction);

        LinearLayout session=BridgeUi.section(body,"Bridge session");
        state=BridgeUi.text(this,"Stopped",16,R.color.on_surface);state.setTextIsSelectable(true);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);session.addView(state);
        session.addView(text("Pairing only. Ordinary messages do not pass through this bridge.",13));

        LinearLayout setup=BridgeUi.section(body,"Device setup");
        role=BridgeUi.selector(this,new String[]{"Source · phone paired with watch","Target · phone or emulator"});addControl(setup,"Device role",role);
        mode=BridgeUi.selector(this,new String[]{"Root helper · no target Vector required","Vector · requires target module setup"});addControl(setup,"Target bridge method",mode);
        setup.addView(text("Source: enable this module for microG Services in Vector. Root helper is the default on target; prefer Vector there when already installed.",14));
        setup.addView(text("Root target: classic ADB-over-TCP, root, xz or Magisk BusyBox, and WhatsApp open. Vector target: install this APK, scope Services + WhatsApp, then start Target mode.",14));
        setup.addView(text("Both target methods need the Wear OS companion app installed and opened. Keep the watch paired to the source.",14));

        android.content.SharedPreferences prefs=getPreferences(0);
        prefs.edit().remove("token").apply();
        LinearLayout connection=BridgeUi.section(body,"Target connection");
        host=edit(prefs.getString("host",""),"Target address, e.g. 192.168.1.100");host.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);addControl(connection,"Target ADB host / IP",host);
        port=edit(prefs.getString("port","5555"),"5555");port.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);addControl(connection,"Target ADB TCP port",port);
        connection.addView(text("Use a classic ADB TCP endpoint on a trusted network. Approve this app's own key on the target. Wireless-debugging pairing-code ports are not supported.",13));

        connection.addView(text("Vector authentication is provisioned automatically through authorized ADB. Start Target / Vector on the target first; no token copying is needed.",13));

        LinearLayout actions=BridgeUi.section(body,"Session controls");
        Button start=BridgeUi.button(actions,"Start bridge",true);start.setOnClickListener(v->startBridge());
        Button stop=BridgeUi.button(actions,"Stop and disconnect",false);stop.setOnClickListener(v->{stopService(new Intent(this,BridgeService.class));state.setText("Stopped");});
        actions.addView(text("Inactive until started. Closing the screen keeps a visible foreground session running. Stop disconnects the ADB session and target helper.",13));
        body.addView(text("No payload capture, account keys, message contents or persistent auto-start.",13));
    }
    private void startBridge(){try{
        boolean source=role.getSelectedItemPosition()==0;String method=mode.getSelectedItemPosition()==0?"root":"vector";
        if(!source&&!method.equals("vector"))throw new IllegalArgumentException("Target app mode is only needed for Vector. Start Root helper from the source device instead.");
        String targetHost=source?Policy.host(host.getText().toString()):"127.0.0.1";int targetPort=source?Policy.port(port.getText().toString()):5555;
        getPreferences(0).edit().putString("host",host.getText().toString()).putString("port",port.getText().toString()).apply();
        Intent intent=new Intent(this,BridgeService.class).setAction("start").putExtra("role",source?"source":"target").putExtra("mode",method).putExtra("host",targetHost).putExtra("port",targetPort);
        startForegroundService(intent);
    }catch(IllegalArgumentException error){new android.app.AlertDialog.Builder(this).setTitle("Check bridge settings").setMessage(error.getMessage()).setPositiveButton("OK",null).show();}}
    private void addControl(LinearLayout parent,String value,View control){
        TextView label=BridgeUi.text(this,value,16,R.color.on_surface);label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));label.setPadding(0,dp(12),0,dp(4));
        int id=View.generateViewId();control.setId(id);label.setLabelFor(id);control.setMinimumHeight(dp(48));
        parent.addView(label,new LinearLayout.LayoutParams(-1,-2));parent.addView(control,new LinearLayout.LayoutParams(-1,-2));
    }
    private TextView text(String value,int sp){return BridgeUi.text(this,value,sp,R.color.muted);}
    private EditText edit(String value,String hint){EditText e=new EditText(this);e.setText(value);e.setHint(hint);e.setTextColor(getColor(R.color.on_surface));e.setHintTextColor(getColor(R.color.muted));e.setSingleLine(true);e.setTextSize(16);e.setMinimumHeight(dp(48));e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);return e;}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override protected void onResume(){super.onResume();handler.post(refresh);}
    @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
