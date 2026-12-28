package ua.ft8ua.core;

import ua.ft8ua.core.web.Http;
import ua.ft8ua.desk.JdbcDb;

import java.io.File;
import java.net.*;
import java.util.*;

/** П34: обмін з логерами по UDP — Heartbeat, Decode, QSO Logged, Logged ADIF, Close; Reply з цього пристрою кличе станцію; чужа адреса не керує. */
public class UdpLinkTest {
    static int fails = 0, n = 0;
    static void check(String w, boolean ok) { n++; if (!ok) fails++; System.out.println((ok ? "  ✓ " : "  ✗ ") + w); }
    static final class P implements App.Platform {
        public Station.AudioOut audioOut() { return new Station.AudioOut() { public int rate() { return 48000; } public void play(float[] w) { } public void stop() { } }; }
        public Station.Ptt ptt() { return new Station.Ptt() { public void ptt(boolean on) { } }; }
        public boolean setDial(long hz) { return true; }
        public byte[] asset(String nm) { return null; }
    }
    static String cmd(App app, String q) { return new String(app.handle(new Http.Request("POST", "/api/cmd?c=" + q)).body, java.nio.charset.StandardCharsets.UTF_8); }

    static App app;
    static DatagramSocket rx;
    static int appPort;

    /** Наступний пакет типу type (інші пропускаються); між спробами — секундний таймер програми. */
    static UdpWire.R recv(int type, long ms) throws Exception {
        long end = System.currentTimeMillis() + ms;
        byte[] buf = new byte[65536];
        while (System.currentTimeMillis() < end) {
            app.udp.tick();
            DatagramPacket p = new DatagramPacket(buf, buf.length);
            try { rx.receive(p); } catch (SocketTimeoutException e) { continue; }
            appPort = p.getPort();
            UdpWire.R r = new UdpWire.R(Arrays.copyOf(p.getData(), p.getLength()), p.getLength());
            if (r.type == type) return r;
        }
        return null;
    }

