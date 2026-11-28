package com.example.miarriendo_v1;

import android.content.Intent;
import android.graphics.drawable.Animatable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Figma: Onboarding / Splash. Anima el logo (la casa se construye, 783:1059) y, si ya hay sesión, abre el inicio
 * del usuario; si no, pasa al login.
 */
public class SplashActivity extends AppCompatActivity {

    /** La animación del logo dura 1,45 s. */
    private static final long SPLASH_DELAY_MS = 1500;
    /** Cada cuánto se vuelve a mirar la red si al terminar el splash no hay internet. */
    private static final long REVISAR_RED_MS = 500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable abrirLogin = this::continuar;

    /** Sin internet se queda aquí (con el aviso de MiArriendoApp): sin red no se puede leer el rol. */
    private void continuar() {
        if (!Conexion.hayInternet(this)) {
            handler.postDelayed(abrirLogin, REVISAR_RED_MS);
            return;
        }
        Runnable irAlLogin = () -> {
            startActivity(new Intent(SplashActivity.this, LoginActivity.class));
            finish();
        };
        // Con el ingreso con huella activado, la sesión guardada se desbloquea en el login.
        if (new BiometricSession(this).isEnabled()) {
            irAlLogin.run();
        } else {
            Pantallas.abrirInicio(this, irAlLogin);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Pantallas.edgeToEdge(this);
        setContentView(R.layout.activity_splash);
    }

    @Override
    protected void onStart() {
        super.onStart();
        ImageView logo = findViewById(R.id.iv_logo);
        ((Animatable) logo.getDrawable()).start();
        handler.postDelayed(abrirLogin, SPLASH_DELAY_MS);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(abrirLogin);
    }
}
