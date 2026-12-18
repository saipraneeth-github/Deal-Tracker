package local.dealwatch;

import java.util.*;

public class RulesTest {
  public static void main(String[] args) {
    Set<String> all = new HashSet<>(Arrays.asList(Categories.all));
    if (all.size() != 31) throw new AssertionError("Unexpected category count");
    for (String group : Rules.slugs)
      for (String slug : group.split(" ")) if (!all.remove(slug)) throw new AssertionError(slug);
    if (!all.isEmpty()) throw new AssertionError(all);
    int checks = 0;
    for (int mask = 0; mask < 8; mask++) {
      Set<String> muted = new HashSet<>();
      for (int i = 0; i < 3; i++) if ((mask & (1 << i)) == 0) muted.add("band" + (70 + 10 * i));
      for (int pct = 0; pct <= 100; pct++) {
        int bit = pct < 70 ? 0 : pct < 80 ? 1 : pct < 90 ? 2 : 4;
        for (String slug : Categories.all) {
          if (Rules.matches(pct, slug, muted) != ((mask & bit) != 0)) throw new AssertionError(pct);
          muted.add(slug);
          if (Rules.matches(pct, slug, muted)) throw new AssertionError(slug);
          muted.remove(slug);
          checks += 2;
        }
      }
    }
    if (new HashSet<>(Arrays.asList(City.cities)).size() != 30) throw new AssertionError();
    System.out.println(checks + " category and band checks passed.");
  }
}
