package com.mama.presion;

import android.content.Context;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.os.*;
import android.print.*;
import android.print.pdf.PrintedPdfDocument;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

class Informe extends PrintDocumentAdapter {
    static final int POR_PAGINA = 32;
    final Context ctx;
    final List<Map.Entry<Long, int[]>> filas; // de la más antigua a la más nueva
    PrintAttributes atr;

    Informe(Context c, List<Map.Entry<Long, int[]>> f) { ctx = c; filas = f; }

    int paginas() { return (filas.size() + POR_PAGINA - 1) / POR_PAGINA; }

    @Override public void onLayout(PrintAttributes antes, PrintAttributes nuevo, CancellationSignal s,
                                   LayoutResultCallback cb, Bundle extra) {
        if (s.isCanceled()) { cb.onLayoutCancelled(); return; }
        atr = nuevo;
        cb.onLayoutFinished(new PrintDocumentInfo.Builder("presion.pdf").setPageCount(paginas()).build(), true);
    }

    @Override public void onWrite(PageRange[] rangos, ParcelFileDescriptor destino, CancellationSignal s,
                                  WriteResultCallback cb) {
        PrintedPdfDocument doc = new PrintedPdfDocument(ctx, atr);
        try {
            for (int i = 0; i < paginas(); i++) {
                PdfDocument.Page p = doc.startPage(i);
                dibujar(p.getCanvas(), i, p.getInfo());
                doc.finishPage(p);
            }
            doc.writeTo(new FileOutputStream(destino.getFileDescriptor()));
            cb.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
        } catch (IOException e) {
            cb.onWriteFailed(e.toString());
        } finally { doc.close(); }
    }

    String promedio(int desde, int hasta) {
        int a = 0, b = 0, n = 0;
        Calendar c = Calendar.getInstance();
        for (Map.Entry<Long, int[]> e : filas) {
            c.setTimeInMillis(e.getKey());
            int h = c.get(Calendar.HOUR_OF_DAY);
            if (h >= desde && h < hasta) { a += e.getValue()[0]; b += e.getValue()[1]; n++; }
        }
        return n == 0 ? "sin datos" : Math.round(a / (float) n) + "/" + Math.round(b / (float) n) + " (" + n + " medidas)";
    }

    void dibujar(Canvas c, int pag, PdfDocument.PageInfo info) {
        float escala = Math.min(info.getContentRect().width() / 595f, info.getContentRect().height() / 842f);
        c.scale(escala, escala);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        SimpleDateFormat f = new SimpleDateFormat("EEE dd/MM/yyyy", MainActivity.ES);
        SimpleDateFormat h = new SimpleDateFormat("h:mm a", MainActivity.ES);

        p.setColor(MainActivity.ROJO);
        c.drawRect(40, 34, 555, 40, p);
        p.setTextSize(20); p.setFakeBoldText(true);
        c.drawText("Registro de presión arterial", 40, 68, p);
        p.setColor(Color.BLACK); p.setTextSize(11); p.setFakeBoldText(false);
        c.drawText("Paciente: ______________________________", 40, 90, p);
        c.drawText("Del " + f.format(filas.get(0).getKey()) + " al " + f.format(filas.get(filas.size() - 1).getKey()), 340, 90, p);
        c.drawText("Promedio general: " + promedio(0, 24), 40, 108, p);
        c.drawText("Mañana: " + promedio(0, 12) + "      Tarde y noche: " + promedio(12, 24), 40, 124, p);

        String[] titulos = {"Fecha", "Hora", "Alta", "Baja", "Pulso"};
        int[] x = {40, 180, 310, 390, 470};
        p.setFakeBoldText(true);
        for (int i = 0; i < 5; i++) c.drawText(titulos[i], x[i], 150, p);
        p.setFakeBoldText(false);

        int fin = Math.min(filas.size(), (pag + 1) * POR_PAGINA);
        for (int i = pag * POR_PAGINA, y = 170; i < fin; i++, y += 19) {
            long k = filas.get(i).getKey();
            int[] v = filas.get(i).getValue();
            if (i % 2 == 0) { p.setColor(0xFFFFF1F2); c.drawRect(36, y - 13, 555, y + 6, p); }
            p.setColor(Color.BLACK);
            c.drawText(f.format(k), x[0], y, p);
            c.drawText(h.format(k), x[1], y, p);
            c.drawText(v[2] > 0 ? "" + v[2] : "-", x[4], y, p);
            p.setColor(MainActivity.color(v[0], v[1]));
            c.drawText("" + v[0], x[2], y, p);
            c.drawText("" + v[1], x[3], y, p);
        }
        p.setColor(Color.GRAY); p.setTextSize(9);
        c.drawText("mmHg. Naranja: 135/85 o más (en casa). Rojo: más de 180/120. Azul: menos de 90/60.", 40, 805, p);
        c.drawText("Página " + (pag + 1) + " de " + paginas(), 500, 820, p);
    }
}
