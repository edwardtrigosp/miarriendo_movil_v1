package com.example.miarriendo_v1;

import android.Manifest;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.GoogleMapOptions;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.UiSettings;
import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MapStyleOptions;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Figma: Inquilino / Buscar · Hoja a media altura (681:5330) y Casa seleccionada (simple) (684:5785). Se entra desde
 * "Buscar en el mapa" de Primeros pasos. Mapa a pantalla completa con un pin (casita y precio corto) por casa
 * disponible y "Tu ubicación" (persona) mientras el GPS esté activo. Arriba ← Volver, el filtro de precio (abre la
 * Hoja de filtros; con un precio se pone morado y su ✕ lo quita) y tune (Más filtros). Abajo la hoja con las casas de
 * la zona visible ordenadas por precio; al tocar un pin la hoja se baja y sale la tarjeta de esa casa.
 */
public class InquilinoMapaActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String META_CLAVE_MAPS = "com.google.android.geo.API_KEY";
    private static final LatLng VALLEDUPAR = new LatLng(10.4631, -73.2532);
    private static final float ZOOM_CIUDAD = 13f;
    private static final float ZOOM_PROPIEDAD = 16f;
    private static final float ZOOM_UBICACION = 15f;
    /** Tu ubicación entra en el encuadre inicial solo si hay casas a menos de esta distancia. */
    private static final float CERCA_METROS = 30_000f;
    private static final long INTERVALO_GPS_MS = 10_000;

    private GoogleMap mapa;
    private FiltrosBusqueda filtros = new FiltrosBusqueda();
    private List<Propiedad> catalogo = new ArrayList<>();
    private boolean catalogoCargado;
    /** Propiedades que cumplen los filtros, por id. */
    private final Map<String, Propiedad> visibles = new LinkedHashMap<>();
    private final Map<String, Marker> marcadores = new HashMap<>();
    private String seleccionadaId;
    /** Cada vez que cambia lo que se muestra se descartan las ubicaciones que todavía venían en camino. */
    private int generacion;
    private int pendientes;
    private boolean ajustarAlTerminar;
    private boolean menorPrimero = true;
    /** Ids de la lista que se ve en la hoja, para no redibujarla si no cambió. */
    private List<String> enLista = new ArrayList<>();

    private Marker miMarcador;
    private LatLng miUbicacion;
    private LocationManager gps;
    private final LocationListener alMoverme = this::mostrarMiUbicacion;

    private View loading, mapContainer, topBar, cardSelected, btnLocate, sheet, sheetEmpty, listScroll;
    private View btnPrice, btnClearPrice, ivPriceExpand;
    private ImageView ivPriceIcon;
    private TextView tvPriceFilter, tvFiltersCount, tvCount, tvEmptyText, btnSort;
    private LinearLayout listHouses;
    private BottomSheetBehavior<View> hoja;
    private int insetInferior;
    /** El permiso se pidió desde el botón Mi ubicación: si se niega, se avisa. */
    private boolean centrarAlTenerPermiso;

    private final ActivityResultLauncher<String[]> pedirUbicacion =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), permisos -> {
                if (UbicacionActual.tienePermiso(this)) {
                    seguirMiUbicacion(true);
                } else if (centrarAlTenerPermiso) {
                    Toast.makeText(this, R.string.location_permission_denied, Toast.LENGTH_LONG).show();
                }
                centrarAlTenerPermiso = false;
            });

    /** Con una casa seleccionada, "Atrás" primero cierra su tarjeta. */
    private final OnBackPressedCallback cerrarTarjeta = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            deseleccionar();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Pantallas.edgeToEdge(this);
        setContentView(R.layout.activity_inquilino_mapa);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        getOnBackPressedDispatcher().addCallback(this, cerrarTarjeta);

        loading = findViewById(R.id.loading);
        mapContainer = findViewById(R.id.map);
        topBar = findViewById(R.id.top_bar);
        btnPrice = findViewById(R.id.btn_price);
        ivPriceIcon = findViewById(R.id.iv_price_icon);
        tvPriceFilter = findViewById(R.id.tv_price_filter);
        ivPriceExpand = findViewById(R.id.iv_price_expand);
        btnClearPrice = findViewById(R.id.btn_clear_price);
        tvFiltersCount = findViewById(R.id.tv_filters_count);
        btnLocate = findViewById(R.id.btn_locate);
        sheet = findViewById(R.id.sheet);
        sheetEmpty = findViewById(R.id.sheet_empty);
        tvEmptyText = findViewById(R.id.tv_empty_text);
        tvCount = findViewById(R.id.tv_count);
        btnSort = findViewById(R.id.btn_sort);
        listScroll = findViewById(R.id.list_scroll);
        listHouses = findViewById(R.id.list_houses);
        cardSelected = findViewById(R.id.card_selected);
        cardSelected.setElevation(dp(4));
        gps = getSystemService(LocationManager.class);

        FiltrosBusqueda recibidos = getIntent().getSerializableExtra(FiltrosActivity.EXTRA_FILTROS, FiltrosBusqueda.class);
        if (recibidos != null) {
            filtros = recibidos;
        }
        mostrarFiltros();

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        btnPrice.setOnClickListener(v -> abrirFiltros(false));
        btnClearPrice.setOnClickListener(v -> {
            filtros.precioMin = 0;
            filtros.precioMax = 0;
            alCambiarFiltros();
        });
        findViewById(R.id.btn_filters).setOnClickListener(v -> abrirFiltros(true));
        btnLocate.setOnClickListener(v -> {
            if (UbicacionActual.tienePermiso(this)) {
                seguirMiUbicacion(true);
            } else {
                centrarAlTenerPermiso = true;
                pedirPermiso();
            }
        });
        btnSort.setOnClickListener(v -> {
            menorPrimero = !menorPrimero;
            btnSort.setText(menorPrimero ? R.string.buscar_sort_low : R.string.buscar_sort_high);
            enLista = new ArrayList<>();
            actualizarLista();
        });
        findViewById(R.id.btn_clear_filters).setOnClickListener(v -> {
            filtros.quitarTodos();
            alCambiarFiltros();
        });
        cardSelected.setOnClickListener(v -> {
            Propiedad p = visibles.get(seleccionadaId);
            if (p != null) {
                abrirDetalle(p);
            }
        });

        prepararHoja();
        aplicarInsets();

        if (!hayClaveDeMapas()) {
            mostrarSinMapa();
            return;
        }
        iniciarMapa();
        cargarCatalogo(true);
        if (!UbicacionActual.tienePermiso(this)) {
            pedirPermiso();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mapa != null && UbicacionActual.tienePermiso(this)) {
            seguirMiUbicacion(false);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        gps.removeUpdates(alMoverme);
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        // Al volver se recarga por si cambió alguna propiedad (precio, disponibilidad).
        if (mapa != null && catalogoCargado) {
            cargarCatalogo(false);
        }
    }

    private void pedirPermiso() {
        pedirUbicacion.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    // ---------- Bordes del sistema y hoja ----------

    /** El mapa va bajo la barra de estado; la barra superior y la hoja dejan sitio a las barras del sistema. */
    private void aplicarInsets() {
        int arriba = topBar.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            topBar.setPadding(topBar.getPaddingLeft(), arriba + barras.top, topBar.getPaddingRight(), topBar.getPaddingBottom());
            insetInferior = barras.bottom;
            listScroll.setPadding(0, 0, 0, barras.bottom);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) cardSelected.getLayoutParams();
            lp.bottomMargin = dp(16) + barras.bottom;
            cardSelected.setLayoutParams(lp);
            hoja.setPeekHeight(dp(96) + barras.bottom);
            topBar.post(() -> hoja.setExpandedOffset(topBar.getBottom()));
            return insets;
        });
    }

    private void prepararHoja() {
        hoja = BottomSheetBehavior.from(sheet);
        hoja.setHideable(true);
        hoja.setState(BottomSheetBehavior.STATE_HALF_EXPANDED);
        hoja.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(View vista, int estado) {
                if (estado == BottomSheetBehavior.STATE_HIDDEN && seleccionadaId == null) {
                    // Solo se esconde para la tarjeta: si el usuario la arrastra del todo, vuelve plegada.
                    hoja.setState(BottomSheetBehavior.STATE_COLLAPSED);
                }
                if (estado != BottomSheetBehavior.STATE_DRAGGING && estado != BottomSheetBehavior.STATE_SETTLING) {
                    actualizarPaddingDelMapa();
                }
            }

            @Override
            public void onSlide(View vista, float desplazamiento) {
                moverBotonUbicacion();
            }
        });
        View.OnLayoutChangeListener alCambiar = (v, l, t, r, b, ol, ot, or, ob) -> {
            moverBotonUbicacion();
            actualizarPaddingDelMapa();
        };
        sheet.addOnLayoutChangeListener(alCambiar);
        cardSelected.addOnLayoutChangeListener(alCambiar);
    }

    /** Lo que tapa el mapa por abajo: la tarjeta, o la hoja hasta la mitad de la pantalla como mucho. */
    private int altoAbajo() {
        View raiz = findViewById(R.id.main);
        if (cardSelected.getVisibility() == View.VISIBLE) {
            return raiz.getHeight() - cardSelected.getTop();
        }
        return Math.min(raiz.getHeight() - sheet.getTop(), raiz.getHeight() / 2);
    }

    /** Mi ubicación siempre visible: justo encima de la tarjeta o de la hoja (la sigue mientras se arrastra). */
    private void moverBotonUbicacion() {
        btnLocate.setTranslationY(-(altoAbajo() + dp(16)));
    }

    private int paddingInferior = -1;

    /** El mapa deja libre el espacio que tapa la hoja o la tarjeta: ahí queda el logo de Google. */
    private void actualizarPaddingDelMapa() {
        if (mapa == null) {
            return;
        }
        int inferior = Math.max(0, altoAbajo());
        if (inferior != paddingInferior) {
            paddingInferior = inferior;
            mapa.setPadding(0, topBar.getBottom(), 0, inferior);
        }
    }

    // ---------- Google Maps ----------

    /** La clave llega por MAPS_API_KEY de local.properties (ver app/build.gradle.kts). */
    private boolean hayClaveDeMapas() {
        try {
            ApplicationInfo info = getPackageManager().getApplicationInfo(getPackageName(),
                    PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA));
            String clave = info.metaData == null ? null : info.metaData.getString(META_CLAVE_MAPS);
            return clave != null && !clave.trim().isEmpty();
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void mostrarSinMapa() {
        loading.setVisibility(View.GONE);
        findViewById(R.id.map_unavailable).setVisibility(View.VISIBLE);
        btnLocate.setVisibility(View.GONE);
        sheet.setVisibility(View.GONE);
    }

    private void iniciarMapa() {
        SupportMapFragment fragmento = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        if (fragmento == null) {
            GoogleMapOptions opciones = new GoogleMapOptions()
                    .camera(CameraPosition.fromLatLngZoom(VALLEDUPAR, ZOOM_CIUDAD))
                    .mapToolbarEnabled(false)
                    .zoomControlsEnabled(false)
                    .tiltGesturesEnabled(false);
            fragmento = SupportMapFragment.newInstance(opciones);
            getSupportFragmentManager().beginTransaction().replace(R.id.map, fragmento).commitNow();
        }
        fragmento.getMapAsync(this);
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mapa = googleMap;
        try {
            mapa.setMapStyle(MapStyleOptions.loadRawResourceStyle(this, R.raw.map_style));
        } catch (Resources.NotFoundException e) {
            // Sin el estilo del diseño se ve el mapa normal de Google.
        }
        UiSettings ui = mapa.getUiSettings();
        ui.setMyLocationButtonEnabled(false);
        ui.setMapToolbarEnabled(false);
        ui.setZoomControlsEnabled(false);
        ui.setTiltGesturesEnabled(false);
        ui.setIndoorLevelPickerEnabled(false);
        mapa.setOnMarkerClickListener(marcador -> {
            if (marcador.getTag() instanceof String) {
                seleccionar((String) marcador.getTag());
            }
            return true;
        });
        mapa.setOnMapClickListener(posicion -> deseleccionar());
        // La lista de la hoja es la de la parte visible: se recalcula cada vez que el mapa se detiene.
        mapa.setOnCameraIdleListener(this::actualizarLista);
        actualizarPaddingDelMapa();
        if (UbicacionActual.tienePermiso(this)) {
            seguirMiUbicacion(false);
        }
        mostrarPropiedades(true);
    }

    // ---------- Tu ubicación ----------

    /**
     * Dibuja la persona y la mantiene al día mientras la pantalla esté abierta.
     * @param centrar acerca el mapa a la ubicación (botón Mi ubicación).
     */
    @SuppressWarnings("MissingPermission")
    private void seguirMiUbicacion(boolean centrar) {
        if (mapa == null) {
            return;
        }
        UbicacionActual.obtener(this, ubicacion -> {
            if (ubicacion == null) {
                if (centrar) {
                    Toast.makeText(this, R.string.location_unavailable, Toast.LENGTH_LONG).show();
                }
                return;
            }
            mostrarMiUbicacion(ubicacion);
            if (centrar) {
                mapa.animateCamera(CameraUpdateFactory.newLatLngZoom(miUbicacion, ZOOM_UBICACION));
            }
        });
        gps.removeUpdates(alMoverme);
        for (String proveedor : new String[]{LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER}) {
            if (gps.isProviderEnabled(proveedor)) {
                gps.requestLocationUpdates(proveedor, INTERVALO_GPS_MS, 10f, alMoverme, getMainLooper());
                break;
            }
        }
    }

    private void mostrarMiUbicacion(Location ubicacion) {
        if (mapa == null || isDestroyed()) {
            return;
        }
        boolean primera = miUbicacion == null;
        miUbicacion = new LatLng(ubicacion.getLatitude(), ubicacion.getLongitude());
        if (miMarcador == null) {
            MarcadoresMapa.Pin pin = MarcadoresMapa.persona(this);
            miMarcador = mapa.addMarker(new MarkerOptions()
                    .position(miUbicacion)
                    .icon(pin.icono)
                    .anchor(pin.anclaX, pin.anclaY)
                    .zIndex(2f)
                    .title(getString(R.string.buscar_my_location)));
        } else {
            miMarcador.setPosition(miUbicacion);
        }
        if (primera) {
            // Con la ubicación ya se pueden mostrar distancias y "cerca de ti".
            enLista = new ArrayList<>();
            actualizarLista();
            if (seleccionadaId != null) {
                mostrarTarjeta(visibles.get(seleccionadaId));
            }
        }
    }

    // ---------- Propiedades ----------

    private void cargarCatalogo(boolean primeraVez) {
        Catalogo.cargar(new Catalogo.Resultado() {
            @Override
            public void listo(List<Propiedad> disponibles) {
                if (isDestroyed()) {
                    return;
                }
                catalogo = disponibles;
                catalogoCargado = true;
                if (!primeraVez) {
                    limpiarMarcadores();
                }
                mostrarPropiedades(primeraVez);
            }

            @Override
            public void error(Exception e) {
                if (isDestroyed()) {
                    return;
                }
                loading.setVisibility(View.GONE);
                Toast.makeText(InquilinoMapaActivity.this,
                        getString(R.string.tenant_load_error, e.getMessage()), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void abrirFiltros(boolean masFiltros) {
        HojaFiltros.mostrar(this, filtros, catalogo, masFiltros, new HojaFiltros.AlElegir() {
            @Override
            public void enMapa(FiltrosBusqueda elegidos) {
                filtros = elegidos;
                alCambiarFiltros();
            }

            @Override
            public void enLista(FiltrosBusqueda elegidos) {
                filtros = elegidos;
                alCambiarFiltros();
                startActivity(new Intent(InquilinoMapaActivity.this, ResultadosActivity.class)
                        .putExtra(FiltrosActivity.EXTRA_FILTROS, filtros));
            }
        });
    }

    private void alCambiarFiltros() {
        mostrarFiltros();
        mostrarPropiedades(true);
    }

    /** Aplica los filtros y deja un pin por cada propiedad que cumple. */
    private void mostrarPropiedades(boolean ajustarCamara) {
        if (mapa == null || !catalogoCargado) {
            return;
        }
        loading.setVisibility(View.GONE);

        List<Propiedad> lista = filtros.aplicar(catalogo);
        visibles.clear();
        for (Propiedad p : lista) {
            visibles.put(p.id, p);
        }

        // Fuera los pines de las propiedades que ya no cumplen los filtros.
        Iterator<Map.Entry<String, Marker>> it = marcadores.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Marker> entrada = it.next();
            if (!visibles.containsKey(entrada.getKey())) {
                entrada.getValue().remove();
                it.remove();
            }
        }
        if (seleccionadaId != null && !visibles.containsKey(seleccionadaId)) {
            deseleccionar();
        } else if (seleccionadaId != null) {
            mostrarTarjeta(visibles.get(seleccionadaId));
        }
        enLista = new ArrayList<>();
        actualizarLista();

        List<Propiedad> porUbicar = new ArrayList<>();
        for (Propiedad p : lista) {
            if (!marcadores.containsKey(p.id)) {
                porUbicar.add(p);
            }
        }
        int actual = ++generacion;
        ajustarAlTerminar = ajustarCamara;
        pendientes = porUbicar.size();
        if (porUbicar.isEmpty()) {
            terminarUbicaciones();
            return;
        }
        for (Propiedad p : porUbicar) {
            UbicacionesPropiedades.resolver(this, p, posicion -> alUbicar(actual, p.id, posicion));
        }
    }

    private void alUbicar(int deGeneracion, String id, LatLng posicion) {
        if (deGeneracion != generacion || isDestroyed() || mapa == null) {
            return;
        }
        Propiedad p = visibles.get(id);
        if (p != null && posicion != null && !marcadores.containsKey(id)) {
            MarcadoresMapa.Pin pin = MarcadoresMapa.crear(this, p, id.equals(seleccionadaId));
            Marker marcador = mapa.addMarker(new MarkerOptions()
                    .position(posicion)
                    .icon(pin.icono)
                    .anchor(pin.anclaX, pin.anclaY)
                    .zIndex(id.equals(seleccionadaId) ? 1f : 0f)
                    .title(p.tituloPublico()));
            if (marcador != null) {
                marcador.setTag(id);
                marcadores.put(id, marcador);
            }
        }
        if (--pendientes <= 0) {
            terminarUbicaciones();
        }
    }

    private void terminarUbicaciones() {
        if (ajustarAlTerminar) {
            ajustarAlTerminar = false;
            ajustarCamara();
        }
        enLista = new ArrayList<>();
        actualizarLista();
    }

    private void limpiarMarcadores() {
        for (Marker marcador : marcadores.values()) {
            marcador.remove();
        }
        marcadores.clear();
    }

    /** Encuadra todos los pines (y tu ubicación si hay casas cerca); con uno solo, se acerca a él. */
    private void ajustarCamara() {
        if (mapa == null || marcadores.isEmpty()) {
            return;
        }
        if (mapContainer.getWidth() == 0) {
            mapContainer.post(this::ajustarCamara);
            return;
        }
        LatLngBounds.Builder limites = new LatLngBounds.Builder();
        boolean conmigo = false;
        for (Marker marcador : marcadores.values()) {
            limites.include(marcador.getPosition());
            conmigo |= miUbicacion != null && distancia(miUbicacion, marcador.getPosition()) < CERCA_METROS;
        }
        if (conmigo) {
            limites.include(miUbicacion);
        }
        if (marcadores.size() == 1 && !conmigo) {
            LatLng unica = marcadores.values().iterator().next().getPosition();
            mapa.animateCamera(CameraUpdateFactory.newLatLngZoom(unica, ZOOM_PROPIEDAD));
            return;
        }
        // El padding del mapa ya descuenta la barra de arriba y la hoja.
        mapa.animateCamera(CameraUpdateFactory.newLatLngBounds(limites.build(), dp(56)));
    }

    // ---------- Filtros ----------

    /** Píldora de precio (blanca o morada con ✕) y número de los demás filtros sobre tune. */
    private void mostrarFiltros() {
        boolean conPrecio = filtros.tienePrecio();
        String texto = HojaFiltros.textoPrecio(this, filtros, true);
        tvPriceFilter.setText(texto);
        btnPrice.setContentDescription(getString(R.string.buscar_price_filter_desc, texto));
        btnPrice.setBackgroundTintList(conPrecio ? ColorStateList.valueOf(color(R.color.brand_primary)) : null);
        tvPriceFilter.setTextColor(color(conPrecio ? R.color.brand_on_primary : R.color.text_primary));
        ivPriceIcon.setImageTintList(ColorStateList.valueOf(color(conPrecio ? R.color.brand_on_primary : R.color.brand_primary)));
        ivPriceExpand.setVisibility(conPrecio ? View.GONE : View.VISIBLE);
        btnClearPrice.setVisibility(conPrecio ? View.VISIBLE : View.GONE);

        int otros = filtros.otrosActivos();
        tvFiltersCount.setVisibility(otros == 0 ? View.GONE : View.VISIBLE);
        tvFiltersCount.setText(String.valueOf(otros));
    }

    // ---------- Hoja de casas y selección ----------

    /** Casas con pin en la parte visible del mapa, por precio. Sin casas en ningún lado: aviso para quitar filtros. */
    private void actualizarLista() {
        if (mapa == null || !catalogoCargado) {
            return;
        }
        boolean vacio = visibles.isEmpty();
        sheetEmpty.setVisibility(vacio ? View.VISIBLE : View.GONE);
        if (vacio) {
            boolean sinCatalogo = catalogo.isEmpty();
            tvCount.setText(sinCatalogo ? R.string.map_empty_title : R.string.map_empty_filters_title);
            tvEmptyText.setText(sinCatalogo ? R.string.tenant_empty : R.string.map_empty_filters_text);
            findViewById(R.id.btn_clear_filters).setVisibility(sinCatalogo ? View.GONE : View.VISIBLE);
            listHouses.removeAllViews();
            enLista = new ArrayList<>();
            return;
        }

        LatLngBounds zona = mapa.getProjection().getVisibleRegion().latLngBounds;
        List<Propiedad> enZona = new ArrayList<>();
        for (Map.Entry<String, Marker> e : marcadores.entrySet()) {
            Propiedad p = visibles.get(e.getKey());
            if (p != null && zona.contains(e.getValue().getPosition())) {
                enZona.add(p);
            }
        }
        enZona.sort((a, b) -> menorPrimero ? Long.compare(a.precio, b.precio) : Long.compare(b.precio, a.precio));
        int n = enZona.size();
        tvCount.setText(getResources().getQuantityString(
                miUbicacion != null ? R.plurals.buscar_count_near : R.plurals.buscar_count_zone, n, n));

        List<String> ids = new ArrayList<>();
        for (Propiedad p : enZona) {
            ids.add(p.id);
        }
        if (ids.equals(enLista)) {
            return;
        }
        enLista = ids;
        listHouses.removeAllViews();
        if (enZona.isEmpty()) {
            TextView aviso = new TextView(this);
            aviso.setText(R.string.buscar_move_map);
            aviso.setTextAppearance(R.style.TextAppearance_Miarriendo_BodySmall);
            aviso.setTextColor(color(R.color.text_secondary));
            listHouses.addView(aviso);
            return;
        }
        for (int i = 0; i < enZona.size(); i++) {
            Propiedad p = enZona.get(i);
            View tarjeta = TarjetasPropiedad.compacta(this, listHouses, p, v -> abrirDetalle(p));
            ponerDireccion(tarjeta, p, false);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tarjeta.getLayoutParams();
            lp.topMargin = i == 0 ? 0 : dp(12);
            listHouses.addView(tarjeta, lp);
        }
    }

    /** "Calle 18 #10-22 · a 400 m" (en la tarjeta del mapa: "… de ti"). Sin tu ubicación, solo la dirección. */
    private void ponerDireccion(View tarjeta, Propiedad p, boolean deTi) {
        Marker marcador = marcadores.get(p.id);
        if (miUbicacion == null || marcador == null) {
            return;
        }
        String metros = Formato.distancia(distancia(miUbicacion, marcador.getPosition()));
        String direccion = noVacio(p.direccion) ? p.direccion : p.direccionCompleta();
        ((TextView) tarjeta.findViewById(R.id.tv_address)).setText(getString(
                deTi ? R.string.buscar_address_distance_you : R.string.buscar_address_distance, direccion, metros));
    }

    private void seleccionar(String id) {
        Propiedad p = visibles.get(id);
        if (p == null) {
            return;
        }
        String anterior = seleccionadaId;
        seleccionadaId = id;
        if (anterior != null && !anterior.equals(id)) {
            marcarMarcador(anterior, false);
        }
        marcarMarcador(id, true);
        mostrarTarjeta(p);
        cardSelected.setVisibility(View.VISIBLE);
        hoja.setState(BottomSheetBehavior.STATE_HIDDEN);
        cerrarTarjeta.setEnabled(true);
        Marker marcador = marcadores.get(id);
        if (marcador != null) {
            LatLng destino = marcador.getPosition();
            // Cuando la tarjeta ya midió su alto, el mapa reserva ese espacio y centra el pin en lo que queda visible.
            cardSelected.post(() -> {
                actualizarPaddingDelMapa();
                mapa.animateCamera(CameraUpdateFactory.newLatLng(destino));
            });
        }
    }

    private void deseleccionar() {
        String anterior = seleccionadaId;
        if (anterior == null) {
            return;
        }
        seleccionadaId = null;
        marcarMarcador(anterior, false);
        cardSelected.setVisibility(View.GONE);
        hoja.setState(BottomSheetBehavior.STATE_HALF_EXPANDED);
        cerrarTarjeta.setEnabled(false);
    }

    private void marcarMarcador(String id, boolean seleccionada) {
        Marker marcador = marcadores.get(id);
        Propiedad p = visibles.get(id);
        if (marcador == null || p == null) {
            return;
        }
        MarcadoresMapa.Pin pin = MarcadoresMapa.crear(this, p, seleccionada);
        marcador.setIcon(pin.icono);
        marcador.setAnchor(pin.anclaX, pin.anclaY);
        marcador.setZIndex(seleccionada ? 1f : 0f);
    }

    /** Casa seleccionada: OwnerPropertyCard con la distancia a ti y el precio completo. */
    private void mostrarTarjeta(Propiedad p) {
        if (p == null) {
            return;
        }
        TarjetasPropiedad.compacta(this, cardSelected, p);
        ponerDireccion(cardSelected, p, true);
    }

    // ---------- Navegación y utilidades ----------

    private void abrirDetalle(Propiedad p) {
        startActivity(new Intent(this, DetalleArriendoActivity.class)
                .putExtra(DetalleArriendoActivity.EXTRA_PROPIEDAD_ID, p.id));
    }

    private static float distancia(LatLng a, LatLng b) {
        float[] r = new float[1];
        Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, r);
        return r[0];
    }

    private int color(int id) {
        return ContextCompat.getColor(this, id);
    }

    private int dp(float valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    private static boolean noVacio(String texto) {
        return texto != null && !texto.trim().isEmpty();
    }
}
