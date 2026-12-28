package ua.ft8ua.core;

import ua.ft8ua.core.web.Http;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * П34: обмін з іншими програмами (логери) по UDP: стан, розшифровки, записані QSO; від них — виклик станції, зупинка TX, повтор розшифровок.
 * Вимкнено за замовчуванням (Опції → Журнал). Свій потік (Bg) — приймання; надсилання — з потоку, де подія. Помилки мережі — лише в журнал подій.
 * Приймаємо лише з адреси, куди надсилаємо, або з цього ж пристрою: чужі в мережі передачею не керують.
 */
final class UdpLink {
    static final String DEF_ADDR = "127.0.0.1:2237";
    private static final int KEEP = 200;
    private final App app;
    private volatile DatagramSocket sock;
    private volatile InetSocketAddress dest;
    private volatile String openFor = "";
    private volatile Thread worker;
    private volatile boolean closed;
    private long beatAt;
    private String lastStatus = "", tgtFor = "", tgtGrid = "";
    /** Останні розшифровки для повтору: {слот (мс), Rx, вид}. */
    private final List<Object[]> recent = new ArrayList<Object[]>();

    UdpLink(App app) { this.app = app; }

    boolean on() { return "1".equals(app.setting("udp_on", "0")); }
    String addr() { return app.setting("udp_addr", DEF_ADDR); }

    /** «хост:порт» → {хост, порт} або null. */
    static Object[] parse(String v) {
        String s = v == null ? "" : v.trim();
        int i = s.lastIndexOf(':');
        if (i <= 0 || i == s.length() - 1 || s.length() > 255) return null;
        String h = s.substring(0, i).trim(), p = s.substring(i + 1).trim();
        if (h.startsWith("[") && h.endsWith("]")) h = h.substring(1, h.length() - 1);
        if (!h.matches("[A-Za-z0-9.:_-]+") || !p.matches("[0-9]{1,5}")) return null;
        int port = Integer.parseInt(p);
        return port < 1 || port > 65535 ? null : new Object[]{h, port};
    }

    /** Пункти розділу «Журнал». */
    static void opts(App app, AppOpts.J j) {
        j.item("b", "x.udp", "Інші програми (UDP)", "Для логерів UR5EQF, Log4OM, JTAlert, GridTracker").v(app.udp.on()).end();
        j.item("t", "x.udpaddr", "Адреса й порт (UDP)", "Типово 127.0.0.1:2237 — програма на цьому пристрої").v(app.udp.addr()).f("ph", DEF_ADDR).end();
    }

    /** Опції: «x.udp» (так/ні) і «x.udpaddr» (хост:порт). */
    String set(String k, String v) {
        if (k.equals("x.udp")) {
            boolean en = "1".equals(v) || "true".equals(v);
            app.set("udp_on", en ? "1" : "0");
            tick();
            return App.ok(true, en ? "Обмін з іншими програмами увімкнено" : "Обмін з іншими програмами вимкнено");
        }
        Object[] a = parse(v);
        if (a == null) return App.ok(false, "Адреса: хост:порт, напр. " + DEF_ADDR);
        String s = a[0] + ":" + a[1];
        app.set("udp_addr", s);
        tick();
        return App.ok(true, "Збережено");
    }

    /** Раз на секунду (App.tick): запустити/перезапустити потік, Heartbeat раз на 15 с, Status при зміні. */
    void tick() {
        if (closed) return;
        boolean en = on();
        String a = addr();
        Thread w = worker;
        if (!en || !a.equals(openFor)) { if (w != null) stop(); if (!en) return; }
        if (worker == null || !worker.isAlive()) { final String fa = a; openFor = a; worker = Bg.start(new Runnable() { public void run() { loop(fa); } }, "ft8ua-udp"); return; }
        if (sock == null) return;
        long now = System.currentTimeMillis();
        if (now - beatAt >= 15000) { beatAt = now; send(UdpWire.heartbeat()); lastStatus = ""; }
        status();
    }

    private void status() {
        QsoEngine q = app.qso;
        String t = q.target();
        String dx = t == null || "CQ".equals(t) ? "" : t;
        if (!dx.equals(tgtFor)) { tgtFor = dx; tgtGrid = dx.isEmpty() ? "" : gridOf(dx); }
        String mode = app.station.ft4() ? "FT4" : "FT8", tx = app.station.txText();
        boolean txOn = q.activated(), txNow = app.station.transmitting();
        int hz = Math.round(q.txHz);
        String sig = q.band + "|" + mode + "|" + dx + "|" + txOn + "|" + txNow + "|" + hz + "|" + q.myCall + "|" + q.myGrid + "|" + tx;
        if (sig.equals(lastStatus)) return;
        lastStatus = sig;
        send(UdpWire.status(q.band, mode, dx, "", txOn, txNow, hz, hz, q.myCall, q.myGrid, tgtGrid, tx));
    }

    private String gridOf(String call) {
        try { List<Object[]> r = app.db.query("SELECT grid FROM call_grid WHERE call = ?", call); return r.isEmpty() || r.get(0)[0] == null ? "" : String.valueOf(r.get(0)[0]); }
        catch (Throwable e) { Report.err("UDP: локатор", e); return ""; }
    }

    /** Нові розшифровки циклу. */
    void decoded(long slot, List<Rx> fresh) {
        if (sock == null || fresh == null) return;
        long st = app.cycle.startOf(slot);
        String m = app.station.ft4() ? "+" : "~";
        for (Rx r : fresh) {
            synchronized (recent) { recent.add(new Object[]{st, r, m}); while (recent.size() > KEEP) recent.remove(0); }
            send(UdpWire.decode(true, st, r, m));
        }
    }

