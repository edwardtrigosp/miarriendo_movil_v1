package com.example.miarriendo_v1;

import android.app.Activity;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.RangeSlider;

import java.util.List;

/**
 * Figma: Hoja de filtros (673:5197). Sube desde abajo sobre un velo; el precio es el filtro principal. Se cierra sin
 * aplicar con ✕, atrás, tocando el velo o deslizando hacia abajo: los filtros solo se aplican con "Ver N en el mapa"
 * (o "Ver en lista"). El número del botón se actualiza con cada cambio.
 */
final class HojaFiltros {

    interface AlElegir {
        void enMapa(FiltrosBusqueda filtros);

        void enLista(FiltrosBusqueda filtros);
    }

    static final long MINIMO = 300_000;
    static final long MAXIMO = 3_000_000;
    private static final long[] ATAJOS = {800_000, 1_200_000, 2_000_000};
    private static final int TRAMOS = 16;

    private final Activity activity;
    private final FiltrosBusqueda filtros;
    private final List<Propiedad> catalogo;
    private final AlElegir alElegir;
    private final BottomSheetDialog dialogo;
    private final View vista;
    private final RangeSlider rango;
    private final HistogramaPrecios histograma;
    private final ChipGroup atajos, tipos, habitaciones;
    private final int[] idsAtajos = {R.id.chip_800, R.id.chip_1200, R.id.chip_2000};
    private boolean sincronizando;

    private HojaFiltros(Activity activity, FiltrosBusqueda actuales, List<Propiedad> catalogo, AlElegir alElegir) {
        this.activity = activity;
        this.filtros = actuales.copia();
        this.catalogo = catalogo;
        this.alElegir = alElegir;
        dialogo = new BottomSheetDialog(activity);
        vista = LayoutInflater.from(activity).inflate(R.layout.hoja_filtros, null, false);
        dialogo.setContentView(vista);
        rango = vista.findViewById(R.id.range);
        histograma = vista.findViewById(R.id.histogram);
        atajos = vista.findViewById(R.id.cg_shortcuts);
        tipos = vista.findViewById(R.id.cg_type);
        habitaciones = vista.findViewById(R.id.cg_bedrooms);
    }

    /** @param masFiltros abre con "Más filtros" desplegado (botón tune del mapa). */
    static void mostrar(Activity activity, FiltrosBusqueda actuales, List<Propiedad> catalogo, boolean masFiltros,
                        AlElegir alElegir) {
        new HojaFiltros(activity, actuales, catalogo, alElegir).armar(masFiltros);
    }

    private void armar(boolean masFiltros) {
        vista.findViewById(R.id.btn_close).setOnClickListener(v -> dialogo.dismiss());
        vista.findViewById(R.id.btn_clear).setOnClickListener(v -> {
            filtros.quitarTodos();
            mostrarValores();
        });

        for (int i = 0; i < ATAJOS.length; i++) {
            Chip chip = vista.findViewById(idsAtajos[i]);
            chip.setText(activity.getString(R.string.buscar_price_to, Formato.precioLargo(ATAJOS[i])));
            long tope = ATAJOS[i];
            chip.setOnClickListener(v -> {
                if (chip.isChecked()) {
                    filtros.precioMin = 0;
                    filtros.precioMax = tope;
                } else {
                    filtros.precioMin = 0;
                    filtros.precioMax = 0;
                }
                mostrarValores();
            });
        }
        rango.addOnChangeListener((slider, valor, delUsuario) -> {
            if (sincronizando || !delUsuario) {
                return;
            }
            List<Float> v = slider.getValues();
            long min = Math.round(v.get(0));
            long max = Math.round(v.get(1));
            filtros.precioMin = min <= MINIMO ? 0 : min;
            filtros.precioMax = max >= MAXIMO ? 0 : max;
            mostrarPrecio();
        });
        rango.setMinSeparationValue(100_000);
        rango.setLabelFormatter(valor -> Formato.precioLargo(Math.round(valor)));
        histograma.setCuentas(cuentas());
        // Las barras quedan sobre la pista: mismo relleno lateral que el slider (que tiene margen de -12).
        rango.post(() -> {
            int lado = rango.getTrackSidePadding() - Math.round(12 * activity.getResources().getDisplayMetrics().density);
            histograma.setPadding(Math.max(0, lado), 0, Math.max(0, lado), 0);
        });

        View seccion = vista.findViewById(R.id.more_section);
        View flecha = vista.findViewById(R.id.iv_more);
        vista.findViewById(R.id.btn_more).setOnClickListener(v -> desplegar(seccion, flecha, seccion.getVisibility() != View.VISIBLE));
        desplegar(seccion, flecha, masFiltros || filtros.otrosActivos() > 0);
        tipos.setOnCheckedStateChangeListener((g, ids) -> {
            if (sincronizando) return;
            int id = g.getCheckedChipId();
            filtros.tipo = id == R.id.chip_type_all || id == View.NO_ID ? "" : ((Chip) g.findViewById(id)).getText().toString();
            mostrarCantidad();
        });
        habitaciones.setOnCheckedStateChangeListener((g, ids) -> {
            if (sincronizando) return;
            int id = g.getCheckedChipId();
            filtros.habitaciones = id == R.id.chip_bedrooms_1 ? 1 : id == R.id.chip_bedrooms_2 ? 2 : id == R.id.chip_bedrooms_3 ? 3 : 0;
            mostrarCantidad();
        });

        vista.findViewById(R.id.btn_map).setOnClickListener(v -> {
            dialogo.dismiss();
            alElegir.enMapa(filtros);
        });
        vista.findViewById(R.id.btn_list).setOnClickListener(v -> {
            dialogo.dismiss();
            alElegir.enLista(filtros);
        });

        mostrarValores();
        dialogo.setOnShowListener(d -> {
            View hoja = dialogo.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (hoja != null) {
                // El fondo y las esquinas de 28 los pone bg_hoja_mapa.
                hoja.setBackgroundColor(Color.TRANSPARENT);
            }
            dialogo.getBehavior().setSkipCollapsed(true);
            dialogo.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        });
        dialogo.show();
    }

