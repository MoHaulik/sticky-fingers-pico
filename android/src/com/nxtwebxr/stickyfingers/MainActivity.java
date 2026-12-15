package com.nxtwebxr.stickyfingers;
import android.app.Activity; import android.content.Intent; import android.net.Uri; import android.os.Bundle;
/** Starts the offline game server, then hands off to the headset's Chromium browser (WebXR + hand tracking). */
public class MainActivity extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    startService(new Intent(this, Server.class));
    Server.awaitReady(3000);
    Intent v = new Intent(Intent.ACTION_VIEW, Uri.parse("http://localhost:" + Server.PORT + "/?app=pico"));
    v.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    try { startActivity(v); } catch (Exception e) { android.widget.Toast.makeText(this, "No browser found", 1).show(); }
    finish();
  }
}
