package local.dealwatch;

public class RankerTest {
  static int checks;

  static void check(boolean ok) {
    checks++;
    if (!ok) throw new AssertionError("Ranking check " + checks);
  }

  public static void main(String[] args) {
    Ranker r = new Ranker();
    check(r.affinity("tech", "Wireless headphones") == 0);
    r.learn("tech", "Wireless earbuds");
    check(r.affinity("tech", "Wireless headphones") > r.affinity("food", "Orange juice"));
    check(r.affinity("tech", "Wireless earbuds") > .99);
    check(Ranker.key("1", "Tea", "500 g", "a").equals(Ranker.key("1", "Tea", "500g", "b")));
    check(!Ranker.key("1", "Tea", "500 g", "a").equals(Ranker.key("1", "Tea", "50 g", "b")));
    check(!Ranker.key("1", "Tea", "", "a").equals(Ranker.key("1", "Tea", "", "b")));
    check(!Ranker.key("1", "Tea", "50g", "a").equals(Ranker.key("2", "Tea", "50g", "b")));
    check(Ranker.suspect(150, 100, 0, 0));
    check(!Ranker.suspect(149, 100, 0, 0));
    check(Ranker.suspect(300, 0, 150, 2));
    check(!Ranker.suspect(300, 0, 150, 1));
    int base = Ranker.score(80, 100, 0, 0, 0, false);
    check(Ranker.score(80, 100, 150, 0, 0, false) > base);
    check(Ranker.score(80, 100, 0, 130, 0, false) > base);
    check(Ranker.score(80, 100, 0, 0, 0.5, false) > base);
    check(Ranker.score(98, 1, 99, 100, 1, false) == 100);
    check(Ranker.score(70, 200, 1, 1, 0, true) == 0);
    check(Ranker.brief("A  new\n item").equals("A new item"));
    check(Ranker.brief("this is a long product name that must be shorter").length() == 40);
    System.out.println(checks + " ranking checks passed.");
  }
}
