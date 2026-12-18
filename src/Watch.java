package local.dealwatch;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.net.Uri;
import android.util.Log;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

public class Watch extends JobService {

  static final Pattern script =
      Pattern.compile("self\\.__next_f\\.push\\((.*?)\\)</script>", Pattern.DOTALL);
  static final Set<String> hosts =
      new HashSet<>(
          Arrays.asList(
              "amazon.in",
              "www.amazon.in",
              "www.zepto.com",
              "zepto.com",
              "www.bigbasket.com",
              "blinkit.com",
              "www.dmart.in",
              "instamart.in",
              "www.swiggy.com",
              "www.flipkart.com",
              "www.jiomart.com"));

  static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("data", 0);
  }

  static void schedule(Context c, boolean once) {
    JobInfo.Builder b =
        new JobInfo.Builder(once ? 2 : 1, new ComponentName(c, Watch.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
    if (once) b.setOverrideDeadline(1000);
    else b.setPersisted(true).setPeriodic(900000);
    c.getSystemService(JobScheduler.class).schedule(b.build());
  }

  static JSONArray readPage(String city, String category) throws Exception {
    HttpURLConnection h =
        (HttpURLConnection)
            new URL("https://dotbuy.app/" + city + "/" + category + "/").openConnection();
    h.setConnectTimeout(10000);
    h.setReadTimeout(12000);
    try (InputStream in = h.getInputStream()) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) != -1) {
        out.write(buf, 0, n);
        if (out.size() > 4000000) throw new IOException("Size limit");
      }
      Matcher m = script.matcher(out.toString("UTF-8"));
      StringBuilder data = new StringBuilder();
      while (m.find()) {
        JSONArray a = new JSONArray(m.group(1));
        if (a.optInt(0) == 1) data.append(a.optString(1));
      }
      String key = "\"initialProducts\":";
      int start = data.indexOf(key);
      if (start < 0) throw new IOException("No listings");
      return (JSONArray) new JSONTokener(data.substring(start + key.length())).nextValue();
    } finally {
      h.disconnect();
    }
  }

  static boolean valid(String u) {
    Uri uri = Uri.parse(u);
    return "https".equals(uri.getScheme())
        && hosts.contains(uri.getEncodedAuthority())
        && !u.contains("\\");
  }

  static String money(double n) {
    return "₹" + (n == (long) n ? Long.toString((long) n) : Double.toString(n));
  }

  static String detail(JSONObject d) {
    return d.optString("name")
        + "  "
        + d.optString("quantity_variation")
        + "  ·  "
        + d.optString("platform");
  }

  final Map<Integer, Thread> workers = new HashMap<>();

  public boolean onStartJob(JobParameters job) {
    if (!workers.isEmpty()) return false;
    Thread worker =
        new Thread(
            () -> {
              try {
                scan();
              } catch (Exception e) {
                Log.e("DealWatch", "Scan", e);
              } finally {
                Thread current = Thread.currentThread();
                new android.os.Handler(getMainLooper())
                    .post(
                        () -> {
                          if (workers.remove(job.getJobId(), current)) jobFinished(job, false);
                        });
              }
            });
    workers.put(job.getJobId(), worker);
    worker.start();
    return true;
  }

  public boolean onStopJob(JobParameters job) {
    Thread worker = workers.remove(job.getJobId());
    if (worker != null) worker.interrupt();
    return true;
  }

  void scan() throws Exception {
    SharedPreferences p = prefs(this);
    String city = City.current(p), suffix = City.suffix(city);
    int cursor = p.getInt("cursor" + suffix, 0), checked = 0, ok = 0;
    long now = System.currentTimeMillis();
    Map<String, JSONObject> deals = new LinkedHashMap<>();
    JSONArray old = new JSONArray(p.getString("deals" + suffix, "[]"));
    for (int i = 0; i < old.length(); i++) {
      JSONObject d = old.getJSONObject(i);
      if (now - d.optLong("time") < 86400000) deals.put(d.getString("product_link"), d);
    }
    HashSet<String> fresh = new HashSet<>();
    for (int k = 0; k < 8; k++) {
      if (Thread.currentThread().isInterrupted() || !City.current(p).equals(city)) return;
      String cat = Categories.all[(cursor + k) % Categories.all.length];
      try {
        JSONArray products = readPage(city, cat);
        for (int i = 0; i < products.length(); i++) {
          JSONObject x = products.getJSONObject(i);
          JSONArray vs = x.optJSONArray("variations");
          if (vs == null) continue;
          for (int j = 0; j < vs.length(); j++) {
            JSONObject v = vs.getJSONObject(j);
            String u = v.optString("product_link");
            if (!valid(u)) continue;
            checked++;
            double price = v.optDouble("price", 0), mrp = v.optDouble("mrp", 0);
            JSONObject prev = deals.get(u);
            if (price <= 0
                || mrp <= 0
                || price * 100 > mrp * 30
                || mrp > price * 50
                || x.optDouble("priceAgeSeconds", 0) > 86400) {
              deals.remove(u);
              fresh.remove(u);
              continue;
            }
            if (prev == null || price < prev.optDouble("price")) fresh.add(u);
            JSONArray images = v.optJSONArray("image_links");
            if (images != null) v.put("photo", images.optString(0));
            String slug = x.optString("category_slug");
            v.put("category", Rules.group(slug) >= 0 ? slug : cat);
            v.remove("image_links");
            v.put("name", x.getString("name").replace("&amp;", "&"))
                .put("off", (int) Math.floor(100 - 100 * price / mrp + 1e-8))
                .put("time", now);
            Picks.observe(x, vs, v, prev);
            if (prev != null && Picks.suspect(prev) && !Picks.suspect(v)) fresh.add(u);
            deals.put(u, v);
          }
        }
        ok++;
      } catch (Exception e) {
        Log.w("DealWatch", cat + " " + e);
      }
      Thread.sleep(650);
    }
    ArrayList<JSONObject> list = new ArrayList<>(deals.values());
    list.sort((a, b) -> b.optInt("off") - a.optInt("off"));
    String status = ok + "/8 pages   ·   " + checked + " listings checked";
    Picks picks = new Picks(p);
    int flagged = 0, observed = 0;
    for (JSONObject d : list) {
      if (Picks.suspect(d)) flagged++;
      if (d.has("productId")) observed++;
    }
    List<JSONObject> ranked = picks.rank(list);
    Log.i(
        "DealWatch",
        status
            + " matches="
            + list.size()
            + " new="
            + fresh.size()
            + " observed="
            + observed
            + " flagged="
            + flagged
            + " ranked="
            + ranked.size());
    if (Thread.currentThread().isInterrupted() || !p.getBoolean("enabled", false)) return;
    p.edit()
        .putString("status" + suffix, status)
        .putLong("time" + suffix, now)
        .putInt("cursor" + suffix, ok == 0 ? cursor : (cursor + 8) % Categories.all.length)
        .putString("deals" + suffix, new JSONArray(list).toString())
        .commit();
    if (!fresh.isEmpty())
      new android.os.Handler(getMainLooper())
          .post(
              () -> {
                if (City.current(p).equals(city)) Alerts.send(this, list, fresh, false);
              });
  }
}
