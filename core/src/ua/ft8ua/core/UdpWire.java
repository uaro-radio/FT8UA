package ua.ft8ua.core;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * П34: формат пакетів обміну з логерами (UDP, потік Qt QDataStream, big-endian). Власна реалізація за описом формату.
 * Заголовок: magic 0xADBCCBDA, схема 2, тип, id програми. Рядок — quint32 довжина + байти UTF-8 (0xFFFFFFFF — порожній/null).
 * QTime — мс від півночі UTC (quint32); QDateTime — юліанський день (qint64) + мс (quint32) + вид часу (quint8, 1 — UTC); bool — 1 байт.
 */
final class UdpWire {
    private UdpWire() { }

    static final int MAGIC = 0xADBCCBDA, SCHEMA = 2;
    static final int HEARTBEAT = 0, STATUS = 1, DECODE = 2, REPLY = 4, LOGGED = 5, CLOSE = 6, REPLAY = 7, HALT = 8, FREE_TEXT = 9, LOGGED_ADIF = 12;
    static final String ID = "FT8UA";
    /** Юліанський день 1970-01-01. */
    static final long JD_1970 = 2440588L;
    static final long DAY = 86400000L;

    /** Будівник пакета. */
    static final class W {
        final ByteArrayOutputStream bo = new ByteArrayOutputStream(256);
        final DataOutputStream o = new DataOutputStream(bo);
        W(int type) { u32(MAGIC); u32(SCHEMA); u32(type); str(ID); }
        W u32(long v) { try { o.writeInt((int) v); } catch (IOException e) { throw new IllegalStateException(e); } return this; }
        W u64(long v) { try { o.writeLong(v); } catch (IOException e) { throw new IllegalStateException(e); } return this; }
        W u8(int v) { try { o.writeByte(v); } catch (IOException e) { throw new IllegalStateException(e); } return this; }
        W f64(double v) { try { o.writeDouble(v); } catch (IOException e) { throw new IllegalStateException(e); } return this; }
        W bool(boolean v) { return u8(v ? 1 : 0); }
        W str(String s) {
            if (s == null) return u32(0xFFFFFFFFL);
            byte[] b = s.getBytes(StandardCharsets.UTF_8);
            u32(b.length);
            try { o.write(b); } catch (IOException e) { throw new IllegalStateException(e); }
            return this;
        }
        /** QTime: мс від півночі UTC. */
        W time(long utcMs) { return u32(Math.floorMod(utcMs, DAY)); }
        /** QDateTime в UTC. */
        W dateTime(long utcMs) { return u64(JD_1970 + Math.floorDiv(utcMs, DAY)).u32(Math.floorMod(utcMs, DAY)).u8(1); }
        byte[] bytes() { return bo.toByteArray(); }
    }

    /** Читач пакета; кидає RuntimeException на обрізаному чи зіпсованому пакеті. */
    static final class R {
        final ByteBuffer b;
        final int type;
        final String id;
        R(byte[] d, int len) {
            b = ByteBuffer.wrap(d, 0, len); // big-endian за замовчуванням
            if (b.getInt() != MAGIC) throw new IllegalArgumentException("magic");
            long sc = b.getInt() & 0xFFFFFFFFL;
            if (sc < 1 || sc > 3) throw new IllegalArgumentException("schema " + sc);
            type = b.getInt();
            id = str();
        }
        long u32() { return b.getInt() & 0xFFFFFFFFL; }
        int i32() { return b.getInt(); }
        long u64() { return b.getLong(); }
        double f64() { return b.getDouble(); }
        boolean bool() { return b.get() != 0; }
        int u8() { return b.get() & 0xFF; }
        String str() {
            long n = u32();
            if (n == 0xFFFFFFFFL) return "";
            if (n > b.remaining()) throw new IllegalArgumentException("рядок");
            byte[] x = new byte[(int) n];
            b.get(x);
            return new String(x, StandardCharsets.UTF_8);
        }
        boolean more() { return b.hasRemaining(); }
    }

    static byte[] heartbeat() { return new W(HEARTBEAT).u32(3).str(Version.NAME).str("").bytes(); }

    static byte[] close() { return new W(CLOSE).bytes(); }

    /** Розшифровка: mode — «~» FT8, «+» FT4. */
    static byte[] decode(boolean fresh, long slotMs, Rx r, String mode) {
        return new W(DECODE).bool(fresh).time(slotMs).u32(r.snr).f64(Math.round(r.dt * 10) / 10.0).u32(Math.round(r.freqHz))
                .str(mode).str(r.text).bool(r.weak).bool(false).bytes();
    }

    /** Стан: частота, вид, ціль, TX, частоти в смузі, свій позивний і локатор, текст передачі. */
    static byte[] status(long dialHz, String mode, String dxCall, String report, boolean txOn, boolean txNow, int rxDf, int txDf,
                         String myCall, String myGrid, String dxGrid, String txText) {
        return new W(STATUS).u64(dialHz).str(mode).str(dxCall).str(report).str(mode).bool(txOn).bool(txNow).bool(false)
                .u32(rxDf).u32(txDf).str(myCall).str(myGrid).str(dxGrid).bool(false).str("").bool(false).u8(0)
                .u32(0xFFFFFFFFL).u32(0xFFFFFFFFL).str("Default").str(txText).bytes();
    }

    /** Записане QSO (поля — як у журналі). */
    static byte[] logged(long offMs, String call, String grid, long dialHz, String mode, String sent, String rcvd, String pwr, String comment,
                         long onMs, String myCall, String myGrid, String xSent, String xRcvd) {
        return new W(LOGGED).dateTime(offMs).str(call).str(grid).u64(dialHz).str(mode).str(sent).str(rcvd).str(pwr).str(comment).str("")
                .dateTime(onMs).str("").str(myCall).str(myGrid).str(xSent).str(xRcvd).str("").bytes();
    }

    static byte[] loggedAdif(String adif) { return new W(LOGGED_ADIF).str(adif).bytes(); }
}
