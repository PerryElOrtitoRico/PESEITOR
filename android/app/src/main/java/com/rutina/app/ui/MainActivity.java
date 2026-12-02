package com.rutina.app.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.rutina.app.App;
import com.rutina.app.R;
import com.rutina.app.datos.Almacen;
import com.rutina.registro.PlanCelular;
import com.rutina.registro.RegistroCelular;

import java.io.IOException;

/**
 * Inicio de PESEITOR: barra de abajo con Sesión · Pliometría · Planes · Exportar. También recibe planes y registros que llegan por el menú
 * Compartir o "Abrir con" de Android, sin mirar el nombre ni el tipo del archivo (decide el campo "formato").
 */
public class MainActivity extends AppCompatActivity {

    private BottomNavigationView navegacion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        Bordes.aplicar(this, true);
        setSupportActionBar((MaterialToolbar) findViewById(R.id.barra));

        navegacion = findViewById(R.id.navegacion);
        navegacion.setOnItemSelectedListener(item -> {
            mostrar(item.getItemId());
            return true;
        });

        // Al recrearse (girar, cambiar de modo) la barra y el fragmento se restauran solos.
        if (savedInstanceState == null) {
            mostrar(R.id.nav_sesion);
            manejarIntent(getIntent());
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        manejarIntent(intent);
    }

    private void mostrar(int seccion) {
        Fragment f;
        if (seccion == R.id.nav_plio) f = new PlioFragment();
        else if (seccion == R.id.nav_planes) f = new PlanesFragment();
        else if (seccion == R.id.nav_exportar) f = new ExportarFragment();
        else f = new InicioFragment();
        getSupportFragmentManager().beginTransaction().replace(R.id.contenido, f).commit();
    }

    /** Muestra la sección Sesión (y la rearma si ya estaba ahí). */
    void irASesion() {
        if (navegacion.getSelectedItemId() == R.id.nav_sesion) mostrar(R.id.nav_sesion);
        else navegacion.setSelectedItemId(R.id.nav_sesion);
    }

    /** Un archivo recibido por Compartir (ACTION_SEND) o "Abrir con" (ACTION_VIEW). */
    @SuppressWarnings("deprecation")
    private void manejarIntent(Intent intent) {
        if (intent == null) return;
        String accion = intent.getAction();
        String texto = null;
        try {
            if (Intent.ACTION_SEND.equals(accion)) {
                Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                texto = uri != null ? Archivos.leerTexto(getContentResolver(), uri) : intent.getStringExtra(Intent.EXTRA_TEXT);
            } else if (Intent.ACTION_VIEW.equals(accion) && intent.getData() != null) {
                texto = Archivos.leerTexto(getContentResolver(), intent.getData());
            }
        } catch (IOException | SecurityException e) {
            Dialogos.aviso(this, "No se pudo leer el archivo", String.valueOf(e.getMessage()));
            return;
        }
        if (texto != null) cargarTexto(texto);
    }

    /** Carga un plan o un registro (según su campo "formato"); lo deja activo y muestra la sección Sesión. */
    void cargarTexto(String texto) {
        cargarTexto(texto, false);
    }

    private void cargarTexto(String texto, boolean reemplazar) {
        try {
            Object cargado = App.almacen().cargarDesdeTexto(texto, reemplazar);
            if (cargado instanceof PlanCelular) {
                PlanCelular plan = (PlanCelular) cargado;
                App.almacen().activo(plan.mesocicloId());
                Toast.makeText(this, "Plan cargado: " + plan.perfil(), Toast.LENGTH_SHORT).show();
            } else {
                RegistroCelular registro = (RegistroCelular) cargado;
                App.almacen().activo(registro.mesocicloId());
                Toast.makeText(this, "Registro cargado: " + registro.sesiones().size() + " sesiones", Toast.LENGTH_SHORT).show();
            }
            irASesion();
        } catch (Almacen.PisaSesiones e) {
            Dialogos.confirmar(this, "Este registro no tiene " + e.cantidad + (e.cantidad == 1 ? " sesión que ya anotaste" : " sesiones que ya anotaste")
                    + " en el celular. Si lo cargás, se pierden. ¿Reemplazar igual?", "Reemplazar", () -> cargarTexto(texto, true));
        } catch (IllegalArgumentException e) {
            Dialogos.aviso(this, "No se pudo cargar", String.valueOf(e.getMessage()));
        } catch (IOException e) {
            Dialogos.aviso(this, "No se pudo guardar", String.valueOf(e.getMessage()));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        SyncPanel.lanzar();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.principal, menu);
        menu.findItem(R.id.menu_oscuro).setChecked(App.almacen().oscuro());
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.menu_oscuro) {
            boolean oscuro = !item.isChecked();
            item.setChecked(oscuro);
            try {
                App.almacen().oscuro(oscuro);
            } catch (IOException e) {
                // si no se puede guardar, el modo igual se aplica en esta sesión
            }
            App.aplicarTema(oscuro);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
