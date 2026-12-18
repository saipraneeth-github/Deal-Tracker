package local.dealwatch;

import java.util.*;

final class Rules {
  static final int[] bands = {90, 80, 70};
  static final String[] groups = {
    "Tech",
    "Groceries",
    "Home",
    "Beauty & care",
    "Health & baby",
    "Fashion",
    "Pets",
    "Toys & stationery",
    "Other"
  };
  static final String[] slugs = {
    "electronics-appliances",
    "fresh-fruits-vegetables dairy-bread-eggs atta-rice-grains meat-fish-seafood"
        + " masalas-spices-salts edible-oils-ghee dry-fruits-cereals packaged-instant-food"
        + " sauces-spreads-pickles tea-coffee-hot-drinks beverages-juices ice-cream-frozen-desserts"
        + " snacks-namkeen biscuits-bakery chocolates-sweets cafe",
    "home-kitchen cleaning-laundry",
    "beauty-makeup skin-care-face hair-care personal-care-hygiene men-s-grooming feminine-hygiene",
    "health-pharma baby-care",
    "fashion-accessories",
    "pet-care",
    "stationery-toys-games",
    "others"
  };

  static int group(String slug) {
    for (int i = 0; i < slugs.length; i++)
      if ((" " + slugs[i] + " ").contains(" " + slug + " ")) return i;
    return -1;
  }

  static int band(int off) {
    return off >= 90 ? 90 : off >= 80 ? 80 : off >= 70 ? 70 : 0;
  }

  static String range(int b) {
    return b == 90 ? "90%+" : b + "–" + (b + 9) + "%";
  }

  static boolean matches(int off, String slug, Set<String> muted) {
    int b = band(off);
    return b != 0 && group(slug) >= 0 && !muted.contains(slug) && !muted.contains("band" + b);
  }

  static String title(String slug) {
    String s = slug.replace("-", " ").replace("men s", "men’s");
    return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
  }
}
