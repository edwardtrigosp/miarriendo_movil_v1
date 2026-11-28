package com.example.miarriendo_v1;

import com.google.android.material.textfield.TextInputLayout;
import android.widget.EditText;
import android.text.TextWatcher;
import android.text.Editable;
import android.graphics.Rect;
import android.content.Intent;
import android.graphics.Color;
import android.view.View;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;

/** Utilidades compartidas por las pantallas. */
final class Pantallas {

    private Pantallas() {
    }

    /** Activa edge-to-edge; los íconos de las barras del sistema siguen el modo claro u oscuro. */
    static void edgeToEdge(ComponentActivity activity) {
        EdgeToEdge.enable(activity,
                SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT));
    }

    /** El error de un campo desaparece en cuanto la persona lo corrige. */
    static void limpiarErrorAlEscribir(TextInputLayout... campos) {
        for (TextInputLayout campo : campos) {
            EditText entrada = campo.getEditText();
            if (entrada == null) {
                continue;
            }
            entrada.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    campo.setError(null);
                }
            });
        }
    }

    /** Deja el contenido fuera de la barra de estado y de navegación (edge-to-edge). */
    static void aplicarInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            if (insets.isVisible(WindowInsetsCompat.Type.ime())) {
                // Al salir el teclado, el campo en el que se escribe queda a la vista.
                v.post(() -> {
                    View campo = v.findFocus();
                    if (campo instanceof EditText) {
                        campo.requestRectangleOnScreen(new Rect(0, 0, campo.getWidth(), campo.getHeight()), false);
                    }
                });
            }
            return insets;
        });
    }

    /** Destino después de iniciar sesión o crear la cuenta, según el rol guardado en Firebase. */
    static void abrirInicio(ComponentActivity activity) {
        abrirInicio(activity, () -> Toast.makeText(activity, R.string.home_pending, Toast.LENGTH_LONG).show());
    }

    /**
     * Abre el inicio que corresponde al rol del usuario con sesión iniciada.
     * Si no hay sesión o no se pudo leer su rol, ejecuta {@code sinInicio}.
     */
    static void abrirInicio(ComponentActivity activity, Runnable sinInicio) {
        FirebaseUser usuario = FirebaseAuth.getInstance().getCurrentUser();
        if (usuario == null) {
            sinInicio.run();
            return;
        }
        FirebaseDatabase.getInstance().getReference("usuarios").child(usuario.getUid()).child("rol")
                .get()
                .addOnSuccessListener(snapshot -> {
                    String rol = snapshot.getValue(String.class);
                    // Un solo inicio por módulos para los dos roles; sin rol conocido no hay inicio que abrir.
                    if (!RegisterRoleActivity.ROL_PROPIETARIO.equals(rol) && !RegisterRoleActivity.ROL_INQUILINO.equals(rol)) {
                        sinInicio.run();
                        return;
                    }
                    Intent inicio = new Intent(activity, InicioActivity.class);
                    inicio.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    activity.startActivity(inicio);
                })
                .addOnFailureListener(e -> sinInicio.run());
    }
}
