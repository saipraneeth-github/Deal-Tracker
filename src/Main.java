package local.dealwatch;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

public class Main extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
  static final int purple = 0xff5039d5,
      ink = 0xff191931,
      grey = 0xff686982,
      white = Color.WHITE,
      mist = 0xfff5f6fb,
      lilac = 0xffebe8ff,
      lime = 0xffd7ff86,
      green = 0xff056755;
  SharedPreferences prefs;
  Set<String> muted, saved;
  Picks picks;
  List<JSONObject> all = new ArrayList<>(), visible = new ArrayList<>();
  LinearLayout root, content;
  int tab, band, expanded = -1;
  String query = "";

  String suffix() {
    return City.suffix(City.current(prefs));
  }

  boolean mine;
  ListView feed;
  TextView total;

  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  void pad(View v, int x, int y) {
    v.setPadding(dp(x), dp(y), dp(x), dp(y));
  }

  void bg(View v, int color, int r) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(r));
    v.setBackground(g);
  }

  void add(LinearLayout p, View v, int w, int h, float weight) {
    p.addView(v, new LinearLayout.LayoutParams(w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, weight));
  }

  LinearLayout box(LinearLayout p, boolean row, int color, int radius) {
    LinearLayout v = new LinearLayout(this);
    v.setOrientation(row ? 0 : 1);
    v.setGravity(row ? Gravity.CENTER_VERTICAL : Gravity.START);
    bg(v, color, radius);
    if (p != null) add(p, v, -1, -2, 0);
    return v;
  }

  TextView t(LinearLayout p, String s, int size, int color, boolean bold) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTextSize(size);
    v.setTextColor(color);
    if (bold) v.setTypeface(Typeface.create("sans-serif-medium", 0));
    v.setIncludeFontPadding(false);
    add(p, v, -2, -2, 0);
    return v;
  }

  void flex(View v) {
    v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
  }

  void gap(LinearLayout p, int n) {
    add(p, new View(this), n, n, 0);
  }

  Glyph icon(LinearLayout p, int id, int color, int size, String label) {
    Glyph g = new Glyph(this, id, color);
    g.setContentDescription(label);
    add(p, g, size, size, 0);
    return g;
  }

  TextView chip(LinearLayout p, String name, boolean on) {
    TextView v = t(p, name, 14, on ? white : ink, true);
    bg(v, on ? purple : white, 24);
    pad(v, 12, 12);
    v.setSelected(on);
    return v;
  }

  void toast(String s) {
    Toast.makeText(this, s, 0).show();
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    prefs = Watch.prefs(this);
    muted = Alerts.muted(this);
    saved = new HashSet<>(prefs.getStringSet("saved" + suffix(), Collections.emptySet()));
    Alerts.setup(this);
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
      requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 1);
    if (enabled() && getSystemService(JobScheduler.class).getPendingJob(1) == null) {
      prefs.edit().putBoolean("enabled", true).apply();
      Watch.schedule(this, false);
    }
    if (!prefs.contains("v2")) {
      prefs.edit().putBoolean("v2", true).apply();
      if (enabled()) Watch.schedule(this, true);
    }
    band = getIntent().getIntExtra("band", 0);
    mine = band != 0;
    if (b != null) {
      tab = b.getInt("tab");
      band = b.getInt("band");
      mine = b.getBoolean("mine");
      query = b.getString("query", "");
    }
    getWindow().setStatusBarColor(mist);
    getWindow().setNavigationBarColor(white);
    getWindow().getDecorView().setSystemUiVisibility(8208);
    if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("tab", tab);
    b.putInt("band", band);
    b.putBoolean("mine", mine);
    b.putString("query", query);
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    tab = 0;
    band = i.getIntExtra("band", 0);
    mine = band != 0;
    query = "";
    render();
  }

  boolean enabled() {
    return prefs.getBoolean("enabled", true);
  }

  protected void onResume() {
    super.onResume();
    prefs.registerOnSharedPreferenceChangeListener(this);
    load();
    render();
  }

  protected void onPause() {
    prefs.unregisterOnSharedPreferenceChangeListener(this);
    super.onPause();
  }

  public void onSharedPreferenceChanged(SharedPreferences p, String key) {
    if (key.equals("time" + suffix())) {
      load();
      if (tab != 2) render();
    }
  }

  void load() {
    all.clear();
    try {
      JSONArray a = new JSONArray(prefs.getString("deals" + suffix(), "[]"));
      for (int i = 0; i < a.length(); i++) {
        JSONObject d = a.getJSONObject(i);
        if (System.currentTimeMillis() - d.optLong("time") < 86400000) all.add(d);
      }
      for (String url : saved) {
        boolean found = false;
        for (JSONObject d : all) if (url.equals(d.optString("product_link"))) found = true;
        if (!found && prefs.contains(url + suffix()))
          all.add(new JSONObject(prefs.getString(url + suffix(), "{}")).put("old", true));
      }
    } catch (JSONException ignored) {
    }
  }

  void render() {
    root = box(null, false, mist, 0);
    setContentView(root);
    if (Build.VERSION.SDK_INT >= 30)
      root.setOnApplyWindowInsetsListener(
          (v, i) -> {
            Insets a =
                i.getInsets(
                    WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
            v.setPadding(a.left, a.top, a.right, a.bottom);
            return i;
          });
    content = box(null, false, mist, 0);
    add(root, content, -1, 0, 1);
    content.setPadding(dp(18), dp(12), dp(18), 0);
    LinearLayout top = box(content, true, 0, 0);
    if (tab == 0) {
      ImageView logo = new ImageView(this);
      logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
      add(top, logo, 35, 35, 0);
      gap(top, 10);
    }
    flex(t(top, new String[] {"Deal Watch", "Saved deals", "Alert settings"}[tab], 25, ink, true));
    if (tab == 0) {
      Glyph refresh = icon(top, 3, purple, 44, "Scan now");
      bg(refresh, lilac, 22);
      refresh.setOnClickListener(
          v -> {
            if (enabled()) {
              Watch.schedule(this, true);
              toast("Checking the next 8 categories…");
            } else toast("Resume alerts to scan");
          });
    } else gap(top, 44);
    gap(content, 14);
    if (tab == 2) settings();
    else deals();
    LinearLayout nav = box(root, true, white, 0);
    pad(nav, 4, 7);
    for (int i = 0; i < 3; i++) {
      int j = i;
      boolean active = i == tab;
      LinearLayout cell = box(nav, false, 0, 0);
      flex(cell);
      cell.setGravity(Gravity.CENTER);
      Glyph g = icon(cell, i, active ? purple : grey, 38, null);
      if (active) bg(g, lilac, 14);
      t(cell, new String[] {"Deals", "Saved", "Alerts"}[i], 12, active ? purple : grey, true);
      cell.setSelected(active);
      cell.setOnClickListener(
          v -> {
            tab = j;
            query = "";
            band = 0;
            mine = false;
            render();
          });
    }
  }

  void pickCity() {
    String[] labels = new String[City.cities.length];
    for (int i = 0; i < labels.length; i++) labels[i] = City.label(City.cities[i]);
    new AlertDialog.Builder(this)
        .setTitle("Choose a city")
        .setSingleChoiceItems(
            labels,
            Arrays.asList(City.cities).indexOf(City.current(prefs)),
            (dialog, index) -> {
              dialog.dismiss();
              String city = City.cities[index];
              if (City.current(prefs).equals(city)) return;
              getSystemService(JobScheduler.class).cancelAll();
              Alerts.clear(this);
              prefs.edit().putString("city", city).apply();
              saved = new HashSet<>(prefs.getStringSet("saved" + suffix(), Collections.emptySet()));
              if (enabled()) {
                Watch.schedule(this, false);
                Watch.schedule(this, true);
              }
              tab = 0;
              mine = false;
              band = 0;
              query = "";
              load();
              render();
              toast(enabled() ? "Checking " + City.label(city) + " listings" : "Alerts paused");
            })
        .setNegativeButton("Cancel", null)
        .show();
  }

  void deals() {
    if (tab == 0) {
      LinearLayout hero = box(content, true, purple, 22);
      pad(hero, 18, 17);
      LinearLayout info = box(hero, false, 0, 0);
      flex(info);
      t(
              info,
              City.label(City.current(prefs)).toUpperCase(Locale.ROOT)
                  + "  ▾    /    "
                  + (enabled() ? "MONITORING" : "PAUSED"),
              11,
              lime,
              true)
          .setLetterSpacing(.09f);
      gap(info, 6);
      total = t(info, "", 26, white, true);
      gap(info, 6);
      long last = prefs.getLong("time" + suffix(), 0);
      t(
          info,
          last == 0
              ? "Waiting for the first scan"
              : prefs.getString("status" + suffix(), "").replace(" listings checked", " items")
                  + "  ·  "
                  + new SimpleDateFormat("HH:mm", Locale.US).format(new Date(last)),
          12,
          0xffeeecff,
          false);
      TextView mark = t(hero, "%", 40, ink, true);
      pad(mark, 15, 6);
      bg(mark, lime, 15);
      mark.setRotation(-12);
      hero.setClipToPadding(false);
      hero.setOnClickListener(v -> pickCity());
      gap(content, 8);
      t(content, "City listings may overlap. Verify local prices in store.", 12, grey, false);
      gap(content, 10);
    }
    LinearLayout search = box(content, true, white, 16);
    icon(search, 7, grey, 42, null);
    EditText input = new EditText(this);
    input.setSingleLine();
    input.setTextSize(15);
    input.setHint("Search products or stores");
    input.setTextColor(ink);
    input.setHintTextColor(grey);
    input.setBackground(null);
    input.setText(query);
    input.setSelection(query.length());
    add(search, input, 0, 48, 1);
    Glyph clear = icon(search, 6, grey, 40, "Clear search");
    clear.setOnClickListener(v -> input.setText(""));
    gap(content, 12);
    HorizontalScrollView scroll = new HorizontalScrollView(this);
    scroll.setHorizontalScrollBarEnabled(false);
    add(content, scroll, -1, -2, 0);
    LinearLayout chips = box(null, true, 0, 0);
    scroll.addView(chips);
    chip(chips, tab == 0 && prefs.getBoolean("smart", true) ? "Top" : "All", band == 0 && !mine)
        .setOnClickListener(
            v -> {
              mine = false;
              band = 0;
              render();
            });
    if (tab == 0) {
      gap(chips, 7);
      chip(chips, "My alerts", mine && band == 0)
          .setOnClickListener(
              v -> {
                mine = true;
                band = 0;
                render();
              });
    }
    for (int b : Rules.bands) {
      gap(chips, 7);
      TextView c = chip(chips, Rules.range(b), band == b);
      c.setOnClickListener(
          v -> {
            band = b;
            mine = false;
            render();
          });
      if (band == b) scroll.post(() -> scroll.smoothScrollTo(c.getLeft() - dp(60), 0));
    }
    gap(content, 9);
    feed = new ListView(this);
    feed.setDivider(null);
    feed.setVerticalScrollBarEnabled(false);
    feed.setSelector(android.R.color.transparent);
    add(content, feed, -1, 0, 1);
    input.addTextChangedListener(
        new TextWatcher() {
          public void onTextChanged(CharSequence s, int a, int b, int c) {
            query = s.toString();
            filter();
          }

          public void afterTextChanged(Editable e) {}

          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
        });
    filter();
  }

  void filter() {
    picks = new Picks(prefs);
    visible.clear();
    for (JSONObject d : all) {
      if (tab == 1 ? !saved.contains(d.optString("product_link")) : d.optBoolean("old")) continue;
      if (band != 0 && Rules.band(d.optInt("off")) != band) continue;
      if (mine && !Rules.matches(d.optInt("off"), d.optString("category"), muted)) continue;
      if (!Watch.detail(d).toLowerCase(Locale.ROOT).contains(query.trim().toLowerCase(Locale.ROOT)))
        continue;
      visible.add(d);
    }
    if (tab == 0) visible = picks.rank(visible);
    if (tab == 0) total.setText(visible.size() + (visible.size() == 1 ? " offer" : " offers"));
    feed.setAdapter(
        new BaseAdapter() {
          public int getCount() {
            return Math.max(1, visible.size());
          }

          public long getItemId(int i) {
            return i;
          }

          public Object getItem(int i) {
            return visible.isEmpty() ? null : visible.get(i);
          }

          public View getView(int i, View recycled, ViewGroup parent) {
            LinearLayout wrap = box(null, false, 0, 0);
            gap(wrap, 9);
            if (visible.isEmpty()) {
              t(
                  wrap,
                  tab == 1 && saved.isEmpty()
                      ? "Tap the bookmark on a deal to save it here."
                      : "No matching offers yet. Check your filters or wait for the next scan.",
                  16,
                  grey,
                  false);
              return wrap;
            }
            card(wrap, visible.get(i));
            return wrap;
          }
        });
  }

  void card(LinearLayout wrap, JSONObject d) {
    LinearLayout row = box(wrap, true, white, 19);
    pad(row, 11, 13);
    String url = d.optString("product_link");
    ImageView pic = new ImageView(this);
    add(row, pic, 74, 80, 0);
    String name = d.optString("name").replace("&amp;", "&");
    Bitmap tile = Bitmap.createBitmap(170, 170, Bitmap.Config.ARGB_8888);
    Canvas cv = new Canvas(tile);
    Paint paint = new Paint(3);
    paint.setColor(lilac);
    cv.drawRoundRect(0, 0, 170, 170, 32, 32, paint);
    paint.setTextAlign(Paint.Align.CENTER);
    paint.setTypeface(Typeface.DEFAULT_BOLD);
    paint.setTextSize(60);
    paint.setColor(purple);
    cv.drawText(
        name.substring(0, Math.min(2, name.length())).toUpperCase(Locale.ROOT), 85, 106, paint);
    pic.setImageBitmap(tile);
    pic.setScaleType(ImageView.ScaleType.FIT_CENTER);
    Photos.load(pic, d.optString("photo"));
    gap(row, 11);
    LinearLayout body = box(row, false, 0, 0);
    flex(body);
    LinearLayout meta = box(body, true, 0, 0);
    TextView badge = t(meta, d.optInt("off") + "% OFF", 11, green, true);
    pad(badge, 7, 4);
    bg(badge, 0xffd8fae9, 7);
    gap(meta, 7);
    t(meta, d.optString("platform").toUpperCase(Locale.ROOT), 11, grey, true);
    gap(body, 6);
    TextView title = t(body, name, 15, ink, true);
    title.setMaxLines(2);
    title.setEllipsize(TextUtils.TruncateAt.END);
    gap(body, 4);
    t(
        body,
        d.optBoolean("old") ? "Saved price · expired" : d.optString("quantity_variation"),
        12,
        grey,
        false);
    gap(body, 6);
    LinearLayout price = box(body, true, 0, 0);
    t(price, Watch.money(d.optDouble("price")), 19, ink, true);
    gap(price, 8);
    TextView mrp = t(price, Watch.money(d.optDouble("mrp")), 13, grey, false);
    mrp.setPaintFlags(mrp.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
    if (!d.optBoolean("old") && (picks.smart || Picks.suspect(d))) {
      String reason = picks.reason(d);
      gap(body, 5);
      String score = picks.smart ? "Score " + picks.score(d) + "/100" : "";
      t(
          body,
          score + (reason.isEmpty() || score.isEmpty() ? "" : "  ·  ") + reason,
          12,
          Picks.suspect(d) ? 0xffa34912 : purple,
          true);
    }
    boolean has = saved.contains(url);
    Glyph bookmark = icon(row, 1, has ? purple : grey, 42, has ? "Remove bookmark" : "Save deal");
    bookmark.setOnClickListener(
        v -> {
          SharedPreferences.Editor edit = prefs.edit();
          if (has) {
            saved.remove(url);
            edit.remove(url + suffix());
          } else {
            saved.add(url);
            edit.putString(url + suffix(), d.toString());
          }
          edit.putStringSet("saved" + suffix(), new HashSet<>(saved)).apply();
          int pos = feed.getFirstVisiblePosition(), y = feed.getChildAt(0).getTop();
          filter();
          feed.setSelectionFromTop(pos, y);
        });
    row.setOnClickListener(
        v -> {
          if (Watch.valid(url))
            try {
              startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (ActivityNotFoundException e) {
              toast("No browser available");
            }
        });
  }

  void heading(LinearLayout p, String name) {
    gap(p, 21);
    t(p, name, 18, ink, true);
    gap(p, 9);
  }

  Switch toggle(LinearLayout p, String label, boolean on) {
    Switch s = new Switch(this);
    s.setContentDescription(label);
    s.setChecked(on);
    s.setThumbTintList(android.content.res.ColorStateList.valueOf(on ? purple : grey));
    s.setTrackTintList(android.content.res.ColorStateList.valueOf(on ? 0xffc6bbff : 0xffdedeea));
    add(p, s, -2, 48, 0);
    return s;
  }

  ScrollView settingsScroll;

  void refreshSettings() {
    int y = settingsScroll.getScrollY();
    render();
    settingsScroll.post(() -> settingsScroll.scrollTo(0, y));
  }

  void saveFilters() {
    prefs.edit().putStringSet("muted", new HashSet<>(muted)).apply();
    Alerts.clear(this);
    refreshSettings();
  }

  void settings() {
    settingsScroll = new ScrollView(this);
    settingsScroll.setVerticalScrollBarEnabled(false);
    add(content, settingsScroll, -1, 0, 1);
    LinearLayout panel = box(null, false, 0, 0);
    settingsScroll.addView(panel);
    LinearLayout main = box(panel, true, white, 18);
    pad(main, 15, 10);
    LinearLayout info = box(main, false, 0, 0);
    flex(info);
    t(info, "Deal alerts", 17, ink, true);
    gap(info, 4);
    t(info, enabled() ? "Any time, day or night" : "Scanning paused", 13, grey, false);
    toggle(main, "Deal alerts", enabled())
        .setOnCheckedChangeListener(
            (v, on) -> {
              prefs.edit().putBoolean("enabled", on).apply();
              if (on) {
                Watch.schedule(this, false);
                Watch.schedule(this, true);
              } else {
                getSystemService(JobScheduler.class).cancelAll();
                Alerts.clear(this);
              }
              refreshSettings();
            });
    NotificationManager nm = getSystemService(NotificationManager.class);
    boolean blocked = !nm.areNotificationsEnabled();
    for (int b : Rules.bands)
      if (!muted.contains("band" + b) && nm.getNotificationChannel("tier" + b).getImportance() == 0)
        blocked = true;
    if (blocked) {
      TextView fix = t(panel, "Android has blocked alerts. Open settings →", 14, purple, true);
      pad(fix, 0, 12);
      fix.setOnClickListener(
          v ->
              startActivity(
                  new Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                      .putExtra("android.provider.extra.APP_PACKAGE", getPackageName())));
    }
    gap(panel, 10);
    LinearLayout location = box(panel, true, white, 18);
    pad(location, 15, 10);
    flex(t(location, "City  ·  " + City.label(City.current(prefs)), 16, ink, true));
    icon(location, 4, grey, 36, "Choose city");
    location.setOnClickListener(v -> pickCity());
    gap(panel, 10);
    LinearLayout smart = box(panel, true, white, 18);
    pad(smart, 15, 10);
    LinearLayout text = box(smart, false, 0, 0);
    flex(text);
    t(text, "Smart ranking", 16, ink, true);
    gap(text, 5);
    t(
        text,
        "Ranks by price and saves, groups matching packs and hides unusual MRPs. Turn off to see"
            + " all listings.",
        13,
        grey,
        false);
    toggle(smart, "Smart ranking", prefs.getBoolean("smart", true))
        .setOnCheckedChangeListener(
            (v, on) -> {
              prefs.edit().putBoolean("smart", on).apply();
              Alerts.clear(this);
              refreshSettings();
            });
    heading(panel, "Discount bands");
    LinearLayout bands = box(panel, true, 0, 0);
    for (int b : Rules.bands) {
      if (b != 90) gap(bands, 8);
      String key = "band" + b;
      boolean on = !muted.contains(key);
      LinearLayout slot = box(bands, false, on ? purple : white, 16);
      flex(slot);
      slot.setGravity(Gravity.CENTER);
      pad(slot, 1, 13);
      t(slot, Rules.range(b), 16, on ? white : ink, true);
      gap(slot, 6);
      t(slot, on ? "✓  On" : "Off", 13, on ? lime : grey, true);
      slot.setSelected(on);
      slot.setOnClickListener(
          v -> {
            if (on) muted.add(key);
            else muted.remove(key);
            saveFilters();
          });
    }
    gap(panel, 9);
    t(panel, "Choose any combination. Each deal fits one band.", 13, grey, false);
    heading(panel, "Categories");
    LinearLayout actions = box(panel, true, 0, 0);
    int selected = 0;
    for (String slug : Categories.all) if (!muted.contains(slug)) selected++;
    flex(t(actions, selected + " of 31 selected", 14, grey, false));
    for (boolean select : new boolean[] {true, false}) {
      TextView action = t(actions, select ? "Select all" : "Clear", 14, purple, true);
      pad(action, 10, 12);
      action.setOnClickListener(
          v -> {
            for (String slug : Categories.all)
              if (select) muted.remove(slug);
              else muted.add(slug);
            saveFilters();
          });
    }
    LinearLayout groups = box(panel, false, white, 18);
    pad(groups, 12, 4);
    for (int i = 0; i < Rules.groups.length; i++) {
      final int index = i;
      String[] slugs = Rules.slugs[i].split(" ");
      int n = 0;
      for (String slug : slugs) if (!muted.contains(slug)) n++;
      LinearLayout row = box(groups, true, 0, 0);
      String name = Rules.groups[i];
      flex(t(row, name, 16, ink, true));
      if (slugs.length > 1) {
        t(row, n + "/" + slugs.length, 13, grey, false);
        icon(row, 4, grey, 34, "Expand " + name).setRotation(expanded == i ? 90 : 0);
        row.setOnClickListener(
            v -> {
              expanded = expanded == index ? -1 : index;
              refreshSettings();
            });
      }
      Switch sw = toggle(row, name, n > 0);
      sw.setOnCheckedChangeListener(
          (v, on) -> {
            for (String slug : slugs)
              if (on) muted.remove(slug);
              else muted.add(slug);
            saveFilters();
          });
      if (slugs.length == 1) row.setOnClickListener(v -> sw.toggle());
      if (expanded == i) {
        LinearLayout sub = box(groups, false, mist, 12);
        pad(sub, 9, 4);
        for (String slug : slugs) {
          CheckBox check = new CheckBox(this);
          check.setText(Rules.title(slug));
          check.setTextColor(ink);
          check.setChecked(!muted.contains(slug));
          check.setButtonTintList(android.content.res.ColorStateList.valueOf(purple));
          add(sub, check, -1, 46, 0);
          check.setOnCheckedChangeListener(
              (v, on) -> {
                if (on) muted.remove(slug);
                else muted.add(slug);
                saveFilters();
              });
        }
      }
    }
    gap(panel, 16);
    TextView test = chip(panel, "Send test notifications", true);
    test.setGravity(Gravity.CENTER);
    test.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(50)));
    test.setOnClickListener(
        v -> {
          if (!enabled()) {
            toast("Turn on deal alerts first");
            return;
          }
          boolean any = false;
          for (String slug : Categories.all)
            for (int b : Rules.bands) any |= Rules.matches(b, slug, muted);
          if (!any) {
            toast("Select a category and a discount band");
            return;
          }
          List<JSONObject> live = new ArrayList<>();
          for (JSONObject d : all) if (!d.optBoolean("old")) live.add(d);
          Alerts.send(this, live, Collections.emptySet(), true);
        });
    gap(panel, 12);
    t(
        panel,
        "New offers and lower prices only. Android schedules checks about every 15 minutes. Battery"
            + " saver or Do Not Disturb may delay or silence alerts.",
        13,
        grey,
        false);
    gap(panel, 12);
    t(
        panel,
        "DotBuy city pages may share prices across locations. Verify prices, variants and stock in"
            + " the store before purchase.",
        13,
        grey,
        false);
    gap(panel, 30);
  }
}
