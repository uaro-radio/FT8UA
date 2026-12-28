package ua.ft8ua.core;

/**
 * 1.0 LogGuard і AdiBackup: автокопія журналу «ft8ua_log.adi» після кожного QSO і захист від втрати журналу.
 * Користувач сам видалив/очистив (App.shrinkOk) — зменшення не тривога; інакше пропонуємо повернути з автокопії (App.lgMissing).
 * Винесено з App (код 10/10, K8) без зміни поведінки.
 */
final class LogGuard {
    private final App app;
    LogGuard(App app) { this.app = app; }

    private volatile boolean adiPending;
    /** П22 (1.12): куди востаннє записано автокопію (як повернула оболонка) — для рядка в «Журналі». */
    volatile String lastPath = "";

    /** П22: відомості для «Журнал» → «Файл журналу»: автокопія увімкнена, де лежить, скільки QSO. */
    String info(boolean remote) {
        String p = lastPath;
        if (p.isEmpty() || remote) p = "Завантаження/FT8UA/" + adiName(); // через сайт — без повного шляху (ім'я користувача ОС)
        return new Json().obj().kv("ok", true).kv("auto", !"0".equals(app.setting("adi_backup", "1"))).kv("path", p)
                .kv("n", (int) App.num(app.setting(countKey(), "-1"), -1)).kv("open", app.pf instanceof App.Files && ((App.Files) app.pf).canReveal()).end().toString();
    }

    /** Автокопія на всіх платформах — «Завантаження/FT8UA/<ПОЗИВНИЙ>/ft8ua_log.adi» (14.11, автор); позивного ще немає — «Завантаження/FT8UA/ft8ua_log.adi». */
    String adiName() {
        String c = app.qso.myCall == null ? "" : app.qso.myCall.trim().toUpperCase(java.util.Locale.ROOT).replace('/', '_');
        return c.matches("[A-Z0-9_-]{1,20}") ? c + "/ft8ua_log.adi" : "ft8ua_log.adi";
    }

    /** Автокопія: своя тека позивного, інакше стара (до 14.11 — без підтеки). */
    private byte[] loadCopy() {
        App.Files f = (App.Files) app.pf;
        byte[] b = f.load(adiName());
        return b != null ? b : f.load("ft8ua_log.adi");
    }

    /** 0.1.8 (№36, тестер): «Дописувати нові QSO» — як WSJT-X: нові QSO в кінець файлу; файлу немає (перейменували) — новий лише з новими. */
    private String lastKey() { String n = adiName(); return n.indexOf('/') < 0 ? "adi_last" : "adi_last." + n.substring(0, n.indexOf('/')); }
    private long maxId() { Object v = app.db.query("SELECT MAX(id) FROM qso").get(0)[0]; return v == null ? 0 : ((Number) v).longValue(); }
    /** Опцію ввімкнено: дописувати з наступного QSO. */
    void appendFrom() { app.set(lastKey(), String.valueOf(maxId())); }
    private void append() throws java.io.IOException {
        long last = (long) App.num(app.setting(lastKey(), "-1"), -1), mx = maxId();
        if (last < 0) { app.set(lastKey(), String.valueOf(mx)); return; }
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        Adif.write(app.db, bo, app.qso.myCall, " WHERE deleted = 0 AND id > ? AND id <= ?", new Object[]{last, mx});
        byte[] add = bo.toByteArray();
        if (eors(add) == 0) { app.set(lastKey(), String.valueOf(mx)); return; }
        App.Files f = (App.Files) app.pf;
        byte[] old = f.load(adiName()), data = add;
        if (old != null && old.length > 0) {
            String a = new String(add, java.nio.charset.StandardCharsets.UTF_8);
            int h = a.toUpperCase(java.util.Locale.ROOT).indexOf("<EOH>");
            byte[] recs = a.substring(h < 0 ? 0 : a.indexOf('\n', h) + 1).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            boolean nl = old[old.length - 1] == '\n';
            data = new byte[old.length + (nl ? 0 : 1) + recs.length];
            System.arraycopy(old, 0, data, 0, old.length);
            if (!nl) data[old.length] = '\n';
            System.arraycopy(recs, 0, data, old.length + (nl ? 0 : 1), recs.length);
        }
        String at = f.save(adiName(), data);
        if (at != null) { lastPath = at; app.set(lastKey(), String.valueOf(mx)); saveFail = false; }
        else if (!saveFail) { saveFail = true; Report.ev("Автокопія ADI: не записано"); app.note("Автокопію журналу не записано — збережіть журнал вручну (Опції → Журнал)"); }
    }

