package ua.ft8ua.core;

import ua.ft8ua.core.web.Http;
import ua.ft8ua.desk.JdbcDb;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** 30.11 (тестер; автор): деталізація водоспаду «Звичайна / Висока» — смуги, частоти, очищення історії, типове за пристроєм, звуження через ретранслятор. */
public class WaterfallTest {
    static int fails = 0, n = 0;
    static void check(String w, boolean ok) { n++; if (!ok) fails++; System.out.println((ok ? "  ✓ " : "  ✗ ") + w); }

    static final class P implements App.Platform, App.Dirs {
        final File root;
        P(File root) { this.root = root; }
        public Station.AudioOut audioOut() { return new Station.AudioOut() { public int rate() { return 48000; } public void play(float[] w) { } public void stop() { } }; }
        public Station.Ptt ptt() { return on -> { }; }
        public boolean setDial(long hz) { return true; }
        public byte[] asset(String nm) { return null; }
        public File cacheDir() { return new File(root, "cache"); }
        public File dataDir() { return root; }
    }

    /** Звук: тони (Гц) по 0,1 амплітуди, 12 кГц, len відліків. */
    static float[] tones(int len, double... hz) {
        float[] x = new float[len];
        for (int i = 0; i < len; i++) { double v = 0; for (double f : hz) v += 0.1 * Math.sin(2 * Math.PI * f * i / 12000.0); x[i] = (float) v; }
        return x;
    }

    static int peak(byte[] r) { int b = 0; for (int i = 1; i < r.length; i++) if ((r[i] & 0xFF) > (r[b] & 0xFF)) b = i; return b; }

    /** Глибина провалу між двома піками (дБ): мінімум між ними нижче за слабший пік. */
    static int dip(byte[] r, double f1, double f2) {
        double hz = 3000.0 / r.length;
        int a = (int) Math.round(f1 / hz), b = (int) Math.round(f2 / hz);
        int p1 = 0, p2 = 0, mn = 255;
        for (int i = a - 1; i <= a + 1; i++) p1 = Math.max(p1, r[i] & 0xFF);
        for (int i = b - 1; i <= b + 1; i++) p2 = Math.max(p2, r[i] & 0xFF);
        for (int i = a + 1; i < b; i++) mn = Math.min(mn, r[i] & 0xFF);
        return Math.min(p1, p2) - mn;
    }

    public static void main(String[] a) throws Exception {
        System.out.println("=== Водоспад: звичайна і висока деталізація");
        Waterfall w = new Waterfall();
        float[] s = tones(12000, 1500);
        w.feed(s, 0, s.length);
        w.row(1000);
        byte[] r = w.get(0);
        check("звичайна: 512 смуг", r != null && r.length == 512);
        check("звичайна: тон 1500 Гц — на своїй смузі (" + peak(r) * 3000 / 512 + " Гц)", Math.abs(peak(r) * 3000.0 / 512 - 1500) <= 6);

        w.setHigh(true);
        check("зміна деталізації — історію очищено", w.get(0) == null && w.high());
        w.row(1100);
        byte[] h = w.get(1);
        check("висока: 1024 смуги", h != null && h.length == 1024);
        check("висока: тон 1500 Гц — на своїй смузі (" + peak(h) * 3000 / 1024 + " Гц)", Math.abs(peak(h) * 3000.0 / 1024 - 1500) <= 3);
        check("лічильник рядків іде далі (екран не плутається)", w.seq() == 2);

        // два тони FT8 через один (12,5 Гц): висока розділяє чітко, звичайна — ледь
        float[] t2 = tones(12000, 1500, 1512.5);
        w.feed(t2, 0, t2.length);
        w.row(1200);
        int dh = dip(w.get(2), 1500, 1512.5);
        w.setHigh(false);
        w.feed(t2, 0, t2.length);
        w.row(1300);
        int dn = dip(w.get(3), 1500, 1512.5);
        check("два тони через 12,5 Гц: висока — провал " + dh + " дБ, звичайна — " + dn + " дБ", dh >= 6 && dh > dn + 3);
        w.setHigh(false);
        check("та сама деталізація — історію не чіпає", w.get(3) != null);

        System.out.println("=== Типове за пристроєм, опція, ретранслятор");
        File tmp = Files.createTempDirectory("ft8ua_wf").toFile();
        P pf = new P(new File(tmp, "app"));
        pf.root.mkdirs();
        App app = new App(new JdbcDb(new File(tmp, "a.db").getPath()), pf, System::currentTimeMillis);
        app.deviceKind = "pc";
        check("ПК без налаштування — висока", AirView.wfHigh(app));
        app.deviceKind = "phone";
        check("телефон без налаштування — звичайна", !AirView.wfHigh(app));
        app.set("wf_hi", "1");
        check("телефон, вибрано «Висока» — висока", AirView.wfHigh(app));
        app.deviceKind = "pc";
        app.set("wf_hi", "0");
        check("ПК, вибрано «Звичайна» — звичайна", !AirView.wfHigh(app));
        AppOpts.set(app, "p.wf_hi", "1");
        check("опцію можна змінити командою (PSET)", AppOpts.PSET.contains("wf_hi") && "1".equals(app.setting("wf_hi", "")));

        app.wf.setHigh(true);
        app.wf.feed(s, 0, s.length);
        app.wf.row(System.currentTimeMillis());
        Http.Request loc = new Http.Request("GET", "/api/spec?since=0");
        String jl = new String(app.handle(loc).bytes(), StandardCharsets.UTF_8);
        Http.Request rem = new Http.Request("GET", "/api/spec?since=0");
        rem.remote = true;
        String jr = new String(app.handle(rem).bytes(), StandardCharsets.UTF_8);
        check("локально — 1024 смуги", rowLen(jl) == 1024);
        check("через ретранслятор — звужено до 512 (трафік)", rowLen(jr) == 512);
        check("через ретранслятор: тон 1500 Гц не загубився при звуженні", Math.abs(peak(row(jr)) * 3000.0 / 512 - 1500) <= 6);

        System.out.println(fails == 0 ? "ВОДОСПАД: УСІ " + n + " ПЕРЕВІРОК ЗЕЛЕНІ" : "ВОДОСПАД: ПРОВАЛІВ " + fails + " з " + n);
        System.exit(fails == 0 ? 0 : 1);
    }

    static byte[] row(String json) {
        int i = json.indexOf("\"rows\":[\"");
        if (i < 0) return new byte[0];
        int b = i + 9, e = json.indexOf('"', b);
        return java.util.Base64.getDecoder().decode(json.substring(b, e));
    }
    static int rowLen(String json) { return row(json).length; }
}
