package com.rodrigopdq.desviabomba;

import android.animation.ObjectAnimator;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Tela do jogo "Desvia da Bomba".
 *
 * Regras:
 *  - Diamantes (💎) e bombas (💣) aparecem em casas aleatórias de um tabuleiro 4x4
 *    e somem depois de um tempo.
 *  - Tocar num diamante: +10 pontos. Com 5 ou mais acertos seguidos (combo): +5 de bônus.
 *  - Tocar numa bomba: -15 pontos e perde 1 vida (são 3 vidas).
 *  - Tocar numa casa vazia: -2 pontos.
 *  - A partida termina quando o tempo (30 s) acaba ou quando as 3 vidas acabam.
 *  - Quanto maior a pontuação, mais rápido os itens aparecem/somem e mais bombas surgem.
 */
public class GameActivity extends AppCompatActivity {

    // ----- Configuração das regras -----
    private static final int TAMANHO_GRADE = 4;
    private static final int TOTAL_CELULAS = TAMANHO_GRADE * TAMANHO_GRADE;
    private static final long DURACAO_PARTIDA_MS = 30_000;
    private static final int MAX_VIDAS = 3;
    private static final int PONTOS_ACERTO = 10;
    private static final int BONUS_COMBO = 5;
    private static final int COMBO_MINIMO = 5;
    private static final int PENALIDADE_BOMBA = 15;
    private static final int PENALIDADE_VAZIO = 2;

    private enum Estado { VAZIO, DIAMANTE, BOMBA }

    // ----- Views -----
    private GridLayout grid;
    private TextView tvPontos, tvTempo, tvVidas, tvFeedback;
    private ProgressBar progressTempo;
    private TextView[] celulas;

    // ----- Estado da partida -----
    private final Estado[] estados = new Estado[TOTAL_CELULAS];
    // "versão" de cada célula: evita que um sumiço agendado apague um item novo
    private final int[] versoes = new int[TOTAL_CELULAS];
    private int pontuacao, acertos, bombasTocadas, combo;
    private long tempoRestanteMs;
    private boolean emJogo = false;
    private boolean pausado = false;
    private boolean mostrarPausaAoVoltar = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private CountDownTimer timer;
    private AlertDialog dialogAtual;

    private String apelido;
    private RecordeManager recordeManager;
    private SomEfeitos som;

