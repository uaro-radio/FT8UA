package ua.ft8ua.core;

import java.util.List;

/** П30 (тестер 2.12): виклик станції з карти — команда callwait (Commands) і очікування станції, якої зараз не чути. */
final class MapCall {
    private MapCall() { }

    /** П30: очікуваний виклик з карти — станцію почули: та сама дія, що дотик до її рядка (callStation + TX). 10 хв — забуваємо. Без замка app (К4). */
    static void check(App app, List<Rx> fresh) {
        QsoEngine qso = app.qso;
        String p = qso.pendCall;
        if (p.isEmpty()) return;
        if (app.cycle.now() - qso.pendSince > PEND_MS) { qso.pendCall = ""; Report.ev("Виклик " + p + " з карти скасовано: не чути 10 хв"); return; }
        if (qso.running() && qso.order() >= 2 && !p.equals(qso.target())) return; // триває QSO з іншою станцією — чекаємо кінця
        for (Rx r : fresh) {
            if (!p.equalsIgnoreCase(r.from)) continue;
            qso.pendCall = "";
            if (qso.txBlocked() || !app.lamp.voxOk() || app.block().blocked(r.from)) { Report.ev("Виклик " + p + " з карти: передачу не ввімкнено (позивний, трансивер чи фільтр)"); return; }
            if (!qso.activated()) qso.setActivated(true);
            qso.callStation(r);
            Report.ev("Виклик " + p + " з карти: станцію чути — кличу");
            return;
        }
    }
    static final long PEND_MS = 10 * 60 * 1000L;

    /** П30: остання розшифровка від станції (не старша maxMs) — для виклику з карти. */
    static App.Heard lastFrom(App app, String call, long maxMs) {
        long now = app.cycle.now();
        synchronized (app.heard) { for (int i = app.heard.size() - 1; i >= 0; i--) { App.Heard h = app.heard.get(i); if (now - h.slot > maxMs) return null; if (call.equalsIgnoreCase(h.rx.from)) return h; } }
        return null;
    }
}