    /** QSO записано в журнал (тестовий ефір — не надсилаємо). */
    void logged(QsoEngine.Qso q, ua.ft8ua.core.db.LogStore.Qso x) {
        if (sock == null || TestAir.MARK.equals(x.comment)) return;
        long on = q.start == 0 ? q.end : q.start;
        send(UdpWire.logged(q.end, x.call, x.grid, q.band, x.mode, x.rstSent, x.rstRcvd, app.setting("tx_pwr", ""), x.comment, on, x.station, x.myGrid,
                q.stx > 0 ? q.rstS + " " + String.format(Locale.ROOT, "%04d", q.stx) : "", q.stx > 0 ? q.rstR + " " + q.xr : ""));
        try {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            Adif.write(app.db, bo, x.station, " WHERE uuid = ?", new Object[]{x.uuid});
            send(UdpWire.loggedAdif(new String(bo.toByteArray(), java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Throwable e) { Report.err("UDP: ADIF", e); }
    }

    void send(byte[] b) {
        DatagramSocket s = sock;
        InetSocketAddress d = dest;
        if (s == null || d == null) return;
        try { s.send(new DatagramPacket(b, b.length, d)); } catch (Throwable e) { Report.err("UDP: надсилання на " + openFor, e); }
    }

    /** Потік: відкрити сокет, приймати команди до вимкнення/зміни адреси/виходу. */
    private void loop(String a) {
        DatagramSocket s = null;
        try {
            Object[] p = parse(a);
            if (p == null) { Report.ev("UDP: невірна адреса " + a); return; }
            InetAddress h = InetAddress.getByName((String) p[0]);
            s = h.isLoopbackAddress() ? new DatagramSocket(0, InetAddress.getLoopbackAddress()) : new DatagramSocket(); // на цей пристрій — і слухаємо лише його
            s.setSoTimeout(500);
            dest = new InetSocketAddress(h, (Integer) p[1]);
            sock = s;
            Report.ev("UDP: обмін з іншими програмами — " + a);
            beatAt = 0; lastStatus = "";
            byte[] buf = new byte[4096];
            while (!closed && !Thread.currentThread().isInterrupted() && a.equals(openFor) && sock == s) {
                DatagramPacket pk = new DatagramPacket(buf, buf.length);
                try { s.receive(pk); } catch (SocketTimeoutException t) { continue; }
                if (!trusted(pk.getAddress(), h)) { foreign(pk.getAddress()); continue; }
                try { onPacket(new UdpWire.R(pk.getData(), pk.getLength())); } catch (RuntimeException e) { Report.err("UDP: розбір пакета", e); }
            }
        } catch (Throwable e) {
            if (!closed) Report.err("UDP: " + a, e);
        } finally {
            if (sock == s) { sock = null; dest = null; }
            if (s != null) s.close();
        }
    }

    private long foreignAt;
    /** Чужий пакет — у журнал подій не частіше разу на хвилину. */
    private void foreign(InetAddress a) {
        long now = System.currentTimeMillis();
        if (now - foreignAt < 60000) return;
        foreignAt = now;
        Report.ev("UDP: пакет з чужої адреси " + a.getHostAddress() + " — пропущено");
    }

    static boolean trusted(InetAddress from, InetAddress dest) { return from != null && (from.isLoopbackAddress() || from.equals(dest)); }

    void onPacket(UdpWire.R r) {
        if (r.type == UdpWire.REPLY) {
            long tm = r.u32(); r.i32(); r.f64(); long df = r.u32(); r.str();
            String text = r.str();
            reply(tm, df, text);
        } else if (r.type == UdpWire.HALT) {
            Report.ev("UDP: зупинка передачі");
            cmd("stop", null);
        } else if (r.type == UdpWire.REPLAY) {
            List<Object[]> l;
            synchronized (recent) { l = new ArrayList<Object[]>(recent); }
            for (Object[] o : l) send(UdpWire.decode(false, (Long) o[0], (Rx) o[1], (String) o[2]));
        } else if (r.type == UdpWire.FREE_TEXT) {
            Report.ev("UDP: вільний текст не підтримується — пропущено");
        }
    }

    /** Виклик станції — та сама дія, що дотик до рядка в «Ефірі» (команда call: VOX, фільтри, права). */
    private void reply(long tm, long df, String text) {
        App.Heard best = null;
        String t = text == null ? "" : text.trim().replaceAll(" +", " ");
        synchronized (app.heard) {
            for (int i = app.heard.size() - 1; i >= 0; i--) {
                App.Heard h = app.heard.get(i);
                if (!h.rx.text.equals(t)) continue;
                if (best == null) best = h;
                if (Math.floorMod(app.cycle.startOf(h.slot), UdpWire.DAY) / 1000 == tm / 1000 || Math.abs(Math.round(h.rx.freqHz) - df) <= 3) { best = h; break; }
            }
        }
        if (best == null) { Report.ev("UDP: виклик — повідомлення вже немає в списку: " + t); return; }
        String res = cmd("call", best.key());
        Report.ev("UDP: виклик за «" + t + "» — " + res);
    }

    private String cmd(String c, String k) {
        Http.Request r = new Http.Request("POST", "/api/cmd");
        r.params.put("c", c);
        if (k != null) r.params.put("k", k);
        r.headers.put("User-Agent", "UDP");
        try { return Commands.cmd(app, r); } catch (Throwable e) { Report.err("UDP: команда " + c, e); return ""; }
    }

    private void stop() {
        Thread w = worker;
        worker = null;
        openFor = "";
        DatagramSocket s = sock;
        sock = null; dest = null;
        if (s != null) s.close();
        if (w != null) w.interrupt();
    }

    /** Вихід з програми: Close і закрити сокет. */
    void close() {
        if (sock != null) send(UdpWire.close());
        closed = true;
        stop();
    }
}