    private void desplegar(View seccion, View flecha, boolean abierto) {
        seccion.setVisibility(abierto ? View.VISIBLE : View.GONE);
        flecha.setRotation(abierto ? 180f : 0f);
        vista.findViewById(R.id.btn_more).setStateDescription(activity.getString(abierto ? R.string.hoja_filtros_expanded : R.string.hoja_filtros_collapsed));
    }

    /** Pone en los controles lo que tienen los filtros (al abrir y con Limpiar). */
    private void mostrarValores() {
        sincronizando = true;
        float min = filtros.precioMin > 0 ? limitar(filtros.precioMin) : MINIMO;
        float max = filtros.precioMax > 0 ? limitar(filtros.precioMax) : MAXIMO;
        if (max - min < 100_000) {
            max = Math.min(MAXIMO, min + 100_000);
        }
        rango.setValues(min, max);
        tipos.check(idDeTipo());
        habitaciones.check(filtros.habitaciones == 1 ? R.id.chip_bedrooms_1 : filtros.habitaciones == 2 ? R.id.chip_bedrooms_2
                : filtros.habitaciones >= 3 ? R.id.chip_bedrooms_3 : R.id.chip_bedrooms_all);
        sincronizando = false;
        mostrarPrecio();
    }

    private int idDeTipo() {
        for (int i = 0; i < tipos.getChildCount(); i++) {
            Chip c = (Chip) tipos.getChildAt(i);
            if (!filtros.tipo.isEmpty() && c.getText().toString().equalsIgnoreCase(filtros.tipo)) {
                return c.getId();
            }
        }
        return R.id.chip_type_all;
    }

    private static float limitar(long valor) {
        long redondeado = Math.round(valor / 50_000.0) * 50_000;
        return Math.max(MINIMO, Math.min(MAXIMO, redondeado));
    }

    /** Valor en grande, atajo marcado, barras del rango y el número del botón. */
    private void mostrarPrecio() {
        TextView valor = vista.findViewById(R.id.tv_price_value);
        valor.setText(textoPrecio(activity, filtros, false));
        int marcado = View.NO_ID;
        for (int i = 0; i < ATAJOS.length; i++) {
            if (filtros.precioMin == 0 && filtros.precioMax == ATAJOS[i]) {
                marcado = idsAtajos[i];
            }
        }
        if (marcado == View.NO_ID) {
            atajos.clearCheck();
        } else {
            atajos.check(marcado);
        }
        List<Float> v = rango.getValues();
        float total = MAXIMO - MINIMO;
        histograma.setRango((v.get(0) - MINIMO) / total, (v.get(1) - MINIMO) / total);
        mostrarCantidad();
    }

    private void mostrarCantidad() {
        int n = filtros.aplicar(catalogo).size();
        MaterialButton boton = vista.findViewById(R.id.btn_map);
        boton.setText(n == 0 ? activity.getString(R.string.hoja_filtros_none)
                : activity.getResources().getQuantityString(R.plurals.hoja_filtros_see_map, n, n));
        boton.setEnabled(n > 0);
    }

    /** Cuántas casas disponibles (sin filtros de precio) caen en cada tramo de la pista. */
    private int[] cuentas() {
        int[] cuentas = new int[TRAMOS];
        FiltrosBusqueda sinPrecio = new FiltrosBusqueda();
        double tramo = (MAXIMO - MINIMO) / (double) TRAMOS;
        for (Propiedad p : sinPrecio.aplicar(catalogo)) {
            int i = (int) ((Math.max(MINIMO, Math.min(MAXIMO - 1, p.precio)) - MINIMO) / tramo);
            cuentas[Math.max(0, Math.min(TRAMOS - 1, i))]++;
        }
        return cuentas;
    }

    /**
     * Texto del precio elegido. Corto (píldora del mapa): "Hasta $1,2 millones". Largo (hoja): "Hasta $1.200.000".
     * Sin precio: "Cualquier precio".
     */
    static String textoPrecio(Activity a, FiltrosBusqueda f, boolean corto) {
        String min = corto ? Formato.precioLargo(f.precioMin) : "$" + Propiedad.formatearMiles(f.precioMin);
        String max = corto ? Formato.precioLargo(f.precioMax) : "$" + Propiedad.formatearMiles(f.precioMax);
        if (f.precioMin > 0 && f.precioMax > 0) {
            return a.getString(R.string.buscar_price_range, min, max);
        } else if (f.precioMax > 0) {
            return a.getString(R.string.buscar_price_to, max);
        } else if (f.precioMin > 0) {
            return a.getString(R.string.buscar_price_from, min);
        }
        return a.getString(R.string.buscar_any_price);
    }
}
