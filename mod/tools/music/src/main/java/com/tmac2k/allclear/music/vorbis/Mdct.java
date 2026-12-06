package com.tmac2k.allclear.music.vorbis;

/**
 * Forward MDCT of 2N samples to N coefficients, X[k] = sum x[n] cos(pi/N (n + 1/2 + N/2)(k + 1/2)),
 * computed as a DCT-IV through an N/2-point complex FFT.
 */
final class Mdct {
    final int n;
    private final int m;
    private final double[] preCos, preSin, postCos, postSin, fftCos, fftSin;
    private final int[] bitrev;
    private final double[] u, re, im;

    Mdct(int n) {
        this.n = n;
        this.m = n / 2;
        preCos = new double[m];
        preSin = new double[m];
        postCos = new double[m];
        postSin = new double[m];
        for (int i = 0; i < m; i++) {
            double a = -Math.PI * (4 * i + 1) / (4.0 * n);
            preCos[i] = Math.cos(a);
            preSin[i] = Math.sin(a);
            double b = -Math.PI * i / n;
            postCos[i] = Math.cos(b);
            postSin[i] = Math.sin(b);
        }
        fftCos = new double[m / 2];
        fftSin = new double[m / 2];
        for (int i = 0; i < m / 2; i++) {
            fftCos[i] = Math.cos(-2 * Math.PI * i / m);
            fftSin[i] = Math.sin(-2 * Math.PI * i / m);
        }
        int bits = Integer.numberOfTrailingZeros(m);
        bitrev = new int[m];
        for (int i = 0; i < m; i++) bitrev[i] = Integer.reverse(i) >>> (32 - bits);
        u = new double[n];
        re = new double[m];
        im = new double[m];
    }

    /** @param x 2N input samples (already windowed) @param out N coefficients */
    void forward(double[] x, double[] out) {
        int h = n / 2;
        for (int i = 0; i < h; i++) {
            u[i] = -x[n + h - 1 - i] - x[n + h + i];      // -c_r - d
            u[h + i] = x[i] - x[n - 1 - i];               // a - b_r
        }
        for (int i = 0; i < m; i++) {
            double r = u[2 * i], q = u[n - 1 - 2 * i];
            int j = bitrev[i];
            re[j] = r * preCos[i] - q * preSin[i];
            im[j] = r * preSin[i] + q * preCos[i];
        }
        fft();
        for (int k = 0; k < m; k++) {
            double dr = re[k] * postCos[k] - im[k] * postSin[k];
            double di = re[k] * postSin[k] + im[k] * postCos[k];
            out[2 * k] = dr;
            out[n - 1 - 2 * k] = -di;
        }
    }

    private void fft() {
        for (int size = 2; size <= m; size <<= 1) {
            int half = size >> 1, step = m / size;
            for (int start = 0; start < m; start += size) {
                for (int j = 0; j < half; j++) {
                    double wr = fftCos[j * step], wi = fftSin[j * step];
                    int a = start + j, b = a + half;
                    double tr = re[b] * wr - im[b] * wi;
                    double ti = re[b] * wi + im[b] * wr;
                    re[b] = re[a] - tr;
                    im[b] = im[a] - ti;
                    re[a] += tr;
                    im[a] += ti;
                }
            }
        }
    }
}
