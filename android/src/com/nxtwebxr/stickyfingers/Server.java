package com.nxtwebxr.stickyfingers;
import android.app.*; import android.content.Intent; import android.content.res.AssetManager; import android.os.IBinder;
import java.io.*; import java.net.*; import java.util.*; import java.util.concurrent.*;
/** Tiny HTTP server for the bundled game (assets/www) on localhost. localhost is a secure context, so WebXR works offline. */
public class Server extends Service {
  public static final int PORT = 8317; // fixed: same origin every launch, so localStorage (trail cam photos) survives
  private static final CountDownLatch READY = new CountDownLatch(1);
  private static final Map<String,String> MIME = new HashMap<>();
  static { String[] m = {"html","text/html; charset=utf-8","js","text/javascript","mjs","text/javascript","css","text/css","json","application/json",
    "png","image/png","jpg","image/jpeg","webp","image/webp","svg","image/svg+xml","glb","model/gltf-binary","gltf","model/gltf+json",
    "woff2","font/woff2","mp3","audio/mpeg","ogg","audio/ogg","wav","audio/wav","m4a","audio/mp4","mp4","video/mp4","webm","video/webm","wasm","application/wasm","ktx2","image/ktx2"};
    for (int i = 0; i < m.length; i += 2) MIME.put(m[i], m[i+1]); }
  private ServerSocket ss; private final ExecutorService pool = Executors.newFixedThreadPool(8);
  public static void awaitReady(long ms) { try { READY.await(ms, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) {} }
  @Override public IBinder onBind(Intent i) { return null; }
  @Override public int onStartCommand(Intent i, int f, int id) {
    if (ss == null) {
      NotificationManager nm = getSystemService(NotificationManager.class);
      nm.createNotificationChannel(new NotificationChannel("sf", "Sticky Fingers", NotificationManager.IMPORTANCE_MIN));
      startForeground(1, new Notification.Builder(this, "sf").setContentTitle("Sticky Fingers is running").setSmallIcon(android.R.drawable.ic_media_play).build());
      new Thread(this::loop, "sf-server").start();
    } else READY.countDown();
    return START_STICKY;
  }
  private void loop() {
    try { ss = new ServerSocket(PORT, 50, InetAddress.getByName("127.0.0.1")); } catch (IOException e) { READY.countDown(); return; } // port taken = already running
    READY.countDown();
    while (!ss.isClosed()) try { Socket s = ss.accept(); pool.execute(() -> serve(s)); } catch (IOException ignored) {}
  }
  private void serve(Socket s) {
    try (Socket c = s; InputStream in = new BufferedInputStream(c.getInputStream()); OutputStream out = new BufferedOutputStream(c.getOutputStream())) {
      String line = readLine(in); if (line == null) return; String[] p = line.split(" "); if (p.length < 2) return;
      long rs = -1, re = -1; String h;
      while ((h = readLine(in)) != null && !h.isEmpty()) { String l = h.toLowerCase(Locale.ROOT);
        if (l.startsWith("range: bytes=")) { String[] r = l.substring(13).trim().split("-", 2);
          try { rs = Long.parseLong(r[0]); re = r.length > 1 && !r[1].isEmpty() ? Long.parseLong(r[1]) : -1; } catch (NumberFormatException e) { rs = -1; } } }
      String path = URLDecoder.decode(p[1].split("[?#]")[0], "UTF-8");
      if (path.contains("..")) { status(out, "403 Forbidden"); return; }
      if (path.endsWith("/")) path += "index.html";
      AssetManager am = getAssets(); byte[] body;
      try (InputStream a = am.open("www" + path)) { body = readAll(a); }
      catch (IOException e) { try (InputStream a = am.open("www" + path + "/index.html")) { body = readAll(a); path += "/index.html"; } catch (IOException e2) { status(out, "404 Not Found"); return; } }
      String ext = path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
      String type = MIME.getOrDefault(ext, "application/octet-stream"); boolean head = "HEAD".equals(p[0]);
      int from = 0, to = body.length - 1; String st = "200 OK";
      if (rs >= 0 && rs < body.length) { from = (int) rs; to = re >= 0 ? (int) Math.min(re, body.length - 1) : body.length - 1; st = "206 Partial Content"; }
      StringBuilder hd = new StringBuilder("HTTP/1.1 ").append(st).append("\r\nContent-Type: ").append(type)
        .append("\r\nContent-Length: ").append(to - from + 1).append("\r\nAccept-Ranges: bytes\r\nCache-Control: no-cache\r\nConnection: close\r\n");
      if (st.startsWith("206")) hd.append("Content-Range: bytes ").append(from).append('-').append(to).append('/').append(body.length).append("\r\n");
      out.write(hd.append("\r\n").toString().getBytes("UTF-8")); if (!head) out.write(body, from, to - from + 1); out.flush();
    } catch (IOException ignored) {}
  }
  private static void status(OutputStream o, String st) throws IOException { o.write(("HTTP/1.1 " + st + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); o.flush(); }
  private static String readLine(InputStream in) throws IOException { StringBuilder b = new StringBuilder(); int c;
    while ((c = in.read()) != -1) { if (c == '\n') break; if (c != '\r') b.append((char) c); } return c == -1 && b.length() == 0 ? null : b.toString(); }
  private static byte[] readAll(InputStream a) throws IOException { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[65536]; int n; while ((n = a.read(buf)) > 0) b.write(buf, 0, n); return b.toByteArray(); }
}
