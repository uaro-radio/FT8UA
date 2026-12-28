package ua.ft8ua.core;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * П28 (тестер 1.12): «вже працював» береться з журналу FT8UA, а зв'язки тестера — у журналі WSJT-X / JTDX.
 * ПК: знайти wsjtx_log.adi цих програм і запропонувати в «Журналі» імпорт (рядок, не майстер). Відмова чи імпорт — більше не питати
 * про цей файл. Телефон: цих програм немає — нічого не шукаємо.
 */
final class OtherLogs {
    private OtherLogs() { }

    /** {назва, файл} — де WSJT-X і JTDX тримають журнал (Windows, Linux, macOS). */
    static List<String[]> candidates() {
        List<String[]> l = new ArrayList<String[]>();
        String home = System.getProperty("user.home", ""), la = System.getenv("LOCALAPPDATA");
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String[][] apps = {{"WSJT-X", "WSJT-X"}, {"JTDX", "JTDX"}};
        for (String[] a : apps) {
            String dir = os.contains("win") ? (la == null ? "" : la + File.separator + a[1])
                    : os.contains("mac") ? home + "/Library/Application Support/" + a[1] : home + "/.local/share/" + a[1];
            if (!dir.isEmpty()) l.add(new String[]{a[0], dir + File.separator + "wsjtx_log.adi"});
        }
        String t = System.getProperty("ft8ua.otherlog"); // лише тести: свій файл замість справжніх тек
        if (t != null) { l.clear(); l.add(new String[]{"WSJT-X", t}); }
        return l;
    }

    /** Перший знайдений журнал, про який ще не питали: {назва, шлях, QSO}; null — нема чого пропонувати. */
    static String[] find(App app) {
        if ("phone".equals(app.deviceKind)) return null;
        String done = app.setting("olog_done", "");
        for (String[] c : candidates()) {
            File f = new File(c[1]);
            if (!f.isFile() || f.length() < 50 || done.contains("|" + f.getAbsolutePath() + "|")) continue;
            int n = count(f);
            if (n > 0) return new String[]{c[0], f.getAbsolutePath(), String.valueOf(n)};
        }
        return null;
    }

    /** Кількість записів (<EOR>) — для підказки «N QSO». */
    static int count(File f) {
        int n = 0;
        try (java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(f))) {
            int st = 0, b;
            final String eor = "<eor>";
            while ((b = in.read()) >= 0) {
                char ch = Character.toLowerCase((char) b);
                st = ch == eor.charAt(st) ? st + 1 : ch == '<' ? 1 : 0;
                if (st == eor.length()) { n++; st = 0; }
            }
        } catch (Throwable e) { return 0; }
        return n;
    }

    static String json(App app) {
        String[] f = find(app);
        Json j = new Json().obj().kv("ok", true);
        if (f != null) j.kv("name", f[0]).kv("path", f[1]).kv("n", Integer.parseInt(f[2]));
        return j.end().toString();
    }

    /** Більше не питати про цей файл. */
    static void done(App app, String path) {
        String d = app.setting("olog_done", "");
        if (!d.contains("|" + path + "|")) app.set("olog_done", (d.isEmpty() ? "|" : d) + path + "|");
    }

    /** «Імпортувати»: копія (імпорт видаляє свій файл) → звичайний імпорт у фоні; «Ні» — лише запам'ятати. */
    static String act(App app, boolean imp) {
        String[] f = find(app);
        if (f == null) return App.ok(false, "Журнал іншої програми не знайдено");
        if (imp && app.impPct >= 0 && app.impPct < 100) return App.ok(false, "Імпорт уже триває"); // рецензія 1.12: не два імпорти разом
        done(app, f[1]);
        if (!imp) return App.ok(true, "");
        try {
            File tmp = File.createTempFile("ft8ua_import", ".adi");
            java.nio.file.Files.copy(new File(f[1]).toPath(), tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            WebApi.runImport(app, tmp, false);
            Report.ev("Імпорт журналу " + f[0] + ": " + f[2] + " записів");
            return App.ok(true, "Імпорт журналу " + f[0] + " розпочато");
        } catch (Throwable e) { return App.ok(false, "Не вдалося прочитати журнал " + f[0] + ": " + e.getMessage()); }
    }
}
