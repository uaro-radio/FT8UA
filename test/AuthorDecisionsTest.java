package ua.ft8ua.core;

import ua.ft8ua.core.web.Http;
import ua.ft8ua.desk.JdbcDb;

import java.io.File;
import java.util.*;

/** Рішення автора 14.11 (питання з довідки): АВТО = автопілот + передача; одна опція сповіщень; автокопія ADI у теці позивного. */
public class AuthorDecisionsTest {
    static int fails = 0, n = 0;
    static void check(String w, boolean ok) { n++; if (!ok) fails++; System.out.println((ok ? "  ✓ " : "  ✗ ") + w); }
    static final Map<String, byte[]> saved = new HashMap<String, byte[]>();
    static final class P implements App.Platform, App.Files {
        public Station.AudioOut audioOut() { return new Station.AudioOut() { public int rate() { return 48000; } public void play(float[] w) { } public void stop() { } }; }
        public Station.Ptt ptt() { return new Station.Ptt() { public void ptt(boolean on) { } }; }
        public boolean setDial(long hz) { return true; }
        public byte[] asset(String nm) { return null; }
        public String save(String name, byte[] data) { saved.put(name, data); return name; }
        public byte[] load(String name) { return saved.get(name); }
    }
    static String cmd(App app, String q) { return new String(app.handle(new Http.Request("POST", "/api/cmd?c=" + q)).body, java.nio.charset.StandardCharsets.UTF_8); }

    public static void main(String[] a) throws Exception {
        File db = File.createTempFile("decide", ".db"); db.delete();
        JdbcDb jd = new JdbcDb(db.getPath());
        new ua.ft8ua.core.db.LogStore(jd).create();
        new ua.ft8ua.core.db.LogStore(jd).setSetting("phone_alerts", "0");
        new ua.ft8ua.core.db.LogStore(jd).setSetting("notify", "1");
        new ua.ft8ua.core.db.LogStore(jd).setSetting("autopilot", "1");
        App app = new App(jd, new P(), System::currentTimeMillis);

        System.out.println("Сповіщення — одна опція");
        check("була ввімкнена одна з двох — phone_alerts увімкнено", "1".equals(app.setting("phone_alerts", "?")));
        check("стара опція notify прибрана", app.store.setting("notify") == null);
        check("в Опціях немає p.notify, є p.phone_alerts", !AppOpts.json(app).contains("\"p.notify\"") && AppOpts.json(app).contains("\"p.phone_alerts\""));

        System.out.println("АВТО = автопілот + передача");
        check("після запуску АВТО вимкнено (передача — лише натисканням)", !app.qso.autopilot && !app.qso.activated());
        String r = cmd(app, "auto&v=1");
        check("без позивного й VOX АВТО не вмикається: " + r, !app.qso.activated() && r.contains("\"ok\":false"));
        cmd(app, "set&k=callsign&v=UT3UTX"); cmd(app, "set&k=grid&v=KO50");
        r = cmd(app, "auto");
        check("VOX не підтверджено — АВТО просить підтвердження, передачі немає", !app.qso.activated());
        cmd(app, "vox&b=" + app.qso.band);
        r = cmd(app, "auto");
        check("АВТО: автопілот і передача увімкнені разом (CQ): " + r, app.qso.autopilot && app.qso.activated() && "CQ".equals(app.qso.target()));
        cmd(app, "auto");
        check("АВТО вимкнено — передачу теж", !app.qso.autopilot && !app.qso.activated());
        cmd(app, "auto&v=1"); cmd(app, "tx&v=0");
        check("TX вимкнено — АВТО теж", !app.qso.autopilot && !app.qso.activated());
        app.qso.autopilot = true; app.qso.setActivated(false); // увімкнено з Опцій без передачі
        cmd(app, "auto");
        check("АВТО світиться без передачі — натискання запускає, а не гасить", app.qso.autopilot && app.qso.activated());
        cmd(app, "stop");

        System.out.println("П30: виклик з карти (з підтвердженням на екрані)");
        r = cmd(app, "callwait&call=UT0TST");
        check("станції не чути — виклик чекає, передачі немає: " + r, "UT0TST".equals(app.qso.pendCall) && !app.qso.activated() && r.contains("не чути"));
        app.onDecoded(app.cycle.now(), Arrays.asList(new Rx("CQ DL1ABC JO62", -12, 0.1f, 900, 0, 7074000, false)), true);
        check("інша станція — далі чекаємо", "UT0TST".equals(app.qso.pendCall) && !app.qso.activated());
        app.onDecoded(app.cycle.now(), Arrays.asList(new Rx("CQ UT0TST KN88", -10, 0.1f, 1200, 0, 7074000, false)), true);
        check("станцію почули — кличемо її, TX увімкнено", "UT0TST".equals(app.qso.target()) && app.qso.activated() && app.qso.pendCall.isEmpty());
        cmd(app, "stop");
        r = cmd(app, "callwait&call=UT0TST");
        check("станцію чути зараз — одразу виклик, як дотик до рядка: " + r, "UT0TST".equals(app.qso.target()) && app.qso.activated() && r.contains("Виклик UT0TST"));
        cmd(app, "stop");
        cmd(app, "callwait&call=SP9UPH"); cmd(app, "stop");
        check("«Стоп» скасовує очікуваний виклик", app.qso.pendCall.isEmpty());

        System.out.println("Автокопія ADI — Завантаження/FT8UA/<позивний>/");
        check("ім'я: UT3UTX/ft8ua_log.adi", app.logGuard.adiName().equals("UT3UTX/ft8ua_log.adi"));
        app.qso.myCall = "UT3UTX/P";
        check("дробовий позивний — UT3UTX_P/", app.logGuard.adiName().equals("UT3UTX_P/ft8ua_log.adi"));
        app.qso.myCall = "";
        check("позивного немає — без підтеки", app.logGuard.adiName().equals("ft8ua_log.adi"));
        app.qso.myCall = "UT3UTX";
        check("App.subDir: одна безпечна підтека", App.subDir("UT3UTX/x.adi").equals("UT3UTX") && App.subDir("x.adi").isEmpty()
                && App.subDir("../x.adi").isEmpty() && App.subDir("a/b/x.adi").isEmpty() && App.subDir("/x.adi").isEmpty());
        saved.put("ft8ua_log.adi", "<call:6>UA1AAA <eor> <call:6>UA1BBB <eor>".getBytes("UTF-8"));
        app.logGuard.check();
        check("стара копія без підтеки знаходиться (перехід): бракує " + app.lgMissing, app.lgMissing == 2);

        System.out.println(fails == 0 ? "РІШЕННЯ АВТОРА: УСІ " + n + " ПЕРЕВІРОК ЗЕЛЕНІ" : "РІШЕННЯ АВТОРА: ПРОВАЛЕНО " + fails);
        System.exit(fails == 0 ? 0 : 1);
    }
}
