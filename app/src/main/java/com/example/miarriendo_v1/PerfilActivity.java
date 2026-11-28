package com.example.miarriendo_v1;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;

import org.json.JSONObject;

/**
 * Figma: Propietario / Perfil (193:387) y confirmación de cierre de sesión (193:514).
 * Con {@link #EXTRA_INQUILINO}: Inquilino / Perfil y configuración (319:5709), sin estadísticas.
 */
public class PerfilActivity extends AppCompatActivity {

    static final String EXTRA_INQUILINO = "inquilino";

    private TextView tvInitials, tvName, tvEmail, tvRole;
    private TextView tvCountProperties, tvCountTenants, tvCountRequests;
    private boolean inquilino;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Pantallas.edgeToEdge(this);
        inquilino = getIntent().getBooleanExtra(EXTRA_INQUILINO, false);
        setContentView(inquilino ? R.layout.activity_configuracion : R.layout.activity_perfil);
        Pantallas.aplicarInsets(findViewById(R.id.main));

        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            irAlLogin();
            return;
        }

        tvInitials = findViewById(R.id.tv_initials);
        tvName = findViewById(R.id.tv_name);
        tvEmail = findViewById(R.id.tv_email);
        tvRole = findViewById(R.id.tv_role);
        tvCountProperties = findViewById(R.id.tv_count_properties);
        tvCountTenants = findViewById(R.id.tv_count_tenants);
        tvCountRequests = findViewById(R.id.tv_count_requests);

        tvEmail.setText(usuario.getEmail());
        tvRole.setText(inquilino ? R.string.profile_role_tenant : R.string.profile_role_owner);
        if (inquilino) {
            ((TextView) findViewById(R.id.tv_app_bar_title)).setText(R.string.profile_settings_title);
        }

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        configurarItem(R.id.item_personal_data, R.drawable.ic_person, R.string.profile_personal_data);
        configurarItem(R.id.item_security, R.drawable.ic_lock, R.string.profile_security);
        configurarItem(R.id.item_biometric, R.drawable.ic_fingerprint, R.string.profile_biometric);
        findViewById(R.id.item_biometric).setOnClickListener(v ->
                startActivity(new Intent(this, HuellaActivity.class)));
        configurarItem(R.id.item_bank_account, R.drawable.ic_account_balance, R.string.profile_bank_account);
        findViewById(R.id.item_bank_account).setOnClickListener(v ->
                startActivity(new Intent(this, CuentaBancariaActivity.class)));
        configurarItem(R.id.item_notifications, R.drawable.ic_notifications, R.string.profile_notifications);
        configurarItem(R.id.item_help, R.drawable.ic_help, R.string.profile_help);
        configurarItem(R.id.item_terms, R.drawable.ic_description, R.string.profile_terms);
        findViewById(R.id.btn_logout).setOnClickListener(v -> confirmarCierreSesion());
        findViewById(R.id.btn_delete_account).setOnClickListener(v -> confirmarEliminacion());

        cargarPerfil(usuario.getUid());
        if (!inquilino) {
            cargarEstadisticas(usuario.getUid());
        }
    }

    /** Llena un ListItem incluido con su ícono y texto. Las pantallas de destino aún no existen. */
    private void configurarItem(int id, int icono, int texto) {
        View item = findViewById(id);
        ((ImageView) item.findViewById(R.id.iv_icon)).setImageResource(icono);
        ((TextView) item.findViewById(R.id.tv_label)).setText(texto);
        item.setOnClickListener(v -> Toast.makeText(this, R.string.soon, Toast.LENGTH_SHORT).show());
    }

    private void cargarPerfil(String uid) {
        FirebaseDatabase.getInstance().getReference("usuarios").child(uid).get()
                .addOnSuccessListener(snapshot -> {
                    Usuario u = snapshot.getValue(Usuario.class);
                    if (u == null) {
                        return;
                    }
                    String nombre = valor(u.getNombre());
                    String apellido = valor(u.getApellido());
                    tvName.setText((nombre + " " + apellido).trim());
                    tvInitials.setText(iniciales(nombre, apellido));
                    if (!valor(u.getEmail()).isEmpty()) {
                        tvEmail.setText(u.getEmail());
                    }
                    tvRole.setText(RegisterRoleActivity.ROL_INQUILINO.equals(u.getRol())
                            ? R.string.profile_role_tenant : R.string.profile_role_owner);
                });
    }

    /** Propiedades publicadas e inquilinos asignados. Las solicitudes aún no existen en la base. */
    private void cargarEstadisticas(String uid) {
        FirebaseDatabase.getInstance().getReference("propiedades")
                .orderByChild("propietarioId").equalTo(uid).get()
                .addOnSuccessListener(snapshot -> {
                    int propiedades = 0, inquilinos = 0;
                    for (DataSnapshot hijo : snapshot.getChildren()) {
                        Propiedad p = hijo.getValue(Propiedad.class);
                        if (p == null) {
                            continue;
                        }
                        propiedades++;
                        if (p.inquilinoNombre != null && !p.inquilinoNombre.isEmpty()) {
                            inquilinos++;
                        }
                    }
                    tvCountProperties.setText(String.valueOf(propiedades));
                    tvCountTenants.setText(String.valueOf(inquilinos));
                });
        tvCountRequests.setText("0");
    }

    private void confirmarCierreSesion() {
        int mensaje = R.string.logout_message;
        if (inquilino) {
            mensaje = R.string.logout_message_tenant;
        } else if (new BiometricSession(this).isEnabled()) {
            mensaje = R.string.logout_message_biometric;
        }
        Dialogo.nuevo(this)
                .titulo(R.string.logout_title)
                .mensaje(mensaje)
                .cancelar(R.string.cancel)
                .confirmar(R.string.logout_confirm, Dialogo.Tono.DESTRUCTIVO, this::cerrarSesion)
                .mostrar();
    }

    /**
     * Con el ingreso con huella activado se conserva la sesión cifrada: el login muestra
     * "Hola de nuevo" y se vuelve a entrar con la huella. "Cambiar de cuenta" es la salida completa.
     */
    private void cerrarSesion() {
        if (!new BiometricSession(this).isEnabled()) {
            FirebaseAuth.getInstance().signOut();
        }
        irAlLogin();
    }

    private void confirmarEliminacion() {
        Dialogo.nuevo(this)
                .titulo(R.string.delete_account_title)
                .mensaje(inquilino ? R.string.delete_account_message_tenant : R.string.delete_account_message_owner)
                .cancelar(R.string.cancel)
                .confirmar(R.string.delete_account_confirm, Dialogo.Tono.DESTRUCTIVO, this::eliminarCuenta)
                .mostrar();
    }

    /** El servidor borra los datos y el usuario; la app solo cierra la sesión cuando confirma. */
    private void eliminarCuenta() {
        TextView boton = findViewById(R.id.btn_delete_account);
        boton.setClickable(false);
        boton.setText(R.string.delete_account_deleting);
        ApiBackend.post(this, "/api/cuenta/eliminar", new JSONObject(), new ApiBackend.Respuesta() {
            @Override
            public void ok(JSONObject datos) {
                new BiometricSession(getApplicationContext()).disable();
                FirebaseAuth.getInstance().signOut();
                Toast.makeText(getApplicationContext(), R.string.delete_account_done, Toast.LENGTH_LONG).show();
                irAlLogin();
            }

            @Override
            public void error(int estado, String mensaje) {
                if (isDestroyed()) {
                    return;
                }
                boton.setClickable(true);
                boton.setText(R.string.delete_account);
                Dialogo.nuevo(PerfilActivity.this)
                        .titulo(R.string.delete_account_failed_title)
                        .mensaje(mensaje)
                        .confirmar(R.string.delete_account_failed_ok, Dialogo.Tono.PRINCIPAL, null)
                        .mostrar();
            }
        });
    }

    private void irAlLogin() {
        Intent login = new Intent(this, LoginActivity.class);
        login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(login);
        finish();
    }

    /** "Edward", "Trigos" → "ET" */
    private static String iniciales(String nombre, String apellido) {
        StringBuilder sb = new StringBuilder();
        if (!nombre.isEmpty()) sb.append(Character.toUpperCase(nombre.charAt(0)));
        if (!apellido.isEmpty()) sb.append(Character.toUpperCase(apellido.charAt(0)));
        return sb.toString();
    }

    private static String valor(String s) {
        return s == null ? "" : s.trim();
    }
}
