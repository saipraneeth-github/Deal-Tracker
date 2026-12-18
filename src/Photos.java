package local.dealwatch;

import android.graphics.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

final class Photos {
  private static final Executor pool = Executors.newFixedThreadPool(3);
  private static final LruCache<String, Bitmap> cache = new LruCache<>(48);
  private static final Set<String> hosts =
      new HashSet<>(
          Arrays.asList(
              "www.bbassets.com",
              "cdn.zeptonow.com",
              "cdn.grofers.com",
              "cdn.dmart.in",
              "instamart-media-assets.swiggy.com",
              "rukminim2.flixcart.com",
              "rukminim1.flixcart.com",
              "m.media-amazon.com"));

  static void load(ImageView view, String url) {
    view.setTag(url);
    if (cache.get(url) != null) {
      view.setImageBitmap(cache.get(url));
      return;
    }
    pool.execute(
        () -> {
          if (!url.equals(view.getTag())) return;
          try {
            URL u = new URL(url);
            if (!"https".equals(u.getProtocol()) || !hosts.contains(u.getAuthority())) return;
            HttpURLConnection h = (HttpURLConnection) u.openConnection();
            h.setInstanceFollowRedirects(false);
            h.setReadTimeout(6000);
            h.setConnectTimeout(6000);
            try (InputStream in = h.getInputStream()) {
              ByteArrayOutputStream out = new ByteArrayOutputStream();
              byte[] buf = new byte[8192];
              int n;
              while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                if (out.size() > 1800000) return;
              }
              byte[] bytes = out.toByteArray();
              BitmapFactory.Options o = new BitmapFactory.Options();
              o.inJustDecodeBounds = true;
              BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
              o.inJustDecodeBounds = false;
              o.inSampleSize = 1;
              while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 300) o.inSampleSize *= 2;
              Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
              if (bmp != null) {
                cache.put(url, bmp);
                view.post(
                    () -> {
                      if (url.equals(view.getTag())) view.setImageBitmap(bmp);
                    });
              }
            } finally {
              h.disconnect();
            }
          } catch (IOException ignored) {
          }
        });
  }
}
