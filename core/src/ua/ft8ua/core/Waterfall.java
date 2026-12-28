package ua.ft8ua.core;

/**
 * Історія водоспаду (як 1.0): 10 рядків/с, 3 хв, рядок — 512 бінів по ≈ 5,86 Гц (0…3000 Гц), байт = дБ + 130.
 * 30.11 (тестер; автор): «Висока» деталізація — вікно 4096 → 1024 біни по ≈ 2,93 Гц (як WSJT-X), розмитіше в часі (341 мс).
 * Декодер водоспад не використовує. Зміна деталізації очищає історію (рядки різної довжини не змішуються).
 * Звук (12 кГц, −1…1) — {@link #feed}; рядок рахує {@link #row} (таймер оболонки або tick).
 */
public final class Waterfall {
    public static final int ROWS = 1800, BINS = 512, MS_PER_ROW = 100, N = 2048, N_HI = 4096;

    private final float[] last = new float[N_HI];
    private int lp = 0;
    private boolean any = false;
    private final byte[][] ring = new byte[ROWS][];
    private final long[] times = new long[ROWS];
    private volatile long seq = 0;
    private final double[] win = new double[N], winHi = new double[N_HI];
    private double[] fre = new double[N], fim = new double[N];
    private volatile boolean hi;
    private final Object rowLock = new Object();

    public Waterfall() {
        for (int i = 0; i < N; i++) win[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (N - 1));
        for (int i = 0; i < N_HI; i++) winHi[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (N_HI - 1));
    }

    public boolean high() { return hi; }

    /** Деталізація: true — 1024 біни, false — 512. Зміна — історія з нуля (лічильник рядків іде далі). */
    public void setHigh(boolean h) {
        if (h == hi) return;
        synchronized (rowLock) {
            synchronized (ring) {
                hi = h;
                java.util.Arrays.fill(ring, null);
                java.util.Arrays.fill(times, 0L);
            }
        }
    }

    public synchronized void feed(float[] x, int off, int len) {
        for (int i = 0; i < len; i++) { last[lp] = x[off + i]; if (++lp == N_HI) lp = 0; }
        any = true;
    }

    /** Порахувати й записати рядок (час — за годинником програми). */
    public void row(long now) {
        synchronized (rowLock) { // 17.11: робочі масиви FFT — спільні, а не нові на кожен рядок
            int n = hi ? N_HI : N, bins = n / 4; // 0…3000 Гц при 12 кГц
            double[] w = hi ? winHi : win;
            if (fre.length != n) { fre = new double[n]; fim = new double[n]; }
            double[] re = fre, im = fim;
            byte[] out = new byte[bins];
            synchronized (this) {
                if (!any) return;
                for (int i = 0; i < n; i++) re[i] = last[(lp + N_HI - n + i) % N_HI] * w[i]; // останні n відліків
            }
            java.util.Arrays.fill(im, 0.0);
            fft(re, im);
            for (int i = 0; i < bins; i++) {
                double db = 10 * Math.log10(re[i] * re[i] + im[i] * im[i] + 1e-18);
                out[i] = (byte) Math.max(0, Math.min(255, (int) Math.round(db + 130)));
            }
            synchronized (ring) {
                int k = (int) (seq % ROWS);
                ring[k] = out;
                times[k] = now;
                seq++;
            }
        }
    }

    public long seq() { return seq; }

    /** Час рядка k (годинник програми); 0 — рядка вже/ще немає. */
    public long time(long k) {
        synchronized (ring) { return k < 0 || k >= seq || k < seq - ROWS ? 0 : times[(int) (k % ROWS)]; }
    }

    public byte[] get(long k) {
        synchronized (ring) {
            if (k < 0 || k >= seq || k < seq - ROWS) return null;
            return ring[(int) (k % ROWS)];
        }
    }

    static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) { double t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2 * Math.PI / len, wr = Math.cos(ang), wi = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double cr = 1, ci = 0;
                for (int k = 0; k < len / 2; k++) {
                    int a = i + k, b = i + k + len / 2;
                    double xr = re[b] * cr - im[b] * ci, xi = re[b] * ci + im[b] * cr;
                    re[b] = re[a] - xr; im[b] = im[a] - xi;
                    re[a] += xr; im[a] += xi;
                    double t = cr * wr - ci * wi;
                    ci = cr * wi + ci * wr;
                    cr = t;
                }
            }
        }
    }
}
