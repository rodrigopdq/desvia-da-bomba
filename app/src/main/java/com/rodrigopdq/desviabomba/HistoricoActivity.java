package com.rodrigopdq.desviabomba;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Tela "Histórico de Jogadas".
 * Consulta o WebService (GET) e mostra num RecyclerView:
 *  - as 10 partidas mais recentes, ou
 *  - o top 10 de pontuações.
 * As 3 maiores pontuações da lista exibida ficam destacadas (ouro, prata, bronze).
 */
public class HistoricoActivity extends AppCompatActivity {

    /** Quantos registros buscar para calcular o top 10 (a API não ordena por pontos). */
    private static final int LIMITE_CONSULTA = 200;
    private static final int TAMANHO_LISTA = 10;

    private RecyclerView rvJogadas;
    private ProgressBar progress;
    private LinearLayout painelMensagem;
    private TextView tvMensagem;
    private MaterialButtonToggleGroup toggleModo;

    private final JogadaAdapter adapter = new JogadaAdapter();
    private List<Jogada> recentes = new ArrayList<>();
    private List<Jogada> top10 = new ArrayList<>();
    private boolean carregado = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historico);

        rvJogadas = findViewById(R.id.rvJogadas);
        progress = findViewById(R.id.progress);
        painelMensagem = findViewById(R.id.painelMensagem);
        tvMensagem = findViewById(R.id.tvMensagem);
        toggleModo = findViewById(R.id.toggleModo);
        MaterialButton btnTentarNovamente = findViewById(R.id.btnTentarNovamente);
        MaterialButton btnLogHttp = findViewById(R.id.btnLogHttp);

        rvJogadas.setLayoutManager(new LinearLayoutManager(this));
        rvJogadas.setAdapter(adapter);

        findViewById(R.id.btnVoltar).setOnClickListener(v -> finish());
        btnTentarNovamente.setOnClickListener(v -> carregar());
        btnLogHttp.setOnClickListener(v -> mostrarLogHttp());

        estilizarBotaoModo(findViewById(R.id.btnRecentes));
        estilizarBotaoModo(findViewById(R.id.btnTop10));

        toggleModo.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked && carregado) exibirLista();
        });

        carregar();
    }

    /** Botão selecionado fica laranja; o outro fica com a cor do card. */
    private void estilizarBotaoModo(MaterialButton botao) {
        int[][] estados = {{android.R.attr.state_checked}, {}};
        int[] cores = {
                ContextCompat.getColor(this, R.color.laranja),
                ContextCompat.getColor(this, R.color.fundo_card)
        };
        botao.setBackgroundTintList(new ColorStateList(estados, cores));
        botao.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.laranja)));
        botao.setTextColor(ContextCompat.getColor(this, R.color.branco));
    }

    /** GET no WebService. */
    private void carregar() {
        progress.setVisibility(View.VISIBLE);
        painelMensagem.setVisibility(View.GONE);
        rvJogadas.setVisibility(View.GONE);

        WebServiceClient.listarJogadas(LIMITE_CONSULTA, new WebServiceClient.Callback<List<Jogada>>() {
            @Override
            public void onSucesso(List<Jogada> todas) {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(View.GONE);
                separarListas(todas);
                carregado = true;
                exibirLista();
            }

            @Override
            public void onErro(String mensagem) {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(View.GONE);
                carregado = false;
                mostrarMensagem(getString(R.string.historico_erro, mensagem), true);
            }
        });
    }

    /** Monta as listas "10 recentes" e "top 10" a partir da resposta do GET. */
    private void separarListas(List<Jogada> todas) {
        // mais recentes primeiro (o id cresce a cada novo registro)
        List<Jogada> porData = new ArrayList<>(todas);
        Collections.sort(porData, (a, b) -> Integer.compare(b.getId(), a.getId()));
        recentes = new ArrayList<>(porData.subList(0, Math.min(TAMANHO_LISTA, porData.size())));

        // maiores pontuações primeiro; empate: quem fez antes fica na frente
        List<Jogada> porPontos = new ArrayList<>(todas);
        Collections.sort(porPontos, (a, b) -> {
            int cmp = Integer.compare(b.getPontuacao(), a.getPontuacao());
            return cmp != 0 ? cmp : Integer.compare(a.getId(), b.getId());
        });
        top10 = new ArrayList<>(porPontos.subList(0, Math.min(TAMANHO_LISTA, porPontos.size())));
    }

    private void exibirLista() {
        boolean modoTop = toggleModo.getCheckedButtonId() == R.id.btnTop10;
        List<Jogada> lista = modoTop ? top10 : recentes;

        if (lista.isEmpty()) {
            mostrarMensagem(getString(R.string.historico_vazio), false);
            return;
        }
        painelMensagem.setVisibility(View.GONE);
        rvJogadas.setVisibility(View.VISIBLE);
        adapter.setJogadas(lista);
        rvJogadas.scrollToPosition(0);
    }

    private void mostrarMensagem(String texto, boolean mostrarBotaoTentar) {
        rvJogadas.setVisibility(View.GONE);
        painelMensagem.setVisibility(View.VISIBLE);
        tvMensagem.setText(texto);
        findViewById(R.id.btnTentarNovamente)
                .setVisibility(mostrarBotaoTentar ? View.VISIBLE : View.GONE);
    }

    /** Mostra as últimas chamadas HTTP e os JSON enviados/recebidos. */
    private void mostrarLogHttp() {
        String log = WebServiceClient.getLogChamadas();
        new AlertDialog.Builder(this)
                .setTitle(R.string.log_titulo)
                .setMessage(log.isEmpty() ? getString(R.string.log_vazio) : log)
                .setPositiveButton(R.string.ok, null)
                .show();
    }
}
