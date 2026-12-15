package com.notionstudio.tarikh;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Learns when Hijri months began in Bangladesh by reading news headlines about the
 * National Moon Sighting Committee (Google News RSS). A month is accepted only when at
 * least two different news outlets give the same start date, and that date is within
 * two days of the astronomical (Umm al-Qura) calendar.
 */
public final class NewsHijri {
    private NewsHijri() {}

    public static final String FEED =
        "https://news.google.com/rss/search?q=%E0%A6%9A%E0%A6%BE%E0%A6%81%E0%A6%A6+%E0%A6%A6%E0%A7%87%E0%A6%96%E0%A6%BE+%E0%A6%95%E0%A6%AE%E0%A6%BF%E0%A6%9F%E0%A6%BF+when:60d&hl=bn&gl=BD&ceid=BD:bn";
    static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");

    /** one learned month: Hijri year, month, start day number, number of agreeing outlets */
    public static final class Month { public final int y, m, sources; public final long start;
        Month(int y, int m, long start, int sources) { this.y = y; this.m = m; this.start = start; this.sources = sources; } }

    /* ---- month names (several spellings) → month number ---- */
    private static final String[][] MONTHS = {
        {"1", "মহররম", "মুহাররম", "মহরম", "মুহররম", "আশুরা", "হিজরি নববর্ষ"},
        {"2", "সফর"},
        {"3", "রবিউল আউয়াল", "রবিউল আওয়াল", "রবিউল আউয়াল", "রবিউল আওয়াল", "মিলাদুন্নবী", "ঈদে মিলাদ"},
        {"4", "রবিউস সানি", "রবিউস সানী", "রবিউল আখির", "রবিউল আখের", "ফাতেহা-ই-ইয়াজদাহম", "ফাতিহা-ই-ইয়াজদাহম"},
        {"5", "জমাদিউল আউয়াল", "জমাদিউল আওয়াল", "জমাদিউল আউয়াল", "জমাদিউল আওয়াল", "জুমাদাল উলা", "জমাদিউল উলা"},
        {"6", "জমাদিউস সানি", "জমাদিউস সানী", "জুমাদাল আখিরা", "জমাদিউল আখির", "জমাদিউস সানির"},
        {"7", "রজব", "শবে মেরাজ", "শবে মিরাজ"},
        {"8", "শাবান", "শা'বান", "শাবানের", "শবে বরাত"},
        {"9", "রমজান", "রমযান", "রোজা শুরু", "রোজা শুরু"},
        {"10", "শাওয়াল", "শাওয়াল", "ঈদুল ফিতর", "ঈদুল ফিতর", "ঈদ-উল-ফিতর"},
        {"11", "জিলকদ", "জিলক্বদ", "জিলকদ", "জ্বিলকদ", "জিলকাদ"},
        {"12", "জিলহজ", "জিলহজ্জ", "জিলহজ", "জ্বিলহজ", "ঈদুল আজহা", "ঈদুল আযহা", "ঈদুল আজহা", "কোরবানির ঈদ"}
    };
    private static final String[] EN_MONTHS = {"জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"};
    private static final String[] ABROAD = {"সৌদি", "মধ্যপ্রাচ্য", "আরব", "ভারতে", "ভারতের", "পাকিস্তান", "ইন্দোনেশিয়া", "মালয়েশিয়া", "ওমান", "কাতার", "আমিরাত", "দুবাই", "যুক্তরাজ্য", "আমেরিকা", "যুক্তরাষ্ট্র", "কুয়েত", "মিশর", "তুরস্ক", "আফগানিস্তান"};

