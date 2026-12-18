package local.dealwatch;

import android.content.SharedPreferences;
import java.util.*;
import org.json.*;

final class Picks {
  final Ranker model = new Ranker();
  final boolean smart;

  Picks(SharedPreferences p) {
    smart = p.getBoolean("smart", true);
    String suffix = City.suffix(City.current(p));
    for (String url : p.getStringSet("saved" + suffix, Collections.emptySet())) {
      try {
        JSONObject d = new JSONObject(p.getString(url + suffix, "{}"));
        model.learn(d.optString("category"), d.optString("name"));
      } catch (JSONException ignored) {
      }
    }
  }

  static String key(JSONObject d) {
    return Ranker.key(
        d.optString("productId"),
        d.optString("name"),
        d.optString("quantity_variation"),
        d.optString("product_link"));
  }

  static boolean suspect(JSONObject d) {
    return d.optBoolean("uncertain");
  }

  int score(JSONObject d) {
    return Ranker.score(
        d.optInt("off"),
        d.optDouble("price"),
        d.optDouble("previous", 0),
        d.optDouble("peer", 0),
        model.affinity(d.optString("category"), d.optString("name")),
        suspect(d));
  }

  String reason(JSONObject d) {
    if (suspect(d)) return "Check MRP";
    double price = d.optDouble("price"),
        prior = d.optDouble("previous", 0),
        other = d.optDouble("peer", 0);
    if (prior > price) return "Was " + Watch.money(prior);
    if (other > price) return "Lower than peers";
    if (model.affinity(d.optString("category"), d.optString("name")) >= 0.4)
      return "Like your saves";
    return "";
  }

  // Filter for city, band, search and freshness before choosing a store.
  List<JSONObject> rank(List<JSONObject> candidates) {
    if (!smart) return candidates;
    Map<String, JSONObject> best = new LinkedHashMap<>();
    Map<JSONObject, Integer> scores = new IdentityHashMap<>();
    for (JSONObject d : candidates) {
      if (suspect(d)) continue;
      String key = key(d);
      JSONObject prev = best.get(key);
      if (prev == null || d.optDouble("price") < prev.optDouble("price")) best.put(key, d);
    }
    ArrayList<JSONObject> result = new ArrayList<>(best.values());
    for (JSONObject d : result) scores.put(d, score(d));
    result.sort(
        Comparator.<JSONObject>comparingInt(scores::get)
            .reversed()
            .thenComparingDouble(d -> d.optDouble("price")));
    return result;
  }

  // Compare the same catalogue product and pack across distinct stores on this page.
  static void observe(JSONObject x, JSONArray variants, JSONObject d, JSONObject prev)
      throws JSONException {
    String id = x.optString("id", "");
    String qty = Ranker.pack(d.optString("quantity_variation"));
    if (id.isEmpty() || id.equals("null")) return;
    d.put("productId", id);
    Map<String, Double> mrps = new HashMap<>();
    double lowest = Double.MAX_VALUE;
    if (qty.matches(".*\\d.*")) {
      for (int k = 0; k < variants.length(); k++) {
        JSONObject peer = variants.optJSONObject(k);
        if (peer == null || !qty.equals(Ranker.pack(peer.optString("quantity_variation"))))
          continue;
        String store = peer.optString("platform");
        double rp = peer.optDouble("mrp", 0), price = peer.optDouble("price", 0);
        if (store.isEmpty()
            || store.equals(d.optString("platform"))
            || price <= 0
            || rp < price
            || !Watch.valid(peer.optString("product_link"))) continue;
        mrps.put(store, rp);
        lowest = Math.min(lowest, price);
      }
    }
    if (lowest < Double.MAX_VALUE) d.put("peer", lowest);
    ArrayList<Double> refs = new ArrayList<>(mrps.values());
    Collections.sort(refs);
    double median =
        refs.isEmpty() ? 0 : (refs.get((refs.size() - 1) / 2) + refs.get(refs.size() / 2)) / 2;
    double baseline = 0;
    if (prev != null
        && qty.equals(Ranker.pack(prev.optString("quantity_variation")))
        && id.equals(prev.optString("productId", id))) {
      baseline = prev.optDouble("baseline", prev.optDouble("mrp", 0));
      d.put("previous", prev.optDouble("price"));
    }
    double mrp = d.optDouble("mrp");
    d.put("baseline", baseline > 0 ? Math.min(mrp, baseline) : mrp);
    d.put("uncertain", Ranker.suspect(mrp, baseline, median, refs.size()));
  }
}
