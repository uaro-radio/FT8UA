package ua.ft8ua.core;

/**
 * 30.11 (тестери PapaKosta, US2YW; рішення автора): вигляд «Ефіру» — однаково на телефоні, ПК і вебі.
 * Водоспад смугою над декодами, відстань і/або азимут у рядку, лише нові станції, колір рядка за статусом (US2YW; замість позначок), країни в рядку.
 * Фільтр «лише нові» — тільки показ у «Ефірі»: автопілот і «Виклик» не змінюються; хто кличе вас — видно завжди.
 */
final class AirView {
    private AirView() { }

    static void items(AppOpts.J j, App app) {
        j.item("b", "p.air_wf", "Водоспад у «Ефірі»", "Смуга водоспаду над списком декодів. Торкніться її — частота передачі. Вкладка «Спектр» лишається").v(airWf(app)).end();
        j.item("s", "p.wf_hi", "Деталізація водоспаду", "Висока — вдвічі дрібніше за частотою (видно окремі тони), трохи розмитіше в часі. На телефоні різниці майже не видно. Типово: ПК — висока, телефон — звичайна")
                .v(wfHigh(app) ? "1" : "0").opts(new String[]{"0", "1"}, new String[]{"Звичайна", "Висока"}).end();
        j.item("s", "p.air_dist", "У рядку: відстань чи азимут", "Азимут — напрямок на станцію (для спрямованої антени). Торкніться значення — короткий і довгий шлях")
                .v(app.setting("air_dist", "0")).opts(new String[]{"0", "1", "2"}, new String[]{"Відстань", "Азимут", "Відстань і азимут"}).end();
        j.item("s", "p.air_show", "Показувати в «Ефірі»", "Решта станцій ховається. Хто кличе вас — видно завжди. Автопілот це не змінює").v(app.setting("air_show", "0"))
                .opts(new String[]{"0", "1", "2", "5", "3", "4"}, new String[]{"Усі станції", "Лише нові країни", "Нові країни на діапазоні", "Нові квадрати на діапазоні", "Нові позивні", "Нові позивні на діапазоні"}).end();
        j.item("s", "p.air_kind", "Фільтр «Ефіру»", "Лише CQ — хто кличе; з RR73 і 73 — ще й ті, хто щойно закінчив QSO. Хто кличе вас — видно завжди. Приховати континенти — у розділі «Фільтр країн»").v(app.setting("air_kind", "0"))
                .opts(new String[]{"0", "1", "2"}, new String[]{"Усі", "Лише CQ", "CQ, RR73 і 73"}).end(); // 0.1.8 (№38/55)
        j.item("b", "p.air_color", "Колір рядка за статусом", "Фіолетовий — нова країна, синій — нова на діапазоні, помаранчевий — новий квадрат (локатор) на діапазоні, зелений — новий позивний, червоний — кличуть вас; CQ — жирним, жовта смуга — CQ від того, з ким уже працювали. Позначки біля країни тоді не показуються").v(!"0".equals(app.setting("air_color", "1"))).end();
        if (!"0".equals(app.setting("air_color", "1"))) for (String[] c : COLS) // П16б (тестер 30.11): свої кольори статусів
            j.item("s", "p.col_" + c[0], "Колір: " + c[1], null).v(app.setting("col_" + c[0], "")).opts(PAL_V, palLabels(c[2])).end();
        j.item("b", "p.air_cty", "Країни в рядку", "Назва країни й прапорець. Вимкнено — лише позначки «нова країна», «вже є»").v(!"0".equals(app.setting("air_cty", "1"))).end();
    }

    /** Опції → «Оформлення» (агент-довідка 1.12: шрифт і вигляд шукають там, а не в «Прийом і передача»). */
    static void look(AppOpts.J j, App app) {
        j.item("s", "p.ui_compact", "Вигляд списків", "Таблиця — рядок на станцію чи QSO без рамок, щільніше («Ефір» і «Виклик» на ПК, «Журнал» усюди). Типово: ПК — таблиця, телефон — картки")
                .v(compact(app) ? "1" : "0").opts(new String[]{"0", "1"}, new String[]{"Картки", "Таблиця"}).end(); // П18 + П24 (тестери 30.11, 1.12)
        j.item("s", "p.ui_fz", "Розмір шрифту", "Для всіх екранів. «Як у системі» — на телефоні за налаштуванням Android, на ПК — звичайний")
                .v(app.setting("ui_fz", "")).opts(new String[]{"", "0.9", "1.1", "1.25", "1.4"}, new String[]{"Як у системі", "Менший", "Більший", "Великий", "Дуже великий"}).end(); // П17а (тестер 30.11)
    }