    /** Лічильник QSO в автокопії — свій для кожного позивного (своя тека). */
    private String countKey() { String n = adiName(); return n.indexOf('/') < 0 ? "adi_count" : "adi_count." + n.substring(0, n.indexOf('/')); }

    static int eors(byte[] b) {
        int k = 0;
        for (int i = 0; i + 4 < b.length; i++) if (b[i] == '<' && (b[i + 1] | 0x20) == 'e' && (b[i + 2] | 0x20) == 'o' && (b[i + 3] | 0x20) == 'r' && b[i + 4] == '>') k++;
        return k;
    }

    /** Після запуску: автокопія є і в ній більше QSO, ніж у журналі (нове встановлення, збій бази) — запропонувати повернути. */
    void check() {
        if (!(app.pf instanceof App.Files) || app.dev.active()) return;
        byte[] b = loadCopy();
        if (b == null) return;
        int k = eors(b), n = ((Number) app.db.query("SELECT COUNT(*) FROM qso WHERE deleted = 0").get(0)[0]).intValue();
        if (k > n && shrank()) { backupSoon(); return; } // В7: користувач видалив, а автокопію не встигли перезаписати до виходу
        if (k > n) { app.lgMissing = k - n; Report.ev("Захист журналу: в автокопії " + k + ", у журналі " + n); }
    }

    String restore() {
        byte[] b = app.pf instanceof App.Files ? loadCopy() : null;
        if (b == null || eors(b) == 0) return "!Автокопію «FT8UA/" + adiName() + "» не знайдено — виберіть файл в «Опції → Журнал → Імпорт журналу (ADI)»";
        if (app.impPct >= 0 && app.impPct < 100) return "!Імпорт уже триває";
        try {
            java.io.File f = java.io.File.createTempFile("ft8ua_restore", ".adi");
            java.nio.file.Files.write(f.toPath(), b);
            WebApi.runImport(app, f, true);
            return "Повертаю зв'язки з автокопії…";
        } catch (Throwable e) { return "!Помилка: " + e.getMessage(); }
    }

    /** В7: користувач сам зменшив журнал (видалення, очищення, скасування імпорту, тестові QSO) — прапорець у базі, щоб пережив перезапуск; автокопію — перезаписати. */
    void userShrank() {
        app.shrinkOk = true;
        app.set("adi_shrink", "1");
        backupSoon();
    }

    private boolean saveFail;

    boolean shrank() { return "1".equals(app.setting("adi_shrink", "0")); }

    /** 1.0 AdiBackup: після кожного QSO весь журнал — у «Завантаження/FT8UA/<ПОЗИВНИЙ>/ft8ua_log.adi» (у фоні, не частіше раз на 5 с). */
    void backupSoon() {
        if ("0".equals(app.setting("adi_backup", "1")) || !(app.pf instanceof App.Files) || adiPending) return;
        adiPending = true;
        Bg.start(new Runnable() { public void run() {
            try {
                Thread.sleep(5000);
                adiPending = false;
                if ("1".equals(app.setting("adi_append", "0"))) { append(); return; } // 0.1.8 (№36)
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                Adif.write(app.db, bo, app.qso.myCall);
                byte[] data = bo.toByteArray();
                int n = eors(data), prev = (int) App.num(app.setting(countKey(), "-1"), -1);
                if (prev > n && !app.shrinkOk && !shrank()) { // 1.0 LogGuard: журнал коротший за автокопію — автокопію не перезаписуємо
                    app.lgMissing = prev - n;
                    Report.ev("Автокопію ADI не перезаписано: у журналі " + n + ", в автокопії " + prev);
                    return;
                }
                app.shrinkOk = false;
                String at = ((App.Files) app.pf).save(adiName(), data); if (at != null) { lastPath = at; app.set(countKey(), String.valueOf(n)); app.set("adi_shrink", "0"); app.lgMissing = 0; saveFail = false; }
                else if (!saveFail) { saveFail = true; Report.ev("Автокопія ADI: не записано"); app.note("Автокопію журналу не записано — збережіть журнал вручну (Опції → Журнал)"); } // 24.11: раніше — мовчки
            } catch (Throwable e) { adiPending = false; Report.ev("Автокопія ADI: " + e); }
        } }, "ft8ua-adi");
    }
}
