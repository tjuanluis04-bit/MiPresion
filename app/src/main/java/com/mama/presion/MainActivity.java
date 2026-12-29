package com.mama.presion;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintManager;
import android.util.AtomicFile;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    static final int ROJO = 0xFFBE123C, TINTA = 0xFF1F2937, GRIS = 0xFF6B7280, SUAVE = 0xFFFFE4E6, BLANCO = 0xFFFFFFFF;
    static final Locale ES = new Locale("es");
    // momento -> {alta, baja, pulso}; lo más nuevo primero
    final TreeMap<Long, int[]> datos = new TreeMap<>(Collections.reverseOrder());
    AtomicFile archivo;
    boolean enInicio;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        archivo = new AtomicFile(new File(getFilesDir(), "presion.csv"));
        try (InputStream in = archivo.openRead()) { leer(in); }
        catch (FileNotFoundException e) { /* primera vez */ }
        catch (IOException e) { aviso("No se pudieron leer los datos"); }
        inicio();
    }

    // ---------- datos ----------
    int leer(InputStream in) throws IOException {
        int antes = datos.size();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        for (String l; (l = r.readLine()) != null; ) {
            try {
                String[] p = l.split(",");
                datos.put(Long.parseLong(p[0].trim()), new int[]{
                    Integer.parseInt(p[2].trim()), Integer.parseInt(p[3].trim()), Integer.parseInt(p[4].trim())});
            } catch (RuntimeException ignorar) { /* encabezado o línea rota */ }
        }
        return datos.size() - antes;
    }

    void escribir(OutputStream out) throws IOException {
        StringBuilder s = new StringBuilder("id,fecha,alta,baja,pulso\n");
        SimpleDateFormat f = new SimpleDateFormat("dd/MM/yyyy HH:mm", ES);
        for (Map.Entry<Long, int[]> e : datos.entrySet()) {
            int[] v = e.getValue();
            s.append(e.getKey()).append(',').append(f.format(e.getKey())).append(',')
             .append(v[0]).append(',').append(v[1]).append(',').append(v[2]).append('\n');
        }
        out.write(s.toString().getBytes("UTF-8"));
    }

    boolean persistir() {
        FileOutputStream out = null;
        try { out = archivo.startWrite(); escribir(out); archivo.finishWrite(out); return true; }
        catch (IOException e) {
            if (out != null) archivo.failWrite(out);
            aviso("No se pudo guardar");
            return false;
        }
    }

    // ---------- piezas de interfaz ----------
    static int color(int a, int b) {
        return a > 180 || b > 120 ? 0xFF991B1B : a >= 135 || b >= 85 ? 0xFFC2410C : a < 90 || b < 60 ? 0xFF1D4ED8 : 0xFF15803D;
    }
    static String estado(int a, int b) {
        return a > 180 || b > 120 ? "Muy alta" : a >= 135 || b >= 85 ? "Alta" : a < 90 || b < 60 ? "Baja" : "En rango";
    }
    String fecha(long t) { return new SimpleDateFormat("EEE d MMM, h:mm a", ES).format(t); }
    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    void aviso(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    TextView texto(String s, int sp, int c) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(c); t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(4), dp(8), dp(4));
        return t;
    }
    GradientDrawable fondo(int c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c); g.setCornerRadius(dp(16));
        return g;
    }
    Drawable toque(int c) { return new RippleDrawable(ColorStateList.valueOf(0x33000000), fondo(c), null); }

    Button boton(String s, int icono, boolean principal, View.OnClickListener l) {
        Button b = new Button(this);
        int c = principal ? BLANCO : ROJO;
        b.setText(s); b.setAllCaps(false); b.setTextSize(principal ? 26 : 18); b.setTextColor(c);
        b.setBackground(toque(principal ? ROJO : SUAVE)); b.setStateListAnimator(null);
        b.setPadding(dp(20), 0, dp(20), 0);
        if (icono != 0) {
            Drawable d = getDrawable(icono).mutate();
            d.setTint(c); d.setBounds(0, 0, dp(32), dp(32));
            b.setCompoundDrawables(d, null, null, null);
        }
        b.setOnClickListener(l);
        return b;
    }
    LinearLayout columna() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(12), dp(12), dp(12), dp(12));
        return l;
    }
    LinearLayout.LayoutParams lp(int w, int h, float peso) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, peso);
        p.setMargins(dp(4), dp(4), dp(4), dp(4));
        return p;
    }

    // ---------- pantallas ----------
    void inicio() {
        enInicio = true;
        LinearLayout c = columna();
        c.addView(texto("Mi Presión", 30, ROJO));
        LinearLayout tarjeta = columna();
        tarjeta.setBackground(fondo(BLANCO)); tarjeta.setElevation(dp(2));
        if (datos.isEmpty()) tarjeta.addView(texto("Todavía no hay medidas.\nToca el botón rojo.", 20, GRIS));
        else {
            Map.Entry<Long, int[]> u = datos.firstEntry();
            int[] v = u.getValue();
            tarjeta.addView(texto("Última: " + fecha(u.getKey()), 16, GRIS));
            tarjeta.addView(texto(v[0] + " / " + v[1], 56, color(v[0], v[1])));
            tarjeta.addView(texto(estado(v[0], v[1]) + (v[2] > 0 ? ", pulso " + v[2] : ""), 20, color(v[0], v[1])));
        }
        c.addView(tarjeta, lp(-1, -2, 0));
        c.addView(boton("Anotar presión", R.drawable.ic_add, true, x -> anotar()), lp(-1, dp(120), 0));
        c.addView(boton("Ver mis medidas", R.drawable.ic_list, false, x -> historial()), lp(-1, dp(72), 0));
        c.addView(boton("Imprimir para el doctor", R.drawable.ic_print, false, x -> imprimir()), lp(-1, dp(72), 0));
        c.addView(boton("Guardar copia", R.drawable.ic_save, false, x -> elegir(1)), lp(-1, dp(56), 0));
        c.addView(boton("Recuperar copia", R.drawable.ic_restore, false, x -> elegir(2)), lp(-1, dp(56), 0));
        ScrollView s = new ScrollView(this);
        s.addView(c);
        setContentView(s);
    }

    static boolean completo(String s) {
        return s.length() >= 3 || (s.length() == 2 && s.charAt(0) != '1' && s.charAt(0) != '2');
    }

    void anotar() {
        enInicio = false;
        final String[] val = {"", "", ""};
        final int[] activo = {0};
        final Calendar cuando = Calendar.getInstance();
        final String[] nombres = {"Alta (SYS)", "Baja (DIA)", "Pulso"};
        final TextView[] cajas = new TextView[3];
        LinearLayout c = columna();
        Runnable pintar = () -> {
            for (int i = 0; i < 3; i++) {
                cajas[i].setText(nombres[i] + ":   " + (val[i].isEmpty() ? "___" : val[i]));
                cajas[i].setTextColor(i == activo[0] ? BLANCO : TINTA);
                cajas[i].setBackground(fondo(i == activo[0] ? ROJO : BLANCO));
            }
        };
        // Mismo orden que la pantalla del tensiómetro
        for (int i = 0; i < 3; i++) {
            final int n = i;
            cajas[i] = texto("", 28, TINTA);
            cajas[i].setOnClickListener(x -> { activo[0] = n; val[n] = ""; pintar.run(); });
            c.addView(cajas[i], lp(-1, -2, 0));
        }
        Button hora = boton("Ahora (tocar para cambiar)", 0, false, null);
        hora.setOnClickListener(x -> elegirFecha(cuando, () -> hora.setText(fecha(cuando.getTimeInMillis()))));
        c.addView(hora, lp(-1, dp(48), 0));

        String[] teclas = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "Borrar", "0", "Salir"};
        LinearLayout fila = null;
        for (int i = 0; i < teclas.length; i++) {
            if (i % 3 == 0) {
                fila = new LinearLayout(this);
                c.addView(fila, new LinearLayout.LayoutParams(-1, 0, 1));
            }
            final String k = teclas[i];
            Button b = boton(k, 0, false, x -> {
                if (k.equals("Salir")) { inicio(); return; }
                int a = activo[0];
                if (k.equals("Borrar")) {
                    if (val[a].isEmpty() && a > 0) a--;
                    if (!val[a].isEmpty()) val[a] = val[a].substring(0, val[a].length() - 1);
                } else {
                    if (completo(val[a])) return;
                    val[a] += k;
                    if (completo(val[a]) && a < 2) a++;
                }
                activo[0] = a;
                pintar.run();
            });
            if (k.length() == 1) { b.setTextSize(34); b.setTextColor(TINTA); b.setBackground(toque(BLANCO)); }
            fila.addView(b, lp(0, -1, 1));
        }
        c.addView(boton("Guardar", 0, true, x -> guardar(val, cuando)), lp(-1, dp(76), 0));
        pintar.run();
        setContentView(c);
    }

    static int num(String s) { return s.isEmpty() ? 0 : Integer.parseInt(s); }

    void guardar(String[] val, Calendar cuando) {
        int a = num(val[0]), b = num(val[1]), p = num(val[2]);
        if (a < 60 || a > 260 || b < 30 || b > 160 || b >= a || (p != 0 && (p < 30 || p > 220))) {
            new AlertDialog.Builder(this).setTitle("Revisa los números")
                .setMessage("Toca la casilla equivocada y escríbela otra vez.")
                .setPositiveButton("Entendido", null).show();
            return;
        }
        datos.put(cuando.getTimeInMillis(), new int[]{a, b, p});
        if (!persistir()) return;
        inicio();
        if (a > 180 || b > 120) {
            new AlertDialog.Builder(this).setTitle("Presión muy alta")
                .setMessage("Ya quedó anotada. Descansa unos minutos y vuelve a medirte. Si sigue igual, llama hoy a tu médico.\n\n"
                    + "Si tienes dolor de pecho o de espalda, falta de aire, adormecimiento, debilidad, cambios en la vista "
                    + "o te cuesta hablar: llama a emergencias YA.")
                .setPositiveButton("Entendido", null).show();
        } else aviso("✔ Guardado");
    }

    void elegirFecha(Calendar c, Runnable listo) {
        DatePickerDialog d = new DatePickerDialog(this, (v, y, m, dia) -> {
            c.set(y, m, dia);
            listo.run();
            new TimePickerDialog(this, (t, h, min) -> {
                c.set(Calendar.HOUR_OF_DAY, h);
                c.set(Calendar.MINUTE, min);
                listo.run();
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMaxDate(System.currentTimeMillis());
        d.show();
    }

    void historial() {
        enInicio = false;
        final List<Long> claves = new ArrayList<>(datos.keySet());
        LinearLayout c = columna();
        c.addView(boton("Volver", 0, true, x -> inicio()), lp(-1, dp(64), 0));
        c.addView(texto("Toca una medida para borrarla", 16, GRIS));
        ListView l = new ListView(this);
        l.setAdapter(new ArrayAdapter<Long>(this, android.R.layout.simple_list_item_1, claves) {
            @Override public View getView(int i, View v, ViewGroup g) {
                TextView t = (TextView) super.getView(i, v, g);
                int[] d = datos.get(getItem(i));
                t.setText(fecha(getItem(i)) + "\n" + d[0] + " / " + d[1] + (d[2] > 0 ? "   ♥ " + d[2] : ""));
                t.setTextSize(22);
                t.setTextColor(color(d[0], d[1]));
                return t;
            }
        });
        l.setOnItemClickListener((p, v, i, id) -> new AlertDialog.Builder(this)
            .setTitle("¿Borrar esta medida?")
            .setMessage(((TextView) v).getText())
            .setNegativeButton("No", null)
            .setPositiveButton("Sí, borrar", (q, w) -> { datos.remove(claves.get(i)); persistir(); historial(); })
            .show());
        c.addView(l, lp(-1, 0, 1));
        setContentView(c);
    }

    // ---------- imprimir / copias ----------
    void imprimir() {
        if (datos.isEmpty()) { aviso("No hay medidas para imprimir"); return; }
        final SimpleDateFormat m = new SimpleDateFormat("MMMM yyyy", ES);
        final List<String> meses = new ArrayList<>();
        for (Long t : datos.keySet()) {
            String s = m.format(t);
            if (!meses.contains(s)) meses.add(s);
        }
        final boolean[] ok = new boolean[meses.size()];
        ok[0] = true;
        new AlertDialog.Builder(this).setTitle("¿Qué meses?")
            .setMultiChoiceItems(meses.toArray(new String[0]), ok, (d, i, v) -> ok[i] = v)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Imprimir", (d, w) -> {
                List<Map.Entry<Long, int[]>> filas = new ArrayList<>();
                for (Map.Entry<Long, int[]> e : datos.descendingMap().entrySet())
                    if (ok[meses.indexOf(m.format(e.getKey()))]) filas.add(e);
                if (filas.isEmpty()) { aviso("Marca al menos un mes"); return; }
                ((PrintManager) getSystemService(PRINT_SERVICE)).print("Mi presion", new Informe(this, filas), null);
            }).show();
    }

    void elegir(int q) {
        Intent i = new Intent(q == 1 ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(q == 1 ? "text/csv" : "*/*");
        if (q == 1) i.putExtra(Intent.EXTRA_TITLE, "presion-" + new SimpleDateFormat("yyyy-MM-dd", ES).format(new Date()) + ".csv");
        try { startActivityForResult(i, q); }
        catch (ActivityNotFoundException e) { aviso("Este teléfono no tiene gestor de archivos"); }
    }

    @Override protected void onActivityResult(int q, int r, Intent i) {
        if (r != RESULT_OK || i == null || i.getData() == null) return;
        Uri u = i.getData();
        try {
            if (q == 1) {
                try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) { escribir(o); }
                aviso("✔ Copia guardada");
            } else {
                try (InputStream in = getContentResolver().openInputStream(u)) {
                    int n = leer(in);
                    if (persistir()) aviso("Medidas nuevas recuperadas: " + n);
                }
                inicio();
            }
        } catch (IOException | SecurityException e) { aviso("No funcionó, inténtalo otra vez"); }
    }

    @Override public void onBackPressed() {
        if (enInicio) super.onBackPressed(); else inicio();
    }
}