    /** Раз на секунду (App): деталізація водоспаду й «чекати зайняту ціль» (22.11 п.7) — з Опцій. */
    static void tick(App app) {
        app.wf.setHigh(wfHigh(app));
        app.qso.waitBusy = "1".equals(app.setting("ap_wait", "0"));
    }

    /** П16б: статуси з кольором (ключ, назва, типовий колір). */
    static final String[][] COLS = {{"nk", "нова країна", "B57BEA"}, {"nb", "нова на діапазоні", "5BA4F0"}, {"ng", "новий квадрат", "F09A3E"},
            {"nc", "новий позивний", "4CC38A"}, {"me", "кличуть вас", "FF6B6B"}, {"cq", "CQ", "F2C12E"}};
    static final String[] PAL_V = {"", "B57BEA", "5BA4F0", "3CC8E0", "4CC38A", "F2C12E", "F09A3E", "FF6B6B", "F06FB0", "8A949E", "-"};
    static final String[] PAL_N = {"Типовий", "Фіолетовий", "Синій", "Блакитний", "Зелений", "Жовтий", "Помаранчевий", "Червоний", "Рожевий", "Сірий", "Без кольору"};
    static String[] palLabels(String def) {
        String[] l = PAL_N.clone();
        for (int i = 1; i < PAL_V.length; i++) if (PAL_V[i].equals(def)) l[0] = "Типовий (" + PAL_N[i].toLowerCase(java.util.Locale.ROOT) + ")";
        return l;
    }
    /** «nk=B57BEA;cq=-» — лише змінені (екран ставить змінні CSS). */
    static String colors(App app) {
        StringBuilder b = new StringBuilder();
        for (String[] c : COLS) { String v = app.setting("col_" + c[0], ""); if (v.matches("[0-9A-F]{6}|-")) b.append(c[0]).append('=').append(v).append(';'); }
        return b.toString();
    }

    /** П21 (тестер 30.11: «водоспад завжди відкритий»): смуга водоспаду в «Ефірі»; не задано — ПК увімкнено, телефон вимкнено. */
    static boolean airWf(App app) { String v = app.setting("air_wf", ""); return v.isEmpty() ? !"phone".equals(app.deviceKind) : "1".equals(v); }

    /** П18 + П24: компактний вигляд списків; не задано — ПК таблиця, телефон картки. */
    static boolean compact(App app) { String v = app.setting("ui_compact", ""); return v.isEmpty() ? !"phone".equals(app.deviceKind) : "1".equals(v); }

    /** Деталізація водоспаду (wf_hi); не задано — ПК висока, телефон звичайна. */
    static boolean wfHigh(App app) { String v = app.setting("wf_hi", ""); return v.isEmpty() ? !"phone".equals(app.deviceKind) : "1".equals(v); }

    /** Поля стану для екрана: ad — відстань/азимут, ash — що показувати, acty — країни, wfa — водоспад у «Ефірі». */
    static void state(Json j, App app) {
        j.kv("ad", (long) App.num(app.setting("air_dist", "0"), 0)).kv("ash", (long) App.num(app.setting("air_show", "0"), 0)).kv("akd", (long) App.num(app.setting("air_kind", "0"), 0))
                .kv("acty", !"0".equals(app.setting("air_cty", "1"))).kv("wfa", airWf(app)).kv("acol", !"0".equals(app.setting("air_color", "1"))).kv("ufz", app.setting("ui_fz", "").matches("0\\.9|1\\.1|1\\.25|1\\.4") ? app.setting("ui_fz", "") : "").kv("ucp", compact(app)).kv("ucol", colors(app));
    }
}