    /** Gera itens no tabuleiro em intervalos que diminuem com a pontuação. */
    private final Runnable gerador = new Runnable() {
        @Override
        public void run() {
            if (!emJogo || pausado) return;
            gerarItem();
            // com pontuação alta, às vezes aparecem dois itens de uma vez
            if (pontuacao >= 150 && random.nextDouble() < 0.35) {
                gerarItem();
            }
            handler.postDelayed(this, intervaloGeracao());
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        apelido = getIntent().getStringExtra(MainActivity.EXTRA_APELIDO);
        if (apelido == null || apelido.isEmpty()) apelido = "Jogador";

        recordeManager = new RecordeManager(this);
        som = new SomEfeitos();

        grid = findViewById(R.id.grid);
        tvPontos = findViewById(R.id.tvPontos);
        tvTempo = findViewById(R.id.tvTempo);
        tvVidas = findViewById(R.id.tvVidas);
        tvFeedback = findViewById(R.id.tvFeedback);
        progressTempo = findViewById(R.id.progressTempo);
        MaterialButton btnDesistir = findViewById(R.id.btnDesistir);

        btnDesistir.setOnClickListener(v -> pedirDesistencia());

        // botão "voltar" do celular também pede confirmação
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                pedirDesistencia();
            }
        });

        // espera o GridLayout ser medido para criar células quadradas
        grid.post(() -> {
            criarCelulas();
            iniciarPartida();
        });
    }

    // ==================================================================
    // Montagem do tabuleiro
    // ==================================================================
    private void criarCelulas() {
        if (celulas != null) return;
        celulas = new TextView[TOTAL_CELULAS];

        int margem = dp(5);
        int tamanho = grid.getWidth() / TAMANHO_GRADE - 2 * margem;

        for (int i = 0; i < TOTAL_CELULAS; i++) {
            TextView tv = new TextView(this);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = tamanho;
            lp.height = tamanho;
            lp.setMargins(margem, margem, margem, margem);

            final int indice = i;
            tv.setOnClickListener(v -> aoTocar(indice));

            grid.addView(tv, lp);
            celulas[i] = tv;
            estados[i] = Estado.VAZIO;
            renderizar(i);
        }
    }

    // ==================================================================
    // Ciclo da partida
    // ==================================================================
    private void iniciarPartida() {
        pontuacao = 0;
        acertos = 0;
        bombasTocadas = 0;
        combo = 0;
        limparTabuleiro();
        tvFeedback.setText("");
        atualizarPlacar();

        emJogo = true;
        pausado = false;
        tempoRestanteMs = DURACAO_PARTIDA_MS;
        atualizarTempo();
        iniciarTimer(DURACAO_PARTIDA_MS);
        handler.postDelayed(gerador, 600);
    }

    private void iniciarTimer(long duracaoMs) {
        if (timer != null) timer.cancel();
        timer = new CountDownTimer(duracaoMs, 100) {
            @Override
            public void onTick(long restante) {
                tempoRestanteMs = restante;
                atualizarTempo();
            }

            @Override
            public void onFinish() {
                tempoRestanteMs = 0;
                atualizarTempo();
                encerrarPartida(getString(R.string.motivo_tempo));
            }
        }.start();
    }

    private void encerrarPartida(String motivo) {
        if (!emJogo) return;
        emJogo = false;
        pausado = false;

        if (timer != null) timer.cancel();
        handler.removeCallbacksAndMessages(null);
        limparTabuleiro();
        som.fim();

        int duracaoSeg = (int) Math.max(1, Math.round((DURACAO_PARTIDA_MS - tempoRestanteMs) / 1000.0));

        // 1) recorde local (SharedPreferences)
        boolean novoRecorde = recordeManager.atualizarSeMaior(pontuacao);

        // 2) registro no WebService (POST) - se falhar, o jogo segue normalmente
        enviarParaWebService(duracaoSeg, novoRecorde);

        // 3) AlertDialog de fim de jogo
        mostrarDialogoFim(motivo, duracaoSeg, novoRecorde);
    }

    private void enviarParaWebService(int duracaoSeg, boolean novoRecorde) {
        String data = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        Jogada jogada = new Jogada(apelido, WebServiceClient.GRUPO, data, pontuacao, duracaoSeg, novoRecorde);

        WebServiceClient.registrarJogada(jogada, new WebServiceClient.Callback<String>() {
            @Override
            public void onSucesso(String resposta) {
                Toast.makeText(getApplicationContext(), R.string.ws_enviado, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onErro(String mensagem) {
                Toast.makeText(getApplicationContext(), R.string.ws_falha_envio, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void mostrarDialogoFim(String motivo, int duracaoSeg, boolean novoRecorde) {
        if (isFinishing() || isDestroyed()) return;
        fecharDialogo();

        String mensagem = getString(R.string.fim_mensagem,
                motivo, pontuacao, acertos, bombasTocadas, duracaoSeg);

        dialogAtual = new AlertDialog.Builder(this)
                .setTitle(novoRecorde ? R.string.fim_titulo_recorde : R.string.fim_titulo)
                .setMessage(mensagem)
                .setCancelable(false)
                .setPositiveButton(R.string.btn_jogar_novamente, (d, w) -> iniciarPartida())
                .setNegativeButton(R.string.btn_tela_inicial, (d, w) -> finish())
                .show();
    }

    // ==================================================================
    // Pausa / desistência
    // ==================================================================
    private void pedirDesistencia() {
        if (!emJogo) {
            finish();
            return;
        }
        pausar();
        mostrarDialogoPausa();
    }

    private void mostrarDialogoPausa() {
        if (isFinishing() || isDestroyed()) return;
        if (dialogAtual != null && dialogAtual.isShowing()) return;

        dialogAtual = new AlertDialog.Builder(this)
                .setTitle(R.string.desistir_titulo)
                .setMessage(R.string.desistir_mensagem)
                .setCancelable(false)
                .setPositiveButton(R.string.btn_continuar, (d, w) -> retomar())
                .setNegativeButton(R.string.btn_desistir, (d, w) -> {
                    emJogo = false;
                    finish();
                })
                .show();
    }

    private void pausar() {
        if (!emJogo || pausado) return;
        pausado = true;
        if (timer != null) timer.cancel();
        handler.removeCallbacksAndMessages(null);
        limparTabuleiro();
    }

    private void retomar() {
        if (!emJogo || !pausado) return;
        pausado = false;
        iniciarTimer(tempoRestanteMs);
        handler.postDelayed(gerador, 400);
    }

    @Override
    protected void onPause() {
        super.onPause();
        // app foi para segundo plano no meio da partida: pausa
        if (emJogo && !pausado) {
            pausar();
            mostrarPausaAoVoltar = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mostrarPausaAoVoltar) {
            mostrarPausaAoVoltar = false;
            mostrarDialogoPausa();
        }
    }

    @Override
    protected void onDestroy() {
        emJogo = false;
        if (timer != null) timer.cancel();
        handler.removeCallbacksAndMessages(null);
        fecharDialogo();
        som.liberar();
        super.onDestroy();
    }

    private void fecharDialogo() {
        if (dialogAtual != null && dialogAtual.isShowing()) {
            dialogAtual.dismiss();
        }
        dialogAtual = null;
    }

    // ==================================================================
    // Mecânica
    // ==================================================================
    private void gerarItem() {
        List<Integer> livres = new ArrayList<>();
        for (int i = 0; i < TOTAL_CELULAS; i++) {
            if (estados[i] == Estado.VAZIO) livres.add(i);
        }
        if (livres.isEmpty()) return;

        int indice = livres.get(random.nextInt(livres.size()));
        estados[indice] = random.nextDouble() < probabilidadeBomba() ? Estado.BOMBA : Estado.DIAMANTE;
        final int versao = ++versoes[indice];
        renderizar(indice);
        animarSurgimento(celulas[indice]);

        // agenda o sumiço do item
        handler.postDelayed(() -> expirar(indice, versao), tempoDeVida());
    }

    private void expirar(int indice, int versao) {
        if (!emJogo || versoes[indice] != versao) return; // célula já mudou
        if (estados[indice] == Estado.DIAMANTE) {
            combo = 0; // deixou um diamante escapar: perde o combo
        }
        estados[indice] = Estado.VAZIO;
        versoes[indice]++;
        renderizar(indice);
    }

    private void aoTocar(int indice) {
        if (!emJogo || pausado) return;
        TextView celula = celulas[indice];

        switch (estados[indice]) {
            case DIAMANTE: {
                combo++;
                acertos++;
                int ganho = PONTOS_ACERTO + (combo >= COMBO_MINIMO ? BONUS_COMBO : 0);
                pontuacao += ganho;
                String texto = combo >= COMBO_MINIMO ? "COMBO x" + combo + "  +" + ganho : "+" + ganho;
                mostrarFeedback(texto, cor(R.color.verde));
                esvaziar(indice);
                piscar(celula, cor(R.color.verde_claro));
                animarToque(celula);
                som.acerto();
                break;
            }
            case BOMBA: {
                bombasTocadas++;
                combo = 0;
                pontuacao = Math.max(0, pontuacao - PENALIDADE_BOMBA);
                mostrarFeedback("💥 BOOM!  -" + PENALIDADE_BOMBA, cor(R.color.vermelho));
                esvaziar(indice);
                piscar(celula, cor(R.color.vermelho));
                tremer(celula);
                celula.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                som.bomba();
                atualizarPlacar();
                if (bombasTocadas >= MAX_VIDAS) {
                    encerrarPartida(getString(R.string.motivo_bombas));
                }
                return;
            }
            case VAZIO:
            default: {
                combo = 0;
                pontuacao = Math.max(0, pontuacao - PENALIDADE_VAZIO);
                mostrarFeedback("-" + PENALIDADE_VAZIO, cor(R.color.texto_secundario));
                tremer(celula);
                som.erro();
                break;
            }
        }
        atualizarPlacar();
    }

    /** Dificuldade progressiva: quanto mais pontos, menor o intervalo. */
    private long intervaloGeracao() {
        return Math.max(380, 850 - pontuacao * 2L);
    }

    /** Quanto mais pontos, menos tempo o item fica na tela. */
    private long tempoDeVida() {
        return Math.max(650, 1500 - pontuacao * 3L);
    }

    /** Quanto mais pontos, mais bombas (máximo 45%). */
    private double probabilidadeBomba() {
        return Math.min(0.45, 0.22 + pontuacao / 800.0);
    }

    // ==================================================================
    // Interface / feedback visual
    // ==================================================================
    private void esvaziar(int indice) {
        estados[indice] = Estado.VAZIO;
        versoes[indice]++;
        celulas[indice].setText("");
    }

    private void limparTabuleiro() {
        for (int i = 0; i < TOTAL_CELULAS; i++) {
            estados[i] = Estado.VAZIO;
            versoes[i]++;
            if (celulas != null) renderizar(i);
        }
    }

    private void renderizar(int indice) {
        TextView tv = celulas[indice];
        switch (estados[indice]) {
            case DIAMANTE:
                tv.setText("💎");
                tv.setBackground(fundo(0xFF1E6B45, cor(R.color.verde)));
                break;
            case BOMBA:
                tv.setText("💣");
                tv.setBackground(fundo(cor(R.color.vermelho_escuro), cor(R.color.vermelho)));
                break;
            case VAZIO:
            default:
                tv.setText("");
                tv.setBackground(fundo(cor(R.color.celula_vazia), 0));
                break;
        }
    }

    private GradientDrawable fundo(int corFundo, int corBorda) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(corFundo);
        g.setCornerRadius(dp(14));
        if (corBorda != 0) g.setStroke(dp(2), corBorda);
        return g;
    }

    /** Pisca a célula numa cor e depois volta ao estado atual dela. */
    private void piscar(TextView celula, int corFlash) {
        celula.setBackground(fundo(corFlash, 0));
        final int indice = indiceDe(celula);
        handler.postDelayed(() -> {
            if (indice >= 0) renderizar(indice);
        }, 180);
    }

    private int indiceDe(View v) {
        for (int i = 0; i < TOTAL_CELULAS; i++) {
            if (celulas[i] == v) return i;
        }
        return -1;
    }

    private void animarSurgimento(View v) {
        v.setScaleX(0.4f);
        v.setScaleY(0.4f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
    }

    private void animarToque(View v) {
        v.animate().cancel();
        v.setScaleX(1.15f);
        v.setScaleY(1.15f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
    }

    private void tremer(View v) {
        ObjectAnimator.ofFloat(v, "translationX", 0, 14, -14, 9, -9, 4, 0)
                .setDuration(300)
                .start();
    }

    private void mostrarFeedback(String texto, int corTexto) {
        tvFeedback.animate().cancel();
        tvFeedback.setText(texto);
        tvFeedback.setTextColor(corTexto);
        tvFeedback.setAlpha(1f);
        tvFeedback.setScaleX(1.35f);
        tvFeedback.setScaleY(1.35f);
        tvFeedback.animate()
                .setStartDelay(0)
                .scaleX(1f).scaleY(1f)
                .setDuration(150)
                .withEndAction(() -> tvFeedback.animate()
                        .setStartDelay(450)
                        .alpha(0f)
                        .setDuration(300)
                        .start())
                .start();
    }

    private void atualizarPlacar() {
        tvPontos.setText(getString(R.string.pontos_formato, pontuacao));

        StringBuilder vidas = new StringBuilder();
        for (int i = 0; i < MAX_VIDAS; i++) {
            vidas.append(i < MAX_VIDAS - bombasTocadas ? "❤️" : "🖤");
        }
        tvVidas.setText(vidas.toString());
    }

    private void atualizarTempo() {
        int segundos = (int) Math.ceil(tempoRestanteMs / 1000.0);
        tvTempo.setText(getString(R.string.tempo_formato, segundos));
        tvTempo.setTextColor(segundos <= 5 ? cor(R.color.vermelho) : cor(R.color.ouro));
        progressTempo.setProgress((int) (tempoRestanteMs / 100));
    }

    private int cor(int resId) {
        return ContextCompat.getColor(this, resId);
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }
}
