package local.dealwatch;

import android.app.*;
import android.content.*;
import java.util.*;
import org.json.JSONObject;

final class Alerts {
  static Set<String> muted(Context c) {
    return new HashSet<>(Watch.prefs(c).getStringSet("muted", Collections.emptySet()));
  }

  static void setup(Context c) {
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    for (int b : Rules.bands)
      nm.createNotificationChannel(
          new NotificationChannel(
              "tier" + b, Rules.range(b) + " off", NotificationManager.IMPORTANCE_DEFAULT));
    if (nm.getNotificationChannel("offers") != null) nm.deleteNotificationChannel("offers");
  }

  static void clear(Context c) {
    for (int b : Rules.bands) c.getSystemService(NotificationManager.class).cancel(b);
  }

  static void send(Context c, List<JSONObject> list, Set<String> fresh, boolean test) {
    setup(c);
    if (!Watch.prefs(c).getBoolean("enabled", false)) return;
    Set<String> muted = muted(c);
    Picks picks = new Picks(Watch.prefs(c));
    List<JSONObject> eligible = new ArrayList<>();
    for (JSONObject d : list) {
      if (Rules.matches(d.optInt("off"), d.optString("category"), muted)) eligible.add(d);
    }
    List<JSONObject> ranked = picks.rank(eligible);
    for (int b : Rules.bands) {
      if (muted.contains("band" + b)) continue;
      int count = 0;

      StringBuilder lines = new StringBuilder();
      for (JSONObject d : ranked) {
        int off = d.optInt("off");
        if (Rules.band(off) != b) continue;
        if (!test && !fresh.contains(d.optString("product_link"))) continue;

        if (count++ >= 3) continue;
        lines
            .append(Watch.money(d.optDouble("price")))
            .append(" · ")
            .append(d.optInt("off"))
            .append("% · ")
            .append(Ranker.brief(d.optString("name")))
            .append(" ")
            .append(d.optString("quantity_variation"))
            .append(" · ")
            .append(d.optString("platform"))
            .append("\n");
      }
      if (!test && count == 0) continue;
      String title =
          City.label(City.current(Watch.prefs(c)))
              + " · "
              + (test ? "Test · " : "")
              + Rules.range(b)
              + " off  ·  "
              + count
              + (test ? " matching" : " new or cheaper");
      String body =
          count == 0 ? "No current matches. This is a test notification." : lines.toString().trim();
      Intent open =
          new Intent(c, Main.class).putExtra("band", b).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
      Notification n =
          new Notification.Builder(c, "tier" + b)
              .setSmallIcon(c.getResources().getIdentifier("alert", "drawable", c.getPackageName()))
              .setColor(0xff4936ce)
              .setContentTitle(title)
              .setContentText(body)
              .setStyle(new Notification.BigTextStyle().bigText(body))
              .setContentIntent(
                  PendingIntent.getActivity(
                      c, b, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
              .setAutoCancel(true)
              .build();
      c.getSystemService(NotificationManager.class).notify(b, n);
    }
  }
}
