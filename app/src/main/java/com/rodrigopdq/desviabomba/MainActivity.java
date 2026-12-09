package com.rodrigopdq.desviabomba;

import android.content.Intent;
import android.os.Bundle;
import android.view.animation.AnimationUtils;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

/**
 * Tela inicial: nome/logo do jogo, recorde salvo, apelido do jogador,
 * botão para jogar e botão para o histórico.
 */
public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_APELIDO = "apelido";

    private TextView tvRecorde;
    private EditText etApelido;
    private RecordeManager recordeManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        recordeManager = new RecordeManager(this);

        tvRecorde = findViewById(R.id.tvRecorde);
        etApelido = findViewById(R.id.etApelido);
        ImageView imgLogo = findViewById(R.id.imgLogo);
        MaterialButton btnJogar = findViewById(R.id.btnJogar);
        MaterialButton btnHistorico = findViewById(R.id.btnHistorico);

        // animação do logo
        imgLogo.startAnimation(AnimationUtils.loadAnimation(this, R.anim.pulsar));

        // traz o último apelido usado
        etApelido.setText(recordeManager.getApelido());

        btnJogar.setOnClickListener(v -> iniciarJogo());
        btnHistorico.setOnClickListener(v ->
                startActivity(new Intent(this, HistoricoActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // atualiza o recorde sempre que volta para a tela inicial
        tvRecorde.setText("🏆 " + recordeManager.getRecorde());
    }

    private void iniciarJogo() {
        String apelido = etApelido.getText().toString().trim();
        if (apelido.isEmpty()) {
            etApelido.setError(getString(R.string.erro_apelido));
            etApelido.requestFocus();
            return;
        }
        recordeManager.salvarApelido(apelido);

        Intent intent = new Intent(this, GameActivity.class);
        intent.putExtra(EXTRA_APELIDO, apelido);
        startActivity(intent);
    }
}
