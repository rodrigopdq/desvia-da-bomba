package com.rodrigopdq.desviabomba;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Cliente do WebService do professor.
 *
 * Endpoint: https://ferdinandizdoom.com/trabalho_final/api/jogadas.php
 *  - POST: registra uma partida (corpo JSON)
 *  - GET : lista partidas (?grupo=...&limite=...), mais recentes primeiro
 *
 * Usa HttpURLConnection (nativo do Android) numa thread separada,
 * e devolve o resultado na thread principal (UI) pelo Callback.
 *
 * Toda chamada é registrada no Logcat com a tag "WS_HTTP"
 * (método, URL, JSON enviado, código HTTP e JSON recebido).
 */
public class WebServiceClient {

    public static final String TAG = "WS_HTTP";
    public static final String URL_API = "https://ferdinandizdoom.com/trabalho_final/api/jogadas.php";

    /** Identifica os registros deste jogo no banco compartilhado da turma. */
    public static final String GRUPO = "desvia_bomba_rodrigopdq";

    private static final int TIMEOUT_MS = 10000;

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    /** Guarda as últimas chamadas para exibir na tela (botão "Ver JSON"). */
    private static final List<String> logChamadas = new ArrayList<>();
    private static final int MAX_LOG = 6;

    public interface Callback<T> {
        void onSucesso(T resultado);
        void onErro(String mensagem);
    }

    // ------------------------------------------------------------------
    // POST - registrar partida
    // ------------------------------------------------------------------
    public static void registrarJogada(Jogada jogada, Callback<String> callback) {
        executor.execute(() -> {
            try {
                String corpo = jogada.toJson().toString();
                String resposta = requisicao("POST", URL_API, corpo);

                // A API não documenta a resposta do POST: se vier JSON com
                // "sucesso": false, tratamos como erro; caso contrário, ok.
                try {
                    JSONObject json = new JSONObject(resposta);
                    if (json.has("sucesso") && !json.optBoolean("sucesso")) {
                        String msg = json.optString("mensagem", json.optString("erro", "sucesso=false"));
                        throw new IOException("Servidor recusou: " + msg);
                    }
                } catch (org.json.JSONException ignorado) {
                    // resposta não é JSON: o código HTTP 2xx já indica sucesso
                }

                mainHandler.post(() -> callback.onSucesso(resposta));
            } catch (Exception e) {
                Log.e(TAG, "Falha no POST: " + e.getMessage(), e);
                String msg = descreverErro(e);
                mainHandler.post(() -> callback.onErro(msg));
            }
        });
    }

    // ------------------------------------------------------------------
    // GET - listar partidas do grupo
    // ------------------------------------------------------------------
    public static void listarJogadas(int limite, Callback<List<Jogada>> callback) {
        executor.execute(() -> {
            try {
                String url = URL_API
                        + "?grupo=" + URLEncoder.encode(GRUPO, "UTF-8")
                        + "&limite=" + limite;

                String resposta = requisicao("GET", url, null);

                JSONObject json = new JSONObject(resposta);
                if (!json.optBoolean("sucesso", false)) {
                    throw new IOException("Servidor retornou sucesso=false");
                }

                List<Jogada> lista = new ArrayList<>();
                JSONArray array = json.optJSONArray("jogadas");
                if (array != null) {
                    for (int i = 0; i < array.length(); i++) {
                        lista.add(Jogada.fromJson(array.getJSONObject(i)));
                    }
                }

                mainHandler.post(() -> callback.onSucesso(lista));
            } catch (Exception e) {
                Log.e(TAG, "Falha no GET: " + e.getMessage(), e);
                String msg = descreverErro(e);
                mainHandler.post(() -> callback.onErro(msg));
            }
        });
    }

    // ------------------------------------------------------------------
    // Requisição HTTP genérica
    // ------------------------------------------------------------------
    private static String requisicao(String metodo, String endereco, String corpoJson) throws IOException {
        HttpURLConnection conexao = null;
        StringBuilder registro = new StringBuilder();
        String hora = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());

        try {
            conexao = (HttpURLConnection) new URL(endereco).openConnection();
            conexao.setRequestMethod(metodo);
            conexao.setConnectTimeout(TIMEOUT_MS);
            conexao.setReadTimeout(TIMEOUT_MS);
            conexao.setRequestProperty("Accept", "application/json");

            Log.d(TAG, "--> " + metodo + " " + endereco);
            registro.append("[").append(hora).append("] ").append(metodo).append(" ").append(endereco).append("\n");

            if (corpoJson != null) {
                conexao.setDoOutput(true);
                conexao.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                Log.d(TAG, "--> JSON enviado: " + corpoJson);
                registro.append("Enviado: ").append(corpoJson).append("\n");

                try (OutputStream os = conexao.getOutputStream()) {
                    os.write(corpoJson.getBytes(StandardCharsets.UTF_8));
                }
            }

            int codigo = conexao.getResponseCode();
            InputStream is = (codigo >= 200 && codigo < 300)
                    ? conexao.getInputStream()
                    : conexao.getErrorStream();
            String resposta = (is != null) ? lerTudo(is) : "";

            Log.d(TAG, "<-- HTTP " + codigo + " (" + metodo + ")");
            Log.d(TAG, "<-- JSON recebido: " + resposta);
            registro.append("HTTP ").append(codigo).append("\n");
            registro.append("Recebido: ").append(resumir(resposta));

            if (codigo < 200 || codigo >= 300) {
                throw new IOException("HTTP " + codigo);
            }
            return resposta;

        } catch (IOException e) {
            if (registro.indexOf("HTTP ") < 0) {
                registro.append("Falha: ").append(e.getMessage());
            }
            throw e;
        } finally {
            adicionarLog(registro.toString());
            if (conexao != null) conexao.disconnect();
        }
    }

    private static String lerTudo(InputStream is) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String linha;
            while ((linha = br.readLine()) != null) {
                sb.append(linha);
            }
        }
        return sb.toString();
    }

    private static String resumir(String texto) {
        return texto.length() > 600 ? texto.substring(0, 600) + "…" : texto;
    }

    private static String descreverErro(Exception e) {
        if (e instanceof java.net.UnknownHostException) return "Sem conexão com a internet.";
        if (e instanceof java.net.SocketTimeoutException) return "O servidor demorou para responder.";
        return e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
    }

    private static synchronized void adicionarLog(String texto) {
        logChamadas.add(0, texto);
        while (logChamadas.size() > MAX_LOG) {
            logChamadas.remove(logChamadas.size() - 1);
        }
    }

    /** Texto com as últimas chamadas HTTP (mais recente primeiro). */
    public static synchronized String getLogChamadas() {
        if (logChamadas.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String s : logChamadas) {
            sb.append(s).append("\n\n");
        }
        return sb.toString().trim();
    }
}
