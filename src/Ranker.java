package local.dealwatch;

import java.util.*;

/** A per-city content-based recommender. Only bookmarked examples contribute to the profile. */
final class Ranker {
  private final Map<String, Double> profile = new HashMap<>();
  private double norm;

  static String normalize(String value) {
    return value.toLowerCase(Locale.ROOT).replace("&amp;", "&").replaceAll("\\s+", " ").trim();
  }

  static String pack(String s) {
    return normalize(s).replaceAll("(?<=\\d)\\s+(?=(?:kg|ml|gm|g|l|pcs?)\\b)", "");
  }

  static String key(String id, String name, String quantity, String url) {
    String unit = pack(quantity);
    if (id.isEmpty() || unit.isEmpty() || unit.equals("null") || !unit.matches(".*\\d.*"))
      return url;
    return id + "|" + normalize(name) + "|" + unit;
  }

  private static Map<String, Double> features(String category, String name) {
    Map<String, Double> x = new HashMap<>();
    if (!category.isEmpty()) x.put("category:" + category, 2.0);
    for (String word : normalize(name).split("[^\\p{L}\\p{N}]+")) {
      if (word.length() > 2 && !word.matches("and|for|the|with|from|pack|set|[0-9]+"))
        x.put(word, 1.0);
    }
    return x;
  }

  void learn(String category, String name) {
    for (Map.Entry<String, Double> e : features(category, name).entrySet()) {
      double before = profile.getOrDefault(e.getKey(), 0.0), after = before + e.getValue();
      profile.put(e.getKey(), after);
      norm += after * after - before * before;
    }
  }

  double affinity(String category, String name) {
    if (norm == 0) return 0;
    double dot = 0, length = 0;
    for (Map.Entry<String, Double> e : features(category, name).entrySet()) {
      dot += profile.getOrDefault(e.getKey(), 0.0) * e.getValue();
      length += e.getValue() * e.getValue();
    }
    return length == 0 ? 0 : Math.min(1, dot / Math.sqrt(norm * length));
  }

  static boolean suspect(double mrp, double priorMrp, double peerMedian, int peers) {
    return (priorMrp > 0 && mrp >= 1.5 * priorMrp)
        || (peers >= 2 && peerMedian > 0 && mrp >= 1.5 * peerMedian);
  }

  static int score(
      int off,
      double current,
      double previous,
      double peerPrice,
      double affinity,
      boolean suspect) {
    double drop = previous > 0 ? Math.max(-1, Math.min(1, (previous - current) / previous)) : 0;
    double edge = peerPrice > 0 ? Math.max(-1, Math.min(1, (peerPrice - current) / peerPrice)) : 0;
    double value =
        45 + (off - 70) * 1.1 + 18 * affinity + 20 * drop + 15 * edge - (suspect ? 40 : 0);
    return (int) Math.max(0, Math.min(100, Math.round(value)));
  }

  static String brief(String name) {
    String s = normalizeSpaces(name);
    return s.codePointCount(0, s.length()) <= 40
        ? s
        : s.substring(0, s.offsetByCodePoints(0, 39)).trim() + "…";
  }

  private static String normalizeSpaces(String s) {
    return s.replaceAll("\\s+", " ").replace("&amp;", "&").trim();
  }
}
