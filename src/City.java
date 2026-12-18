package local.dealwatch;

import android.content.SharedPreferences;
import java.util.*;

final class City {
  static final String[] cities =
      ("ahmedabad bangalore bhopal chennai coimbatore dehradun delhi faridabad ghaziabad"
              + " greater-noida gurgaon guwahati hyderabad indore jaipur kanpur kolkata lucknow"
              + " ludhiana mohali mumbai nagpur navi-mumbai noida patna pune surat thane vadodara"
              + " visakhapatnam")
          .split(" ");

  static String current(SharedPreferences p) {
    return p.getString("city", "hyderabad");
  }

  static String suffix(String city) {
    return city.equals("hyderabad") ? "" : "." + city;
  }

  static String label(String city) {
    if (city.equals("bangalore")) return "Bengaluru";
    if (city.equals("gurgaon")) return "Gurugram";
    StringJoiner j = new StringJoiner(" ");
    for (String word : city.split("-")) j.add(Rules.title(word));
    return j.toString();
  }
}