    static String norm(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c >= '০' && c <= '৯') b.append((char) ('0' + c - '০'));
            else if (c == 'য়') b.append("য়"); // য় → য + nukta, so both spellings match
            else b.append(c);
        }
        return b.toString().replace('’', '\'');
    }
    /** the month a headline is about; when it names two consecutive months
     *  ("শাবান ৩০ দিন পূর্ণ, রোজা শুরু…") it is about the later one */
    static int monthOf(String t) {
        Set<Integer> found = new HashSet<>();
        for (String[] row : MONTHS) for (int i = 1; i < row.length; i++)
            if (t.contains(norm(row[i]))) { found.add(Integer.parseInt(row[0])); break; }
        if (found.size() == 1) return found.iterator().next();
        if (found.size() == 2) {
            Integer[] a = found.toArray(new Integer[0]);
            if (a[1] == a[0] % 12 + 1) return a[1];
            if (a[0] == a[1] % 12 + 1) return a[0];
        }
        return -1;
    }
    static String unescape(String s) {
        s = s.replaceAll("(?s)<!\\[CDATA\\[(.*?)]]>", "$1");
        return s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'");
    }
    private static String tag(String item, String name) {
        Matcher m = Pattern.compile("(?s)<" + name + "(?:\\s[^>]*)?>(.*?)</" + name + ">").matcher(item);
        return m.find() ? unescape(m.group(1)).trim() : "";
    }

    /** the start date (day number) one headline gives for month m, or Long.MIN_VALUE */
    static long startFrom(String t, ZonedDateTime pub) {
        // 1) an explicit date: "১২ নভেম্বর থেকে", "আগামী ১২ নভেম্বর (বৃহস্পতিবার) থেকে"
        for (int i = 0; i < 12; i++) {
            Matcher mm = Pattern.compile("(\\d{1,2})\\s*" + Pattern.quote(norm(EN_MONTHS[i])) + "\\s*(?:\\([^)]{0,20}\\)\\s*)?থেকে").matcher(t);
            if (mm.find()) {
                int d = Integer.parseInt(mm.group(1));
                int y = pub.getYear();
                if (i + 1 < pub.getMonthValue() - 6) y++;
                try { return LocalDate.of(y, i + 1, d).toEpochDay(); } catch (Exception e) { return Long.MIN_VALUE; }
            }
        }
        // 2) seen / not seen tonight: only for reports published that evening (17:00–23:59 Dhaka)
        boolean seen = t.contains(norm("দেখা গেছে")) || t.contains(norm("দেখা গিয়েছে")) || t.contains(norm("দেখা দিয়েছে"));
        boolean notSeen = t.contains(norm("দেখা যায়নি")) || t.contains(norm("দেখা যায় নি"));
        if (seen == notSeen) return Long.MIN_VALUE;
        if (pub.getHour() < 17) return Long.MIN_VALUE;
        long d = pub.toLocalDate().toEpochDay();
        return seen ? d + 1 : d + 2;
    }

    /** Reads an RSS document and returns the months that at least two outlets agree on. */
    public static List<Month> parse(String rss) {
        Map<String, Set<String>> votes = new HashMap<>();
        Matcher it = Pattern.compile("(?s)<item>(.*?)</item>").matcher(rss);
        while (it.find()) {
            String item = it.group(1);
            String title = norm(tag(item, "title"));
            String source = tag(item, "source").toLowerCase(Locale.ROOT);
            int dash = title.lastIndexOf(" - ");
            if (source.isEmpty() && dash > 0) source = title.substring(dash + 3).trim().toLowerCase(Locale.ROOT);
            if (dash > 0) title = title.substring(0, dash);
            if (!title.contains(norm("চাঁদ")) || source.isEmpty()) continue;
            boolean abroad = false;
            for (String a : ABROAD) if (title.contains(norm(a))) { abroad = true; break; }
            if (abroad) continue;
            int m = monthOf(title);
            if (m <= 0) continue;
            ZonedDateTime pub;
            try { pub = ZonedDateTime.parse(tag(item, "pubDate"), DateTimeFormatter.RFC_1123_DATE_TIME).withZoneSameInstant(DHAKA); }
            catch (Exception e) { continue; }
            long start = startFrom(title, pub);
            if (start == Long.MIN_VALUE) continue;
            long pubDay = pub.toLocalDate().toEpochDay();
            if (start < pubDay - 1 || start > pubDay + 3) continue;
            int y = yearFor(m, start);
            if (y <= 0) continue;
            votes.computeIfAbsent(y + "-" + m + "-" + start, k -> new HashSet<>()).add(source);
        }
        // best start for each month; needs 2+ outlets and no equally supported rival
        Map<String, Month> best = new HashMap<>();
        Map<String, Integer> rival = new HashMap<>();
        for (Map.Entry<String, Set<String>> e : votes.entrySet()) {
            String[] p = e.getKey().split("-");
            int y = Integer.parseInt(p[0]), m = Integer.parseInt(p[1]); long start = Long.parseLong(p[2]);
            int n = e.getValue().size(); String key = y + "-" + m;
            Month cur = best.get(key);
            if (cur == null || n > cur.sources) { if (cur != null) rival.put(key, cur.sources); best.put(key, new Month(y, m, start, n)); }
            else rival.put(key, Math.max(rival.getOrDefault(key, 0), n));
        }
        List<Month> out = new ArrayList<>();
        for (Map.Entry<String, Month> e : best.entrySet()) {
            Month mo = e.getValue();
            if (mo.sources >= 2 && mo.sources > rival.getOrDefault(e.getKey(), 0)) out.add(mo);
        }
        return out;
    }

    /** Hijri year of month m starting on day `start`, if the astronomical calendar agrees within 2 days */
    static int yearFor(int m, long start) {
        int[] order = {0, 1, -1, 2, -2};
        for (int a : order) {
            CalMath.D h = CalMath.toHijriPlain(start + a);
            if (h.m == m && h.d == 1) return h.y;
        }
        return -1;
    }
}