    public static void main(String[] a) throws Exception {
        File db = File.createTempFile("udp", ".db"); db.delete();
        JdbcDb jd = new JdbcDb(db.getPath());
        new ua.ft8ua.core.db.LogStore(jd).create();
        new ua.ft8ua.core.db.LogStore(jd).setSetting("phone_alerts", "0");
        app = new App(jd, new P(), System::currentTimeMillis);
        cmd(app, "set&k=callsign&v=UT3UTX"); cmd(app, "set&k=grid&v=KO50");
        cmd(app, "vox&b=" + app.qso.band);
        rx = new DatagramSocket(0, InetAddress.getLoopbackAddress());
        rx.setSoTimeout(200);

        System.out.println("Опції");
        check("типово вимкнено, у розділі «Журнал»", !app.udp.on() && AppOpts.json(app).contains("\"x.udp\"") && AppOpts.json(app).contains("\"x.udpaddr\""));
        check("невірна адреса — помилка", cmd(app, "set&k=x.udpaddr&v=abc").contains("\"ok\":false") && UdpLink.parse("h:70000") == null && UdpLink.parse("127.0.0.1:2237") != null);
        Http.Request net = new Http.Request("POST", "/api/cmd?c=set&k=x.udp&v=1"); net.client = "192.168.1.50";
        check("з мережі не вмикається", new String(app.handle(net).body, "UTF-8").contains("\"ok\":false") && !app.udp.on());
        cmd(app, "set&k=x.udpaddr&v=127.0.0.1:" + rx.getLocalPort());
        cmd(app, "set&k=x.udp&v=1");
        check("увімкнено", app.udp.on());

        System.out.println("Надсилання");
        UdpWire.R r = recv(UdpWire.HEARTBEAT, 5000);
        check("Heartbeat: id FT8UA, схема 3, версія", r != null && "FT8UA".equals(r.id) && r.u32() == 3 && Version.NAME.equals(r.str()));
        r = recv(UdpWire.STATUS, 3000);
        check("Status: частота, FT8, свій позивний", r != null && r.u64() == app.qso.band && "FT8".equals(r.str()));
        long slot = app.cycle.startOf(app.cycle.now());
        Rx d = new Rx("CQ UT0TST KN88", -12, 0.3f, 1234, 0, app.qso.band, false);
        app.station.events.decoded(slot, Arrays.asList(d), Arrays.asList(d), false, 100);
        r = recv(UdpWire.DECODE, 3000);
        boolean ok = r != null && r.bool() && r.u32() == Math.floorMod(slot, 86400000L) && r.i32() == -12 && Math.abs(r.f64() - 0.3) < 1e-6 && r.u32() == 1234
                && "~".equals(r.str()) && "CQ UT0TST KN88".equals(r.str()) && !r.bool() && !r.bool();
        check("Decode: новий, час слоту, SNR, Δt, Гц, «~», текст", ok);

        QsoEngine.Qso q = new QsoEngine.Qso();
        q.call = "UT0TST"; q.grid = "KN88"; q.mode = "FT8"; q.sent = -10; q.rcvd = -7; q.band = app.qso.band; q.myCall = "UT3UTX";
        q.end = 1764676800000L; q.start = q.end - 60000; // 2.12.2025 12:00 UTC
        new QsoLog(app).logQso(q);
        r = recv(UdpWire.LOGGED, 3000);
        ok = r != null && r.u64() == 2440588L + q.end / 86400000L && r.u32() == q.end % 86400000L && r.u8() == 1
                && "UT0TST".equals(r.str()) && "KN88".equals(r.str()) && r.u64() == app.qso.band && "FT8".equals(r.str()) && "-10".equals(r.str()) && "-7".equals(r.str());
        if (ok) { r.str(); r.str(); r.str(); r.u64(); r.u32(); r.u8(); r.str(); ok = "UT3UTX".equals(r.str()) && "KO50".equals(r.str()); }
        check("QSO Logged: час (юліанський день, UTC), позивний, локатор, частота, рапорти, свій позивний", ok);
        r = recv(UdpWire.LOGGED_ADIF, 3000);
        String adif = r == null ? "" : r.str();
        check("Logged ADIF: запис цього QSO", adif.contains("<CALL:6>UT0TST") && adif.contains("<EOR>") && adif.contains("<STATION_CALLSIGN:6>UT3UTX"));

        System.out.println("Прийом");
        byte[] rep = new UdpWire.W(UdpWire.REPLY).time(slot).u32(-12).f64(0.3).u32(1234).str("~").str("CQ UT0TST KN88").bool(false).u8(0).bytes();
        rx.send(new DatagramPacket(rep, rep.length, InetAddress.getLoopbackAddress(), appPort));
        for (int i = 0; i < 30 && !"UT0TST".equals(app.qso.target()); i++) Thread.sleep(100);
        check("Reply з цього пристрою — виклик станції, як дотик до рядка: " + app.qso.target(), "UT0TST".equals(app.qso.target()) && app.qso.activated());
        byte[] halt = new UdpWire.W(UdpWire.HALT).bool(false).bytes();
        rx.send(new DatagramPacket(halt, halt.length, InetAddress.getLoopbackAddress(), appPort));
        for (int i = 0; i < 30 && app.qso.activated(); i++) Thread.sleep(100);
        check("Halt Tx — передачу зупинено", !app.qso.activated());
        byte[] rp = new UdpWire.W(UdpWire.REPLAY).bytes();
        rx.send(new DatagramPacket(rp, rp.length, InetAddress.getLoopbackAddress(), appPort));
        r = recv(UdpWire.DECODE, 3000);
        check("Replay — останні розшифровки ще раз (не нові)", r != null && !r.bool());

        System.out.println("Чужа адреса");
        check("довіра: цей пристрій і адреса призначення — так, інша — ні",
                UdpLink.trusted(InetAddress.getLoopbackAddress(), InetAddress.getByName("192.0.2.1")) && UdpLink.trusted(InetAddress.getByName("192.0.2.1"), InetAddress.getByName("192.0.2.1"))
                && !UdpLink.trusted(InetAddress.getByName("192.0.2.7"), InetAddress.getByName("192.0.2.1")));
        InetAddress lan = null;
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces()))
            for (InetAddress ia : Collections.list(ni.getInetAddresses())) if (ia instanceof Inet4Address && !ia.isLoopbackAddress() && lan == null && ni.isUp()) lan = ia;
        if (lan == null) System.out.println("  (немає мережевої адреси — живу перевірку чужого пакета пропущено)");
        else {
            cmd(app, "set&k=x.udpaddr&v=192.0.2.1:2237"); // TEST-NET: сюди надсилаємо, команди звідти не прийдуть
            for (int i = 0; i < 30; i++) { app.udp.tick(); Thread.sleep(100); }
            cmd(app, "call&k=" + java.net.URLEncoder.encode(slot + "|CQ UT0TST KN88", "UTF-8"));
            int port = 0;
            for (Thread t : Bg.alive()) if (t.getName().equals("ft8ua-udp")) port = 1;
            java.lang.reflect.Field f = UdpLink.class.getDeclaredField("sock"); f.setAccessible(true);
            DatagramSocket s = (DatagramSocket) f.get(app.udp);
            if (s != null) port = s.getLocalPort();
            DatagramSocket foreign = new DatagramSocket(0, lan);
            foreign.send(new DatagramPacket(halt, halt.length, lan, port));
            Thread.sleep(1500);
            check("Halt з чужої адреси (" + lan.getHostAddress() + ") пропущено — передача триває", app.qso.activated() && port > 1 && Report.events().contains("UDP: пакет з чужої адреси"));
            foreign.close();
            cmd(app, "stop");
            cmd(app, "set&k=x.udpaddr&v=127.0.0.1:" + rx.getLocalPort());
            recv(UdpWire.HEARTBEAT, 5000);
        }

        System.out.println("Вихід");
        app.close();
        r = recv(UdpWire.CLOSE, 2000);
        check("Close при виході", r != null && "FT8UA".equals(r.id));
        boolean left = false;
        for (Thread t : Bg.alive()) if (t.getName().equals("ft8ua-udp")) left = true;
        check("потік UDP зупинено", !left);

        System.out.println(fails == 0 ? "UDP-ОБМІН: УСІ " + n + " ПЕРЕВІРОК ЗЕЛЕНІ" : "UDP-ОБМІН: ПРОВАЛЕНО " + fails);
        System.exit(fails == 0 ? 0 : 1);
    }
}
