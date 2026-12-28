package ua.ft8ua.core;

import java.util.List;

/** Перевірки розшифровок циклу щодо цілі QSO (винесено з QsoEngine, межа розміру файлу). Викликаються під монітором автомата. */
final class QsoScan {
    private QsoScan() { }

    /**
     * B2: ціль цього циклу почала або веде QSO з іншою станцією (локатор, рапорт, R+рапорт — не нам), а нам не відповіла.
     * RR73/73 іншому — це кінець чужого QSO (ціль може прийти до нас), CQ — не QSO: тоді null.
     */
    static String busyWith(QsoEngine e, List<Rx> msgs) {
        String other = null;
        for (Rx m : msgs) {
            if (m.seq == e.mySeq || !QsoEngine.fromTarget(m.from, e.target)) continue;
            if (e.isMe(m.to)) return null; // нам теж відповідає — не відпускаємо
            if (m.isCQ() || m.to.length() < 3) continue;
            int o = m.order();
            if (o >= 1 && o <= 3) other = m.to;
        }
        return other;
    }

    /**
     * 22.11 п.7 (тестер): ціль працює з іншим, опція «чекати» — мовчимо до 3 хв (true — далі лише «хто кличе мене»).
     * Звільнилась — лише коли її чути: CQ, RR73/73 іншому або виклик мені (не «просто не розшифровано» — рецензія 1.12).
     */
    static boolean holdBusy(QsoEngine e, String other, List<Rx> msgs, long now) {
        boolean same = !e.waitCall.isEmpty() && e.waitCall.equals(e.target);
        if (!e.waitBusy || !e.autopilot || e.order > 2) { e.waitCall = ""; return false; }
        if (same && now - e.waitSince >= 180000L) { e.waitCall = ""; Report.ev("Автопілот: " + e.target + " — чекав 3 хв"); return false; }
        if (other != null) {
            if (!same) { e.waitCall = e.target; e.waitSince = now; Report.ev("Автопілот: " + e.target + " працює з " + other + " — чекаю, доки закінчить"); }
            return true;
        }
        if (same && free(e, msgs)) { Report.ev("Автопілот: " + e.target + " закінчив — кличу знову"); e.noReplyCount = 0; e.waitCall = ""; }
        return false;
    }

    /** Ціль чути вільною: CQ, кінець чужого QSO (RR73/73) або кличе мене. */
    static boolean free(QsoEngine e, List<Rx> msgs) {
        for (Rx m : msgs) {
            if (m.seq == e.mySeq || !QsoEngine.fromTarget(m.from, e.target)) continue;
            if (m.isCQ() || e.isMe(m.to) || m.order() >= 4) return true;
        }
        return false;
    }

    /** Не передавати в цей слот (лише з автопілотом): кличемо ціль, що ще працює з іншим (п.7), або пауза CQ (п.6). */
    static boolean mute(QsoEngine e, long now) {
        if (!e.autopilot) return false;
        return (e.waitBusy && e.order <= 2 && !e.waitCall.isEmpty() && e.waitCall.equals(e.target)) || (e.order == 6 && e.cqPauseUntil > now);
    }

    /** 0 — ціль кличе мене; 1 — від цілі нічого; >1 — ціль кличе інших. */
    static int callsMe(QsoEngine e, List<Rx> msgs) {
        int n = 1;
        for (int i = msgs.size() - 1; i >= 0; i--) {
            Rx m = msgs.get(i);
            if (m.seq == e.mySeq) continue;
            if (e.isMe(m.to) && QsoEngine.fromTarget(m.from, e.target)) return 0;
            if (QsoEngine.fromTarget(m.from, e.target)) n++;
        }
        return n;
    }

    /** 0.1.8 (№44, тестер): на CQ відповіли двоє — другого (за тим самим порядком) у чергу; після QSO автопілот кличе його. */
    static void queueSecond(QsoEngine e, List<Rx> msgs, Rx best) {
        Rx sec = null;
        int secR = Integer.MIN_VALUE, secS = Integer.MIN_VALUE;
        for (int i = msgs.size() - 1; i >= 0; i--) {
            Rx m = msgs.get(i);
            if (m.from.equals(best.from) || e.excludedMsg(m) || e.env.huntSkip(m.from) || !e.isMe(m.to) || m.extra.trim().equals("73")) continue;
            int r = e.env.rarity(m.from);
            if (sec == null || r > secR || (r == secR && m.snr > secS)) { sec = m; secR = r; secS = m.snr; }
        }
        if (sec != null) { e.queued = sec; e.queuedAt = e.env.now(); Report.ev("Автопілот: " + sec.from + " — у черзі після " + best.from); }
    }
    static boolean callQueued(QsoEngine e) {
        Rx q = e.queued;
        if (q == null || !e.autopilot || !e.activated || e.haveTarget()) return false;
        e.queued = null;
        if (e.env.now() - e.queuedAt > 3 * 60 * 1000L || q.band != e.band || e.env.excluded(q.from) || e.env.workedTodayOnBand(q.from)) return false; // застаріла чи вже є QSO
        Report.ev("Автопілот: кличу " + q.from + " з черги");
        e.setTransmit(q.from, q.freqHz, q.seq, q.snr, QsoEngine.next(q.order()), q.extra);
        return true;
    }
}
